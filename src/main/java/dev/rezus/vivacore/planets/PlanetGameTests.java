package dev.rezus.vivacore.planets;

import com.google.gson.JsonParser;
import dev.rezus.vivacore.VivaConfig;
import dev.rezus.vivacore.VivaCore;
import dev.rezus.vivacore.gametest.TestPlayers;
import dev.rezus.vivacore.planets.PlanetData.Hearth;
import dev.rezus.vivacore.planets.PlanetData.Phase;
import dev.rezus.vivacore.planets.PlanetData.State;
import dev.rezus.vivacore.protection.SporeGuard;
import dev.rezus.vivacore.stage.ServerStage;
import dev.rezus.vivacore.structures.Structures;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.BiConsumer;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Заражение планет (К4). Номеров в «09 Тесты» нет. Измерений Northstar в dev нет — планетой служит мир теста. */
@GameTestHolder(VivaCore.MOD_ID)
@PrefixGameTestTemplate(false)
public final class PlanetGameTests {
    private PlanetGameTests() {}

    private static final String TEST = """
            {"dimension": "minecraft:overworld", "order": 1, "goal": 1000, "mobs_per_player": [16, 14, 12, 10],
             "mobs": {"1": ["minecraft:zombie"], "3": ["minecraft:husk"]}, "mix": [[100, 0], [50, 50], [0, 100], [0, 100]],
             "calamities": {"75": "minecraft:ravager"}, "rewards": {"75": ["minecraft:apple 3"], "0": ["trophy minecraft:stone"]},
             "hearth": {"core": "minecraft:slime", "growth": ["minecraft:husk"]}}""";

    /** Тело — на чистой планете-тесте; после всё как было. */
    /** По умолчанию планеты выключены, пока полёт не проверен целиком; тестам они нужны. */
    @net.minecraft.gametest.framework.BeforeBatch(batch = "planets")
    public static void planetsOn(ServerLevel level) {
        dev.rezus.vivacore.VivaConfig.PLANETS_ENABLED.set(true);
    }

    @net.minecraft.gametest.framework.BeforeBatch(batch = "planets_off")
    public static void planetsOnBeforeOff(ServerLevel level) {
        dev.rezus.vivacore.VivaConfig.PLANETS_ENABLED.set(true);
    }

    private static void planet(GameTestHelper h, BiConsumer<Planet, State> body) {
        MinecraftServer server = h.getLevel().getServer();
        List<Planet> before = Planets.all();
        int stage = ServerStage.get(server);
        Planet planet = Planet.parse("moon", JsonParser.parseString(TEST).getAsJsonObject());
        PlanetData.get(server).forget("moon");
        Planets.setAll(List.of(planet));
        try {
            body.accept(planet, Planets.state(server, planet));
        } finally {
            Planets.setAll(before);
            PlanetData.get(server).forget("moon");
            PlanetMobs.reset();
            ServerStage.set(server, stage);
        }
        h.succeed();
    }

    /** Запись Луны: числа геймдизайнера, и у каждого моба из набора очки равны весу набора. */
    @GameTest(template = "empty", batch = "planets")
    public static void moonIsInData(GameTestHelper h) {
        Planet moon = Planets.byId("moon");
        h.assertTrue(moon != null && moon.goal() == 5000 && moon.mix().size() == 4 && moon.mobsMax() == 60, "Луна: " + moon);
        moon.pools().forEach((worth, pool) -> pool.forEach(id -> h.assertTrue(points(id) == worth, id + " стоит " + points(id) + ", а стоит в наборе " + worth)));
        h.assertTrue(moon.calamities().size() == 3 && moon.calamities().values().stream().mapToInt(PlanetGameTests::points).sum() == 1050, "Бедствия — 1 050 очков");
        h.assertTrue(moon.mobsPerPlayer(100) == 16 && moon.mobsPerPlayer(75) == 14 && moon.mobsPerPlayer(1) == 10, "мобов на игрока");
        h.assertTrue(moon.rewards().keySet().containsAll(List.of(75, 50, 25, 0)), "награды");
        h.succeed();
    }

    /** Очки по таблице: в dev самой Spore нет, поэтому по имени. */
    private static int points(String id) {
        for (String row : VivaConfig.planetsPoints()) {
            if (List.of(row.substring(row.indexOf('=') + 1).split("\\|")).contains(id.replace("spore:", ""))) return Integer.parseInt(row.substring(0, row.indexOf('=')));
        }
        return 0;
    }

    /** 100 % → пороги по одному разу → 0 % навсегда; пустая планета болеет сильнее, чистая — нет. */
    @GameTest(template = "empty", batch = "planets")
    public static void infectionFallsAndGrows(GameTestHelper h) {
        planet(h, (planet, s) -> {
            MinecraftServer server = h.getLevel().getServer();
            ServerPlayer p = TestPlayers.player(h);
            h.assertTrue(Planets.infection(server, planet) == 100, "в начале 100 %");
            Planets.score(server, planet, 260, List.of(p));
            h.assertTrue(Planets.percent(Planets.infection(server, planet)) == 74 && s.passed.contains(75) && s.calamities.equals(List.of(75)), "порог 75: " + s.passed);
            h.assertTrue(s.owed.get(p.getUUID()).equals(List.of(75)), "не в сети — награда ждёт");
            // 1 % — 20 игровых дней по 24 000 тиков
            Planets.grow(server, planet, 480000);
            h.assertTrue(Math.abs(Planets.infection(server, planet) - 75) < 0.01, "выросло на 1 %: " + Planets.infection(server, planet));
            Planets.grow(server, planet, 480000 * 5);
            Planets.score(server, planet, 100, List.of(p));
            h.assertTrue(s.owed.get(p.getUUID()).size() == 1 && s.calamities.size() == 1, "порог второй раз не даётся");
            Planets.score(server, planet, 5000, List.of(p));
            h.assertTrue(Planets.clean(server, planet) && Planets.infection(server, planet) == 0 && s.owed.get(p.getUUID()).equals(List.of(75, 0)), "чистая: " + s.owed);
            h.assertTrue(s.calamities.isEmpty(), "Бедствий больше нет");
            Planets.grow(server, planet, 480000 * 50);
            h.assertTrue(Planets.infection(server, planet) == 0, "чистая не заражается");
        });
    }

    /** Награды: предметы и именной трофей, один раз. */
    @GameTest(template = "empty", batch = "planets")
    public static void rewardsWaitForPlayer(GameTestHelper h) {
        planet(h, (planet, s) -> {
            ServerPlayer p = TestPlayers.player(h), stranger = TestPlayers.player(h);
            Planets.score(h.getLevel().getServer(), planet, 1000, List.of(p));
            Planets.payDebts(p);
            Planets.payDebts(p);
            Planets.payDebts(stranger);
            h.assertTrue(p.getInventory().countItem(net.minecraft.world.item.Items.APPLE) == 3, "яблок " + p.getInventory().countItem(net.minecraft.world.item.Items.APPLE));
            h.assertTrue(p.getInventory().countItem(net.minecraft.world.item.Items.STONE) == 1, "трофей один");
            h.assertTrue(stranger.getInventory().isEmpty(), "кто здесь не воевал — без награды");
        });
    }

    /** Очки — за честную гибель рядом с игроком: не за холод, не за падение и не без людей. */
    @GameTest(template = "empty", batch = "planets")
    public static void onlyHonestKillsCount(GameTestHelper h) {
        List<? extends String> before = VivaConfig.planetsPoints();
        VivaConfig.PLANETS_POINTS.set(List.of("10=minecraft:zombie"));
        try {
            planet(h, (planet, s) -> {
                ServerLevel level = h.getLevel();
                ServerPlayer p = TestPlayers.player(h);
                Entity zombie = EntityType.ZOMBIE.create(level);
                Planets.died(level, planet, zombie, level.damageSources().freeze(), List.of(p));
                Planets.died(level, planet, zombie, level.damageSources().fall(), List.of(p));
                Planets.died(level, planet, zombie, level.damageSources().genericKill(), List.of(p));
                Planets.died(level, planet, zombie, level.damageSources().playerAttack(p), List.of());
                h.assertTrue(s.points == 0, "очков быть не должно: " + s.points);
                Planets.died(level, planet, zombie, level.damageSources().playerAttack(p), List.of(p));
                Planets.died(level, planet, zombie, level.damageSources().explosion(null, null), List.of(p)); // пушка без хозяина
                h.assertTrue(s.points == 20, "за двоих 20: " + s.points);
            });
        } finally {
            VivaConfig.PLANETS_POINTS.set(before);
        }
    }

    /** Нексус на Земле погиб, а планета больна: мобы Spore на неё встают; растущее — только у очага; на чистую — никто. */
    @GameTest(template = "empty", batch = "planets")
    public static void sporeLivesOnPlanetAfterNexus(GameTestHelper h) {
        List<? extends String> names = VivaConfig.protectionSporeNamespaces(), growth = VivaConfig.frontGrowth();
        VivaConfig.PROTECTION_SPORE_NAMESPACES.set(List.of("minecraft"));
        VivaConfig.FRONT_GROWTH.set(List.of("minecraft:slime"));
        MinecraftServer server = h.getLevel().getServer();
        boolean destroyed = Structures.nexusDestroyed(server);
        try {
            planet(h, (planet, s) -> {
                Structures.setNexusDestroyed(server, true);
                BlockPos at = h.absolutePos(new BlockPos(1, 2, 1));
                h.assertTrue(in(h, EntityType.ZOMBIE, at), "моб Spore встаёт");
                h.assertTrue(!in(h, EntityType.SLIME, at) && !infects(h, at), "без очага ничего не растёт");
                Hearth hearth = new Hearth(1, false, at);
                hearth.phase = Phase.ALIVE;
                s.hearths.add(hearth);
                h.assertTrue(in(h, EntityType.SLIME, at) && infects(h, at) && !infects(h, at.offset(40, 0, 0)), "у очага растёт, дальше нет");
                Planets.score(server, planet, 1000, List.of());
                h.assertTrue(!in(h, EntityType.ZOMBIE, at) && !in(h, EntityType.SLIME, at) && !infects(h, at), "чистая планета");
            });
        } finally {
            Structures.setNexusDestroyed(server, destroyed);
            VivaConfig.PROTECTION_SPORE_NAMESPACES.set(names);
            VivaConfig.FRONT_GROWTH.set(growth);
        }
    }

    private static boolean in(GameTestHelper h, EntityType<?> type, BlockPos at) {
        Entity e = type.create(h.getLevel());
        e.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5);
        boolean in = h.getLevel().addFreshEntity(e);
        e.discard();
        return in;
    }

    private static boolean infects(GameTestHelper h, BlockPos at) {
        boolean[] out = new boolean[1];
        SporeGuard.runAsSpore(() -> out[0] = !SporeGuard.denies(h.getLevel(), at, Blocks.DIRT.defaultBlockState()));
        return out[0];
    }

    /** Первые минуты после посадки игрока не выбирают целью, пока он сам не ударил. */
    @GameTest(template = "empty", batch = "planets")
    public static void landingTruce(GameTestHelper h) {
        ServerPlayer p = TestPlayers.player(h);
        h.assertTrue(!Planets.landingTruce(p), "не прилетал — обычный игрок");
        Planets.Landing l = new Planets.Landing("moon");
        Planets.LANDINGS.put(p.getUUID(), l);
        try {
            h.assertTrue(Planets.landingTruce(p), "ещё спускается");
            long now = h.getLevel().getGameTime(), safe = dev.rezus.vivacore.VivaConfig.planetsLandingSafeSeconds() * 20L;
            l.down = now - safe + 100;
            h.assertTrue(Planets.landingTruce(p), "недавно сел");
            l.fought = true;
            h.assertTrue(!Planets.landingTruce(p), "сам напал");
            l.fought = false;
            l.down = now - safe - 1;
            h.assertTrue(!Planets.landingTruce(p), "время вышло");
        } finally {
            Planets.LANDINGS.remove(p.getUUID());
        }
        h.succeed();
    }

    /** Планеты выключены: ракета с Земли не стартует, домой — можно; оператор запрет снимает; планеты включены — решает очередь. */
    @GameTest(template = "empty", batch = "planets")
    public static void rocketStaysWhilePlanetsAreOff(GameTestHelper h) {
        boolean on = VivaConfig.PLANETS_ENABLED.get(), launch = VivaConfig.PLANETS_LAUNCH.get();
        var earth = net.minecraft.world.level.Level.OVERWORLD;
        var moon = net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.DIMENSION, net.minecraft.resources.ResourceLocation.parse("northstar:moon"));
        ServerPlayer p = TestPlayers.player(h);
        var rocket = net.minecraft.world.entity.EntityType.ARMOR_STAND.create(h.getLevel());
        try {
            VivaConfig.PLANETS_ENABLED.set(false);
            VivaConfig.PLANETS_LAUNCH.set(false);
            h.assertTrue(RocketCheck.grounded(earth) && RocketCheck.closed(rocket, p), "с Земли — нельзя");
            h.assertTrue(!RocketCheck.grounded(moon), "домой — можно");
            VivaConfig.PLANETS_LAUNCH.set(true);
            h.assertTrue(!RocketCheck.grounded(earth) && !RocketCheck.closed(rocket, p), "оператор снял запрет");
            VivaConfig.PLANETS_LAUNCH.set(false);
            VivaConfig.PLANETS_ENABLED.set(true);
            h.assertTrue(!RocketCheck.grounded(earth), "планеты включены — решает очередь");
        } finally {
            VivaConfig.PLANETS_ENABLED.set(on);
            VivaConfig.PLANETS_LAUNCH.set(launch);
        }
        h.succeed();
    }

    /** Жара: порог Northstar — 300 градусов, на Луне и Марсе предупреждения нет; одна часть без защиты — уже предупреждаем. */
    @GameTest(template = "empty", batch = "planets")
    public static void heatWarning(GameTestHelper h) {
        h.assertTrue(!RocketCheck.scorching(-183) && !RocketCheck.scorching(-100) && !RocketCheck.scorching(Float.NaN), "Луна, Марс, нет данных — тихо");
        h.assertTrue(RocketCheck.scorching(434) && RocketCheck.scorching(464), "Меркурий днём и Венера");
        // без Northstar метку несёт только незерит из ванили
        var hot = new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.NETHERITE_LEGGINGS);
        var iron = new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.IRON_CHESTPLATE);
        h.assertTrue(!RocketCheck.holdsHeat(List.of(hot, iron)) && !RocketCheck.holdsHeat(List.of(hot, net.minecraft.world.item.ItemStack.EMPTY)), "одна часть не держит");
        if (net.neoforged.fml.ModList.get().isLoaded("northstar")) h.assertTrue(RocketCheck.holdsHeat(List.of(hot, hot, hot, hot)), "все держат");
        h.succeed();
    }

    /** Спуск ракеты: без пилота зовём к пульту, быстрому и низкому — тормозить, автопосадке не мешаем. */
    @GameTest(template = "empty", batch = "planets")
    public static void descentAdvice(GameTestHelper h) {
        h.assertTrue("vivacore.planets.rocket.pilot".equals(RocketCheck.advice(false, false, false, false, 100, 1000)), "за пульт");
        h.assertTrue("vivacore.planets.rocket.brake".equals(RocketCheck.advice(true, false, false, false, 100, 600)), "тормози");
        h.assertTrue("vivacore.planets.rocket.brake".equals(RocketCheck.advice(true, false, false, false, 100, 1050)), "за пять секунд до предела");
        h.assertTrue("vivacore.planets.rocket.brake".equals(RocketCheck.advice(true, false, false, false, 100, Double.NaN)), "земли не видно — тоже тормози");
        h.assertTrue(RocketCheck.advice(true, false, false, true, 100, 600) == null, "уже тормозит");
        h.assertTrue(RocketCheck.advice(true, false, false, false, 100, 1150) == null && RocketCheck.advice(true, false, false, false, 10, 50) == null, "рано или медленно");
        h.assertTrue(RocketCheck.advice(false, false, true, false, 100, 100) == null, "автопосадка сама");
        // пилот не затормозил: ракета сама, пока тормозного пути хватает; с торможением 0,025 за тик садится мягко
        h.assertTrue(!RocketCheck.late(5, 900, 0.5f) && RocketCheck.late(5, 700, 0.5f), "на полной скорости — с 760");
        h.assertTrue(!RocketCheck.late(0.3f, 5, 0.5f) && !RocketCheck.late(5, Double.NaN, 0.5f) && !RocketCheck.late(5, Double.POSITIVE_INFINITY, 0.5f), "медленно или земли не видно");
        float v = 5;
        for (double y = 1500; y > 0; y -= v) v = RocketCheck.late(v, y, 0.5f) ? v - 0.018f : Math.min(5, v + 0.01f);
        h.assertTrue(v < 0.5f, "без пилота и со слабыми двигателями: " + v);
        h.assertTrue("vivacore.planets.rocket.brake".equals(RocketCheck.advice(false, true, false, false, 4, 600)), "вернули за пульт — держи пробел");
        h.succeed();
    }

    /** Пилота после перехода возвращают за пульт: сервер признаёт его с первым нажатием, чужого и отпустившего пульт — нет. */
    @GameTest(template = "empty", batch = "planets")
    public static void pilotReturns(GameTestHelper h) {
        var type = com.simibubi.create.AllEntityTypes.ORIENTED_CONTRAPTION.get();
        var from = type.create(h.getLevel());
        var to = type.create(h.getLevel());
        to.setUUID(from.getUUID());
        ServerPlayer p = TestPlayers.player(h), other = TestPlayers.player(h);
        BlockPos controls = new BlockPos(1, 2, 3);
        try {
            h.assertTrue(RocketPilot.leaving(from) == null, "за пультом никого");
            from.setControllingPlayer(p.getUUID());
            RocketPilot.control(from, controls, List.of(4), p);
            Object left = RocketPilot.leaving(from);
            RocketPilot.stop(from); // пассажиров высаживают посреди перехода
            RocketPilot.arrived(to, left);
            h.assertTrue(left != null && RocketPilot.waiting(to) && to.getControllingPlayer().isEmpty(), "прилетели: ждём нажатия, ракета ещё без пилота");
            RocketPilot.control(to, controls, List.of(4), other);
            h.assertTrue(to.getControllingPlayer().isEmpty(), "чужое нажатие не в счёт");
            RocketPilot.control(to, controls, List.of(), p);
            RocketPilot.control(to, controls, List.of(0), p);
            h.assertTrue(to.getControllingPlayer().isEmpty() && RocketPilot.waiting(to), "клиент загрузился, пробела не было: скорость безопасная");
            RocketPilot.control(to, controls, List.of(4), p);
            h.assertTrue(to.getControllingPlayer().filter(p.getUUID()::equals).isPresent() && !RocketPilot.waiting(to), "первое нажатие — снова пилот");
            RocketPilot.stop(to);
            h.assertTrue(RocketPilot.leaving(to) == null, "отпустил пульт — не вернём");
        } finally {
            RocketPilot.SEATS.remove(from.getUUID());
        }
        h.succeed();
    }

    /** Скафандр: износ делится на число из настроек, дробь — случаем; Жива предупреждает при одной пятой. Тормоз держится секунду после нажатия. */
    @GameTest(template = "empty", batch = "planets")
    public static void suitWearAndBrake(GameTestHelper h) {
        h.assertTrue(SuitWear.share(10, 4, 0.6) == 2 && SuitWear.share(10, 4, 0.4) == 3, "удар рубаки: 2,5 в среднем");
        h.assertTrue(SuitWear.share(1, 4, 0.2) == 1 && SuitWear.share(1, 4, 0.3) == 0 && SuitWear.share(7, 1, 0) == 7, "мелкий удар и делитель 1");
        var iron = new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.IRON_CHESTPLATE);
        h.assertTrue(SuitWear.wear(iron, 10) == 10, "чужая броня — как была");
        h.assertTrue(SuitWear.worn(176, 220) && !SuitWear.worn(175, 220) && !SuitWear.worn(0, 0), "пятая часть");
        long until = RocketCheck.brake(List.of(4), 100, 0);
        h.assertTrue(until == 120 && RocketCheck.brake(List.of(), 110, until) == 120 && RocketCheck.brake(List.of(1), 130, until) == 120, "пробел держит ещё 20 тиков");
        h.succeed();
    }

    /** Покой после посадки: удар рукой и снаряд — драка, имплант (indirectMagic) — нет. */
    @GameTest(template = "empty", batch = "planets")
    public static void implantIsNotFight(GameTestHelper h) {
        ServerPlayer p = TestPlayers.player(h);
        var sources = h.getLevel().damageSources();
        var arrow = EntityType.ARROW.create(h.getLevel());
        h.assertTrue(Planets.ownHand(sources.playerAttack(p), p) && Planets.ownHand(sources.arrow(arrow, p), p), "сам");
        h.assertTrue(!Planets.ownHand(sources.indirectMagic(p, p), p), "имплант");
        h.succeed();
    }

    /** Ракета для тестов: Northstar в них нет. */
    private static final class TestRocket extends com.simibubi.create.content.contraptions.OrientedContraptionEntity implements RocketRiders.Craft {
        final Map<UUID, net.minecraft.world.phys.Vec3> seats = new HashMap<>();
        boolean flying = true;

        TestRocket(ServerLevel level, net.minecraft.world.phys.Vec3 at) {
            super(com.simibubi.create.AllEntityTypes.ORIENTED_CONTRAPTION.get(), level);
            var c = new com.simibubi.create.content.contraptions.bearing.BearingContraption();
            c.bounds = new net.minecraft.world.phys.AABB(BlockPos.ZERO);
            setContraption(c);
            setPos(at);
        }

        @Override
        public void tick() {}

        @Override
        public net.minecraft.world.phys.Vec3 getPassengerPosition(Entity e, float partial) {
            return position().add(seats.getOrDefault(e.getUUID(), net.minecraft.world.phys.Vec3.ZERO));
        }

        @Override
        public Map<UUID, net.minecraft.world.phys.Vec3> vivacore$seats() {
            return seats;
        }

        @Override
        public boolean vivacore$flying() {
            return flying;
        }
    }

    /** Вышел из игры в полёте: пустая ракета ждёт, с другими летит; вернулся — на своё место и за пульт; ракеты нет — на землю. */
    @GameTest(template = "empty", batch = "planets", timeoutTicks = 200)
    public static void riderComesBackToRocket(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        ServerPlayer pilot = TestPlayers.player(h), other = TestPlayers.player(h);
        BlockPos controls = new BlockPos(1, 2, 3), floor = h.absolutePos(new BlockPos(0, 60, 0));
        var seat = new net.minecraft.world.phys.Vec3(1, 2, 0);
        TestRocket rocket = new TestRocket(level, h.absoluteVec(new net.minecraft.world.phys.Vec3(0.5, 90, 0.5)));
        level.addFreshEntity(rocket);
        TestPlayers.listed(pilot, true);
        TestPlayers.listed(other, true);
        PlanetData d = PlanetData.get(level.getServer());
        // сущность в мире видна не сразу
        h.runAfterDelay(5, () -> {
            try {
                rocket.seats.put(pilot.getUUID(), seat);
                pilot.startRiding(rocket, true);
                rocket.setControllingPlayer(pilot.getUUID());
                RocketPilot.control(rocket, controls, List.of(4), pilot);
                h.assertTrue(!RocketRiders.hold(rocket), "игрок внутри: летит");
                // выход: запись у игрока, пульт свободен, ракета ждёт
                RocketRiders.left(pilot);
                TestPlayers.listed(pilot, false);
                h.assertTrue(RocketRiders.hold(rocket), "вышел, но остался в пассажирах: стоит");
                pilot.stopRiding();
                rocket.seats.clear();
                h.assertTrue(pilot.getPersistentData().contains(RocketRiders.TAG) && rocket.getControllingPlayer().isEmpty(), "место записано, пульт свободен");
                h.assertTrue(RocketRiders.hold(rocket), "никого: стоит");
                other.startRiding(rocket, true);
                h.assertTrue(!RocketRiders.hold(rocket), "остался другой: летит");
                rocket.setControllingPlayer(other.getUUID());
                RocketPilot.release(rocket);
                h.assertTrue(rocket.getControllingPlayer().isPresent(), "пилот внутри: пульт его");
                rocket.setControllingPlayer(pilot.getUUID());
                RocketPilot.release(rocket);
                h.assertTrue(rocket.getControllingPlayer().isEmpty(), "пилота в ракете нет: пульт свободен, скорость безопасная");
                other.stopRiding();
                // возвращение
                pilot.setPos(h.absoluteVec(new net.minecraft.world.phys.Vec3(0.5, 70, 0.5)));
                TestPlayers.listed(pilot, true);
                RocketRiders.RETURNING.put(pilot.getUUID(), 0);
                h.assertTrue(RocketRiders.hold(rocket), "вошёл, но ещё не в ракете: ждёт");
                h.assertTrue(RocketRiders.back(pilot, 0), "ракета есть: сразу");
                RocketRiders.RETURNING.remove(pilot.getUUID());
                h.assertTrue(pilot.getVehicle() == rocket && seat.equals(rocket.seats.get(pilot.getUUID())), "на своём месте");
                h.assertTrue(RocketPilot.waiting(rocket) && controls.equals(RocketPilot.controls(rocket, pilot)), "снова за пультом");
                h.assertTrue(!pilot.getPersistentData().contains(RocketRiders.TAG) && d.rockets.get(rocket.getUUID()) == null && !RocketRiders.hold(rocket), "запись снята, летим");
                // сел без него: встаёт у ракеты, а не в неё
                RocketRiders.left(pilot);
                pilot.stopRiding();
                rocket.flying = false;
                h.assertTrue(RocketRiders.back(pilot, 0) && pilot.getVehicle() == null && pilot.position().distanceTo(rocket.position().add(seat)) < 0.1, "ракета села: рядом с ней");
                // ракеты нет: сперва ждём, потом земля
                rocket.flying = true;
                pilot.startRiding(rocket, true);
                RocketRiders.left(pilot);
                pilot.stopRiding();
                CompoundTag lost = pilot.getPersistentData().getCompound(RocketRiders.TAG);
                lost.putUUID("rocket", UUID.randomUUID());
                level.setBlockAndUpdate(floor, Blocks.STONE.defaultBlockState());
                pilot.fallDistance = 500;
                h.assertTrue(!RocketRiders.back(pilot, 0) && pilot.fallDistance == 0, "ещё ищем, не падает");
                h.assertTrue(RocketRiders.back(pilot, 200) && pilot.blockPosition().equals(floor.above()), "на земле: " + pilot.blockPosition() + ", ждали " + floor.above());
                h.assertTrue(!pilot.getPersistentData().contains(RocketRiders.TAG), "больше не возвращаем");
                // память о ракете с другими переживает перезапуск
                CompoundTag t = new CompoundTag();
                t.putBoolean("landed", true);
                d.rockets.put(rocket.getUUID(), t);
                PlanetData again = PlanetData.load(d.save(new CompoundTag(), level.registryAccess()), level.registryAccess());
                h.assertTrue(t.equals(again.rockets.get(rocket.getUUID())), "записано");
            } finally {
                TestPlayers.listed(pilot, false);
                TestPlayers.listed(other, false);
                RocketRiders.RETURNING.remove(pilot.getUUID());
                RocketPilot.SEATS.remove(rocket.getUUID());
                d.rockets.remove(rocket.getUUID());
                rocket.discard();
                level.removeBlock(floor, false);
            }
            h.succeed();
        });
    }

    /** Очаг встаёт, выжигается с очками; станция ждёт воздуха подряд, потом рядом с ней тихо. */
    @GameTest(template = "empty", batch = "planets", timeoutTicks = 600)
    public static void hearthBurnsAndStationBreathes(GameTestHelper h) {
        // растущее встаёт и в соседних чанках: пока их существа не загружены, getEntity их не находит (так тест изредка и падал)
        inTheSky(h, (level, up) -> {
            try {
                planet(h, (planet, s) -> {
                    ServerPlayer p = TestPlayers.player(h);
                    p.setPos(up.getCenter());
                    Hearth hearth = new Hearth(ChunkPos.asLong(up), false, up);
                    s.hearths.add(hearth);
                    h.assertTrue(Hearths.plant(level, planet, s, hearth) && hearth.phase == Phase.ALIVE, "очаг встал: " + hearth.phase);
                    h.assertTrue(hearth.alive.size() >= 2 && hearth.alive.size() <= 4, "курган и растущее: " + hearth.alive.size());
                    for (UUID u : List.copyOf(hearth.alive)) {
                        h.assertTrue(hearth.phase == Phase.ALIVE, "ещё жив");
                        LivingEntity e = (LivingEntity) level.getEntity(u);
                        Planets.died(level, planet, e, level.damageSources().playerAttack(p), List.of(p));
                    }
                    h.assertTrue(hearth.phase == Phase.DONE && s.points == VivaConfig.planetsHearthPoints(), "выжжен: " + s.points);
                    Hearth station = new Hearth(5, true, up);
                    station.phase = Phase.BURNT;
                    s.hearths.add(station);
                    h.assertTrue(!Hearths.quiet(s, up), "воздуха ещё нет");
                    for (int i = 1; i < VivaConfig.planetsAirSeconds(); i++) Hearths.air(level, planet, s, station, List.of(p));
                    h.assertTrue(station.phase == Phase.BURNT, "секунды не хватает");
                    Hearths.air(level, planet, s, station, List.of(p));
                    h.assertTrue(station.phase == Phase.DONE && s.stations == 1 && Hearths.quiet(s, up.offset(20, 0, 0)) && !Hearths.quiet(s, up.offset(40, 0, 0)), "станция живая");
                    h.assertTrue(s.points == VivaConfig.planetsHearthPoints() + VivaConfig.planetsAirPoints(), "очки " + s.points);
                });
            } finally {
                for (Entity e : level.getEntities((Entity) null, new net.minecraft.world.phys.AABB(up).inflate(20))) if (!(e instanceof ServerPlayer)) e.discard();
            }
        });
    }

    /** «Дома» Жива говорит, когда игрок вышел из ракеты и стоит на земле, а не пока та падает. */
    @GameTest(template = "empty", batch = "planets")
    public static void homeWordsWaitForGround(GameTestHelper h) {
        var before = Planets.all();
        ServerPlayer p = TestPlayers.player(h);
        try {
            Planets.setAll(List.of(other("test_a", "minecraft:the_nether", "")));
            var said = java.util.Set.of("test_a.arrive");
            p.setOnGround(false);
            h.assertTrue(Planets.zhivaLine(p, said) == null, "ещё летит");
            p.setOnGround(true);
            h.assertTrue("test_a.home".equals(Planets.zhivaLine(p, said)), "встал на землю");
        } finally {
            Planets.setAll(before);
            PlanetData.get(p.server).forget("test_a");
        }
        h.succeed();
    }

    /** Дорога к планете закрыта, пока не очищена предыдущая; домой и к чужим измерениям — всегда открыта. */
    @GameTest(template = "empty", batch = "planets")
    public static void planetsOpenInOrder(GameTestHelper h) {
        MinecraftServer server = h.getLevel().getServer();
        var before = Planets.all();
        var one = net.minecraft.world.level.Level.NETHER;
        var two = net.minecraft.world.level.Level.END;
        var mars = net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.DIMENSION, net.minecraft.resources.ResourceLocation.parse("northstar:mars"));
        try {
            Planet a = other("test_a", "minecraft:the_nether", ""), b = other("test_b", "minecraft:the_end", "");
            Planets.setAll(List.of(a, b));
            h.assertTrue(Planets.level(server, a) != null && Planets.level(server, b) != null, "измерения есть");
            h.assertTrue(Planets.barrier(server, one) == null && Planets.barrier(server, two) == a && Planets.barrier(server, mars) == a, "первая больна: дальше неё нельзя");
            h.assertTrue(Planets.barrier(server, net.minecraft.world.level.Level.OVERWORLD) == null, "домой можно всегда");
            var paradise = net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.DIMENSION, net.minecraft.resources.ResourceLocation.parse("aether:the_aether"));
            h.assertTrue(Planets.barrier(server, paradise) == null, "не космос — не наше дело");
            Planets.score(server, a, 1000, List.of());
            h.assertTrue(Planets.barrier(server, two) == null && Planets.barrier(server, mars) == b, "первая чистая: открылась вторая");
            Planets.score(server, b, 1000, List.of());
            h.assertTrue(Planets.barrier(server, mars) == null, "все известные чистые");
        } finally {
            Planets.setAll(before);
            PlanetData.get(server).forget("test_a");
            PlanetData.get(server).forget("test_b");
        }
        h.succeed();
    }

    /** Открыта только Луна: к остальным и на орбиты нельзя, домой можно; карта закрытую планету не называет и не зовёт. */
    @GameTest(template = "empty", batch = "planets")
    public static void onlyListedPlanetsAreOpen(GameTestHelper h) {
        java.util.function.Function<String, net.minecraft.resources.ResourceKey<net.minecraft.world.level.Level>> dim = d ->
                net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.DIMENSION, net.minecraft.resources.ResourceLocation.parse(d));
        var before = List.copyOf(dev.rezus.vivacore.VivaConfig.PLANETS_OPEN.get());
        try {
            h.assertTrue(dev.rezus.vivacore.VivaConfig.PLANETS_OPEN.getDefault().equals(List.of("northstar:moon")), "по умолчанию — Луна");
            dev.rezus.vivacore.VivaConfig.PLANETS_OPEN.set(List.of("northstar:moon"));
            h.assertTrue(Planets.reachable(dim.apply("northstar:moon")) && Planets.reachable(dim.apply("minecraft:overworld")) && Planets.reachable(dim.apply("aether:the_aether")), "Луна, дом и не космос");
            for (String d : List.of("mars", "mercury", "venus", "earth_orbit")) h.assertTrue(!Planets.reachable(dim.apply("northstar:" + d)), "закрыто: " + d);
            dev.rezus.vivacore.VivaConfig.PLANETS_OPEN.set(List.of("northstar:moon", "northstar:mars"));
            h.assertTrue(Planets.reachable(dim.apply("northstar:mars")) && !Planets.reachable(dim.apply("northstar:venus")), "Марс открыли");
            // стадия держит измерение: игрока не пустят, значит, и ракету
            MinecraftServer server = h.getLevel().getServer();
            int stage = ServerStage.get(server);
            try {
                ServerStage.set(server, 4);
                h.assertTrue(RocketCheck.early(server, dim.apply("northstar:moon")) && !RocketCheck.early(server, dim.apply("minecraft:overworld")), "стадия 4: Луна рано, домой можно");
                ServerStage.set(server, 5);
                h.assertTrue(!RocketCheck.early(server, dim.apply("northstar:moon")), "стадия 5: Луна открыта");
            } finally {
                ServerStage.set(server, stage);
            }
        } finally {
            dev.rezus.vivacore.VivaConfig.PLANETS_OPEN.set(before);
        }
        h.succeed();
    }

    private static Planet other(String id, String dimension, String more) {
        return Planet.parse(id, JsonParser.parseString("{\"dimension\": \"" + dimension + "\", \"goal\": 1000" + more + "}").getAsJsonObject());
    }

    /** Дело планеты — из данных: без записи воздух с числами конфига, своё — своими; ошибка в записи видна сразу. */
    @GameTest(template = "empty", batch = "planets")
    public static void deedsAreInData(GameTestHelper h) {
        Planet plain = other("test_a", "minecraft:the_nether", "");
        h.assertTrue(Planet.AIR.equals(plain.site()) && plain.deeds().get(Planet.AIR).score() == VivaConfig.planetsAirPoints()
                && plain.deeds().get(Planet.AIR).times() == VivaConfig.planetsAirMax() && plain.deeds().get(Planet.AIR).hold() == VivaConfig.planetsAirSeconds(), "воздух из конфига");
        Planet mars = other("test_a", "minecraft:the_nether", ", \"deeds\": {\"air\": {\"max\": 16}, \"garden\": {\"points\": 100, \"blocks\": [\"minecraft:wheat\", \"no:such\"]}}");
        h.assertTrue(mars.deeds().get(Planet.AIR).times() == 16 && mars.deeds().get(Planet.AIR).score() == VivaConfig.planetsAirPoints(), "своё только число раз");
        h.assertTrue(mars.deeds().get(Planet.GARDEN).need() == 16 && mars.deeds().get(Planet.GARDEN).blocks().equals(java.util.Set.of(Blocks.WHEAT)), "чего нет в сборке — мимо");
        h.assertTrue(other("test_a", "minecraft:the_nether", ", \"deeds\": {}").site() == null, "дел нет");
        for (String bad : List.of("{\"sing\": {}}", "{\"air\": {}, \"beacon\": {}}")) {
            try {
                other("test_a", "minecraft:the_nether", ", \"deeds\": " + bad);
            } catch (IllegalArgumentException e) {
                continue;
            }
            h.fail("прочиталось: " + bad);
        }
        h.succeed();
    }

    /** Маяк: стоит и рядом люди — отсчёт идёт и приходят волны; сломали — сначала; удержали — очки и тишина вокруг. */
    @GameTest(template = "empty", batch = "planets", timeoutTicks = 600)
    public static void beaconHolds(GameTestHelper h) {
        inTheSky(h, (level, up) -> {
            planet(h, (old, s) -> {
                Planet planet = other("moon", "minecraft:overworld", ", \"mobs\": {\"1\": [\"minecraft:zombie\"]}, \"deeds\": {\"beacon\": {\"points\": 150, \"seconds\": 5, \"wave\": 2, \"every\": 2, \"blocks\": [\"minecraft:gold_block\"]}}");
                ServerPlayer p = TestPlayers.player(h);
                p.setPos(up.getCenter());
                Hearth wreck = new Hearth(5, true, up);
                wreck.phase = Phase.BURNT;
                s.hearths.add(wreck);
                Hearths.beacon(level, planet, s, wreck, List.of(p));
                h.assertTrue(wreck.air == 0, "маяка нет");
                level.setBlock(up.offset(3, 0, 3), Blocks.GOLD_BLOCK.defaultBlockState(), 2);
                for (int i = 0; i < 4; i++) Hearths.beacon(level, planet, s, wreck, List.of(p));
                h.assertTrue(wreck.air == 4 && wreck.phase == Phase.BURNT, "считает: " + wreck.air);
                level.setBlock(up.offset(3, 0, 3), Blocks.AIR.defaultBlockState(), 2);
                Hearths.beacon(level, planet, s, wreck, List.of(p));
                h.assertTrue(wreck.air == 0, "сломали — сначала");
                level.setBlock(up.offset(3, 0, 3), Blocks.GOLD_BLOCK.defaultBlockState(), 2);
                for (int i = 0; i < 3; i++) Hearths.beacon(level, planet, s, wreck, List.of(p));
                p.setPos(up.getCenter().add(40, 0, 0));
                Hearths.beacon(level, planet, s, wreck, List.of(p));
                h.assertTrue(wreck.air == 0, "отошли — сначала");
                p.setPos(up.getCenter());
                for (int i = 0; i < 5; i++) Hearths.beacon(level, planet, s, wreck, List.of(p));
                h.assertTrue(wreck.phase == Phase.DONE && s.stations == 1 && s.points == 150 && Hearths.quiet(s, up), "удержали: " + s.points);
            });
        });
    }

    /** Теплица: считаются только выросшие растения из списка и только один раз на станцию. */
    @GameTest(template = "empty", batch = "planets", timeoutTicks = 600)
    public static void gardenGrows(GameTestHelper h) {
        inTheSky(h, (level, up) -> {
            planet(h, (old, s) -> {
                Planet planet = other("moon", "minecraft:overworld", ", \"deeds\": {\"air\": {}, \"garden\": {\"points\": 100, \"max\": 10, \"need\": 4, \"blocks\": [\"minecraft:wheat\", \"minecraft:poppy\"]}}");
                ServerPlayer p = TestPlayers.player(h);
                Hearth station = new Hearth(5, true, up);
                station.phase = Phase.DONE;
                s.hearths.add(station);
                BlockState young = Blocks.WHEAT.defaultBlockState(), ripe = young.setValue(net.minecraft.world.level.block.CropBlock.AGE, 7);
                // 18 = без проверки соседей: на голом камне растения осыпались бы друг от друга
                for (int i = 0; i < 4; i++) level.setBlock(up.offset(i, 0, 0), i < 2 ? ripe : young, 18);
                level.setBlock(up.offset(0, 0, 2), Blocks.POPPY.defaultBlockState(), 18);
                level.setBlock(up.offset(1, 0, 2), Blocks.DANDELION.defaultBlockState(), 18);
                Hearths.grown(level, planet, s, station, List.of(p));
                h.assertTrue(!station.garden && s.points == 0, "выросло только три");
                level.setBlock(up.offset(2, 0, 0), ripe, 18);
                Hearths.grown(level, planet, s, station, List.of(p));
                h.assertTrue(station.garden && s.gardens == 1 && s.points == 100, "теплица: " + s.points);
            });
        });
    }

    /** Каменная площадка высоко над местом теста: соседние тесты не задеты; ждём, пока чанки вокруг оживут. */
    private static void inTheSky(GameTestHelper h, BiConsumer<ServerLevel, BlockPos> body) {
        ServerLevel level = h.getLevel();
        ChunkPos c = new ChunkPos(h.absolutePos(BlockPos.ZERO));
        BlockPos up = c.getMiddleBlockPosition(h.absolutePos(new BlockPos(2, 1, 2)).getY()).above(40);
        // билет у каждого теста свой: общий setChunkForced снял бы сосед, закончивший раньше
        var ticket = net.minecraft.server.level.TicketType.create("vivacore_test_sky", java.util.Comparator.comparingLong(ChunkPos::toLong));
        level.getChunkSource().addRegionTicket(ticket, c, 3, c);
        h.startSequence().thenWaitUntil(() -> ChunkPos.rangeClosed(c, 1).forEach(q ->
                h.assertTrue(level.isPositionEntityTicking(q.getWorldPosition()), "чанк ещё не готов: " + q))).thenExecute(() -> {
            Map<BlockPos, BlockState> was = new HashMap<>();
            for (BlockPos p : BlockPos.betweenClosed(up.offset(-14, -1, -14), up.offset(14, 1, 14))) {
                was.put(p.immutable(), level.getBlockState(p));
                level.setBlock(p, (p.getY() < up.getY() ? Blocks.STONE : Blocks.AIR).defaultBlockState(), 2);
            }
            try {
                body.accept(level, up);
            } finally {
                for (Entity e : level.getEntities((Entity) null, new net.minecraft.world.phys.AABB(up).inflate(45))) if (e.getTags().contains(PlanetMobs.TAG)) e.discard();
                was.forEach((p, b) -> level.setBlock(p, b, 2));
                level.getChunkSource().removeRegionTicket(ticket, c, 3, c);
            }
        });
    }

    /** Погибло без игроков — очаг не засчитан и встанет снова. */
    @GameTest(template = "empty", batch = "planets")
    public static void hearthNeedsPlayers(GameTestHelper h) {
        planet(h, (planet, s) -> {
            Entity e = EntityType.SLIME.create(h.getLevel());
            e.addTag(Hearths.TAG);
            Hearth hearth = new Hearth(1, true, BlockPos.ZERO);
            hearth.phase = Phase.ALIVE;
            hearth.alive.add(e.getUUID());
            s.hearths.add(hearth);
            Planets.died(h.getLevel(), planet, e, h.getLevel().damageSources().freeze(), List.of(TestPlayers.player(h)));
            h.assertTrue(hearth.phase == Phase.SEEN && s.points == 0, "замёрз сам: " + hearth.phase);
        });
    }

    /** Бедствие снова видит игрока, а застрявшее выходит к нему заново с тем же здоровьем; на чистой планете наших не остаётся. */
    @GameTest(template = "empty", batch = "planets")
    public static void calamityComesBack(GameTestHelper h) {
        planet(h, (planet, s) -> {
            ServerLevel level = h.getLevel();
            ServerPlayer p = TestPlayers.player(h);
            p.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
            List<ServerPlayer> here = List.of(p);
            var m = EntityType.RAVAGER.create(level);
            m.setNoAi(true);
            m.addTag(PlanetMobs.TAG);
            m.moveTo(p.getX(), p.getY() + 70, p.getZ(), 0, 0);
            level.addFreshEntity(m);
            m.setHealth(33);
            h.assertTrue(PlanetMobs.chase(level, s, m, 5, here, 3, 8) == 6 && m.getTarget() == p, "далеко: секунда в счёт, цель есть");
            int lost = 59;
            for (int i = 0; i < 40 && lost > 0; i++) lost = PlanetMobs.chase(level, s, m, lost, here, 3, 8);
            h.assertTrue(lost == 0 && m.distanceTo(p) < 12 && m.getHealth() == 33, "вышло заново: " + lost + ", до игрока " + m.distanceTo(p) + ", здоровье " + m.getHealth());
            h.assertTrue(PlanetMobs.chase(level, s, m, 40, here, 3, 8) == 0, "рядом: счёт с начала");
            // рядом, но под камнем: драки нет — счёт идёт, ранил — с начала
            var above = m.position();
            m.setPos(above.x, level.getMinBuildHeight() + 1, above.z);
            m.tickCount = 1000;
            h.assertTrue(PlanetMobs.chase(level, s, m, 40, here, 3, 8) == 41, "застряло в породе рядом");
            m.setLastHurtMob(p);
            h.assertTrue(PlanetMobs.chase(level, s, m, 40, here, 3, 8) == 0, "дерётся — не отстало");
            m.setPos(above);
            Entity named = EntityType.HUSK.create(level);
            named.addTag(PlanetMobs.TAG);
            named.setCustomName(net.minecraft.network.chat.Component.literal("свой"));
            named.setPos(p.position());
            level.addFreshEntity(named);
            Entity pet = EntityType.HUSK.create(level);
            pet.setCustomName(net.minecraft.network.chat.Component.literal("свой"));
            pet.setPos(p.position());
            level.addFreshEntity(pet);
            Planets.score(level.getServer(), planet, 1000, here);
            h.assertTrue(m.isRemoved() && named.isRemoved() && !pet.isRemoved(), "чистая: наши ушли и с именем, чужой именной остался");
            pet.discard();
        });
    }

    /** Чем чище планета, тем крупнее заражённые. */
    @GameTest(template = "empty", batch = "planets")
    public static void mobsGrowBigger(GameTestHelper h) {
        planet(h, (planet, s) -> {
            RandomSource random = RandomSource.create(7);
            int[] big = new int[3];
            double[] at = {100, 60, 30};
            for (int i = 0; i < 3; i++) for (int n = 0; n < 400; n++) if ("minecraft:husk".equals(PlanetMobs.pick(planet, at[i], random))) big[i]++;
            h.assertTrue(big[0] == 0 && big[1] > 140 && big[1] < 260 && big[2] == 400, "крупных " + big[0] + ", " + big[1] + ", " + big[2]);
        });
    }

    /** Состояние переживает перезапуск. */
    @GameTest(template = "empty", batch = "planets")
    public static void planetSurvivesRestart(GameTestHelper h) {
        UUID who = UUID.randomUUID();
        PlanetData d = new PlanetData();
        d.signal = true;
        State s = d.state("moon");
        s.points = 1234.5;
        s.passed.add(75);
        s.calamities.add(75);
        s.earned.add(who);
        s.owed.put(who, new java.util.ArrayList<>(List.of(75, 50)));
        s.stations = 2;
        s.gardens = 3;
        Hearth hearth = new Hearth(77, true, new BlockPos(1, -20, 3));
        hearth.phase = Phase.BURNT;
        hearth.alive.add(who);
        s.hearths.add(hearth);
        var registries = h.getLevel().registryAccess();
        PlanetData back = PlanetData.load(d.save(new CompoundTag(), registries), registries);
        State b = back.state("moon");
        Hearth bh = b.hearth(77, true);
        h.assertTrue(back.signal && b.points == 1234.5 && b.passed.contains(75) && b.calamities.contains(75) && b.earned.contains(who) && b.stations == 2 && b.gardens == 3, "числа");
        h.assertTrue(b.owed.get(who).equals(List.of(75, 50)) && bh != null && bh.phase == Phase.BURNT && bh.pos.getY() == -20 && bh.alive.contains(who), "долги и очаг");
        h.succeed();
    }

    /** Карта: до последней стадии пустая, потом — проценты и «ты здесь»; вернуться с Земли командой нельзя. */
    @GameTest(template = "empty", batch = "planets")
    public static void mapAndReturn(GameTestHelper h) {
        planet(h, (planet, s) -> {
            MinecraftServer server = h.getLevel().getServer();
            ServerPlayer p = TestPlayers.player(h);
            ServerStage.set(server, 4);
            h.assertTrue(keys(Planets.map(server, p)).equals(List.of("vivacore.planets.map.locked")), "до стадии 5: " + keys(Planets.map(server, p)));
            ServerStage.set(server, 5);
            Planets.score(server, planet, 100, List.of());
            List<Component> map = Planets.map(server, p);
            h.assertTrue(keys(map).contains("vivacore.planets.map.row.grows"), "строка планеты: " + keys(map));
            Component row = map.get(2);
            h.assertTrue(row.getContents() instanceof TranslatableContents t && Integer.valueOf(90).equals(t.getArgs()[1]), "90 %");
            h.assertTrue(row.getSiblings().size() == 2, "«ты здесь»");
            h.assertTrue(!PlanetReturn.ask(p), "с Земли возвращаться некуда");
            h.assertTrue(Hearths.side(0, -5).equals("n") && Hearths.side(5, -5).equals("ne") && Hearths.side(-5, 0).equals("w") && Hearths.side(0, 5).equals("s"), "стороны света");
        });
    }

    /** Поиск пола в постройке не выходит за её короб: у перегородки в один блок — ничего, а не полпланеты. */
    /** Уничтожитель: чужое рядом — отказ, отсчёт переживает перезапуск, удар один, постройка цела, больше предела не снять. */
    @GameTest(template = "empty", batch = "planets", timeoutTicks = 600)
    public static void breakerStrikesOnce(GameTestHelper h) {
        inTheSky(h, (level, up) -> planet(h, (planet, s) -> {
            boolean on = VivaConfig.breakerEnabled();
            int clear = VivaConfig.breakerClear();
            VivaConfig.BREAKER_CLEAR.set(10);
            BlockState bomb = PlanetBreaker.BLOCK.get().defaultBlockState();
            java.util.function.Function<BlockPos, String> why = at -> {
                var no = PlanetBreaker.refusal(level, at);
                return no == null ? "" : ((net.minecraft.network.chat.contents.TranslatableContents) no.getContents()).getKey().replace("vivacore.planets.breaker.", "");
            };
            try {
                VivaConfig.BREAKER_ENABLED.set(false);
                level.setBlock(up, bomb, 2);
                h.assertTrue(why.apply(up).equals("off"), "выключен");
                VivaConfig.BREAKER_ENABLED.set(true);
                BlockPos hut = up.offset(4, 0, 0);
                level.setBlock(hut, Blocks.OAK_PLANKS.defaultBlockState(), 2);
                h.assertTrue(why.apply(up).equals("near"), "рядом дом: " + why.apply(up));
                level.setBlock(hut, Blocks.AIR.defaultBlockState(), 2);
                level.setBlock(up.above(5), Blocks.STONE.defaultBlockState(), 2);
                h.assertTrue(why.apply(up).equals("sky"), "под крышей: " + why.apply(up));
                level.setBlock(up.above(5), Blocks.AIR.defaultBlockState(), 2);
                h.assertTrue(why.apply(up).isEmpty(), "можно: " + why.apply(up));

                PlanetBreaker.start(level, planet, up, UUID.randomUUID());
                h.assertTrue(why.apply(up).equals("busy"), "второй отсчёт");
                for (int i = 0; i < 20; i++) PlanetBreaker.second(level, planet, s);
                PlanetData back = PlanetData.load(PlanetData.get(level.getServer()).save(new CompoundTag(), level.registryAccess()), level.registryAccess());
                h.assertTrue(up.equals(back.state("moon").breaker) && back.state("moon").breakerLeft == 40, "перезапуск: осталось " + back.state("moon").breakerLeft);
                level.setBlock(hut, Blocks.OAK_PLANKS.defaultBlockState(), 2);
                for (int i = 0; i < 100; i++) PlanetBreaker.second(level, planet, s);
                h.assertTrue(s.strikes == 1 && Math.abs(s.points - planet.goal() * 0.15) < 1e-6 && s.breaker == null, "удар один, очков " + s.points);
                h.assertTrue(level.getBlockState(up).isAir() && level.getBlockState(up.offset(2, -1, 2)).isAir() && level.getBlockState(hut).is(Blocks.OAK_PLANKS), "кратер есть, дом цел");
                level.setBlock(hut, Blocks.AIR.defaultBlockState(), 2);

                level.setBlock(up, bomb, 2);
                PlanetBreaker.start(level, planet, up, UUID.randomUUID());
                level.setBlock(up, Blocks.AIR.defaultBlockState(), 2);
                PlanetBreaker.second(level, planet, s);
                h.assertTrue(s.breaker == null && s.strikes == 1, "сломали — удара нет");
                level.setBlock(up, bomb, 2);
                s.strikes = 4;
                h.assertTrue(why.apply(up).equals("limit"), "пятый удар: " + why.apply(up));
            } finally {
                level.setBlock(up, Blocks.AIR.defaultBlockState(), 2);
                VivaConfig.BREAKER_ENABLED.set(on);
                VivaConfig.BREAKER_CLEAR.set(clear);
            }
        }));
    }

    /** Прото-разума пускаем только с меткой Бедствия и только туда, где он записан последним. */
    @GameTest(template = "empty", batch = "planets")
    public static void protoIsOnlyVenusCalamity(GameTestHelper h) {
        Planet venus = Planets.byId("venus"), moon = Planets.byId("moon");
        h.assertTrue("spore:proto".equals(venus.calamities().get(25)), "последнее Бедствие Венеры");
        h.assertTrue(PlanetMobs.last(venus, java.util.Set.of(PlanetMobs.TAG, PlanetMobs.CALAMITY)), "Бедствие Венеры — можно");
        h.assertTrue(!PlanetMobs.last(venus, java.util.Set.of(PlanetMobs.TAG)) && !PlanetMobs.last(venus, java.util.Set.of()), "сам пришёл — нет");
        h.assertTrue(!PlanetMobs.last(moon, java.util.Set.of(PlanetMobs.TAG, PlanetMobs.CALAMITY)), "на Луне его нет");
        h.succeed();
    }

    /** Обломок: в шаблонах есть пол под крышей, начало записано в генерацию, очаг встаёт внутри, а не снаружи. */
    @GameTest(template = "empty", batch = "planets")
    public static void wrecksHaveRooms(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        var structure = level.registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.STRUCTURE).get(ResourceLocation.parse("vivacore:ship_wreck"));
        h.assertTrue(structure != null, "постройка есть");
        for (String id : List.of("mercury", "venus")) h.assertTrue(ResourceLocation.parse("vivacore:ship_wreck").equals(Planets.byId(id).hearthStructure()), id + ": очаги в обломках");
        for (String id : List.of("split", "nose", "pods")) {
            var wreck = level.getStructureManager().get(ResourceLocation.parse("vivacore:wreck/" + id)).orElse(null);
            h.assertTrue(wreck != null && wreck.getSize().getX() > 20, id + ": шаблон есть");
            BlockPos at = h.absolutePos(BlockPos.ZERO).above(120);
            var settings = new net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings();
            var box = wreck.getBoundingBox(settings, at);
            for (int x = box.minX() >> 4; x <= box.maxX() >> 4; x++) for (int z = box.minZ() >> 4; z <= box.maxZ() >> 4; z++) level.getChunk(x, z);
            wreck.placeInWorld(level, at, at, settings, level.random, 2);
            try {
                List<BlockPos> floors = new java.util.ArrayList<>();
                Hearths.floors(level, box, floors);
                long under = floors.stream().filter(p -> !level.canSeeSky(p)).count();
                h.assertTrue(under >= 40, id + ": пола под крышей " + under);
                List<String> loot = new java.util.ArrayList<>();
                for (BlockPos p : BlockPos.betweenClosed(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ())) {
                    if (level.getBlockEntity(p) instanceof net.minecraft.world.level.block.entity.BarrelBlockEntity b) {
                        loot.add(b.getLootTable() == null ? "пусто" : b.getLootTable().location().toString());
                        h.assertTrue(!level.canSeeSky(p.above()) && level.getBlockState(p.above()).isAir(), id + ": бочка под крышей, открыть можно");
                    }
                }
                h.assertTrue(loot.equals(List.of("vivacore:chests/ship_wreck")), id + ": бочка с добычей одна, " + loot);
            } finally {
                for (BlockPos p : BlockPos.betweenClosed(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ())) level.setBlock(p, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 2);
            }
        }
        h.succeed();
    }

    @GameTest(template = "empty", batch = "planets")
    public static void baseFloorsStayInside(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos o = h.absolutePos(new BlockPos(1, 1, 1));
        for (int x = 0; x < 3; x++) for (int z = 0; z < 3; z++) level.setBlockAndUpdate(o.offset(x, 1, z), Blocks.STONE.defaultBlockState());
        List<BlockPos> out = new java.util.ArrayList<>();
        Hearths.floors(level, new net.minecraft.world.level.levelgen.structure.BoundingBox(o.getX(), o.getY(), o.getZ(), o.getX() + 2, o.getY() + 5, o.getZ() + 2), out);
        h.assertTrue(out.equals(List.of(o.offset(1, 2, 1))), "обычный короб: " + out);
        out.clear();
        int chunks = level.getChunkSource().getLoadedChunksCount();
        var thin = new net.minecraft.world.level.levelgen.structure.BoundingBox(o);
        Hearths.floors(level, thin, out);
        Hearths.floors(level, new net.minecraft.world.level.levelgen.structure.BoundingBox(o.getX() + 100000, 0, o.getZ(), o.getX() + 100064, 40, o.getZ() + 64), out);
        h.assertTrue(out.isEmpty() && level.getChunkSource().getLoadedChunksCount() == chunks, "лишнее не грузим: " + out.size());
        h.succeed();
    }

    /** Выключатель: планет нет ни для карты, ни для правил Spore, сигнал молчит. */
    @GameTest(template = "empty", batch = "planets_off")
    public static void planetsSwitchedOff(GameTestHelper h) {
        h.assertTrue(!Planets.all().isEmpty(), "включено — планеты есть");
        dev.rezus.vivacore.VivaConfig.PLANETS_ENABLED.set(false);
        try {
            h.assertTrue(Planets.all().isEmpty() && Planets.of(h.getLevel()) == null && Planets.byId("moon") == null, "выключено — планет нет");
        } finally {
            dev.rezus.vivacore.VivaConfig.PLANETS_ENABLED.set(true);
        }
        h.succeed();
    }

    private static List<String> keys(List<Component> lines) {
        return lines.stream().map(c -> c.getContents() instanceof TranslatableContents t ? t.getKey() : c.getString()).toList();
    }
}
