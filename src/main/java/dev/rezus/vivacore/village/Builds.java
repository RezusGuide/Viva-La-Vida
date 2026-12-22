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

    /** Только для тестов: игровой день вместо часов мира. */
    @Nullable
    static Long testDay;
    private static final Map<UUID, BlockPos> CORNER = new HashMap<>();
    private static List<? extends String> source;
    private static List<Building> buildings = List.of();

    public static void register(IEventBus mod, IEventBus bus) {
        ITEMS.register(mod);
        bus.addListener(Builds::onUse);
        bus.addListener((PlayerEvent.PlayerLoggedOutEvent e) -> CORNER.remove(e.getEntity().getUUID()));
        Orders.urgent = Builds::urgent;
        Orders.finished = Builds::finished;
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
                // «Доработать»: здание остаётся временно открытым, беды нет; доделают — снова скажут старосте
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

    /** Стройка, которая идёт или ждёт печати; null — никакой. */
    @Nullable
    public static Plot active(MinecraftServer server) {
        for (Plot p : VillageData.get(server).plots) if (p.active()) return p;
        return null;
    }

    @Nullable
    static Plot byKey(MinecraftServer server, String key) {
        for (Plot p : VillageData.get(server).plots) if (p.key().equals(key)) return p;
        return null;
    }

    /** Блок на участке идущей стройки: тут ломают и строят без штрафа, сундуки — не кража. */
    public static boolean site(MinecraftServer server, BlockPos at) {
        Plot p = active(server);
        return p != null && p.box.isInside(at);
    }

    /** Здание этого типа сейчас строят: в старое не ходят. */
    public static boolean closed(MinecraftServer server, @Nullable Marks.Kind kind) {
        Plot p = active(server);
        Building b = p == null || p.state != Plot.State.BUILDING ? null : building(p.building);
        return b != null && kind != null && b.kind() == kind;
    }

    /** День беды: 0 — запасы ещё есть, 1..N — какой срочный заказ на доске; −1 — беды нет. */
    public static int trouble(MinecraftServer server) {
        Plot p = active(server);
        Building b = p == null || p.state != Plot.State.BUILDING ? null : building(p.building);
        if (b == null) return -1;
        long d = day(server) - p.start - ResidentConfig.get(ResidentConfig.BUILD_STORES);
        return d < 0 ? 0 : (int) Math.min(b.orders().size(), d + 1);
    }

    /** Запасы кончились совсем: в здание этого типа не сходить и есть нечего. */
    public static boolean empty(MinecraftServer server, @Nullable Marks.Kind kind) {
        if (!closed(server, kind)) return false;
        Building b = building(active(server).building);
        return b != null && !b.orders().isEmpty() && trouble(server) >= b.orders().size();
    }

    /** Фраза жителя о беде; null — беды нет или ему нечего сказать. */
    @Nullable
    public static Component voice(MinecraftServer server, String who) {
        Plot p = active(server);
        Building b = p == null || p.state != Plot.State.BUILDING ? null : building(p.building);
        return b != null && b.voices().contains(who) ? Component.translatable("vivacore.resident." + who + ".build." + b.id()) : null;
    }

    /** Что староста просит построить: первое по списку, до чего дошла стадия, ещё не принятое. null — стройка идёт или просить нечего. */
    @Nullable
    public static Building offer(MinecraftServer server) {
        if (active(server) != null) return null;
        int stage = ServerStage.get(server);
        for (Building b : buildings()) if (b.stage() <= stage && !built(server, b.id())) return b;
        return null;
    }

    static boolean built(MinecraftServer server, String id) {
        for (Plot p : VillageData.get(server).plots) if (p.building.equals(id) && p.state == Plot.State.ACCEPTED) return true;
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

    /** Вопросы старосте о стройке. */
    static void options(ServerPlayer p, List<String> out) {
        Plot plot = active(p.server);
        if (plot != null || offer(p.server) != null) out.add("build");
        if (plot != null && plot.state == Plot.State.BUILDING) out.add("build_ready");
    }

    /** «Чем помочь деревне?»: просьба и колышки, или как идёт стройка. */
    static Component ask(ServerPlayer p) {
        Plot plot = active(p.server);
        if (plot != null) return Component.translatable(plot.state == Plot.State.OPEN ? "vivacore.build.waiting" : "vivacore.build.going", title(plot));
        Building b = offer(p.server);
        if (b == null) return Component.translatable("vivacore.build.none");
        if (p.getInventory().countItem(STAKE.get()) < 2) {
            ItemStack stakes = new ItemStack(STAKE.get(), 2);
            if (!p.getInventory().add(stakes)) p.drop(stakes, false);
        }
        return Component.translatable("vivacore.build." + b.id() + ".ask").append("\n\n").append(Component.translatable("vivacore.build.stakes", b.title()));
    }

    /** «Готово, зови строителя»: здание временно открыто, беда кончилась, заявка у строителя. */
    static Component ready(ServerPlayer p) {
        Plot plot = active(p.server);
        if (plot == null) return Component.translatable("vivacore.build.none");
        if (plot.state == Plot.State.BUILDING) open(p.server, plot);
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
    static void stake(ServerPlayer p, BlockPos at, ItemStack stack) {
        Building b = offer(p.server);
        if (b == null) {
            p.displayClientMessage(Component.translatable(active(p.server) != null ? "vivacore.build.stake.busy" : "vivacore.build.none"), true);
            return;
        }
        BlockPos first = CORNER.remove(p.getUUID());
        if (first == null || first.equals(at) || p.level().dimension() != Level.OVERWORLD) {
            CORNER.put(p.getUUID(), at.immutable());
            p.displayClientMessage(Component.translatable("vivacore.build.stake.first", at.getX(), at.getZ()), true);
            p.playNotifySound(SoundEvents.WOOD_PLACE, SoundSource.PLAYERS, 0.8f, 1.2f);
            return;
        }
        String why = start(p.serverLevel(), p, b, first, at);
        if (why != null) {
            CORNER.put(p.getUUID(), first);
            p.displayClientMessage(Component.translatable("vivacore.build.stake." + why, ResidentConfig.get(ResidentConfig.BUILD_SIZE),
                    ResidentConfig.get(ResidentConfig.BUILD_NEAR)), true);
            return;
        }
        stack.shrink(Math.min(2, stack.getCount()));
    }

    // ---------------------------------------------------------------- ход стройки

    /** Начать стройку на участке между двумя колышками. null — начата, иначе причина отказа (ключ {@code vivacore.build.stake.*}). */
    @Nullable
    static String start(ServerLevel level, @Nullable ServerPlayer by, Building b, BlockPos a, BlockPos c) {
        MinecraftServer server = level.getServer();
        if (active(server) != null) return "busy";
        int size = ResidentConfig.get(ResidentConfig.BUILD_SIZE), near = ResidentConfig.get(ResidentConfig.BUILD_NEAR);
        int dx = Math.abs(a.getX() - c.getX()) + 1, dz = Math.abs(a.getZ() - c.getZ()) + 1;
        if (dx > size || dz > size) return "big";
        if (dx < 3 || dz < 3) return "small";
        if (!Village.near(server, GlobalPos.of(Level.OVERWORLD, a), near) || !Village.near(server, GlobalPos.of(Level.OVERWORLD, c), near)) return "far";
        BoundingBox box = new BoundingBox(Math.min(a.getX(), c.getX()), Math.min(a.getY(), c.getY()) - 3, Math.min(a.getZ(), c.getZ()),
                Math.max(a.getX(), c.getX()), Math.max(a.getY(), c.getY()) + ResidentConfig.get(ResidentConfig.BUILD_HEIGHT), Math.max(a.getZ(), c.getZ()));
        // на месте старого здания этого типа или рядом с ним; старого нет — где угодно в деревне
        ReputationData d = ReputationData.get(server);
        String mark = null;
        boolean any = false;
        for (var e : d.kinds.entrySet()) {
            if (e.getValue() != b.kind() || !d.buildings.containsKey(e.getKey())) continue;
            any = true;
            for (BoundingBox old : d.buildings.get(e.getKey())) if (old.inflatedBy(near).intersects(box)) mark = e.getKey();
        }
        if (any && mark == null) return "old";
        VillageData v = VillageData.get(server);
        Plot plot = new Plot(v.nextPlot++, b.id(), box);
        plot.start = day(server);
        plot.by = by == null ? null : by.getUUID();
        plot.mark = mark;
        StructureTemplate before = new StructureTemplate();
        before.fillFromWorld(level, new BlockPos(box.minX(), box.minY(), box.minZ()), box.getLength().offset(1, 1, 1), false, Blocks.AIR);
        BuildData bd = BuildData.get(server);
        bd.blocks.put(plot.id, before.save(new CompoundTag()));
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
        open(server, plot);
        plot.state = Plot.State.ACCEPTED;
        plot.accepted = day(server);
        plot.names.clear();
        plot.names.addAll(names);
        BuildData bd = BuildData.get(server);
        bd.blocks.remove(plot.id);
        bd.boxes.remove(plot.id);
        bd.setDirty();
        VillageData.get(server).setDirty();
        Component line = Component.translatable("vivacore.elder.name").append(": ").append(Component.translatable("vivacore.build." + plot.building + ".open"));
        tell(server, line);
        if (!names.isEmpty()) tell(server, Component.translatable("vivacore.paper.building.sign", String.join(", ", names)));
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
        if (saved != null) {
            BoundingBox box = plot.box;
            for (BlockPos at : BlockPos.betweenClosed(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ())) {
                if (level.getBlockState(at).isAir()) continue;
                if (level.getBlockEntity(at) instanceof Container c) c.clearContent(); // своё заберут из шаблона, не из воздуха
                level.setBlock(at, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
            }
            StructureTemplate before = new StructureTemplate();
            before.load(level.holderLookup(Registries.BLOCK), saved);
            BlockPos min = new BlockPos(box.minX(), box.minY(), box.minZ());
            before.placeInWorld(level, min, min, new StructurePlaceSettings(), level.random, Block.UPDATE_CLIENTS);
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
        d.setDirty();
        bd.setDirty();
        VillageData.get(server).setDirty();
        dev.rezus.vivacore.village.npc.Population.rebuilt(level);
        tell(server, Component.translatable("vivacore.build.returned", title(plot)));
        return true;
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
                            String why = start(ctx.getSource().getLevel(), ctx.getSource().getPlayer(), b, BlockPosArgument.getBlockPos(ctx, "from"),
                                    BlockPosArgument.getBlockPos(ctx, "to"));
                            if (why != null) {
                                ctx.getSource().sendFailure(Component.translatable("vivacore.build.stake." + why, ResidentConfig.get(ResidentConfig.BUILD_SIZE),
                                        ResidentConfig.get(ResidentConfig.BUILD_NEAR)));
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
