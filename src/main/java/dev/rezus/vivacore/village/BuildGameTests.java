package dev.rezus.vivacore.village;

import dev.rezus.vivacore.VivaConfig;
import dev.rezus.vivacore.VivaCore;
import dev.rezus.vivacore.builder.Paper;
import dev.rezus.vivacore.builder.Works;
import dev.rezus.vivacore.gametest.TestPlayers;
import dev.rezus.vivacore.orders.Order;
import dev.rezus.vivacore.orders.Orders;
import dev.rezus.vivacore.stage.ServerStage;
import dev.rezus.vivacore.village.npc.ResidentConfig;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Стройки деревни (Р1). Одна пачка: каждый тест проходит целиком за один тик (с возвратом данных), поэтому стройки разных тестов не встречаются. Деревня — коробка вокруг теста, старая таверна — отметка
 * {@code tavern} в (2..4, 1..3, 2..4), участок — (1, 1, 1)…(7, 1, 7).
 */
@GameTestHolder(VivaCore.MOD_ID)
@PrefixGameTestTemplate(false)
public final class BuildGameTests {
    private BuildGameTests() {}

    private static final BlockPos A = new BlockPos(1, 1, 1), C = new BlockPos(7, 1, 7), OLD = new BlockPos(3, 2, 3), HOUSE = new BlockPos(11, 1, 11);

    /** Своя деревня, стадия 2, пустая разметка и ни одной стройки; потом всё как было. */
    static void with(GameTestHelper h, Runnable body) {
        MinecraftServer server = h.getLevel().getServer();
        HolderLookup.Provider reg = server.registryAccess();
        VillageData v = VillageData.get(server);
        CompoundTag village = v.save(new CompoundTag(), reg);
        ReputationData d = ReputationData.get(server);
        CompoundTag rep = d.save(new CompoundTag(), reg);
        int stage = ServerStage.get(server);
        ServerStage.set(server, 2);
        List<? extends String> buildings = ResidentConfig.get(ResidentConfig.BUILDINGS);
        ResidentConfig.BUILDINGS.set(ResidentConfig.BUILDINGS.getDefault()); // в файле прошлых прогонов может лежать строка старого вида
        List<? extends String> levels = ResidentConfig.LEVELS.get();
        ResidentConfig.LEVELS.set(ResidentConfig.LEVELS.getDefault()); // и уровни: значения по умолчанию в файл сами не попадают
        v.box = BoundingBox.fromCorners(h.absolutePos(new BlockPos(-2, 0, -2)), h.absolutePos(new BlockPos(14, 8, 14)));
        v.point = h.absolutePos(new BlockPos(13, 1, 13)); // участки тестов — не ближе 4 блоков к точке возрождения
        v.plots.clear();
        v.lands.clear();
        v.newcomers.clear();
        v.level = 1;
        d.buildings.clear();
        d.kinds.clear();
        d.homes.clear();
        d.placed.clear();
        d.gifts.clear();
        // тесты стоят в нескольких блоках друг от друга, а деревня занимает 15×15: блоки соседа, что уже отработал, убираем,
        // и светящий маяк, который GameTest ставит под каждым тестом, — тоже
        for (BlockPos p : BlockPos.betweenClosed(h.absolutePos(new BlockPos(-1, -3, -1)), h.absolutePos(new BlockPos(15, 12, 15)))) {
            net.minecraft.world.Clearable.tryClear(h.getLevel().getBlockEntity(p));
            h.getLevel().setBlock(p, (p.getY() < h.absolutePos(BlockPos.ZERO).getY() ? Blocks.DIRT : Blocks.AIR).defaultBlockState(), net.minecraft.world.level.block.Block.UPDATE_CLIENTS | net.minecraft.world.level.block.Block.UPDATE_KNOWN_SHAPE);
        }
        for (int x = 0; x < 15; x++) for (int z = 0; z < 15; z++) h.setBlock(x, 0, z, Blocks.GRASS_BLOCK);
        for (int x = 2; x <= 4; x++) for (int z = 2; z <= 4; z++) for (int y = 1; y <= 3; y++) h.setBlock(x, y, z, Blocks.OAK_PLANKS);
        Reputation.building(server, "tavern", BoundingBox.fromCorners(h.absolutePos(new BlockPos(2, 1, 2)), h.absolutePos(new BlockPos(4, 3, 4))));
        d.kinds.put("tavern", Marks.Kind.TAVERN);
        Reputation.building(server, "house", BoundingBox.fromCorners(h.absolutePos(HOUSE), h.absolutePos(HOUSE.above())));
        Builds.testDay = 1000L;
        try {
            body.run();
        } finally {
            Builds.testDay = null;
            ServerStage.set(server, stage);
            ResidentConfig.BUILDINGS.set(buildings);
            ResidentConfig.LEVELS.set(levels);
            VillageData ov = VillageData.load(village, reg);
            v.box = ov.box;
            v.point = ov.point;
            v.plots.clear();
            v.plots.addAll(ov.plots);
            v.lands.clear();
            v.lands.addAll(ov.lands);
            v.newcomers.clear();
            v.newcomers.addAll(ov.newcomers);
            v.level = ov.level;
            v.levelDay = ov.levelDay;
            ReputationData od = ReputationData.load(rep, reg);
            d.buildings.clear();
            d.buildings.putAll(od.buildings);
            d.kinds.clear();
            d.kinds.putAll(od.kinds);
            d.homes.clear();
            d.homes.putAll(od.homes);
            d.placed.clear();
            d.placed.putAll(od.placed);
            d.gifts.clear();
            d.gifts.putAll(od.gifts);
            d.setDirty();
            v.setDirty();
        }
        h.succeed();
    }

    static Plot start(GameTestHelper h) {
        String why = why(h, A, C);
        h.assertTrue(why == null, "стройка не началась: " + why);
        return Builds.active(h.getLevel().getServer());
    }

    /** Причина отказа участку a…c под таверну; null — стройка началась. */
    /** Крыша и стены, которых хватает старосте. */
    static void walls(GameTestHelper h) {
        for (int x = 1; x <= 7; x++) for (int z = 1; z <= 7; z++) {
            h.setBlock(x, 6, z, Blocks.SPRUCE_PLANKS); // крыша
            if (x == 1 || x == 7 || z == 1 || z == 7) for (int y = 4; y <= 5; y++) h.setBlock(x, y, z, Blocks.SPRUCE_LOG); // стены под ней
        }
    }

    private static String why(GameTestHelper h, BlockPos a, BlockPos c) {
        Builds.Refusal r = Builds.start(h.getLevel(), null, Builds.building("tavern"), h.absolutePos(a), h.absolutePos(c));
        return r == null ? null : r.reason();
    }

    private static ServerPlayer survivor(GameTestHelper h) {
        ServerPlayer p = TestPlayers.player(h, new BlockPos(9, 1, 9));
        p.setGameMode(GameType.SURVIVAL);
        Reputation.set(p.server, p.getUUID(), 50); // свой: видит все заказы
        return p;
    }

    /** Таверна по умолчанию разобрана: три заказа, четверо говорят; просьба старосты — по стадии, второй стройки сразу нет. */
    @GameTest(template = "empty", batch = "builds")
    public static void tavernIsOffered(GameTestHelper h) {
        with(h, () -> {
            MinecraftServer server = h.getLevel().getServer();
            Building b = Builds.building("tavern");
            h.assertTrue(b != null && b.kind() == Marks.Kind.TAVERN && b.orders().size() == 3 && b.voices().contains("fisher")
                    && b.needs().equals(List.of("seat", "cook")), "таверна в конфиге: " + b);
            h.assertTrue(Builds.offer(server) == b, "на стадии 2 староста просит таверну");
            ServerStage.set(server, 1);
            h.assertTrue(Builds.offer(server) == null, "на стадии 1 — ещё рано");
            ServerStage.set(server, 2);
            ServerPlayer p = survivor(h);
            Builds.ask(p);
            h.assertTrue(p.getInventory().countItem(Builds.STAKE.get()) == 2, "староста дал два колышка");
            int near = ResidentConfig.get(ResidentConfig.BUILD_NEAR);
            ResidentConfig.BUILD_NEAR.set(2);
            try {
                h.assertTrue("old".equals(why(h, new BlockPos(9, 1, 9), new BlockPos(12, 1, 12))), "дальше 2 блоков от старой таверны — нельзя");
            } finally {
                ResidentConfig.BUILD_NEAR.set(near);
            }
            h.assertTrue("small".equals(why(h, A, new BlockPos(2, 1, 2))), "участок 2×2 — мал");
            start(h);
            h.assertTrue(Builds.offer(server) == null && "busy".equals(why(h, A, C)), "стройка одна за раз");
            h.assertTrue(Builds.voice(server, "fisher") != null && Builds.voice(server, "painter") == null, "о беде говорят те, кто в списке");
        });
    }

    /** На участке ломать и ставить можно без штрафа, вне участка — штраф; после печати здание деревенское. */
    @GameTest(template = "empty", batch = "builds")
    public static void plotIsFree(GameTestHelper h) {
        with(h, () -> {
            MinecraftServer server = h.getLevel().getServer();
            ServerPlayer p = survivor(h);
            Plot plot = start(h);
            int rep = Reputation.get(p);
            BlockPos old = h.absolutePos(OLD);
            Reputation.broken(p, old, h.getLevel().getBlockState(old));
            h.assertTrue(Reputation.get(p) == rep, "старая таверна на участке — без штрафа");
            BlockPos put = h.absolutePos(new BlockPos(6, 1, 6));
            Reputation.placed(p, put, Blocks.STONE.defaultBlockState(), List.of(put));
            h.setBlock(6, 1, 6, Blocks.STONE);
            h.assertTrue(p.getUUID().equals(ReputationData.get(server).placed.get(put.asLong())), "до печати блок — за поставившим");
            BlockPos house = h.absolutePos(HOUSE);
            h.setBlock(HOUSE, Blocks.STONE);
            Reputation.broken(p, house, Blocks.STONE.defaultBlockState());
            h.assertTrue(Reputation.get(p) == rep - VivaConfig.REPUTATION_BREAK_VILLAGE.get(), "дом вне участка — штраф");
            Works.handler.accepted(server, plot.key(), new Paper(0, Paper.Kind.BUILDING, Component.literal("t"), List.of("Ann", "Bob"), 0, "", true));
            h.assertTrue(plot.state == Plot.State.ACCEPTED && plot.names.equals(List.of("Ann", "Bob")), "печать — принято");
            h.assertTrue(!Builds.site(server, put), "после печати участок — не стройка");
            h.assertTrue(!ReputationData.get(server).placed.containsKey(put.asLong()), "после печати здание деревенское");
            h.setBlock(6, 1, 6, Blocks.STONE);
            Reputation.broken(p, put, Blocks.STONE.defaultBlockState());
            h.assertTrue(Reputation.get(p) == rep - 2 * VivaConfig.REPUTATION_BREAK_VILLAGE.get(), "новая таверна — блок деревни");
            h.assertTrue(Marks.kindAt(server, put) == Marks.Kind.TAVERN, "отметка таверны перешла на новое здание");
            h.assertTrue(Builds.offer(server).id().equals("barn") && Works.handler.pending(server).isEmpty(), "таверна построена, дальше — амбар");
        });
    }

    /** Кузня: колышки с меткой от кузнеца, идёт рядом с таверной и её беды не трогает; без любой из нужных вещей не открыть; вторая не нужна. */
    @GameTest(template = "empty", batch = "builds")
    public static void smithyBesideTavern(GameTestHelper h) {
        with(h, () -> {
            MinecraftServer server = h.getLevel().getServer();
            ServerPlayer p = survivor(h);
            Plot tavern = start(h);
            Builds.smithyStakes(p);
            Builds.smithyStakes(p);
            h.assertTrue(p.getInventory().countItem(Builds.STAKE.get()) == 2, "колышков от кузнеца не два: " + p.getInventory().countItem(Builds.STAKE.get()));
            ItemStack stakes = p.getInventory().items.stream().filter(s -> s.is(Builds.STAKE.get())).findFirst().orElseThrow();
            Builds.stake(p, h.absolutePos(new BlockPos(9, 1, 200)), stakes); // первый угол неудачный
            Builds.stake(p, h.absolutePos(new BlockPos(9, 1, 1)), stakes);
            h.assertTrue(Builds.smithy(server) == null, "участок в 200 блоков приняли");
            p.setShiftKeyDown(true); // присев — угол заново
            Builds.stake(p, h.absolutePos(new BlockPos(9, 1, 1)), stakes);
            p.setShiftKeyDown(false);
            Builds.stake(p, h.absolutePos(new BlockPos(14, 1, 6)), stakes);
            Plot plot = Builds.smithy(server);
            h.assertTrue(plot != null && plot.state == Plot.State.BUILDING && stakes.isEmpty(), "кузня не началась рядом с таверной");
            h.assertTrue(Builds.underway(server) == tavern && Builds.active(server) == tavern, "кузня заняла очередь таверны");
            Builds.testDay = tavern.start + 1;
            h.assertTrue(Builds.urgent(server) != null && Builds.urgent(server).id().equals("urgent_tavern_1"), "срочные заказы таверны пропали");
            for (int x = 9; x <= 14; x++) for (int z = 1; z <= 6; z++) {
                h.setBlock(x, 5, z, Blocks.SPRUCE_PLANKS);
                if (x == 9 || x == 14 || z == 1 || z == 6) for (int y = 1; y <= 4; y++) h.setBlock(x, y, z, Blocks.SPRUCE_LOG);
            }
            h.setBlock(12, 1, 2, Blocks.CAULDRON); // пустой котёл — ещё не вода
            java.util.Map<String, Runnable> put = new java.util.LinkedHashMap<>();
            put.put("anvil", () -> h.setBlock(10, 1, 2, Blocks.CHIPPED_ANVIL));
            put.put("furnace", () -> h.setBlock(11, 1, 2, Blocks.BLAST_FURNACE));
            put.put("water", () -> h.setBlock(12, 1, 2, Blocks.WATER_CAULDRON));
            put.put("chest", () -> h.setBlock(13, 1, 2, Blocks.CHEST));
            put.put("light", () -> h.setBlock(13, 1, 3, Blocks.LANTERN));
            put.put("smithbed", () -> {
                var bed = Blocks.LIGHT_GRAY_BED.defaultBlockState().setValue(net.minecraft.world.level.block.BedBlock.FACING, net.minecraft.core.Direction.NORTH);
                h.setBlock(new BlockPos(10, 1, 5), bed);
                h.setBlock(new BlockPos(10, 1, 4), bed.setValue(net.minecraft.world.level.block.BedBlock.PART, net.minecraft.world.level.block.state.properties.BedPart.HEAD));
            });
            List<String> left = new java.util.ArrayList<>(put.keySet());
            for (var e : put.entrySet()) {
                List<String> missing = Builds.missing(h.getLevel(), plot).stream().map(BuildGameTests::key).toList();
                h.assertTrue(missing.equals(left.stream().map(n -> "vivacore.build.check." + n).toList()), "не хватает " + left + ", а староста говорит " + missing);
                h.assertTrue(key(Builds.smithyReady(p)).equals("vivacore.build.check") && !Builds.smithyWorks(server), "открыли без " + e.getKey());
                e.getValue().run();
                left.remove(e.getKey());
            }
            h.assertTrue(key(Builds.smithyReady(p)).equals("vivacore.build.ready") && Builds.smithyWorks(server), "всё есть, а кузня не открылась");
            h.assertTrue(tavern.state == Plot.State.BUILDING && Builds.closed(server, Marks.Kind.TAVERN), "вместе с кузней открылась таверна");
            h.assertTrue(Marks.kindAt(server, h.absolutePos(new BlockPos(11, 2, 3))) == Marks.Kind.SMITHY, "здание не отмечено кузней");
            Builds.Refusal second = Builds.start(h.getLevel(), null, Builds.building(Builds.SMITHY), h.absolutePos(new BlockPos(9, 1, 1)), h.absolutePos(new BlockPos(14, 1, 6)));
            h.assertTrue(second != null && second.reason().equals("smithy"), "вторая кузня: " + second);
        });
    }

    /** Беда: день запасов, потом срочные заказы по дням; открыли — беда кончилась, последний заказ ещё день; предел на стройку. */
    @GameTest(template = "empty", batch = "builds")
    public static void urgentOrdersComeAndGo(GameTestHelper h) {
        with(h, () -> {
            MinecraftServer server = h.getLevel().getServer();
            ServerPlayer p = survivor(h);
            Plot plot = start(h);
            h.assertTrue(Builds.closed(server, Marks.Kind.TAVERN) && !Builds.closed(server, Marks.Kind.SHOP), "таверна закрыта, лавка — нет");
            h.assertTrue(Builds.urgent(server) == null && Builds.trouble(server) == 0, "первый день — запасы есть, заказов нет");
            String[] want = {"urgent_tavern_1", "urgent_tavern_2", "urgent_tavern_3", "urgent_tavern_3"};
            for (int i = 0; i < want.length; i++) {
                Builds.testDay = plot.start + 1 + i;
                Order o = Builds.urgent(server);
                h.assertTrue(o != null && o.id().equals(want[i]), "день " + (i + 1) + ": " + (o == null ? null : o.id()));
            }
            h.assertTrue(Orders.today(p).stream().anyMatch(o -> o.id().equals("urgent_tavern_3")), "срочный заказ — на доске у игрока");
            h.assertTrue(Builds.empty(server, Marks.Kind.TAVERN), "запасы кончились");
            Builds.open(server, plot);
            h.assertTrue(!Builds.closed(server, Marks.Kind.TAVERN) && !Builds.empty(server, Marks.Kind.TAVERN) && Builds.voice(server, "fisher") == null, "открыли — беды нет");
            h.assertTrue(Marks.kindAt(server, h.absolutePos(new BlockPos(6, 2, 6))) == Marks.Kind.TAVERN, "жители идут в новое здание");
            h.assertTrue(Works.handler.pending(server).stream().anyMatch(w -> w.id().equals(plot.key())), "строителю есть что принять");
            Order last = Builds.urgent(server);
            h.assertTrue(last != null && last.id().equals("urgent_tavern_3"), "последняя поставка в день открытия");
            Builds.testDay = plot.open + 1;
            h.assertTrue(Builds.urgent(server) != null, "и на следующий день");
            Builds.testDay = plot.open + 2;
            h.assertTrue(Builds.urgent(server) == null && Orders.today(p).stream().noneMatch(o -> o.id().startsWith("urgent_")), "через день — исчез");
            Builds.testDay = plot.open;
            plot.given = ResidentConfig.get(ResidentConfig.BUILD_ORDERS);
            h.assertTrue(Builds.urgent(server) == null, "за стройку сдали сколько можно — заказов больше нет");
        });
    }

    /**
     * Срочный заказ сдаётся как обычный: еду забирают, плата — тем же {@code Orders.finish} в общем дневном лимите монет (сами монеты в тестах
     * не выдать: мода Numismatics здесь нет), счёт стройки растёт, второй раз за день не сдать.
     */
    @GameTest(template = "empty", batch = "builds")
    public static void urgentPaysWithinDailyCap(GameTestHelper h) throws Exception {
        Field day = Orders.class.getDeclaredField("testDay");
        day.setAccessible(true);
        Method press = Orders.class.getDeclaredMethod("press", ServerPlayer.class, String.class);
        press.setAccessible(true);
        Method progress = Orders.class.getDeclaredMethod("progress", ServerPlayer.class);
        progress.setAccessible(true);
        List<? extends Integer> caps = VivaConfig.ordersDailyCoins();
        with(h, () -> {
            try {
                ServerPlayer p = survivor(h);
                Plot plot = start(h);
                Builds.testDay = plot.start + 1;
                day.set(null, 777_000L + h.getLevel().getGameTime());
                VivaConfig.ORDERS_DAILY_COINS.set(List.of(3, 3, 3, 3, 3));
                Order o = Builds.urgent(h.getLevel().getServer());
                p.getInventory().add(new ItemStack(Items.BREAD, o.count() + 2));
                press.invoke(null, p, o.id());
                h.assertTrue(p.getInventory().countItem(Items.BREAD) == 2, "хлеб забрали: " + p.getInventory().countItem(Items.BREAD));
                Object pr = progress.invoke(null, p);
                @SuppressWarnings("unchecked")
                java.util.Set<String> done = (java.util.Set<String>) pr.getClass().getMethod("done").invoke(pr);
                h.assertTrue(done.contains(o.id()), "заказ засчитан, как обычный (плата — тем же путём, с общим дневным лимитом)");
                h.assertTrue(plot.given == 1, "стройка посчитала поставку");
                p.getInventory().add(new ItemStack(Items.BREAD, o.count()));
                press.invoke(null, p, o.id());
                h.assertTrue(plot.given == 1 && p.getInventory().countItem(Items.BREAD) == o.count() + 2, "второй раз за день тот же заказ не сдать");
            } catch (ReflectiveOperationException e) {
                throw new RuntimeException(e);
            } finally {
                try {
                    day.set(null, null);
                } catch (IllegalAccessException ignored) {}
                VivaConfig.ORDERS_DAILY_COINS.set(caps);
            }
        });
    }

    /** Отменили стройку (№ 5): разобранное не встаёт второй раз, поставленное остаётся своим хозяевам, сундук и дорожка — как есть. */
    @GameTest(template = "empty", batch = "builds")
    public static void returnDoesNotDupe(GameTestHelper h) {
        with(h, () -> {
            MinecraftServer server = h.getLevel().getServer();
            ServerPlayer p = survivor(h);
            ReputationData d = ReputationData.get(server);
            BlockPos road = h.absolutePos(new BlockPos(7, 0, 2)), dug = road.south();
            for (BlockPos at : List.of(road, dug)) {
                h.getLevel().setBlockAndUpdate(at, Blocks.GRAVEL.defaultBlockState());
                d.paths.add(at.asLong());
            }
            h.setBlock(5, 1, 5, Blocks.CHEST);
            if (h.getBlockEntity(new BlockPos(5, 1, 5)) instanceof ChestBlockEntity chest) chest.setItem(0, new ItemStack(Items.COD, 5));
            List<BoundingBox> before = List.copyOf(d.buildings.get("tavern"));
            Plot plot = start(h);
            BlockPos old = h.absolutePos(OLD), mine = h.absolutePos(new BlockPos(6, 2, 6));
            Reputation.broken(p, old, h.getLevel().getBlockState(old));
            h.setBlock(OLD, Blocks.AIR); // доски — у игрока
            for (BlockPos at : List.of(road, dug)) Reputation.broken(p, at, Blocks.GRAVEL.defaultBlockState());
            h.getLevel().setBlockAndUpdate(dug, Blocks.AIR.defaultBlockState()); // одну дорожку вернули на место, второй нет
            h.getLevel().setBlockAndUpdate(mine, Blocks.GLASS.defaultBlockState());
            Reputation.placed(p, mine, Blocks.GLASS.defaultBlockState(), List.of(mine));
            if (h.getBlockEntity(new BlockPos(5, 1, 5)) instanceof ChestBlockEntity chest) chest.clearContent(); // рыбу забрали
            Builds.open(server, plot);
            h.assertTrue(!d.buildings.get("tavern").equals(before), "при открытии отметка ушла на участок");
            BlockPos stock = h.absolutePos(new BlockPos(6, 1, 5)); // бочка строителя с алмазом
            h.getLevel().setBlockAndUpdate(stock, Blocks.BARREL.defaultBlockState());
            Reputation.placed(p, stock, Blocks.BARREL.defaultBlockState(), List.of(stock));
            ((net.minecraft.world.Container) h.getLevel().getBlockEntity(stock)).setItem(0, new ItemStack(Items.DIAMOND));
            var op = server.createCommandSourceStack().withSuppressedOutput();
            h.assertTrue(Builds.returned(op, false) == 0 && plot.active(), "старое разобрано — оператора сначала предупреждают");
            h.assertTrue(Builds.returned(op, true) == 1 && !plot.active(), "подтвердил — отменили");
            h.assertTrue(((net.minecraft.world.Container) h.getLevel().getBlockEntity(stock)).countItem(Items.DIAMOND) == 1, "вещи в бочке целы");
            h.assertBlockPresent(Blocks.AIR, OLD);
            h.assertTrue(h.getBlockEntity(new BlockPos(5, 1, 5)) instanceof ChestBlockEntity chest && chest.isEmpty(), "рыба не вернулась второй раз");
            h.assertBlockPresent(Blocks.GLASS, new BlockPos(6, 2, 6));
            int rep = Reputation.get(p);
            Reputation.broken(p, mine, Blocks.GLASS.defaultBlockState());
            h.assertTrue(Reputation.get(p) == rep, "своё забирают без штрафа");
            h.assertTrue(d.paths.contains(road.asLong()) && !d.paths.contains(dug.asLong()), "отметка вернулась только целой дорожке");
            h.assertTrue(d.buildings.get("tavern").equals(before) && plot.state == Plot.State.RETURNED, "отметка старой таверны вернулась");
            h.assertTrue(Builds.active(server) == null && Builds.offer(server) != null, "можно начать заново");
            h.assertTrue(Builds.start(h.getLevel(), p, Builds.building("tavern"), h.absolutePos(A), h.absolutePos(C)) == null, "на том же месте и сразу");
            h.assertTrue(Builds.returned(op, false) == 1, "ничего не тронуто — без предупреждения");
            d.paths.remove(road.asLong());
        });
    }

    /** № 4: «Уберём колышки», пока старое цело и сундуки не тронуты; стройка стоит — убрать может любой, операторам говорят один раз. */
    @GameTest(template = "empty", batch = "builds")
    public static void stakesCanBeTakenBack(GameTestHelper h) {
        with(h, () -> {
            MinecraftServer server = h.getLevel().getServer();
            ServerPlayer p = survivor(h), other = survivor(h);
            BlockPos chest = new BlockPos(3, 2, 2);
            h.setBlock(chest, Blocks.CHEST);
            ChestBlockEntity box = (ChestBlockEntity) h.getBlockEntity(chest);
            box.setItem(0, new ItemStack(Items.EMERALD, 3));
            h.assertTrue(Builds.start(h.getLevel(), p, Builds.building("tavern"), h.absolutePos(A), h.absolutePos(C)) == null, "началась");
            Plot plot = Builds.underway(server);
            h.setBlock(6, 1, 6, Blocks.OAK_PLANKS); // новое — не помеха
            h.assertTrue(offers(p) && !offers(other), "кнопка — у начавшего");
            box.setItem(0, new ItemStack(Items.EMERALD, 2));
            h.assertTrue(!offers(p) && key(Builds.cancel(p)).equals("vivacore.build.cancel.late"), "взял из сундука — уже не отменить");
            box.setItem(0, new ItemStack(Items.EMERALD, 3));
            h.setBlock(OLD, Blocks.AIR);
            h.assertFalse(offers(p), "старое тронуто");
            h.setBlock(OLD, Blocks.OAK_PLANKS);
            int days = ResidentConfig.get(ResidentConfig.BUILD_STALLED);
            Builds.testDay = plot.start + days - 1;
            h.assertTrue(!Builds.stalled(server) && !offers(other), "рано говорить, что стоит");
            Builds.testDay = plot.start + days;
            h.assertTrue(key(Builds.ask(other)).equals("vivacore.build.stalled") && offers(other), "стоит — продолжить или убрать может любой");
            BlockPos put = h.absolutePos(new BlockPos(6, 1, 5));
            Reputation.placed(other, put, Blocks.OAK_PLANKS.defaultBlockState(), List.of(put));
            h.assertTrue(key(Builds.ask(other)).equals("vivacore.build.going"), "поставили блок — стройка движется");
            Builds.testDay = plot.moved + days;
            boolean told = Builds.stalled(server);
            h.assertTrue(told == plot.told && !Builds.stalled(server), "операторам — один раз");
            h.assertTrue(key(Builds.cancel(p)).equals("vivacore.build.cancel") && Builds.underway(server) == null && plot.state == Plot.State.RETURNED, "убрали");
            h.assertTrue(h.getBlockState(new BlockPos(6, 1, 6)).is(Blocks.OAK_PLANKS) && h.getBlockState(OLD).is(Blocks.OAK_PLANKS), "блоки не тронуты");
            h.assertTrue(Builds.offer(server) != null, "староста попросит снова");
            h.setBlock(chest, Blocks.AIR);
        });
    }

    private static boolean offers(ServerPlayer p) {
        List<String> o = new java.util.ArrayList<>();
        Builds.options(p, o);
        return o.contains("build_cancel");
    }

    /** № 2 и № 9: строитель несколько дней правит здание без штрафа, его сундук — его; чужой или сломанный сундук деревни — кража. */
    @GameTest(template = "empty", batch = "builds")
    public static void honestBuilderIsNotPunished(GameTestHelper h) {
        with(h, () -> {
            MinecraftServer server = h.getLevel().getServer();
            ServerPlayer p = survivor(h), other = survivor(h);
            h.assertTrue(Builds.start(h.getLevel(), p, Builds.building("tavern"), h.absolutePos(A), h.absolutePos(C)) == null, "началась");
            Plot plot = Builds.underway(server);
            BlockPos chest = h.absolutePos(new BlockPos(6, 1, 6)), wall = h.absolutePos(new BlockPos(6, 2, 2)), village = h.absolutePos(new BlockPos(5, 1, 6));
            h.getLevel().setBlockAndUpdate(chest, Blocks.CHEST.defaultBlockState());
            Reputation.placed(p, chest, Blocks.CHEST.defaultBlockState(), List.of(chest));
            h.getLevel().setBlockAndUpdate(wall, Blocks.STONE.defaultBlockState());
            Reputation.placed(p, wall, Blocks.STONE.defaultBlockState(), List.of(wall));
            Builds.accept(server, plot, List.of());
            h.assertTrue(Marks.own(server, chest, p.getUUID()) && !Marks.own(server, wall, p.getUUID()), "сундук за хозяином, стена — деревни");
            int rep = Reputation.get(p), his = Reputation.get(other), block = VivaConfig.REPUTATION_BREAK_VILLAGE.get();
            Reputation.broken(p, wall, Blocks.STONE.defaultBlockState());
            h.assertTrue(Reputation.get(p) == rep, "строитель правит своё");
            Reputation.broken(other, wall, Blocks.STONE.defaultBlockState());
            h.assertTrue(Reputation.get(other) == his - block, "остальным — штраф");
            h.getLevel().setBlockAndUpdate(village, Blocks.BARREL.defaultBlockState()); // бочка деревни с вещами
            ((net.minecraft.world.Container) h.getLevel().getBlockEntity(village)).setItem(0, new ItemStack(Items.EMERALD));
            Reputation.broken(p, village, Blocks.BARREL.defaultBlockState());
            h.assertTrue(Reputation.get(p) == rep - ResidentConfig.get(ResidentConfig.THEFT_HOUSE), "непустая бочка деревни сломана — кража: " + (rep - Reputation.get(p)));
            ((net.minecraft.world.Container) h.getLevel().getBlockEntity(village)).clearContent();
            his = Reputation.get(other);
            Reputation.broken(other, village, Blocks.BARREL.defaultBlockState());
            h.assertTrue(Reputation.get(other) == his - block, "пустая — просто блок");
            Builds.testDay = plot.accepted + ResidentConfig.get(ResidentConfig.BUILD_GRACE);
            rep = Reputation.get(p);
            Reputation.broken(p, wall, Blocks.STONE.defaultBlockState());
            h.assertTrue(Reputation.get(p) == rep - block, "дни вышли — как всем");
        });
    }

    /** № 7: то же здание ещё раз — очки те же. № 8: участок рядом — старое не становится ничьим. */
    @GameTest(template = "empty", batch = "builds")
    public static void sameBuildingCountsOnce(GameTestHelper h) {
        with(h, () -> {
            MinecraftServer server = h.getLevel().getServer();
            ReputationData d = ReputationData.get(server);
            BlockPos old = h.absolutePos(OLD);
            h.assertTrue(why(h, new BlockPos(6, 1, 1), new BlockPos(10, 1, 5)) == null, "рядом со старой — можно");
            Plot near = Builds.underway(server);
            Builds.open(server, near);
            h.assertTrue(Marks.kindAt(server, old) == Marks.Kind.OTHER && Marks.village(server, old) && !"tavern".equals(near.mark), "старая стоит и остаётся деревенской: " + d.kinds);
            Builds.restore(server, near);
            h.assertTrue(d.kinds.get("tavern") == Marks.Kind.TAVERN && Marks.buildings(server, Marks.Kind.TAVERN).size() == 1, "отменили — таверна снова она");
            h.assertTrue(why(h, A, C) == null, "теперь на её месте");
            Builds.accept(server, Builds.underway(server), List.of());
            int points = Growth.points(server);
            h.assertTrue(points == ResidentConfig.get(ResidentConfig.POINTS_BUILDING), "очки за таверну: " + points);
            h.assertTrue(why(h, A, C) == null, "оператор начал её снова");
            Builds.accept(server, Builds.underway(server), List.of());
            h.assertTrue(Growth.points(server) == points, "второй раз очков нет: " + Growth.points(server));
        });
    }

    /** № 6: перестройка принятого — через неделю, когда новой просьбы нет, только целиком; без беды, заказов и очков; польза на время закрыта. */
    @GameTest(template = "empty", batch = "builds")
    public static void acceptedCanBeRebuilt(GameTestHelper h) {
        with(h, () -> {
            MinecraftServer server = h.getLevel().getServer();
            ResidentConfig.BUILDINGS.set(List.of(ResidentConfig.BUILDINGS.getDefault().getFirst())); // только таверна: других просьб нет
            ServerPlayer p = survivor(h);
            h.assertTrue(why(h, A, C) == null, "первая");
            walls(h);
            h.setBlock(6, 1, 6, Blocks.CAMPFIRE);
            h.setBlock(5, 1, 6, Blocks.OAK_STAIRS);
            Builds.accept(server, Builds.underway(server), List.of());
            int points = Growth.points(server), wait = ResidentConfig.get(ResidentConfig.BUILD_AGAIN);
            Builds.testDay += wait - 1;
            h.assertTrue(Builds.again(server).isEmpty() && Builds.rebuild(p, "tavern") == null, "рано");
            Builds.testDay += 1;
            List<String> opts = new java.util.ArrayList<>();
            Builds.options(p, opts);
            h.assertTrue(opts.contains("rebuild") && key(Elder.answer(p, "rebuild")).equals("vivacore.build.rebuild.which") && key(Elder.answer(p, "rebuild_tavern")).equals("vivacore.build.rebuild"), "пора: " + opts);
            ItemStack stakes = p.getInventory().getItem(p.getInventory().findSlotMatchingItem(Builds.stakes("tavern")));
            Builds.stake(p, h.absolutePos(A), stakes);
            Builds.stake(p, h.absolutePos(new BlockPos(4, 1, 7)), stakes);
            h.assertTrue(Builds.underway(server) == null && stakes.getCount() == 2, "половину старого — нельзя");
            Builds.stake(p, h.absolutePos(C), stakes);
            Plot plot = Builds.underway(server);
            h.assertTrue(plot != null && plot.again && plot.building.equals("tavern"), "началась");
            Builds.testDay += 5;
            h.assertTrue(Builds.trouble(server) < 0 && Builds.urgent(server) == null && !Builds.empty(server, Marks.Kind.TAVERN) && Builds.closed(server, Marks.Kind.TAVERN), "закрыта, но без беды и заказов");
            h.assertFalse(Perks.built(server, Marks.Kind.TAVERN), "польза не работает");
            for (int x = 1; x <= 7; x++) for (int z = 1; z <= 7; z++) h.setBlock(x, 6, z, Blocks.AIR);
            h.assertTrue(Builds.missing(h.getLevel(), plot).stream().anyMatch(c -> key(c).equals("vivacore.build.check.roof")), "крышу сняли — рано");
            walls(h);
            h.assertTrue(Builds.missing(h.getLevel(), plot).isEmpty(), "те же стены и крыша — готово: " + Builds.missing(h.getLevel(), plot));
            Builds.accept(server, plot, List.of());
            h.assertTrue(Perks.built(server, Marks.Kind.TAVERN) && Growth.points(server) == points && Builds.urgent(server) == null, "приняли: польза есть, очков не прибавилось");
            h.assertTrue(Marks.buildings(server, Marks.Kind.TAVERN).size() == 1, "отметка одна");
        });
    }

    /** № 8: новое приняли рядом, старое (other) стоит под защитой: ломать — штраф, взрывом не взять; сундук в нём деревенский. */
    @GameTest(template = "empty", batch = "builds")
    public static void oldBuildingStaysProtected(GameTestHelper h) {
        with(h, () -> {
            MinecraftServer server = h.getLevel().getServer();
            ServerPlayer p = survivor(h);
            BlockPos old = h.absolutePos(OLD);
            h.assertTrue(why(h, new BlockPos(6, 1, 1), new BlockPos(10, 1, 5)) == null, "рядом со старой");
            Builds.accept(server, Builds.underway(server), List.of());
            h.assertTrue(Marks.kindAt(server, old) == Marks.Kind.OTHER, "старая — other");
            int rep = Reputation.get(p);
            Reputation.broken(p, old, h.getLevel().getBlockState(old));
            h.assertTrue(Reputation.get(p) == rep - VivaConfig.REPUTATION_BREAK_VILLAGE.get(), "ломать старое — штраф");
            h.assertTrue(dev.rezus.vivacore.protection.SiteProtection.isProtected(h.getLevel(), old), "и от взрывов защищено");
            h.getLevel().setBlockAndUpdate(old, Blocks.BARREL.defaultBlockState());
            ((net.minecraft.world.Container) h.getLevel().getBlockEntity(old)).setItem(0, new ItemStack(Items.EMERALD));
            rep = Reputation.get(p);
            Reputation.broken(p, old, Blocks.BARREL.defaultBlockState());
            h.assertTrue(Reputation.get(p) == rep - ResidentConfig.get(ResidentConfig.THEFT_HOUSE), "вещи старого здания — кража: " + (rep - Reputation.get(p)));
            List<String> many = java.util.stream.IntStream.range(0, 13).mapToObj(String::valueOf).toList();
            var buf = new net.minecraft.network.RegistryFriendlyByteBuf(io.netty.buffer.Unpooled.buffer(), server.registryAccess());
            VillageNetwork.Talk.CODEC.encode(buf, new VillageNetwork.Talk(net.minecraft.network.chat.Component.literal("t"), VillageNetwork.fit(many))); // тринадцатый вопрос не рвёт связь
            h.assertTrue(VillageNetwork.Talk.CODEC.decode(buf).options().size() == VillageNetwork.OPTIONS, "вопросов — сколько вмещает пакет");
        });
    }

    /** № 11, 12, 14: точка возрождения, чужой непустой сундук, колышки на разной высоте. № 13: домик помнит сам колышек. */
    @GameTest(template = "empty", batch = "builds")
    public static void badPlotsAreRefused(GameTestHelper h) {
        with(h, () -> {
            MinecraftServer server = h.getLevel().getServer();
            ServerPlayer p = survivor(h), other = survivor(h);
            VillageData v = VillageData.get(server);
            BlockPos point = v.point;
            v.point = h.absolutePos(new BlockPos(10, 1, 4)); // три блока от края
            h.assertTrue("spawn".equals(why(h, A, C)), "точка возрождения рядом");
            v.point = point;
            h.assertTrue("tall".equals(why(h, A, C.above(9))), "разница высот 9");
            BlockPos chest = h.absolutePos(new BlockPos(6, 1, 6));
            h.getLevel().setBlockAndUpdate(chest, Blocks.CHEST.defaultBlockState());
            Reputation.placed(other, chest, Blocks.CHEST.defaultBlockState(), List.of(chest));
            ((ChestBlockEntity) h.getLevel().getBlockEntity(chest)).setItem(0, new ItemStack(Items.APPLE));
            Builds.Refusal no = Builds.start(h.getLevel(), p, Builds.building("tavern"), h.absolutePos(A), h.absolutePos(C));
            h.assertTrue(no != null && no.reason().equals("chest"), "чужой сундук с вещами: " + (no == null ? null : no.reason()));
            ((ChestBlockEntity) h.getLevel().getBlockEntity(chest)).clearContent();
            Reputation.set(server, p.getUUID(), 100);
            Builds.cottage(p);
            ItemStack stakes = p.getInventory().getItem(p.getInventory().findSlotMatchingItem(Builds.stakes(Builds.COTTAGE)));
            ItemStack saved = ItemStack.parseOptional(server.registryAccess(), (CompoundTag) stakes.save(server.registryAccess())); // перезапуск
            Builds.stake(p, h.absolutePos(new BlockPos(6, 1, 0)), saved);
            Builds.stake(p, h.absolutePos(new BlockPos(9, 1, 3)), saved);
            h.assertTrue(Builds.underway(server) != null && Builds.underway(server).building.equals(Builds.COTTAGE), "колышки домика ставят домик");
        });
    }

    /** Участок не накрывает чужое: другое здание, место старосты, другой участок; своё старое здание — можно. */
    @GameTest(template = "empty", batch = "builds")
    public static void plotKeepsOffOthers(GameTestHelper h) {
        with(h, () -> {
            MinecraftServer server = h.getLevel().getServer();
            VillageData v = VillageData.get(server);
            Reputation.building(server, "bank", BoundingBox.fromCorners(h.absolutePos(new BlockPos(6, 1, 6)), h.absolutePos(new BlockPos(7, 2, 7))));
            h.assertTrue("building".equals(why(h, A, C)), "банк на участке");
            ReputationData.get(server).buildings.remove("bank");
            java.util.UUID elder = v.elder;
            BlockPos elderHome = v.elderHome;
            v.elder = java.util.UUID.randomUUID();
            v.elderHome = h.absolutePos(new BlockPos(6, 1, 2));
            try {
                h.assertTrue("elder".equals(why(h, A, C)), "место старосты на участке");
            } finally {
                v.elder = elder;
                v.elderHome = elderHome;
            }
            Plot barn = new Plot(999, "barn", BoundingBox.fromCorners(h.absolutePos(new BlockPos(7, 0, 7)), h.absolutePos(new BlockPos(9, 4, 9))));
            barn.state = Plot.State.ACCEPTED;
            v.plots.add(barn);
            h.assertTrue("plot".equals(why(h, A, C)), "чужой участок");
            v.plots.remove(barn);
            h.assertTrue(why(h, A, C) == null, "старая таверна — не помеха");
        });
    }

    /** «Готово!» на пустом участке — староста говорит, чего нет: блоков, крыши, где сесть, на чём готовить. Построили — можно открывать. */
    @GameTest(template = "empty", batch = "builds")
    public static void elderChecksTheBuilding(GameTestHelper h) {
        with(h, () -> {
            Plot plot = start(h);
            List<Component> empty = Builds.missing(h.getLevel(), plot);
            List<String> keys = empty.stream().map(c -> c.getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents t ? t.getKey() : "?").toList();
            h.assertTrue(keys.equals(List.of("vivacore.build.check.blocks", "vivacore.build.check.roof", "vivacore.build.check.seat", "vivacore.build.check.cook")),
                    "на пустом участке: " + keys);
            walls(h);
            h.assertTrue(Builds.missing(h.getLevel(), plot).size() == 2, "крыша и стены есть, нет скамьи и огня: " + Builds.missing(h.getLevel(), plot).size());
            h.setBlock(6, 1, 6, Blocks.CAMPFIRE);
            h.setBlock(5, 1, 6, Blocks.OAK_STAIRS);
            h.assertTrue(Builds.missing(h.getLevel(), plot).isEmpty(), "всё есть, а староста недоволен: " + Builds.missing(h.getLevel(), plot).size());
        });
    }

    /** Стройка переживает перезапуск: участок и все его поля — в файле деревни; без старой таверны отметка заводится новая. */
    @GameTest(template = "empty", batch = "builds")
    public static void plotSurvivesRestart(GameTestHelper h) {
        with(h, () -> {
            MinecraftServer server = h.getLevel().getServer();
            ReputationData.get(server).kinds.remove("tavern");
            ReputationData.get(server).buildings.remove("tavern");
            Plot plot = start(h);
            h.assertTrue(plot.mark == null, "старой таверны нет");
            Builds.testDay = plot.start + 2;
            plot.given = 4;
            Builds.open(server, plot);
            h.assertTrue("tavern".equals(plot.mark), "новая отметка по имени здания: " + plot.mark);
            h.assertTrue(ReputationData.get(server).kinds.get(plot.mark) == Marks.Kind.TAVERN, "новой отметке — тип таверны");
            VillageData copy = VillageData.load(VillageData.get(server).save(new CompoundTag(), server.registryAccess()), server.registryAccess());
            Plot back = copy.plots.getLast();
            h.assertTrue(back.id == plot.id && back.state == Plot.State.OPEN && back.box.equals(plot.box) && back.start == plot.start && back.open == plot.open
                    && back.last == 2 && back.given == 4 && plot.mark.equals(back.mark) && copy.nextPlot == VillageData.get(server).nextPlot, "участок после загрузки тот же");
        });
    }

    /** Р4: пять зданий разобраны, у каждого свой тип, тексты и выполнимые заказы; библиотека не принимается за «старый амбар». */
    @GameTest(template = "empty", batch = "builds")
    public static void fiveBuildingsKeepApart(GameTestHelper h) {
        with(h, () -> {
            MinecraftServer server = h.getLevel().getServer();
            h.assertTrue(Builds.buildings().stream().map(Building::id).toList().equals(List.of("tavern", "barn", "library", "bank", "shop")), "здания: " + Builds.buildings());
            h.assertTrue(Builds.buildings().stream().map(Building::kind).distinct().count() == 5, "у каждого здания свой тип");
            var ru = net.minecraft.locale.Language.getInstance();
            for (Building b : Builds.buildings()) {
                h.assertTrue(b.orders().size() == 3 && b.stage() == 2 && b.voices().size() == 4 && !b.needs().isEmpty(), "строка " + b);
                List<String> keys = new java.util.ArrayList<>(List.of("vivacore.build." + b.id(), "vivacore.build." + b.id() + ".ask", "vivacore.build." + b.id() + ".open"));
                b.voices().forEach(w -> keys.add("vivacore.resident." + w + ".build." + b.id()));
                b.needs().forEach(n -> keys.add("vivacore.build.check." + n));
                for (Order o : b.orders()) {
                    keys.addAll(List.of("vivacore.orders." + o.id(), "vivacore.orders." + o.id() + ".text"));
                    // есть хотя бы один подходящий предмет, и он открыт на стадии здания
                    h.assertTrue(net.minecraft.core.registries.BuiltInRegistries.ITEM.stream().anyMatch(i -> o.wants(new ItemStack(i)) && dev.rezus.vivacore.shop.Shop.open(server, i)),
                            "заказ не выполнить на стадии 2: " + o);
                }
                for (String k : keys) h.assertTrue(ru.has(k), "нет текста " + k);
            }
            ServerPlayer p = survivor(h);
            String[] order = {"tavern", "barn", "library", "bank", "shop"};
            VillageData v = VillageData.get(server);
            for (int i = 0; i < order.length; i++) {
                h.assertTrue(Builds.offer(server).id().equals(order[i]), "очередь просьб: " + i + " " + Builds.offer(server).id());
                BlockPos a = i == 0 ? A : new BlockPos(1 + (i - 1) % 2 * 4, 1, 9 + (i - 1) / 2 * 4), c = i == 0 ? new BlockPos(7, 1, 7) : a.offset(2, 0, 2);
                Builds.Refusal no = Builds.start(h.getLevel(), p, Builds.building(order[i]), h.absolutePos(a), h.absolutePos(c));
                h.assertTrue(no == null, order[i] + " рядом с прежними зданиями не начать: " + (no == null ? "" : no.reason()));
                Builds.accept(server, v.plots.getLast(), List.of());
            }
            h.assertTrue(Builds.offer(server) == null, "всё построено — просить нечего");
            for (String id : order) {
                h.assertTrue(Marks.buildings(server, Marks.Kind.of(id)).size() == 1 && ReputationData.get(server).buildings.containsKey(id), "отметка на месте: " + id);
            }
        });
    }

    /** Р5, схема Батыра 23.12: домик для нового жителя просит только друг деревни; строить можно много раз, по одному; нужна светло-серая кровать. */
    @GameTest(template = "empty", batch = "builds")
    public static void cottagesForFriends(GameTestHelper h) {
        with(h, () -> {
            MinecraftServer server = h.getLevel().getServer();
            ServerPlayer p = survivor(h);
            Reputation.set(server, p.getUUID(), 0);
            h.assertTrue(key(Builds.cottage(p)).equals("vivacore.build.cottage.friend") || !Reputation.enabled(), "домик чужому: " + key(Builds.cottage(p)));
            List<String> opts = new java.util.ArrayList<>();
            Builds.options(p, opts);
            h.assertTrue(!opts.contains("cottage") || !Reputation.enabled(), "кнопка домика чужому");
            Reputation.set(server, p.getUUID(), 100);
            for (int n = 1; n <= 2; n++) {
                opts.clear();
                Builds.options(p, opts);
                h.assertTrue(opts.contains("cottage"), "другу кнопки домика нет: " + opts);
                h.assertTrue(key(Builds.cottage(p)).equals("vivacore.build.cottage.ask"), "домик не просят: " + key(Builds.cottage(p)));
                h.assertTrue(p.getInventory().countItem(Builds.STAKE.get()) >= 2, "колышков нет");
                BlockPos a = n == 1 ? new BlockPos(6, 1, 0) : new BlockPos(0, 1, 6), c = n == 1 ? new BlockPos(10, 1, 4) : new BlockPos(4, 1, 10);
                ItemStack stakes = p.getInventory().getItem(p.getInventory().findSlotMatchingItem(Builds.stakes(Builds.COTTAGE)));
                Builds.stake(p, h.absolutePos(a), stakes);
                Builds.stake(p, h.absolutePos(c), stakes);
                Plot plot = Builds.active(server);
                h.assertTrue(plot != null && plot.building.equals(Builds.COTTAGE), n + "-й домик не начался: " + (plot == null ? Builds.start(h.getLevel(), p, Builds.building(Builds.COTTAGE), h.absolutePos(a), h.absolutePos(c)) : plot.building));
                h.assertTrue(Builds.trouble(server) < 0, "домик принёс беду");
                h.assertTrue(Builds.missing(h.getLevel(), plot).stream().anyMatch(m -> key(m).equals("vivacore.build.check.graybed")), "без кровати домик примут");
                h.assertTrue(key(Builds.cottage(p)).equals("vivacore.build.stake.busy"), "второй домик, пока строят первый: " + key(Builds.cottage(p)));
                Builds.accept(server, plot, List.of());
            }
            ReputationData d = ReputationData.get(server);
            h.assertTrue(d.kinds.get(Builds.COTTAGE) == Marks.Kind.HOUSE && d.kinds.get(Builds.COTTAGE + "_2") == Marks.Kind.HOUSE, "домики не отмечены: " + d.kinds);
        });
    }

    private static String key(net.minecraft.network.chat.Component c) {
        return c.getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents t ? t.getKey() : "?";
    }
}
