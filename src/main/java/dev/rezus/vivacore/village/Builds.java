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

    /**
     * Р5: домик для нового жителя. Не из списка строек: просит игрок с репутацией «Друг», строить можно сколько угодно раз, по одному. Беды
     * нет (жители живут где жили), старого здания не ищем; внутри — светло-серая кровать, как у всех в деревне. Принят — свободное место для новичка.
     */
    public static final String COTTAGE = "cottage";
    static final Building HUT = new Building(COTTAGE, Marks.Kind.HOUSE, 1, List.of(), List.of(), List.of("graybed"));
    /** Кто попросил домик: его колышки ставят домик, а не стройку из списка. Только в памяти. */
    private static final java.util.Set<UUID> HUTS = new java.util.HashSet<>();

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

    /** Стройка, которая идёт, а нет её — последняя, что ждёт печати; null — никакой. Для команд оператора и подсказок. */
    @Nullable
    public static Plot active(MinecraftServer server) {
        Plot open = null;
        for (Plot p : VillageData.get(server).plots) {
            if (p.state == Plot.State.BUILDING) return p;
            if (p.active()) open = p;
        }
        return open;
    }

    /**
     * Стройка, которая ещё строится; null — нет. Одна за раз — только она: здание, открытое и ждущее печати строителя, очередь не держит
     * (Мыслитель 23.12: Батыр бывает в игре не всегда). Участки, ждущие печати, накрывать по-прежнему нельзя.
     */
    @Nullable
    public static Plot underway(MinecraftServer server) {
        for (Plot p : VillageData.get(server).plots) if (p.state == Plot.State.BUILDING) return p;
        return null;
    }

    /** Ждут печати, а строителя к ним сейчас не звали (он вернул «почти» или заявки не было): по ним «Готово! Зови строителя» сработает. */
    static List<Plot> uncalled(MinecraftServer server) {
        List<Plot> out = new ArrayList<>();
        for (Plot p : VillageData.get(server).plots) if (p.state == Plot.State.OPEN && !Requests.workWaiting(server, p.key())) out.add(p);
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
        if (b == null || b == HUT) return -1;
        long d = day(server) - p.start - ResidentConfig.get(ResidentConfig.BUILD_STORES);
        return d < 0 ? 0 : (int) Math.min(b.orders().size(), d + 1);
    }

    /** Запасы кончились совсем: в здание этого типа не сходить и есть нечего. */
    public static boolean empty(MinecraftServer server, @Nullable Marks.Kind kind) {
        if (!closed(server, kind)) return false;
        Building b = building(underway(server).building);
        return b != null && !b.orders().isEmpty() && trouble(server) >= b.orders().size();
    }

    /** Фраза жителя о беде, а нет её — о новом уровне деревни (Р6); null — сказать нечего. */
    @Nullable
    public static Component voice(MinecraftServer server, String who) {
        Plot p = underway(server);
        Building b = p == null || p.state != Plot.State.BUILDING ? null : building(p.building);
        return b != null && b.voices().contains(who) ? Component.translatable("vivacore.resident." + who + ".build." + b.id()) : Growth.voice(server, who);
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
        if (plot == null && friend(p)) out.add("cottage");
        if (almost(p.server) != null) out.add("almost");
    }

    /** «Чем помочь деревне?»: просьба и колышки, или как идёт стройка. */
    static Component ask(ServerPlayer p) {
        Plot plot = underway(p.server);
        if (plot != null) return Perks.help(p, plot, Component.translatable("vivacore.build.going", title(plot)), true);
        Building b = offer(p.server);
        if (b == null) return Component.translatable("vivacore.build.none");
        HUTS.remove(p.getUUID()); // колышки снова для стройки из списка
        stakes(p);
        return Component.translatable("vivacore.build." + b.id() + ".ask").append("\n\n").append(Component.translatable("vivacore.build.stakes", b.title()));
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
        HUTS.add(p.getUUID());
        stakes(p);
        Component ask = Component.translatable("vivacore.build.cottage.ask").append("\n\n").append(Component.translatable("vivacore.build.stakes", HUT.title()));
        // мест в деревне нет (и пустых домиков хватает на все): сказать до стройки, а не после; домик всё равно идёт в рост деревни
        int room = Growth.free(p.server) - dev.rezus.vivacore.village.npc.Moves.emptyBeds(p.serverLevel());
        if (room > 0) return ask;
        return Component.translatable("vivacore.build.cottage.level", Growth.limit(p.server)).append("\n\n").append(ask);
    }

    private static void stakes(ServerPlayer p) {
        if (p.getInventory().countItem(STAKE.get()) < 2) {
            ItemStack stakes = new ItemStack(STAKE.get(), 2);
            if (!p.getInventory().add(stakes)) p.drop(stakes, false);
        }
    }

    /** «Готово, зови строителя»: здание временно открыто, беда кончилась, заявка у строителя. */
    static Component ready(ServerPlayer p) {
        Plot plot = underway(p.server);
        if (plot == null) plot = uncalled(p.server).stream().findFirst().orElse(null); // ждёт печати, строитель вернул «почти» — позвать снова
        if (plot == null) return Component.translatable("vivacore.build.none");
        if (plot.state == Plot.State.BUILDING) {
            List<Component> missing = missing(p.serverLevel(), plot);
            if (!missing.isEmpty()) {
                Component line = Component.translatable("vivacore.build.check", title(plot));
                for (Component m : missing) line = line.copy().append("\n• ").append(m);
                return Perks.help(p, plot, line, false);
            }
            open(p.server, plot);
        }
        Requests.work(p.server, p, plot.key(), title(plot), GlobalPos.of(Level.OVERWORLD, plot.box.getCenter()));
        return Component.translatable("vivacore.build.ready", title(plot));
    }

    // ---------------------------------------------------------------- колышки

    private static void onUse(PlayerInteractEvent.RightClickBlock e) {
        if (!e.getItemStack().is(STAKE.get())) return;
        e.setCanceled(true);
        e.setCancellationResult(InteractionResult.SUCCESS);
        if (e.getHand() != InteractionHand.MAIN_HAND || !(e.getEntity() instanceof ServerPlayer p)) return;
        stake(p, e.getPos(), e.getItemStack());
    }

    /** Колышек в землю: первый — угол, второй — участок и начало стройки. */
    public static void stake(ServerPlayer p, BlockPos at, ItemStack stack) {
        Building b = HUTS.contains(p.getUUID()) && underway(p.server) == null ? HUT : offer(p.server);
        if (b == null) {
            p.displayClientMessage(Component.translatable(underway(p.server) != null ? "vivacore.build.stake.busy" : "vivacore.build.none"), true);
            return;
        }
        BlockPos first = CORNER.remove(p.getUUID());
        if (first == null || first.equals(at) || p.level().dimension() != Level.OVERWORLD) {
            CORNER.put(p.getUUID(), at.immutable());
            p.displayClientMessage(Component.translatable("vivacore.build.stake.first", at.getX(), at.getZ()), true);
            p.playNotifySound(SoundEvents.WOOD_PLACE, SoundSource.PLAYERS, 0.8f, 1.2f);
            return;
        }
        Refusal why = start(p.serverLevel(), p, b, first, at);
        if (why != null) {
            CORNER.put(p.getUUID(), first);
            p.displayClientMessage(why.text(), true);
            return;
        }
        HUTS.remove(p.getUUID());
        stack.shrink(Math.min(2, stack.getCount()));
        Component more = Perks.stall(p, underway(p.server), false);
        if (more != null) p.sendSystemMessage(more);
    }

    // ---------------------------------------------------------------- ход стройки

    private static Refusal no(String reason, Object... args) {
        return new Refusal(reason, Component.translatable("vivacore.build.stake." + reason, args));
    }

    /** Участок между колышками: от нижнего на 3 вниз, от верхнего на {@code buildPlotHeight} вверх. */
    static BoundingBox box(BlockPos a, BlockPos c) {
        return new BoundingBox(Math.min(a.getX(), c.getX()), Math.min(a.getY(), c.getY()) - 3, Math.min(a.getZ(), c.getZ()),
                Math.max(a.getX(), c.getX()), Math.max(a.getY(), c.getY()) + ResidentConfig.get(ResidentConfig.BUILD_HEIGHT), Math.max(a.getZ(), c.getZ()));
    }

    /** Начать стройку на участке между двумя колышками. null — начата, иначе отказ. */
    @Nullable
    static Refusal start(ServerLevel level, @Nullable ServerPlayer by, Building b, BlockPos a, BlockPos c) {
        MinecraftServer server = level.getServer();
        if (underway(server) != null) return no("busy");
        int size = ResidentConfig.get(ResidentConfig.BUILD_SIZE), near = ResidentConfig.get(ResidentConfig.BUILD_NEAR);
        int dx = Math.abs(a.getX() - c.getX()) + 1, dz = Math.abs(a.getZ() - c.getZ()) + 1;
        if (dx > size || dz > size) return no("big", size);
        if (dx < 3 || dz < 3) return no("small");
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
        // чужое не накрывать: другие здания деревни, место старосты, кровати жителей, дома игроков, другие участки
        for (var e : d.buildings.entrySet()) {
            if (e.getKey().equals(mark)) continue;
            for (BoundingBox other : e.getValue()) if (other.intersects(box)) return no("building", e.getKey());
        }
        BlockPos elder = Elder.home(server);
        if (elder != null && box.isInside(elder) && !(mark != null && Marks.inside(d.buildings.get(mark), elder))) return no("elder");
        String taken = dev.rezus.vivacore.village.npc.Population.occupied(level, box);
        if (taken != null) return no(taken);
        for (Plot p : VillageData.get(server).plots) {
            if (p.state != Plot.State.RETURNED && p.box.intersects(box) && !(p.state == Plot.State.ACCEPTED && p.mark != null && p.mark.equals(mark))) {
                return no("plot", title(p));
            }
        }
        VillageData v = VillageData.get(server);
        Plot plot = new Plot(v.nextPlot++, b.id(), box);
        plot.start = day(server);
        plot.by = by == null ? null : by.getUUID();
        plot.mark = mark;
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
        bd.setDirty();
        v.plots.add(plot);
        v.setDirty();
        CORNER.clear();
        tell(server, Component.translatable("vivacore.build.started", by == null ? Component.translatable("vivacore.elder.name") : by.getDisplayName(), b.title()));
        return null;
    }

    /** Готово: здание временно открыто — отметка типа на участке, жители идут туда, беда кончилась. */
    static void open(MinecraftServer server, Plot plot) {
        if (plot.state != Plot.State.BUILDING) return;
        Building b = building(plot.building);
        plot.last = Math.max(0, trouble(server));
        plot.open = day(server);
        plot.state = Plot.State.OPEN;
        ReputationData d = ReputationData.get(server);
        BuildData bd = BuildData.get(server);
        if (plot.mark != null && d.buildings.containsKey(plot.mark)) {
            bd.boxes.put(plot.id, new ArrayList<>(d.buildings.get(plot.mark)));
        } else { // старого здания не было: новая отметка с именем здания
            String name = plot.building;
            for (int i = 2; d.buildings.containsKey(name); i++) name = plot.building + "_" + i;
            plot.mark = name;
            if (b != null) d.kinds.put(name, b.kind());
        }
        d.buildings.put(plot.mark, new ArrayList<>(List.of(plot.box)));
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
        bd.setDirty();
        VillageData.get(server).setDirty();
        // Р5: домик принят, а места в деревне нет (уровень) — не обещать новичка на рассвете, а сказать, чего ждать
        boolean full = COTTAGE.equals(plot.building) && Growth.free(server) <= 0;
        Component open = full ? Component.translatable("vivacore.build.cottage.open.wait", Growth.limit(server))
                : Component.translatable("vivacore.build." + plot.building + ".open");
        Component line = Component.translatable("vivacore.elder.name").append(": ").append(open);
        tell(server, line);
        if (!names.isEmpty()) tell(server, Component.translatable("vivacore.paper.building.sign", String.join(", ", names)));
        Perks.accepted(server, plot);
        Growth.sync(server);
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (Village.near(server, GlobalPos.of(p.level().dimension(), p.blockPosition()), 32)) p.playNotifySound(SoundEvents.BELL_BLOCK, SoundSource.AMBIENT, 1f, 1f);
        }
    }

    /** Отменить стройку: вернуть старые блоки и старую отметку. false — возвращать нечего. */
    static boolean restore(MinecraftServer server, Plot plot) {
        if (!plot.active()) return false;
        ServerLevel level = server.overworld();
        BuildData bd = BuildData.get(server);
        CompoundTag saved = bd.blocks.remove(plot.id);
        bd.air.remove(plot.id);
        if (saved != null) {
            BoundingBox box = plot.box;
            // в сундуках — то, что в них лежит сейчас, а не до стройки: взятое не вернётся вдвойне, положенное не пропадёт
            Map<BlockPos, List<ItemStack>> now = new HashMap<>();
            for (BlockPos at : cells(box)) {
                if (level.getBlockState(at).isAir()) continue;
                if (level.getBlockEntity(at) instanceof Container c) {
                    List<ItemStack> items = new ArrayList<>();
                    for (int i = 0; i < c.getContainerSize(); i++) if (!c.getItem(i).isEmpty()) items.add(c.getItem(i).copy());
                    if (!items.isEmpty()) now.put(at.immutable(), items);
                    c.clearContent();
                }
                level.setBlock(at, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
            }
            StructureTemplate before = new StructureTemplate();
            before.load(level.holderLookup(Registries.BLOCK), saved);
            BlockPos min = new BlockPos(box.minX(), box.minY(), box.minZ());
            before.placeInWorld(level, min, min, new StructurePlaceSettings(), level.random, Block.UPDATE_CLIENTS);
            refill(level, box, now);
        }
        ReputationData d = ReputationData.get(server);
        List<BoundingBox> boxes = bd.boxes.remove(plot.id);
        if (plot.state == Plot.State.OPEN && plot.mark != null) {
            if (boxes != null) d.buildings.put(plot.mark, boxes);
            else { // отметку завели при открытии — убрать
                d.buildings.remove(plot.mark);
                Marks.forget(d, plot.mark);
            }
        }
        plot.state = Plot.State.RETURNED;
        Perks.returned(server, plot);
        d.setDirty();
        bd.setDirty();
        VillageData.get(server).setDirty();
        dev.rezus.vivacore.village.npc.Population.rebuilt(level);
        tell(server, Component.translatable("vivacore.build.returned", title(plot)));
        return true;
    }

    /** Вернуть вещи в сундуки старого здания: на своё место, что не влезло — в другие, что не влезло никуда — к старосте (или на середину участка). */
    private static void refill(ServerLevel level, BoundingBox box, Map<BlockPos, List<ItemStack>> now) {
        List<Container> restored = new ArrayList<>();
        List<ItemStack> loose = new ArrayList<>();
        for (BlockPos at : cells(box)) {
            if (!(level.getBlockEntity(at) instanceof Container c)) continue;
            c.clearContent();
            restored.add(c);
            List<ItemStack> mine = now.remove(at.immutable());
            if (mine != null) for (ItemStack s : mine) {
                ItemStack left = net.minecraft.world.level.block.entity.HopperBlockEntity.addItem(null, c, s, null);
                if (!left.isEmpty()) loose.add(left);
            }
        }
        now.values().forEach(loose::addAll);
        BlockPos elder = Elder.home(level.getServer());
        BlockPos drop = elder != null ? elder : box.getCenter();
        for (ItemStack s : loose) {
            for (Container c : restored) if (!s.isEmpty()) s = net.minecraft.world.level.block.entity.HopperBlockEntity.addItem(null, c, s, null);
            if (!s.isEmpty()) net.minecraft.world.Containers.dropItemStack(level, drop.getX() + 0.5, drop.getY() + 0.5, drop.getZ() + 0.5, s);
        }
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
                if (wasAir(air, i) && !s.liquid()) built++;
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
                    if (wasAir(air, index(box, x, y, z)) && !s.getCollisionShape(level, at).isEmpty() && level.getBlockState(at.below()).isAir()
                            && level.getBlockState(at.below(2)).isAir()) covered++;
                    break;
                }
            }
        }
        int want = ResidentConfig.get(ResidentConfig.BUILD_BLOCKS), roof = ResidentConfig.get(ResidentConfig.BUILD_ROOF);
        if (air != null && built < want) out.add(Component.translatable("vivacore.build.check.blocks", built, want));
        if (air != null && covered < roof) out.add(Component.translatable("vivacore.build.check.roof"));
        Building b = building(plot.building);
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
        if (id.contains("stall") || id.contains("counter")) have.add("stall");
        if (b instanceof net.minecraft.world.level.block.HayBlock) have.add("hay");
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
            Plot a = underway(p.server);
            if (a == null) return;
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
                .then(Commands.literal("return").executes(ctx -> {
                    Plot p = active(ctx.getSource().getServer());
                    if (p == null) return none(ctx.getSource());
                    restore(ctx.getSource().getServer(), p);
                    return 1;
                }));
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
