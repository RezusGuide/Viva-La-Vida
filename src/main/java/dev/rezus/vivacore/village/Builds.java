package dev.rezus.vivacore.village;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import dev.rezus.vivacore.VivaCore;
import dev.rezus.vivacore.builder.Paper;
import dev.rezus.vivacore.builder.Requests;
import dev.rezus.vivacore.builder.Works;
import dev.rezus.vivacore.orders.Order;
import dev.rezus.vivacore.orders.Orders;
import dev.rezus.vivacore.stage.ServerStage;
import dev.rezus.vivacore.village.npc.ResidentConfig;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.coordinates.BlockPosArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Стройки деревни (Р1, заметка 29). Староста просит здание ({@link Building}), игроки ставят два колышка — участок; на нём ломать и строить
 * можно без штрафа, старое здание запомнено. Пока строят, здания этого типа нет: жители едят у костра, а когда запасы кончаются, на доске
 * срочные заказы. «Готово» у старосты — здание временно открыто, беда кончилась, староста зовёт строителя ({@link Requests#work}); печать
 * ({@link Works.Handler#accepted}) или команда оператора — принято, праздник. Стройка одна за раз; следующая — только после печати.
 */
public final class Builds {
    private Builds() {}

    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(VivaCore.MOD_ID);
    /** Колышек: два щелчка по земле — два угла участка. Даёт староста. */
    public static final DeferredItem<Item> STAKE = ITEMS.registerSimpleItem("stake", new Item.Properties().stacksTo(16));
    /** Вещь на память от жителя (Р3, дружба 3 и 5): имя и надпись — компоненты стека, сам предмет один на всех. */
    public static final DeferredItem<Item> KEEPSAKE = ITEMS.registerSimpleItem("keepsake", new Item.Properties().stacksTo(1));
    /** Лист для кузнеца: семь вопросов о своей вещи. Ответы хранит мир ({@code npc.SmithData}), сам лист — только чтобы их открыть. */
    public static final DeferredItem<Item> SHEET = ITEMS.registerItem("smith_sheet", dev.rezus.vivacore.village.npc.SmithSheets.Blank::new, new Item.Properties().stacksTo(1));

    /**
     * Р5: домик для нового жителя. Не из списка строек: просит игрок с репутацией «Друг», строить можно сколько угодно раз, по одному. Беды
     * нет (жители живут где жили), старого здания не ищем; внутри — светло-серая кровать, как у всех в деревне. Принят — свободное место для новичка.
     */
    public static final String COTTAGE = "cottage";
    static final Building HUT = new Building(COTTAGE, Marks.Kind.HOUSE, 1, List.of(), List.of(), List.of("graybed"));
    /**
     * Кузня: просит не староста, а сам кузнец ({@link dev.rezus.vivacore.village.npc.Smith}), колышки его, с меткой. Общей очереди не ждёт: идёт рядом с
     * любой другой стройкой, беды и срочных заказов у неё нет. Одна на деревню.
     */
    public static final String SMITHY = "smithy";
    static final Building FORGE = new Building(SMITHY, Marks.Kind.SMITHY, 1, List.of(), List.of(), List.of("anvil", "furnace", "water", "chest", "light", "smithbed"));
    /** Вопрос старосте «перестроим …»: дальше id здания. */
    static final String REBUILD = "rebuild_";
    /** Метка в самом колышке: он ставит домик или перестройку (id здания), а не стройку из списка. Переживает перезапуск и передачу другому. */
    private static final String STAKE_BUILD = "vivacore_build";

    /** Отказ в участке: причина (для тестов) и что сказать игроку. */
    public record Refusal(String reason, Component text) {}

    /** Только для тестов: игровой день вместо часов мира. */
    @Nullable
    static Long testDay;
    private static final Map<UUID, BlockPos> CORNER = new HashMap<>();
    private static List<? extends String> source;
    private static List<Building> buildings = List.of();

    public static void register(IEventBus mod, IEventBus bus) {
        ITEMS.register(mod);
        bus.addListener(Builds::onUse);
        Perks.register(bus);
        bus.addListener((net.neoforged.neoforge.event.tick.ServerTickEvent.Post e) -> {
            if (e.getServer().getTickCount() % 10 == 0) for (ServerPlayer p : e.getServer().getPlayerList().getPlayers()) frame(p);
            if (e.getServer().getTickCount() % 200 == 0) stalled(e.getServer());
        });
        bus.addListener((PlayerEvent.PlayerLoggedOutEvent e) -> CORNER.remove(e.getEntity().getUUID()));
        Orders.urgent = Builds::urgent;
        dev.rezus.vivacore.orders.Order.sporeNear = Growth::sporeNear;
        Orders.authorHere = (s, id) -> {
            String who = dev.rezus.vivacore.village.npc.Talks.author(id);
            return who == null || dev.rezus.vivacore.village.npc.Newcomers.here(s, who);
        };
        Orders.finished = (p, o) -> { // срочные заказы стройки и автор просьбы (Р3)
            finished(p, o);
            dev.rezus.vivacore.village.npc.Talks.orderDone(p, o);
        };
        Works.handler = new Works.Handler() {
            @Override
            public List<Works.Work> pending(MinecraftServer server) {
                List<Works.Work> out = new ArrayList<>();
                for (Plot p : VillageData.get(server).plots) {
                    if (p.state == Plot.State.OPEN) out.add(new Works.Work(p.key(), title(p), GlobalPos.of(Level.OVERWORLD, p.box.getCenter())));
                }
                return out;
            }

            @Override
            public void accepted(MinecraftServer server, String id, Paper paper) {
                Plot p = byKey(server, id);
                if (p != null && p.active()) accept(server, p, paper.names());
            }

            @Override
            public void returned(MinecraftServer server, String id, Paper paper) {
                // «Доработать»: здание остаётся временно открытым, беды нет; доделают — снова скажут старосте.
                // Записка уходит строителю и members, а звавший мог её не увидеть: староста запомнит и перескажет (23.12)
                Plot p = byKey(server, id);
                if (p == null) return;
                p.almostMarks = paper.marks();
                p.almostNote = paper.note();
                VillageData.get(server).setDirty();
                ServerPlayer by = p.by == null ? null : server.getPlayerList().getPlayer(p.by);
                if (by != null) by.sendSystemMessage(Component.translatable("vivacore.elder.name").append(": ").append(almost(p)));
            }
        };
    }

    // ---------------------------------------------------------------- данные

    public static List<Building> buildings() {
        List<? extends String> s = ResidentConfig.get(ResidentConfig.BUILDINGS);
        if (s != source) {
            List<Building> out = new ArrayList<>();
            for (String line : s) {
                Building b = Building.parse(line);
                if (b == null) VivaCore.LOGGER.warn("Viva Core: стройки — строка не разобрана: {}", line);
                else out.add(b);
            }
            buildings = List.copyOf(out);
            source = s;
        }
        return buildings;
    }

    @Nullable
    public static Building building(String id) {
        if (id.equals(COTTAGE)) return HUT;
        if (id.equals(SMITHY)) return FORGE;
        for (Building b : buildings()) if (b.id().equals(id)) return b;
        return null;
    }

    static long day(MinecraftServer server) {
        return testDay != null ? testDay : server.overworld().getDayTime() / 24000L;
    }

    static Component title(Plot p) {
        Building b = building(p.building);
        return b == null ? Component.literal(p.building) : b.title();
    }

    /** Стройка, которая идёт, а нет её — последняя, что ждёт печати; null — никакой. Для команд оператора и подсказок. Кузня — после остальных. */
    @Nullable
    public static Plot active(MinecraftServer server) {
        Plot open = null;
        for (Plot p : VillageData.get(server).plots) {
            if (forge(p)) continue;
            if (p.state == Plot.State.BUILDING) return p;
            if (p.active()) open = p;
        }
        Plot forge = open != null ? null : smithy(server);
        return forge != null && forge.active() ? forge : open;
    }

    private static boolean forge(Plot p) {
        return SMITHY.equals(p.building);
    }

    /** Кузня: строится, ждёт печати или принята; null — участка нет (или колышки убрали). */
    @Nullable
    public static Plot smithy(MinecraftServer server) {
        for (Plot p : VillageData.get(server).plots) if (forge(p) && p.state != Plot.State.RETURNED) return p;
        return null;
    }

    /** Кузня открыта: кузнец работает (печати ждать не надо — как и в других зданиях). */
    public static boolean smithyWorks(MinecraftServer server) {
        Plot p = smithy(server);
        return p != null && p.state != Plot.State.BUILDING;
    }

    /**
     * Стройка, которая ещё строится; null — нет. Одна за раз — только она: здание, открытое и ждущее печати строителя, очередь не держит
     * (Мыслитель 23.12: Батыр бывает в игре не всегда). Участки, ждущие печати, накрывать по-прежнему нельзя. Кузня идёт мимо очереди: {@link #smithy}.
     */
    @Nullable
    public static Plot underway(MinecraftServer server) {
        for (Plot p : VillageData.get(server).plots) if (p.state == Plot.State.BUILDING && !forge(p)) return p;
        return null;
    }

    /** Ждут печати, а строителя к ним сейчас не звали (он вернул «почти» или заявки не было): по ним «Готово! Зови строителя» сработает. */
    static List<Plot> uncalled(MinecraftServer server) {
        List<Plot> out = new ArrayList<>();
        for (Plot p : VillageData.get(server).plots) if (p.state == Plot.State.OPEN && !forge(p) && !Requests.workWaiting(server, p.key())) out.add(p);
        return out;
    }

    @Nullable
    static Plot byKey(MinecraftServer server, String key) {
        for (Plot p : VillageData.get(server).plots) if (p.key().equals(key)) return p;
        return null;
    }

    /** Блок на участке идущей стройки: тут ломают и строят без штрафа, сундуки — не кража. */
    public static boolean site(MinecraftServer server, BlockPos at) {
        for (Plot p : VillageData.get(server).plots) if (p.active() && p.box.isInside(at)) return true;
        return false;
    }

    /** На участке поставили блок: стройка движется. true — это участок. */
    static boolean built(MinecraftServer server, BlockPos at) {
        for (Plot p : VillageData.get(server).plots) {
            if (!p.active() || !p.box.isInside(at)) continue;
            p.moved = day(server);
            p.told = false;
            VillageData.get(server).setDirty();
            return true;
        }
        return false;
    }

    /** Строитель правит своё после печати: несколько дней блоки здания — без штрафа. */
    static boolean graced(ServerPlayer who, BlockPos at) {
        for (Plot p : VillageData.get(who.server).plots) {
            if (p.state == Plot.State.ACCEPTED && p.box.isInside(at) && day(who.server) - p.accepted < ResidentConfig.get(ResidentConfig.BUILD_GRACE)
                    && (who.getUUID().equals(p.by) || p.names.stream().anyMatch(who.getGameProfile().getName()::equalsIgnoreCase))) return true;
        }
        return false;
    }

    /** Сколько игровых дней на участке не ставили блоков; дольше {@code buildStalledDays} — стройка стоит. */
    static boolean stands(MinecraftServer server, Plot p) {
        int days = ResidentConfig.get(ResidentConfig.BUILD_STALLED);
        return days > 0 && p.state == Plot.State.BUILDING && day(server) - Math.max(p.start, p.moved) >= days;
    }

    /** Стройка стоит: один раз сказать операторам (нет их — подождать). Поставят блок — счёт сначала. true — сказали. */
    static boolean stalled(MinecraftServer server) {
        Plot p = underway(server);
        if (p == null || p.told || !stands(server, p)) return false;
        for (ServerPlayer op : server.getPlayerList().getPlayers()) {
            if (!op.hasPermissions(dev.rezus.vivacore.VivaConfig.homeCommandPermission())) continue;
            op.sendSystemMessage(Component.translatable("vivacore.build.stalled.op", title(p), day(server) - Math.max(p.start, p.moved)));
            p.told = true;
        }
        if (p.told) VillageData.get(server).setDirty();
        return p.told;
    }

    /** Здание этого типа сейчас строят: в старое не ходят. */
    public static boolean closed(MinecraftServer server, @Nullable Marks.Kind kind) {
        Plot p = underway(server);
        Building b = p == null || p.state != Plot.State.BUILDING ? null : building(p.building);
        return b != null && b != HUT && kind != null && b.kind() == kind; // пока строят домик, дома жителей открыты
    }

    /** День беды: 0 — запасы ещё есть, 1..N — какой срочный заказ на доске; −1 — беды нет. */
    public static int trouble(MinecraftServer server) {
        Plot p = underway(server);
        Building b = p == null || p.state != Plot.State.BUILDING ? null : building(p.building);
        if (b == null || b == HUT || p.again) return -1;
        long d = day(server) - p.start - ResidentConfig.get(ResidentConfig.BUILD_STORES);
        return d < 0 ? 0 : (int) Math.min(b.orders().size(), d + 1);
    }

    /** Запасы кончились совсем: в здание этого типа не сходить и есть нечего. */
    public static boolean empty(MinecraftServer server, @Nullable Marks.Kind kind) {
        if (!closed(server, kind)) return false;
        Building b = building(underway(server).building);
        return b != null && !underway(server).again && !b.orders().isEmpty() && trouble(server) >= b.orders().size();
    }

    /** Фраза жителя о беде, а нет её — о новом уровне деревни (Р6); null — сказать нечего. */
    @Nullable
    public static Component voice(MinecraftServer server, String who) {
        Plot p = underway(server);
        Building b = p == null || p.state != Plot.State.BUILDING ? null : building(p.building);
        return b != null && !p.again && b.voices().contains(who) ? Component.translatable("vivacore.resident." + who + ".build." + b.id()) : Growth.voice(server, who);
    }

    /** Что староста просит построить: первое по списку, до чего дошла стадия, ещё не принятое. null — стройка идёт или просить нечего. */
    @Nullable
    public static Building offer(MinecraftServer server) {
        if (underway(server) != null) return null;
        int stage = ServerStage.get(server);
        for (Building b : buildings()) if (b.stage() <= stage && !built(server, b.id())) return b;
        return null;
    }

    /** Построено или уже ждёт печати: второй раз не просить. */
    static boolean built(MinecraftServer server, String id) {
        for (Plot p : VillageData.get(server).plots) if (p.building.equals(id) && (p.state == Plot.State.ACCEPTED || p.state == Plot.State.OPEN)) return true;
        return false;
    }

    // ---------------------------------------------------------------- срочные заказы

    /** Стройка, чей срочный заказ сейчас на доске: идущая или только что открытая (последняя поставка — ещё день после открытия). */
    @Nullable
    private static Plot ordering(MinecraftServer server) {
        List<Plot> plots = VillageData.get(server).plots;
        for (int i = plots.size() - 1; i >= 0; i--) {
            Plot p = plots.get(i);
            if (p.again || forge(p)) continue;
            if (p.state == Plot.State.BUILDING) return p;
            if (p.state != Plot.State.RETURNED && p.open >= 0 && p.last > 0 && day(server) <= p.open + 1) return p;
        }
        return null;
    }

    /** Срочный заказ сегодня; null — нет: запасы есть, беда кончилась, или за стройку сдали уже сколько можно. */
    @Nullable
    static Order urgent(MinecraftServer server) {
        Plot p = ordering(server);
        Building b = p == null ? null : building(p.building);
        if (b == null || p.given >= ResidentConfig.get(ResidentConfig.BUILD_ORDERS)) return null;
        int n = p.state == Plot.State.BUILDING ? trouble(server) : p.last;
        return n < 1 || n > b.orders().size() ? null : b.orders().get(n - 1);
    }

    static List<Order> urgent(ServerPlayer p) {
        Order o = urgent(p.server);
        return o == null ? List.of() : List.of(o);
    }

    static void finished(ServerPlayer p, Order o) {
        if (!o.id().startsWith("urgent_")) return;
        Plot plot = ordering(p.server);
        if (plot == null) return;
        plot.given++;
        VillageData.get(p.server).setDirty();
    }

    // ---------------------------------------------------------------- староста

    /** Открытая стройка, которую строитель вернул «почти»; null — таких нет. */
    @Nullable
    static Plot almost(MinecraftServer server) {
        for (Plot p : VillageData.get(server).plots) if (p.state == Plot.State.OPEN && p.almostMarks >= 0) return p;
        return null;
    }

    /** Пересказ записки строителя: что поправить (галочки без отметки) и его слова. */
    public static Component almost(Plot p) {
        Paper.Kind kind = Paper.Kind.BUILDING;
        MutableComponent todo = Component.empty();
        for (int i = 0; i < kind.checks.size(); i++) {
            if ((p.almostMarks >> i & 1) == 1) continue;
            if (!todo.getSiblings().isEmpty()) todo.append("; ");
            todo.append(Component.translatable(kind.key("check." + kind.checks.get(i) + ".todo")));
        }
        MutableComponent out = todo.getSiblings().isEmpty() ? Component.translatable("vivacore.build.almost.marks", title(p))
                : Component.translatable("vivacore.build.almost", title(p), todo);
        if (!p.almostNote.isBlank()) out.append(" ").append(Component.translatable("vivacore.build.almost.note", dev.rezus.vivacore.builder.Notes.text(p.almostNote)));
        return out.append(" ").append(Component.translatable("vivacore.build.almost.again"));
    }

    /** Вопросы старосте о стройке. */
    static void options(ServerPlayer p, List<String> out) {
        Plot plot = underway(p.server);
        if (plot != null || offer(p.server) != null) out.add("build"); // только когда сработает: идёт стройка или есть что просить
        if (plot != null || !uncalled(p.server).isEmpty()) out.add("build_ready");
        if (plot != null && cancellable(p, plot)) out.add("build_cancel");
        if (plot == null && friend(p)) out.add("cottage");
        if (!again(p.server).isEmpty()) out.add("rebuild");
        if (almost(p.server) != null) out.add("almost");
    }

    /** «Чем помочь деревне?»: просьба и колышки, или как идёт стройка. */
    static Component ask(ServerPlayer p) {
        Plot plot = underway(p.server);
        if (plot != null) return Perks.help(p, plot, Component.translatable(stands(p.server, plot) ? "vivacore.build.stalled" : "vivacore.build.going", title(plot)), true);
        Building b = offer(p.server);
        if (b == null) return Component.translatable("vivacore.build.none");
        stakes(p, "");
        return Component.translatable("vivacore.build." + b.id() + ".ask").append("\n\n").append(Component.translatable("vivacore.build.stakes", b.title()))
                .append("\n\n").append(limits());
    }

    /** Чего на участке нельзя: высота, подвал, машины и живой огонь (граница деревни их гасит). */
    private static Component limits() {
        return Component.translatable("vivacore.build.stakes.limits", ResidentConfig.get(ResidentConfig.BUILD_HEIGHT), DEPTH);
    }

    /** «Убрать колышки»: пока ничего старого не тронули — начавший; стройка стоит — любой. */
    static boolean cancellable(ServerPlayer p, Plot plot) {
        return plot.state == Plot.State.BUILDING && (p.getUUID().equals(plot.by) || stands(p.server, plot)) && untouched(p.server.overworld(), plot);
    }

    static Component cancel(ServerPlayer p) {
        Plot plot = underway(p.server);
        if (plot == null) return Component.translatable("vivacore.build.none");
        if (!cancellable(p, plot)) return Component.translatable("vivacore.build.cancel.late", title(plot));
        restore(p.server, plot);
        return Component.translatable("vivacore.build.cancel", title(plot));
    }

    /** Р5: есть принятый домик, чей участок сейчас не загружен, — свободна ли там кровать, сейчас не узнать. */
    public static boolean cottageUnloaded(ServerLevel level) {
        for (Plot p : VillageData.get(level.getServer()).plots)
            if (p.state == Plot.State.ACCEPTED && COTTAGE.equals(p.building) && !level.isLoaded(p.box.getCenter())) return true;
        return false;
    }

    /** Для тестов: принятый домик на этом участке. */
    public static void testCottage(MinecraftServer server, BoundingBox box) {
        VillageData v = VillageData.get(server);
        Plot p = new Plot(100000 + v.plots.size(), COTTAGE, box);
        p.state = Plot.State.ACCEPTED;
        v.plots.add(p);
    }

    /** Репутация «Друг»: можно просить домик для нового жителя. */
    static boolean friend(ServerPlayer p) {
        return !Reputation.enabled() || Reputation.level(p).ordinal() >= Reputation.Level.FRIEND.ordinal();
    }

    /** «Построим домик?»: стройка идёт — подождать; не друг — рано; иначе колышки, и следующие два колышка этого игрока — домик. */
    static Component cottage(ServerPlayer p) {
        if (underway(p.server) != null) return Component.translatable("vivacore.build.stake.busy");
        if (!friend(p)) return Component.translatable("vivacore.build.cottage.friend");
        stakes(p, COTTAGE);
        Component ask = Component.translatable("vivacore.build.cottage.ask").append("\n\n").append(Component.translatable("vivacore.build.stakes", HUT.title()));
        // мест в деревне нет (и пустых домиков хватает на все): сказать до стройки, а не после; домик всё равно идёт в рост деревни
        int room = Growth.free(p.server) - dev.rezus.vivacore.village.npc.Moves.emptyBeds(p.serverLevel());
        if (room > 0) return ask.copy().append("\n\n").append(limits());
        // без пределов участка: с ними фраза длиннее экрана, и нижние вопросы уходят за край
        return Component.translatable("vivacore.build.cottage.level", Growth.limit(p.server)).append("\n\n").append(ask);
    }

    /** Принятые здания, которые уже можно перестроить: прошло время, стройки нет и новой просьбы у старосты тоже. */
    static List<Building> again(MinecraftServer server) {
        List<Building> out = new ArrayList<>();
        if (underway(server) != null || offer(server) != null) return out;
        for (Building b : buildings()) {
            long last = Long.MIN_VALUE;
            boolean waits = false;
            for (Plot p : VillageData.get(server).plots) {
                if (!p.building.equals(b.id())) continue;
                if (p.state == Plot.State.ACCEPTED) last = Math.max(last, p.accepted);
                waits |= p.state == Plot.State.OPEN;
            }
            if (!waits && last != Long.MIN_VALUE && day(server) - last >= ResidentConfig.get(ResidentConfig.BUILD_AGAIN)) out.add(b);
        }
        return out;
    }

    /** «Перестроим …»: свои колышки; участок накроет старое целиком. null — такого вопроса нет. */
    @Nullable
    static Component rebuild(ServerPlayer p, String id) {
        Building b = building(id);
        if (b == null || !again(p.server).contains(b)) return null;
        stakes(p, id);
        return Component.translatable("vivacore.build.rebuild", b.title()).append("\n\n").append(limits());
    }

    private static void stakes(ServerPlayer p, String build) {
        int have = 0;
        for (int i = 0; i < p.getInventory().getContainerSize(); i++) {
            ItemStack s = p.getInventory().getItem(i);
            if (s.is(STAKE.get()) && tag(s).equals(build)) have += s.getCount();
        }
        if (have >= 2) return;
        ItemStack stakes = stakes(build);
        if (!p.getInventory().add(stakes)) p.drop(stakes, false);
    }

    /** Два колышка; у домика и перестройки — с меткой и подписью, для чего они. */
    static ItemStack stakes(String build) {
        ItemStack s = new ItemStack(STAKE.get(), 2);
        Building b = build.isEmpty() ? null : building(build);
        if (b != null) {
            CompoundTag t = new CompoundTag();
            t.putString(STAKE_BUILD, build);
            s.set(net.minecraft.core.component.DataComponents.CUSTOM_DATA, net.minecraft.world.item.component.CustomData.of(t));
            s.set(net.minecraft.core.component.DataComponents.LORE, new net.minecraft.world.item.component.ItemLore(List.of(b.title())));
        }
        return s;
    }

    private static String tag(ItemStack s) {
        var data = s.get(net.minecraft.core.component.DataComponents.CUSTOM_DATA);
        return data == null ? "" : data.copyTag().getString(STAKE_BUILD);
    }

    /** «Готово, зови строителя»: здание временно открыто, беда кончилась, заявка у строителя. */
    static Component ready(ServerPlayer p) {
        Plot plot = underway(p.server);
        if (plot == null) plot = uncalled(p.server).stream().findFirst().orElse(null); // ждёт печати, строитель вернул «почти» — позвать снова
        return plot == null ? Component.translatable("vivacore.build.none") : ready(p, plot);
    }

    private static Component ready(ServerPlayer p, Plot plot) {
        List<Component> missing = missing(p.serverLevel(), plot); // и у открытого: после «почти» его могли разобрать
        if (!missing.isEmpty()) {
            Component line = Component.translatable("vivacore.build.check", title(plot));
            for (Component m : missing) line = line.copy().append("\n• ").append(m);
            return Perks.help(p, plot, line, false);
        }
        if (plot.state == Plot.State.BUILDING) open(p.server, plot);
        Requests.work(p.server, p, plot.key(), title(plot), GlobalPos.of(Level.OVERWORLD, plot.box.getCenter()));
        return Component.translatable("vivacore.build.ready", title(plot));
    }

    // ---------------------------------------------------------------- кузня

    /** Кузнец даёт два колышка с меткой; уже есть — не даёт. */
    public static void smithyStakes(ServerPlayer p) {
        stakes(p, SMITHY);
    }

    /** «Кузня готова»: тот же осмотр и тот же зов строителя, что у старосты. null — звать не к чему: участка нет, строителя уже позвали, принята. */
    @Nullable
    public static Component smithyReady(ServerPlayer p) {
        return smithyCallable(p.server) ? ready(p, smithy(p.server)) : null;
    }

    public static boolean smithyCallable(MinecraftServer server) {
        Plot plot = smithy(server);
        return plot != null && plot.active() && !Requests.workWaiting(server, plot.key());
    }

    /** «Уберём колышки» кузни: на тех же условиях, что у старосты. null — нельзя. */
    @Nullable
    public static Component smithyCancel(ServerPlayer p) {
        if (!smithyCancellable(p)) return null;
        Plot plot = smithy(p.server);
        restore(p.server, plot);
        return Component.translatable("vivacore.build.cancel", title(plot));
    }

    public static boolean smithyCancellable(ServerPlayer p) {
        Plot plot = smithy(p.server);
        return plot != null && cancellable(p, plot);
    }

    /** Кузня строится, но блоков давно не ставили. */
    public static boolean smithyStands(MinecraftServer server) {
        Plot plot = smithy(server);
        return plot != null && stands(server, plot);
    }

    // ---------------------------------------------------------------- колышки

    private static void onUse(PlayerInteractEvent.RightClickBlock e) {
        if (!e.getItemStack().is(STAKE.get())) return;
        e.setCanceled(true);
        e.setCancellationResult(InteractionResult.SUCCESS);
        if (e.getHand() != InteractionHand.MAIN_HAND || !(e.getEntity() instanceof ServerPlayer p)) return;
        stake(p, e.getPos(), e.getItemStack());
    }

    /** Колышек в землю: первый — угол, второй — участок и начало стройки. Присев — снова первый: иначе с неудачного угла не уйти до перезахода. */
    public static void stake(ServerPlayer p, BlockPos at, ItemStack stack) {
        String tag = tag(stack);
        boolean forge = tag.equals(SMITHY);
        Building again = tag.isEmpty() || tag.equals(COTTAGE) || forge ? null : building(tag);
        if (again != null && !again(p.server).contains(again)) again = null;
        Building b = forge ? smithy(p.server) == null ? FORGE : null : underway(p.server) != null ? null : tag.equals(COTTAGE) ? HUT : again != null ? again : offer(p.server);
        if (b == HUT && !friend(p)) {
            p.displayClientMessage(Component.translatable("vivacore.build.cottage.friend"), true);
            return;
        }
        if (b == null) {
            p.displayClientMessage(Component.translatable(forge ? "vivacore.build.stake.smithy" : underway(p.server) != null ? "vivacore.build.stake.busy" : "vivacore.build.none"), true);
            return;
        }
        BlockPos first = CORNER.remove(p.getUUID());
        if (first == null || first.equals(at) || p.isShiftKeyDown() || p.level().dimension() != Level.OVERWORLD) {
            CORNER.put(p.getUUID(), at.immutable());
            p.displayClientMessage(Component.translatable("vivacore.build.stake.first", at.getX(), at.getZ()), true);
            p.playNotifySound(SoundEvents.WOOD_PLACE, SoundSource.PLAYERS, 0.8f, 1.2f);
            return;
        }
        Refusal why = start(p.serverLevel(), p, b, first, at, again != null);
        if (why != null) {
            CORNER.put(p.getUUID(), first);
            p.displayClientMessage(why.text(), true);
            return;
        }
        stack.shrink(Math.min(2, stack.getCount()));
        Component more = forge ? null : Perks.stall(p, underway(p.server), false);
        if (more != null) p.sendSystemMessage(more);
    }

    // ---------------------------------------------------------------- ход стройки

    private static Refusal no(String reason, Object... args) {
        return new Refusal(reason, Component.translatable("vivacore.build.stake." + reason, args));
    }

    /** На сколько блоков ниже нижнего колышка участок. */
    private static final int DEPTH = 3;

    /** Участок между колышками: от нижнего на 3 вниз, от верхнего на {@code buildPlotHeight} вверх. */
    static BoundingBox box(BlockPos a, BlockPos c) {
        return new BoundingBox(Math.min(a.getX(), c.getX()), Math.min(a.getY(), c.getY()) - DEPTH, Math.min(a.getZ(), c.getZ()),
                Math.max(a.getX(), c.getX()), Math.max(a.getY(), c.getY()) + ResidentConfig.get(ResidentConfig.BUILD_HEIGHT), Math.max(a.getZ(), c.getZ()));
    }

    /** Начать стройку на участке между двумя колышками. null — начата, иначе отказ. */
    @Nullable
    static Refusal start(ServerLevel level, @Nullable ServerPlayer by, Building b, BlockPos a, BlockPos c) {
        return start(level, by, b, a, c, false);
    }

    /** @param again перестройка принятого здания: участок обязан накрыть его целиком */
    @Nullable
    static Refusal start(ServerLevel level, @Nullable ServerPlayer by, Building b, BlockPos a, BlockPos c, boolean again) {
        MinecraftServer server = level.getServer();
        if (b == FORGE ? smithy(server) != null : underway(server) != null) return no(b == FORGE ? "smithy" : "busy");
        int size = ResidentConfig.get(ResidentConfig.BUILD_SIZE), near = ResidentConfig.get(ResidentConfig.BUILD_NEAR);
        int dx = Math.abs(a.getX() - c.getX()) + 1, dz = Math.abs(a.getZ() - c.getZ()) + 1;
        if (dx > size || dz > size) return no("big", size);
        if (dx < 3 || dz < 3) return no("small");
        int slope = ResidentConfig.get(ResidentConfig.BUILD_SLOPE);
        if (Math.abs(a.getY() - c.getY()) > slope) return no("tall", slope);
        if (!Growth.reachable(server, a) || !Growth.reachable(server, c)) return no("far");
        BoundingBox box = box(a, c);
        // на месте старого здания этого типа или рядом с ним; старого нет — где угодно в деревне
        ReputationData d = ReputationData.get(server);
        String mark = null;
        boolean any = false;
        for (var e : d.kinds.entrySet()) {
            if (b == HUT) break; // домик — всегда новый, старый не ищем
            if (e.getValue() != b.kind() || !d.buildings.containsKey(e.getKey())) continue;
            any = true;
            for (BoundingBox old : d.buildings.get(e.getKey())) if (old.inflatedBy(near).intersects(box)) mark = e.getKey();
        }
        if (any && mark == null) return no("old", near);
        if (again && mark != null && !covers(box, d.buildings.get(mark))) return no("whole");
        // чужое не накрывать: другие здания деревни, место старосты, кровати жителей, дома игроков, другие участки
        for (var e : d.buildings.entrySet()) {
            if (e.getKey().equals(mark)) continue;
            for (BoundingBox other : e.getValue()) if (other.intersects(box)) return no("building", e.getKey());
        }
        BlockPos spawn = VillageData.get(server).point;
        int off = ResidentConfig.get(ResidentConfig.BUILD_SPAWN);
        if (spawn != null && off > 0 && box.inflatedBy(off - 1).isInside(spawn)) return no("spawn", off);
        BlockPos elder = Elder.home(server);
        if (elder != null && box.isInside(elder) && !(mark != null && Marks.inside(d.buildings.get(mark), elder))) return no("elder");
        String taken = dev.rezus.vivacore.village.npc.Population.occupied(level, box);
        if (taken != null) return no(taken);
        for (Plot p : VillageData.get(server).plots) {
            if (p.state != Plot.State.RETURNED && p.box.intersects(box) && !(p.state == Plot.State.ACCEPTED && p.mark != null && p.mark.equals(mark))) {
                return no("plot", title(p));
            }
        }
        if (by != null) for (var e : d.placed.entrySet()) { // чужие вещи не сносят и не забирают
            BlockPos at = BlockPos.of(e.getKey());
            if (!box.isInside(at) || e.getValue().equals(by.getUUID()) || Growth.housemates(server, by.getUUID(), e.getValue())) continue;
            var items = level.getCapability(net.neoforged.neoforge.capabilities.Capabilities.ItemHandler.BLOCK, at, null);
            if (items == null) continue;
            for (int i = 0; i < items.getSlots(); i++) if (!items.getStackInSlot(i).isEmpty()) return no("chest", at.getX(), at.getY(), at.getZ());
        }
        VillageData v = VillageData.get(server);
        Plot plot = new Plot(v.nextPlot++, b.id(), box);
        plot.start = plot.moved = day(server);
        plot.again = again;
        plot.by = by == null ? null : by.getUUID();
        // старое здание целиком на участке — новое его заменит; рядом или краем — старое останется стоять, чужим не станет
        if (mark == null || covers(box, d.buildings.get(mark))) plot.mark = mark;
        else plot.old = mark;
        StructureTemplate before = new StructureTemplate();
        before.fillFromWorld(level, new BlockPos(box.minX(), box.minY(), box.minZ()), box.getLength().offset(1, 1, 1), false, Blocks.AIR);
        BuildData bd = BuildData.get(server);
        bd.blocks.put(plot.id, before.save(new CompoundTag()));
        long[] air = new long[(volume(box) + 63) / 64];
        int i = 0;
        for (BlockPos at : cells(box)) {
            if (level.getBlockState(at).isAir()) air[i >> 6] |= 1L << (i & 63);
            i++;
        }
        bd.air.put(plot.id, air);
        bd.paths.put(plot.id, d.paths.stream().mapToLong(Long::longValue).filter(at -> box.isInside(BlockPos.of(at))).toArray());
        bd.setDirty();
        v.plots.add(plot);
        v.setDirty();
        CORNER.clear();
        tell(server, Component.translatable("vivacore.build.started", by == null ? Component.translatable("vivacore.elder.name") : by.getDisplayName(), b.title()));
        return null;
    }

    /** Участок накрывает здание целиком; свес крыши в один блок не в счёт. */
    private static boolean covers(BoundingBox plot, List<BoundingBox> old) {
        BoundingBox wide = plot.inflatedBy(1);
        for (BoundingBox b : old) if (!wide.isInside(b.minX(), b.minY(), b.minZ()) || !wide.isInside(b.maxX(), b.maxY(), b.maxZ())) return false;
        return true;
    }

    /** Готово: здание временно открыто — отметка типа на участке, жители идут туда, беда кончилась. */
    static void open(MinecraftServer server, Plot plot) {
        if (plot.state != Plot.State.BUILDING) return;
        Building b = building(plot.building);
        plot.last = b == FORGE ? 0 : Math.max(0, trouble(server)); // беда — у другой стройки
        plot.open = day(server);
        plot.state = Plot.State.OPEN;
        ReputationData d = ReputationData.get(server);
        BuildData bd = BuildData.get(server);
        if (plot.mark != null && d.buildings.containsKey(plot.mark)) {
            bd.boxes.put(plot.id, new ArrayList<>(d.buildings.get(plot.mark)));
        } else { // старого здания не было: новая отметка с именем здания
            bd.boxes.remove(plot.id); // прежних коробок у неё нет: по этому отмена и отличает новую отметку
            String name = plot.building;
            for (int i = 2; d.buildings.containsKey(name); i++) name = plot.building + "_" + i;
            plot.mark = name;
            if (b != null) d.kinds.put(name, b.kind());
            if (plot.old != null && d.buildings.containsKey(plot.old)) d.kinds.put(plot.old, Marks.Kind.OTHER); // стоит, но жителям туда не нужно
        }
        d.buildings.put(plot.mark, new ArrayList<>(List.of(plot.box)));
        if (b == FORGE) Marks.home(server, plot.mark, List.of(dev.rezus.vivacore.village.npc.Smith.ID)); // кровать в кузне — кузнецу, а не новичку
        d.setDirty();
        bd.setDirty();
        VillageData.get(server).setDirty();
        tell(server, Component.translatable("vivacore.build.opened", title(plot)));
    }

    /** Печать (или команда оператора): принято. Беды нет, отметка остаётся на новом здании, старые блоки больше не нужны. */
    static void accept(MinecraftServer server, Plot plot, List<String> names) {
        if (!plot.active()) return;
        plot.almostMarks = -1;
        plot.almostNote = "";
        open(server, plot);
        plot.state = Plot.State.ACCEPTED;
        plot.accepted = day(server);
        plot.names.clear();
        plot.names.addAll(names);
        BuildData bd = BuildData.get(server);
        bd.blocks.remove(plot.id);
        bd.boxes.remove(plot.id);
        bd.air.remove(plot.id);
        bd.paths.remove(plot.id);
        bd.setDirty();
        VillageData.get(server).setDirty();
        // печать: здание деревенское, а сундуки и бочки — тех, кто их поставил
        ReputationData d = ReputationData.get(server);
        ServerLevel level = server.overworld();
        d.placed.keySet().removeIf(at -> {
            BlockPos pos = BlockPos.of(at);
            if (!plot.box.isInside(pos)) return false;
            Block block = level.getBlockState(pos).getBlock();
            return !(block instanceof net.minecraft.world.level.block.ChestBlock) && !(block instanceof net.minecraft.world.level.block.BarrelBlock);
        });
        d.setDirty();
        // Р5: домик принят, а места в деревне нет (уровень) — не обещать новичка на рассвете, а сказать, чего ждать
        boolean full = COTTAGE.equals(plot.building) && Growth.free(server) <= 0;
        Component open = full ? Component.translatable("vivacore.build.cottage.open.wait", Growth.limit(server))
                : Component.translatable("vivacore.build." + plot.building + ".open");
        Component line = Component.translatable("vivacore.elder.name").append(": ").append(open);
        tell(server, line);
        if (!names.isEmpty()) tell(server, Component.translatable("vivacore.paper.building.sign", String.join(", ", names)));
        int grace = ResidentConfig.get(ResidentConfig.BUILD_GRACE);
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (graced(p, plot.box.getCenter())) p.sendSystemMessage(Component.translatable("vivacore.build.grace", title(plot), grace));
        }
        Perks.accepted(server, plot);
        Growth.sync(server);
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (Village.near(server, GlobalPos.of(p.level().dimension(), p.blockPosition()), 32)) p.playNotifySound(SoundEvents.BELL_BLOCK, SoundSource.AMBIENT, 1f, 1f);
        }
    }

    /**
     * Отменить стройку. Блоков она не трогает: старое цело — возвращать нечего, а разобранное уже у игроков, и поставить его снова значило бы
     * удвоить (25.12). Своё, поставленное на участке, строители забирают сами: оно записано за ними. false — отменять нечего.
     */
    static boolean restore(MinecraftServer server, Plot plot) {
        if (!plot.active()) return false;
        ServerLevel level = server.overworld();
        boolean whole = untouched(level, plot);
        BuildData bd = BuildData.get(server);
        bd.blocks.remove(plot.id);
        bd.air.remove(plot.id);
        ReputationData d = ReputationData.get(server);
        long[] paths = bd.paths.remove(plot.id);
        if (paths != null) for (long at : paths) if (Reputation.pathBlock(level.getBlockState(BlockPos.of(at)))) d.paths.add(at);
        List<BoundingBox> boxes = bd.boxes.remove(plot.id);
        if (plot.state == Plot.State.OPEN && plot.mark != null) {
            if (boxes != null) d.buildings.put(plot.mark, boxes);
            else { // отметку завели при открытии — убрать
                d.buildings.remove(plot.mark);
                Marks.forget(d, plot.mark);
                Building b = building(plot.building);
                if (plot.old != null && b != null && d.buildings.containsKey(plot.old)) d.kinds.put(plot.old, b.kind());
            }
        }
        plot.state = Plot.State.RETURNED;
        Perks.returned(server, plot);
        d.setDirty();
        bd.setDirty();
        VillageData.get(server).setDirty();
        dev.rezus.vivacore.village.npc.Population.rebuilt(level);
        tell(server, Component.translatable(whole ? "vivacore.build.returned" : "vivacore.build.returned.touched", title(plot)));
        return true;
    }

    /** Старое на участке цело: каждый блок здания на месте и в сундуках лежит то же самое. Природа (трава, цветы, вода) не в счёт. */
    static boolean untouched(ServerLevel level, Plot plot) {
        CompoundTag saved = BuildData.get(level.getServer()).blocks.get(plot.id);
        if (saved == null) return false;
        var blocks = level.holderLookup(Registries.BLOCK);
        net.minecraft.nbt.ListTag palette = saved.getList("palette", net.minecraft.nbt.Tag.TAG_COMPOUND), list = saved.getList("blocks", net.minecraft.nbt.Tag.TAG_COMPOUND);
        Block[] was = new Block[palette.size()]; // null — природа
        for (int i = 0; i < was.length; i++) {
            BlockState s = net.minecraft.nbt.NbtUtils.readBlockState(blocks, palette.getCompound(i));
            was[i] = s.isAir() || s.liquid() || Reputation.nature(s) ? null : s.getBlock();
        }
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        for (int i = 0; i < list.size(); i++) {
            CompoundTag t = list.getCompound(i);
            Block b = was[t.getInt("state")];
            if (b == null) continue;
            net.minecraft.nbt.ListTag pos = t.getList("pos", net.minecraft.nbt.Tag.TAG_INT);
            at.set(plot.box.minX() + pos.getInt(0), plot.box.minY() + pos.getInt(1), plot.box.minZ() + pos.getInt(2));
            if (!level.getBlockState(at).is(b)) return false;
            if (!t.contains("nbt")) continue;
            CompoundTag before = t.getCompound("nbt");
            var be = level.getBlockEntity(at);
            CompoundTag now = be == null ? new CompoundTag() : be.saveWithoutMetadata(level.registryAccess());
            for (String k : new String[]{"Items", "LootTable", "Inventory", "inventory", "item", "Item"}) if (!java.util.Objects.equals(before.get(k), now.get(k))) return false;
        }
        return true;
    }

    // ---------------------------------------------------------------- клетки участка и осмотр

    static int volume(BoundingBox box) {
        return box.getXSpan() * box.getYSpan() * box.getZSpan();
    }

    /** Все клетки участка, x быстрее всех, потом y, потом z (как {@code BlockPos.betweenClosed}); позиция изменяемая. */
    static Iterable<BlockPos> cells(BoundingBox box) {
        return BlockPos.betweenClosed(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ());
    }

    private static int index(BoundingBox box, int x, int y, int z) {
        return (x - box.minX()) + (y - box.minY()) * box.getXSpan() + (z - box.minZ()) * box.getXSpan() * box.getYSpan();
    }

    private static boolean wasAir(@Nullable long[] air, int i) {
        return air != null && (air[i >> 6] >>> (i & 63) & 1L) != 0;
    }

    /** Блок идёт в счёт стройки: стоит там, где был воздух. У перестройки — любой, кроме природы и земли: здание вправе остаться в прежних стенах. */
    private static boolean laid(Plot plot, @Nullable long[] air, int i, BlockState s) {
        if (wasAir(air, i)) return true;
        return plot.again && !Reputation.nature(s) && !s.is(net.minecraft.tags.BlockTags.DIRT) && !s.is(net.minecraft.tags.BlockTags.BASE_STONE_OVERWORLD)
                && !s.is(net.minecraft.tags.BlockTags.SAND) && !s.is(Blocks.GRAVEL);
    }

    /** Чего не хватает зданию, по словам старосты: новых блоков, крыши, нужного для дела. Пусто — можно открывать. */
    public static List<Component> missing(ServerLevel level, Plot plot) {
        List<Component> out = new ArrayList<>();
        BoundingBox box = plot.box;
        long[] air = BuildData.get(level.getServer()).air.get(plot.id);
        java.util.Set<String> have = new java.util.HashSet<>();
        int built = 0, i = 0;
        for (BlockPos at : cells(box)) {
            BlockState s = level.getBlockState(at);
            if (!s.isAir()) {
                if (laid(plot, air, i, s) && !s.liquid()) built++;
                needs(level, at, s, have);
            }
            i++;
        }
        int covered = 0; // крыша: сверху новый твёрдый блок, под ним два блока воздуха
        for (int x = box.minX(); x <= box.maxX(); x++) {
            for (int z = box.minZ(); z <= box.maxZ(); z++) {
                for (int y = box.maxY(); y >= box.minY() + 2; y--) {
                    BlockPos at = new BlockPos(x, y, z);
                    BlockState s = level.getBlockState(at);
                    if (s.isAir()) continue;
                    if (laid(plot, air, index(box, x, y, z), s) && !s.getCollisionShape(level, at).isEmpty() && level.getBlockState(at.below()).isAir()
                            && level.getBlockState(at.below(2)).isAir()) covered++;
                    break;
                }
            }
        }
        int want = ResidentConfig.get(ResidentConfig.BUILD_BLOCKS), roof = ResidentConfig.get(ResidentConfig.BUILD_ROOF);
        if (air != null && built < want) out.add(Component.translatable("vivacore.build.check.blocks", built, want));
        if (air != null && covered < roof) out.add(Component.translatable("vivacore.build.check.roof"));
        Building b = building(plot.building);
        if (b == FORGE && dev.rezus.vivacore.village.npc.Smith.bed(level, box) != null) have.add("smithbed"); // внутри или рядом
        if (b != null) for (String n : b.needs()) if (!have.contains(n)) out.add(Component.translatable("vivacore.build.check." + n));
        return out;
    }

    /** Что этот блок даёт зданию: где сесть, на чём готовить, кровать, сундук, книги, прилавок, стог, свет. Моды — по словам в id. */
    static void needs(ServerLevel level, BlockPos at, BlockState s, java.util.Set<String> have) {
        Block b = s.getBlock();
        String id = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(b).getPath();
        if (b instanceof net.minecraft.world.level.block.StairBlock || id.endsWith("_seat") || id.contains("chair") || id.contains("stool") || id.contains("bench")
                || id.contains("sofa")) have.add("seat");
        if (s.is(net.minecraft.tags.BlockTags.CAMPFIRES) || b instanceof net.minecraft.world.level.block.AbstractFurnaceBlock || id.contains("stove")
                || id.contains("cooking_pot") || id.contains("oven")) have.add("cook");
        if (b instanceof net.minecraft.world.level.block.BedBlock) have.add("bed");
        if (b == Blocks.LIGHT_GRAY_BED) have.add("graybed");
        if (b instanceof net.minecraft.world.level.block.ChestBlock || b instanceof net.minecraft.world.level.block.BarrelBlock) have.add("chest");
        if (id.contains("bookshelf") || id.contains("bookcase")) have.add("books");
        if (b == dev.rezus.vivacore.shop.Stall.BLOCK.get()) have.add("stall"); // только настоящий: по имени подходили и столешницы
        if (b instanceof net.minecraft.world.level.block.HayBlock) have.add("hay");
        if (b instanceof net.minecraft.world.level.block.AnvilBlock || id.endsWith("anvil")) have.add("anvil");
        if (b instanceof net.minecraft.world.level.block.AbstractFurnaceBlock || id.endsWith("furnace")) have.add("furnace");
        if (s.is(net.minecraft.world.level.block.Blocks.WATER_CAULDRON)) have.add("water");
        if (s.getLightEmission(level, at) > 0) have.add("light");
    }

    // ---------------------------------------------------------------- рамка

    /** Колышек в руке: рамка участка частицами — от первого колышка до того, куда смотришь, или идущей стройки. Только этому игроку. */
    private static void frame(ServerPlayer p) {
        if (!p.getMainHandItem().is(STAKE.get()) && !p.getOffhandItem().is(STAKE.get()) || p.level().dimension() != Level.OVERWORLD) return;
        BlockPos first = CORNER.get(p.getUUID());
        BoundingBox show;
        int y;
        net.minecraft.core.particles.DustParticleOptions color;
        if (first != null) {
            net.minecraft.world.phys.HitResult hit = p.pick(10, 1, false);
            BlockPos to = hit instanceof net.minecraft.world.phys.BlockHitResult bh && hit.getType() == net.minecraft.world.phys.HitResult.Type.BLOCK ? bh.getBlockPos() : first;
            show = box(first, to);
            y = first.getY() + 1;
            int size = ResidentConfig.get(ResidentConfig.BUILD_SIZE);
            boolean fits = show.getXSpan() <= size && show.getZSpan() <= size;
            color = new net.minecraft.core.particles.DustParticleOptions(fits ? new org.joml.Vector3f(1f, 0.85f, 0.2f) : new org.joml.Vector3f(1f, 0.25f, 0.2f), 1.2f);
        } else {
            ItemStack held = p.getMainHandItem().is(STAKE.get()) ? p.getMainHandItem() : p.getOffhandItem();
            Plot a = tag(held).equals(SMITHY) ? smithy(p.server) : underway(p.server);
            if (a == null || a.state != Plot.State.BUILDING) return;
            show = a.box;
            y = a.box.minY() + 4;
            color = new net.minecraft.core.particles.DustParticleOptions(new org.joml.Vector3f(0.3f, 0.9f, 0.35f), 1.2f);
        }
        ServerLevel level = p.serverLevel();
        int step = show.getXSpan() + show.getZSpan() > 120 ? 2 : 1;
        for (int x = show.minX(); x <= show.maxX() + 1; x += step) {
            level.sendParticles(p, color, true, x, y + 0.1, show.minZ(), 1, 0, 0, 0, 0);
            level.sendParticles(p, color, true, x, y + 0.1, show.maxZ() + 1, 1, 0, 0, 0, 0);
        }
        for (int z = show.minZ(); z <= show.maxZ() + 1; z += step) {
            level.sendParticles(p, color, true, show.minX(), y + 0.1, z, 1, 0, 0, 0, 0);
            level.sendParticles(p, color, true, show.maxX() + 1, y + 0.1, z, 1, 0, 0, 0, 0);
        }
    }

    private static void tell(MinecraftServer server, Component line) {
        for (ServerPlayer p : server.getPlayerList().getPlayers()) p.sendSystemMessage(line);
    }

    // ---------------------------------------------------------------- команды

    /** /viva admin village build …: что идёт; начать; готово; принято (тот же вызов, что печать строителя); вернуть старое. */
    static LiteralArgumentBuilder<CommandSourceStack> command() {
        return Commands.literal("build")
                .then(Commands.literal("status").executes(ctx -> {
                    MinecraftServer server = ctx.getSource().getServer();
                    List<Plot> plots = VillageData.get(server).plots;
                    if (plots.isEmpty()) ctx.getSource().sendSuccess(() -> Component.translatable("vivacore.build.command.empty"), false);
                    for (Plot p : plots) {
                        ctx.getSource().sendSuccess(() -> Component.translatable("vivacore.build.command.plot", p.key(), title(p),
                                Component.translatable("vivacore.build.state." + p.state.id()), p.box.minX(), p.box.minZ(), p.box.maxX(), p.box.maxZ(), p.given), false);
                    }
                    Order o = urgent(server);
                    ctx.getSource().sendSuccess(() -> Component.translatable("vivacore.build.command.today", trouble(server), o == null ? "—" : o.id()), false);
                    return plots.size();
                }))
                .then(Commands.literal("start").then(Commands.argument("building", StringArgumentType.word())
                        .suggests((ctx, sb) -> SharedSuggestionProvider.suggest(buildings().stream().map(Building::id), sb))
                        .then(Commands.argument("from", BlockPosArgument.blockPos()).then(Commands.argument("to", BlockPosArgument.blockPos()).executes(ctx -> {
                            Building b = building(StringArgumentType.getString(ctx, "building"));
                            if (b == null) {
                                ctx.getSource().sendFailure(Component.translatable("vivacore.build.command.unknown", Arrays.toString(buildings().stream().map(Building::id).toArray())));
                                return 0;
                            }
                            Refusal why = start(ctx.getSource().getLevel(), ctx.getSource().getPlayer(), b, BlockPosArgument.getBlockPos(ctx, "from"),
                                    BlockPosArgument.getBlockPos(ctx, "to"));
                            if (why != null) {
                                ctx.getSource().sendFailure(why.text());
                                return 0;
                            }
                            return 1;
                        })))))
                .then(Commands.literal("ready").executes(ctx -> {
                    Plot p = active(ctx.getSource().getServer());
                    if (p == null) return none(ctx.getSource());
                    open(ctx.getSource().getServer(), p);
                    return 1;
                }))
                .then(Commands.literal("accept").executes(ctx -> accepted(ctx.getSource(), "")).then(Commands.argument("names", StringArgumentType.greedyString())
                        .executes(ctx -> accepted(ctx.getSource(), StringArgumentType.getString(ctx, "names")))))
                .then(Commands.literal("return").executes(ctx -> returned(ctx.getSource(), false))
                        .then(Commands.literal("confirm").executes(ctx -> returned(ctx.getSource(), true))));
    }

    /** Отменить стройку. Старое уже разобрали — сначала предупредить: оно не вернётся; отмена — по {@code confirm}. */
    static int returned(CommandSourceStack src, boolean sure) {
        Plot p = active(src.getServer());
        if (p == null) return none(src);
        if (!sure && !untouched(src.getServer().overworld(), p)) {
            src.sendFailure(Component.translatable("vivacore.build.command.return.sure", title(p)));
            return 0;
        }
        restore(src.getServer(), p);
        return 1;
    }

    private static int none(CommandSourceStack src) {
        src.sendFailure(Component.translatable("vivacore.build.command.none"));
        return 0;
    }

    /** «Здание принято» оператором — тот же путь, что печать строителя. */
    private static int accepted(CommandSourceStack src, String names) {
        Plot p = active(src.getServer());
        if (p == null) return none(src);
        List<String> list = new ArrayList<>();
        for (String n : names.split("[,\\s]+")) if (!n.isBlank()) list.add(n);
        Works.handler.accepted(src.getServer(), p.key(), new Paper(0, Paper.Kind.BUILDING, title(p), list, 0, "", true));
        return 1;
    }
}
