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
        v.point = h.absolutePos(new BlockPos(9, 1, 9));
        v.plots.clear();
        v.lands.clear();
        v.newcomers.clear();
        v.level = 1;
        d.buildings.clear();
        d.kinds.clear();
        d.homes.clear();
        d.placed.clear();
        d.gifts.clear();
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
            h.assertTrue(!ReputationData.get(server).placed.containsKey(put.asLong()), "на участке блоки ничьи");
            BlockPos house = h.absolutePos(HOUSE);
            h.setBlock(HOUSE, Blocks.STONE);
            Reputation.broken(p, house, Blocks.STONE.defaultBlockState());
            h.assertTrue(Reputation.get(p) == rep - VivaConfig.REPUTATION_BREAK_VILLAGE.get(), "дом вне участка — штраф");
            Works.handler.accepted(server, plot.key(), new Paper(0, Paper.Kind.BUILDING, Component.literal("t"), List.of("Ann", "Bob"), 0, "", true));
            h.assertTrue(plot.state == Plot.State.ACCEPTED && plot.names.equals(List.of("Ann", "Bob")), "печать — принято");
            h.assertTrue(!Builds.site(server, put), "после печати участок — не стройка");
            h.setBlock(6, 1, 6, Blocks.STONE);
            Reputation.broken(p, put, Blocks.STONE.defaultBlockState());
            h.assertTrue(Reputation.get(p) == rep - 2 * VivaConfig.REPUTATION_BREAK_VILLAGE.get(), "новая таверна — блок деревни");
            h.assertTrue(Marks.kindAt(server, put) == Marks.Kind.TAVERN, "отметка таверны перешла на новое здание");
            h.assertTrue(Builds.offer(server).id().equals("barn") && Works.handler.pending(server).isEmpty(), "таверна построена, дальше — амбар");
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

    /** Отменили стройку — старые блоки на месте, новые убраны; в сундуках то, что лежит сейчас (забранное не удваивается), отметка вернулась. */
    @GameTest(template = "empty", batch = "builds")
    public static void oldBuildingReturns(GameTestHelper h) {
        with(h, () -> {
            MinecraftServer server = h.getLevel().getServer();
            h.setBlock(5, 1, 5, Blocks.CHEST);
            if (h.getBlockEntity(new BlockPos(5, 1, 5)) instanceof ChestBlockEntity chest) chest.setItem(0, new ItemStack(Items.COD, 5));
            List<BoundingBox> before = List.copyOf(ReputationData.get(server).buildings.get("tavern"));
            Plot plot = start(h);
            h.setBlock(OLD, Blocks.AIR);
            h.setBlock(6, 2, 6, Blocks.GLASS);
            if (h.getBlockEntity(new BlockPos(5, 1, 5)) instanceof ChestBlockEntity chest) { // рыбу забрали, положили хлеб
                chest.clearContent();
                chest.setItem(3, new ItemStack(Items.BREAD, 2));
            }
            h.setBlock(6, 1, 5, Blocks.BARREL); // новая бочка с алмазом: бочки после возврата нет, алмаз не пропадёт
            if (h.getBlockEntity(new BlockPos(6, 1, 5)) instanceof net.minecraft.world.Container barrel) barrel.setItem(0, new ItemStack(Items.DIAMOND));
            Builds.open(server, plot);
            h.assertTrue(!ReputationData.get(server).buildings.get("tavern").equals(before), "при открытии отметка ушла на участок");
            h.assertTrue(Builds.restore(server, plot), "вернуть");
            h.assertBlockPresent(Blocks.OAK_PLANKS, OLD);
            h.assertBlockPresent(Blocks.AIR, new BlockPos(6, 2, 6));
            h.assertBlockPresent(Blocks.GRASS_BLOCK, new BlockPos(6, 0, 6));
            h.assertBlockPresent(Blocks.AIR, new BlockPos(6, 1, 5));
            h.assertTrue(h.getBlockEntity(new BlockPos(5, 1, 5)) instanceof ChestBlockEntity chest && chest.countItem(Items.COD) == 0 && chest.countItem(Items.BREAD) == 2
                    && chest.countItem(Items.DIAMOND) == 1, "в сундуке то, что лежало при отмене, и алмаз из бочки; забранной рыбы нет");
            h.assertTrue(ReputationData.get(server).buildings.get("tavern").equals(before) && plot.state == Plot.State.RETURNED, "отметка старой таверны вернулась");
            h.assertTrue(Builds.active(server) == null && Builds.offer(server) != null, "можно начать заново");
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
                ItemStack stakes = p.getInventory().getItem(p.getInventory().findSlotMatchingItem(new ItemStack(Builds.STAKE.get())));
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
