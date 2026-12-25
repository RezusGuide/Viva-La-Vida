package dev.rezus.vivacore.village;

import dev.rezus.vivacore.VivaCore;
import dev.rezus.vivacore.home.HomeData;
import dev.rezus.vivacore.project.ProjectData;
import dev.rezus.vivacore.gametest.TestPlayers;
import dev.rezus.vivacore.village.npc.PlayerHomes;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.LongArrayTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.BannerItem;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Деревня растёт (Р6). Номеров в «09 Тесты» нет. Все тесты мгновенные: земля, дома и проект — на время теста свои. */
@GameTestHolder(VivaCore.MOD_ID)
@PrefixGameTestTemplate(false)
public class GrowthGameTests {
    private static final UUID A = new UUID(6, 1), B = new UUID(6, 2);

    /** Деревня без точки (только коробка 17×17), пустые дома и проект. */
    private static void with(GameTestHelper h, Runnable body) {
        BuildGameTests.with(h, () -> {
            var store = h.getLevel().getServer().overworld().getDataStorage();
            HomeData homes = HomeData.get(h.getLevel().getServer());
            ProjectData project = ProjectData.get(h.getLevel().getServer());
            store.set(HomeData.ID, new HomeData());
            store.set(ProjectData.ID, new ProjectData());
            VillageData.get(h.getLevel().getServer()).point = null;
            try {
                body.run();
            } finally {
                store.set(HomeData.ID, homes);
                store.set(ProjectData.ID, project);
            }
        });
    }

    /** Стены дома 4×3×4 с углом клеток в at. */
    private static PlayerHomes.Home walls(BlockPos at) {
        CompoundTag t = new CompoundTag();
        t.putLong("door", at.west().asLong());
        t.putLong("outside", at.west(2).asLong());
        t.put("cells", new LongArrayTag(BlockPos.betweenClosedStream(at, at.offset(3, 2, 3)).mapToLong(BlockPos::asLong).toArray()));
        return PlayerHomes.Home.load(t);
    }

    private static HomeData.Home home(MinecraftServer server, BlockPos at, UUID... who) {
        return HomeData.get(server).stamp(List.of(who), GlobalPos.of(Level.OVERWORLD, at), walls(at));
    }

    private static boolean near(MinecraftServer server, BlockPos at, int margin, boolean homes) {
        return Village.near(server, GlobalPos.of(Level.OVERWORLD, at), margin, homes);
    }

    /** Угол коробки и точка на столько блоков восточнее неё. */
    private static BlockPos east(MinecraftServer server, int blocks) {
        var b = VillageData.get(server).box;
        return new BlockPos(b.maxX() + blocks, b.minY() + 1, b.minZ() + 4);
    }

    /** Граница: коробка, участок здания и дом игрока с полосой 8; между ними — не деревня; дальний дом её не тянет; дом игрока — не укрытие. */
    @GameTest(template = "empty", batch = "builds")
    public static void borderIsMadeOfPlots(GameTestHelper h) {
        with(h, () -> {
            MinecraftServer server = h.getLevel().getServer();
            VillageData v = VillageData.get(server);
            h.assertTrue(Growth.reachable(server, east(server, 24)) && !Growth.reachable(server, east(server, 25)), "на Хуторе строят не дальше 24 блоков от коробки");
            Plot plot = new Plot(1, "library", Builds.box(east(server, 14), east(server, 20).offset(0, 0, 6)));
            v.plots.add(plot);
            Growth.sync(server);
            h.assertTrue(v.lands.isEmpty() && !near(server, east(server, 15), 0, true), "идущая стройка границу не двигает");
            plot.state = Plot.State.ACCEPTED;
            Growth.sync(server);
            Growth.sync(server);
            h.assertTrue(v.lands.size() == 1 && Growth.points(server) == 3, "здание — 3 очка, и один раз: " + Growth.points(server));
            h.assertTrue(near(server, east(server, 28), 0, true) && !near(server, east(server, 29), 0, true), "участок и полоса 8 блоков — деревня");
            h.assertTrue(!near(server, east(server, 3), 0, true) && !near(server, east(server, 16).south(40), 0, true), "граница — не одна растянутая коробка");
            h.assertTrue(Village.protects(server, east(server, 17)) && Village.protects(server, east(server, 27)), "участок здания защищён от взрывов");

            BlockPos close = east(server, 18).south(40), far = east(server, 200);
            home(server, close, A);
            HomeData.Home away = home(server, far, B);
            Growth.sync(server);
            h.assertTrue(Growth.points(server) == 7, "два дома игроков — ещё 4 очка: " + Growth.points(server));
            h.assertTrue(!near(server, far, 0, true), "дальний дом границу к себе не тянет");
            v.lands.forEach(l -> l.joined |= l.key.equals("home_1")); // 40 блоков на юг — дальше Хутора; уровень проверяет следующий тест
            h.assertTrue(near(server, close, 0, true) && near(server, close.offset(-9, 0, 0), 0, true), "дом игрока с полосой — в границе");
            h.assertTrue(!near(server, close, 0, false) && !Village.protects(server, close), "для рейдов и взрывов дом игрока — не деревня");

            VillageData copy = VillageData.load(v.save(new CompoundTag(), server.registryAccess()), server.registryAccess());
            h.assertTrue(copy.lands.size() == 3 && copy.lands.stream().filter(l -> l.joined).count() == 2 && copy.lands.stream().anyMatch(l -> l.players), "земля хранится в мире");
            HomeData.get(server).remove(A);
            HomeData.get(server).remove(B);
            Growth.sync(server);
            h.assertTrue(near(server, close, 0, true) && Growth.points(server) == 7, "дома нет — участок и очки остались");
            home(server, far.east(), B); // тот же дом одобрили заново
            Growth.sync(server);
            h.assertTrue(HomeData.get(server).homeOf(B).get().id() != away.id() && Growth.points(server) == 7, "второй раз за то же место очков нет");
        });
    }

    /** Домик для соседа — 1 очко и под защитой; въехали игроки — уже дом игрока, 2 очка и без защиты. */
    @GameTest(template = "empty", batch = "builds")
    public static void neighborHouseCounts(GameTestHelper h) {
        with(h, () -> {
            MinecraftServer server = h.getLevel().getServer();
            BlockPos at = east(server, 12);
            HomeData.Home house = HomeData.get(server).house(walls(at));
            Growth.sync(server);
            h.assertTrue(Growth.points(server) == 0, "без печати домик не считается");
            house.rooms().add(at);
            Growth.sync(server);
            h.assertTrue(Growth.points(server) == 1 && near(server, at, 0, false) && Village.protects(server, at), "домик с печатью — деревня, 1 очко");
            home(server, at, A);
            Growth.sync(server);
            h.assertTrue(Growth.points(server) == 2 && near(server, at, 0, true) && !near(server, at, 0, false) && !Village.protects(server, at), "стал домом игрока");
        });
    }

    /** Общая доска: заказов в день — по жителю, от 8 до 15; новичок въехал — назавтра на один больше (решение Батыра, 23.12). */
    @GameTest(template = "empty", batch = "builds")
    public static void ordersByResidents(GameTestHelper h) {
        with(h, () -> {
            MinecraftServer server = h.getLevel().getServer();
            VillageData v = VillageData.get(server);
            List<String> was = new java.util.ArrayList<>(v.newcomers);
            v.newcomers.clear();
            try {
                h.assertTrue(dev.rezus.vivacore.orders.Orders.perDay(server) == 8, "восемь местных — 8 заказов: " + dev.rezus.vivacore.orders.Orders.perDay(server));
                Growth.arrived(server, "new_a");
                h.assertTrue(dev.rezus.vivacore.orders.Orders.perDay(server) == 9, "новичок въехал — 9");
                for (int i = 0; i < 20; i++) Growth.arrived(server, "new_m" + i);
                h.assertTrue(dev.rezus.vivacore.orders.Orders.perDay(server) == 15, "не больше 15");
            } finally {
                v.newcomers.clear();
                v.newcomers.addAll(was);
            }
        });
    }

    /** Очки открывают уровни по одному; с уровнем — места, заказы, даль, флаг; последний ждёт «Пускового комплекса». */
    @GameTest(template = "empty", batch = "builds")
    public static void levelsOpen(GameTestHelper h) {
        with(h, () -> {
            MinecraftServer server = h.getLevel().getServer();
            VillageData v = VillageData.get(server);
            h.assertTrue(Growth.level(server) == 1 && Growth.limit(server) == Growth.steps().get(0).residents() && Growth.free(server) == Growth.limit(server) - Growth.LOCALS, "на Хуторе мест: " + Growth.limit(server));
            home(server, east(server, 36), A);
            Growth.sync(server);
            h.assertTrue(!near(server, east(server, 36), 0, true), "Хутор до 36 блоков не достаёт");
            for (int i = 0; i < 2; i++) h.assertTrue(Growth.arrived(server, "new_" + i), "приехал");
            h.assertTrue(!Growth.arrived(server, "new_0") && Growth.points(server) == 4 && !Growth.advance(server), "4 очка — ещё Хутор");
            Growth.arrived(server, "new_2");
            h.assertTrue(Growth.advance(server) && Growth.level(server) == 2 && !Growth.advance(server), "5 очков — Деревня, и только она");
            h.assertTrue(Growth.limit(server) == Growth.steps().get(1).residents() && Growth.free(server) == Growth.limit(server) - Growth.LOCALS - 3 && Growth.orders(server) == 1, "мест и заказов больше: " + Growth.limit(server));
            h.assertTrue(near(server, east(server, 36), 0, true) && !near(server, east(server, 36), 0, false), "дальний дом теперь в границе");
            h.assertTrue(Growth.flag(5).getItem() instanceof BannerItem && Growth.flag(2).getHoverName().getString().contains("Village"), "флаг с именем уровня");
            h.assertTrue(Growth.voice(server, "counter") != null && Growth.voice(server, "trader") == null, "о новом уровне говорят свои");
            Builds.testDay += 3;
            h.assertTrue(Growth.voice(server, "counter") == null, "через три дня привыкли");
            for (int i = 3; i < 60; i++) Growth.arrived(server, "new_" + i);
            int ups = 0;
            while (Growth.advance(server)) ups++;
            h.assertTrue(ups == 2 && Growth.level(server) == 4, "Небесная пристань ждёт комплекса: уровень " + Growth.level(server));
            h.assertTrue(Growth.tell(server).getString().contains("terminal at the crash site"), "староста говорит, чего ждём: " + Growth.tell(server).getString());
            CompoundTag done = new CompoundTag();
            done.putBoolean("launched", true);
            server.overworld().getDataStorage().set(ProjectData.ID, ProjectData.load(done, server.registryAccess()));
            h.assertTrue(Growth.advance(server) && Growth.level(server) == 5 && !Growth.advance(server) && Growth.limit(server) == Growth.steps().get(4).residents(), "комплекс готов — Небесная пристань");
            v.lands.clear();
            v.newcomers.clear();
            h.assertTrue(Growth.level(server) == 5, "уровень назад не идёт");
        });
    }

    /** Мир до Р6: в файле нет ни земли, ни уровня — принятое засчитано при первом запуске. */
    @GameTest(template = "empty", batch = "builds")
    public static void oldWorldIsCounted(GameTestHelper h) {
        with(h, () -> {
            MinecraftServer server = h.getLevel().getServer();
            VillageData v = VillageData.get(server);
            for (int i = 1; i <= 2; i++) {
                Plot plot = new Plot(i, i == 1 ? "tavern" : "barn", Builds.box(east(server, 2).south(12 * i), east(server, 8).south(12 * i + 5)));
                plot.state = Plot.State.ACCEPTED;
                v.plots.add(plot);
            }
            CompoundTag old = v.save(new CompoundTag(), server.registryAccess());
            for (String key : List.of("lands", "level", "levelDay", "newcomers")) old.remove(key);
            VillageData read = VillageData.load(old, server.registryAccess());
            h.assertTrue(read.level == 1 && read.lands.isEmpty() && read.plots.size() == 2 && read.box.equals(v.box), "старый файл читается целиком");
            home(server, east(server, 100), A);
            Growth.sync(server);
            h.assertTrue(Growth.points(server) == 8 && Growth.advance(server) && Growth.level(server) == 2, "два здания и дом — 8 очков, Деревня");
        });
    }

    /** «Бумага на дом» на домике жителя: место одно, очки как за дом (2), а не 1 + 2; в любом порядке. */
    @GameTest(template = "empty", batch = "builds")
    public static void cottageTurnedHomeCountsOnce(GameTestHelper h) {
        for (boolean first : List.of(true, false)) with(h, () -> {
            MinecraftServer server = h.getLevel().getServer();
            BlockPos at = east(server, 10);
            Plot plot = new Plot(1, Builds.COTTAGE, Builds.box(at.offset(-3, 0, -3), at.offset(6, 0, 6)));
            plot.state = Plot.State.ACCEPTED;
            if (first) VillageData.get(server).plots.add(plot);
            else home(server, at, A);
            Growth.sync(server);
            if (first) home(server, at, A);
            else VillageData.get(server).plots.add(plot);
            for (int i = 0; i < 3; i++) Growth.sync(server);
            h.assertTrue(Growth.points(server) == dev.rezus.vivacore.village.npc.ResidentConfig.get(dev.rezus.vivacore.village.npc.ResidentConfig.POINTS_HOME), (first ? "сначала домик: " : "сначала дом: ") + Growth.points(server));
        });
    }

    /** По свидетельству: жильцы ломают в своём доме блоки друг друга без штрафа, гость — со штрафом; за стеной — как у всех. */
    @GameTest(template = "empty", batch = "builds")
    public static void housematesPayNothing(GameTestHelper h) {
        with(h, () -> {
            MinecraftServer server = h.getLevel().getServer();
            ServerPlayer one = player(h), two = player(h), guest = player(h);
            BlockPos at = east(server, 10);
            home(server, at, one.getUUID(), two.getUUID());
            Growth.sync(server);
            BlockState s = Blocks.OAK_PLANKS.defaultBlockState();
            int rep = Reputation.get(two);
            for (BlockPos b : List.of(at.offset(1, 1, 1), at.offset(3, 3, 3), at.offset(8, 0, 0))) { // комната, крыша, двор
                Reputation.placed(one, b, s, List.of(b));
                Reputation.broken(two, b, s);
                h.assertTrue(Reputation.get(two) == rep, "сосед по дому без штрафа у " + b.subtract(at));
            }
            Reputation.placed(one, at, s, List.of(at));
            int was = Reputation.get(guest);
            Reputation.broken(guest, at, s);
            h.assertTrue(Reputation.get(guest) < was, "гость за чужой блок платит");
            BlockPos far = at.offset(0, 0, 40);
            Reputation.placed(one, far, s, List.of(far));
            Reputation.broken(two, far, s);
            h.assertTrue(Reputation.get(two) < rep, "вдали от дома сосед — как все");
        });
    }

    private static ServerPlayer player(GameTestHelper h) {
        ServerPlayer p = TestPlayers.player(h, new BlockPos(9, 1, 9));
        p.setGameMode(GameType.SURVIVAL);
        Reputation.set(p.server, p.getUUID(), 50);
        return p;
    }
}
