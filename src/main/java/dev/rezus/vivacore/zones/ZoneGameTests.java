package dev.rezus.vivacore.zones;

import dev.rezus.vivacore.VivaConfig;
import dev.rezus.vivacore.VivaCore;
import dev.rezus.vivacore.army.OrionMachine;
import dev.rezus.vivacore.orion.Orion;
import dev.rezus.vivacore.stage.ServerStage;
import dev.rezus.vivacore.structures.SiteType;
import dev.rezus.vivacore.structures.Structures;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Тест 32: зоны влияния. Доли в контрольных точках (0, 1 000, 5 000, 9 000, 9 600 блоков от ядра), до 4-й стадии —
 * только охрана 30% у ядра; после отмены программы машины в зоне лаборатории не появляются; после «Нексус уничтожен»
 * зона заражения пуста. Тесты, меняющие общее состояние (ядра, стадия, флаги), — в своих пачках и всё сбрасывают.
 */
@GameTestHolder(VivaCore.MOD_ID)
@PrefixGameTestTemplate(false)
public final class ZoneGameTests {
    private ZoneGameTests() {}

    /** Пояса состава по умолчанию (zones.labComposition). */
    private static final java.util.Set<String> NEAR = java.util.Set.of("infantry_heavy", "mech_walker", "sniper", "tank");
    private static final java.util.Set<String> FAR = java.util.Set.of("scout_drone", "infantry_light", "swarm_unit");

    private static boolean near(double a, double b) {
        return Math.abs(a - b) < 1e-9;
    }

    @GameTest(template = "empty", batch = "zones_math")
    public static void sharesAtControlPoints(GameTestHelper h) {
        int full = 4;
        h.assertTrue(near(InfluenceZones.factionShare(0, full), 1.0), "у ядра — 100%");
        // задача 21: круги 29 500, −3,22% на 1000 блоков, ядро 3 000
        h.assertTrue(near(InfluenceZones.factionShare(2999, full), 1.0), "внутри ядра — 100%");
        h.assertTrue(near(InfluenceZones.factionShare(3000, full), 1 - 0.0322 * 3), "3 000 — около 90%");
        h.assertTrue(near(InfluenceZones.factionShare(15500, full), 1 - 0.0322 * 15.5), "15 500 — около 50%");
        h.assertTrue(near(InfluenceZones.factionShare(29500, full), 1 - 0.0322 * 29.5), "29 500 — около 5%");
        h.assertTrue(Math.abs(InfluenceZones.factionShare(29500, full) - 0.05) < 0.001, "у края круга снова около 5%");
        h.assertTrue(near(InfluenceZones.factionShare(29600, full), 0.0), "29 600 — 0");
        h.assertTrue(near(InfluenceZones.skipChance(2500, full), 1.0) && near(InfluenceZones.skipChance(0, full), 1.0), "ближе 3 000 обычных нет");
        h.assertTrue(near(InfluenceZones.skipChance(15500, full), InfluenceZones.factionShare(15500, full)), "обычные пропускаются с долей стороны");
        // до 4-й стадии: только охрана у ядра
        for (int stage = 1; stage <= 3; stage++) {
            h.assertTrue(near(InfluenceZones.factionShare(0, stage), 0.3) && near(InfluenceZones.factionShare(2999, stage), 0.3),
                    "стадия " + stage + ": у ядра охрана 30%");
            h.assertTrue(near(InfluenceZones.skipChance(2500, stage), 1.0), "стадия " + stage + ": у ядра обычных нет");
            h.assertTrue(near(InfluenceZones.factionShare(3000, stage), 0) && near(InfluenceZones.factionShare(15000, stage), 0)
                    && near(InfluenceZones.skipChance(15000, stage), 0), "стадия " + stage + ": большие круги выключены");
        }
        h.succeed();
    }

    @GameTest(template = "empty", batch = "zones_sides")
    public static void nearestCoreAndFlags(GameTestHelper h) {
        MinecraftServer server = h.getLevel().getServer();
        boolean armyWas = VivaConfig.armyEnabled();
        VivaConfig.ARMY_ENABLED.set(true); // army.enabled по умолчанию false — без него зоны лаборатории нет
        Structures.resetForTests(server);
        Orion.reset(server);
        Structures.setPlanned(server, SiteType.LAB, new BlockPos(100000, 0, 0));
        Structures.setPlanned(server, SiteType.NEXUS, new BlockPos(-100000, 0, 0));
        ServerStage.set(server, 4);
        try {
            InfluenceZones.Share lab = InfluenceZones.shareAt(server, 115500.5, 0.5);
            h.assertTrue(lab.side() == InfluenceZones.Side.LAB && Math.abs(lab.faction() - (1 - 0.0322 * 15.5)) < 1e-6,
                    "15 500 от лаборатории — около 50%: " + lab);
            Front.set(server, 40000); // фронт дошёл дальше точки (Н2)
            InfluenceZones.Share inf = InfluenceZones.shareAt(server, -100000.5, 29000.5);
            h.assertTrue(inf.side() == InfluenceZones.Side.INFECTION && Math.abs(inf.faction() - VivaConfig.frontFarShare()) < 1e-3,
                    "29 000 от Нексуса — не меньше farShare: " + inf);
            h.assertTrue(InfluenceZones.shareAt(server, 130000.5, 0.5).side() == InfluenceZones.Side.NONE, "30 000 от ядра — за кругом");
            h.assertTrue(InfluenceZones.shareAt(server, 0.5, 0.5).side() == InfluenceZones.Side.NONE, "между ядрами (спавн) — нейтрально");
            Structures.setPlanned(server, SiteType.NEXUS, new BlockPos(163000, 0, 0));
            InfluenceZones.Share edge = InfluenceZones.shareAt(server, 128000.5, 0.5);
            h.assertTrue(edge.side() == InfluenceZones.Side.LAB, "у края круга лаборатории farShare не действует, машины на месте: " + edge);
            Structures.setPlanned(server, SiteType.NEXUS, new BlockPos(-100000, 0, 0));
            Front.set(server, 20000);
            h.assertTrue(InfluenceZones.shareAt(server, -100000.5, 29000.5).side() == InfluenceZones.Side.NONE, "фронт не дошёл — заражения нет");
            Front.set(server, 40000);
            ServerStage.set(server, 3);
            h.assertTrue(InfluenceZones.shareAt(server, -100000.5, 900.5).side() == InfluenceZones.Side.INFECTION
                    && InfluenceZones.shareAt(server, -100000.5, 1100.5).side() == InfluenceZones.Side.NONE, "стадия 3: заражение только ближе 1 000 от Нексуса");
            h.assertTrue(InfluenceZones.shareAt(server, 115500.5, 0.5).side() == InfluenceZones.Side.NONE, "стадия 3: большой круг выключен");
            InfluenceZones.Share guard = InfluenceZones.shareAt(server, 102500.5, 0.5);
            h.assertTrue(guard.side() == InfluenceZones.Side.LAB && Math.abs(guard.faction() - 0.3) < 1e-6 && guard.skip() == 1.0,
                    "стадия 3: охрана у ядра 30%: " + guard);
            ServerStage.set(server, 4);
            Structures.setNexusDestroyed(server, true);
            h.assertTrue(InfluenceZones.shareAt(server, -100000.5, 29000.5).side() == InfluenceZones.Side.NONE, "Нексус уничтожен — зоны нет");
            Orion.cancel(server, "test");
            h.assertTrue(InfluenceZones.shareAt(server, 115500.5, 0.5).side() == InfluenceZones.Side.NONE, "программа отменена — зоны нет");
        } finally {
            VivaConfig.ARMY_ENABLED.set(armyWas);
            Orion.reset(server);
            ServerStage.set(server, 1);
            Front.set(server, 0);
            Structures.resetForTests(server);
        }
        h.succeed();
    }

    @GameTest(template = "wheels", batch = "zones_lab_spawn", timeoutTicks = 100)
    public static void labZoneSpawnsMachinesUntilCancelled(GameTestHelper h) {
        MinecraftServer server = h.getLevel().getServer();
        boolean armyWas = VivaConfig.armyEnabled();
        VivaConfig.ARMY_ENABLED.set(true); // army.enabled по умолчанию false — без него зоны лаборатории нет
        Structures.resetForTests(server);
        Orion.reset(server);
        BlockPos pos = h.absolutePos(new BlockPos(6, 1, 7));
        Structures.setPlanned(server, SiteType.LAB, pos.offset(300, 0, 0)); // ядро в 300 блоках: доля 100%
        ServerStage.set(server, 4);
        InfluenceZones.recount(server);
        RandomSource r = RandomSource.create(1);
        AABB area = new AABB(pos).inflate(8);
        try {
            InfluenceZones.Outcome o = InfluenceZones.decide(h.getLevel(), pos, r);
            h.assertTrue(o == InfluenceZones.Outcome.REPLACED, "у ядра — машина вместо обычного моба: " + o);
            var made = h.getLevel().getEntitiesOfClass(OrionMachine.class, area);
            h.assertTrue(made.size() == 1 && !made.get(0).machine().infected, "появилась машина ОРИОНа");
            h.assertTrue(NEAR.contains(made.get(0).machine().id), "у ядра — состав ближнего пояса: " + made.get(0).machine().id);
            made.forEach(m -> m.discard());
            Orion.cancel(server, "test");
            for (int i = 0; i < 50; i++) {
                h.assertTrue(InfluenceZones.decide(h.getLevel(), pos, r) == InfluenceZones.Outcome.NORMAL, "после отмены — обычные мобы");
            }
            h.assertTrue(h.getLevel().getEntitiesOfClass(OrionMachine.class, area).isEmpty(), "после отмены машин нет");
            // стадия 1, 5 000 блоков от ядра — круг выключен, обычные мобы не трогаются
            Orion.reset(server);
            ServerStage.set(server, 1);
            Structures.setPlanned(server, SiteType.LAB, pos.offset(5000, 0, 0));
            for (int i = 0; i < 50; i++) {
                h.assertTrue(InfluenceZones.decide(h.getLevel(), pos, r) == InfluenceZones.Outcome.NORMAL, "стадия 1 вдали — обычные");
            }
        } finally {
            VivaConfig.ARMY_ENABLED.set(armyWas);
            h.getLevel().getEntitiesOfClass(OrionMachine.class, area).forEach(m -> m.discard());
            Orion.reset(server);
            ServerStage.set(server, 1);
            Structures.resetForTests(server);
        }
        h.succeed();
    }

    @GameTest(template = "wheels", batch = "zones_infection_spawn", timeoutTicks = 100)
    public static void infectionZoneStopsAfterNexus(GameTestHelper h) {
        MinecraftServer server = h.getLevel().getServer();
        Structures.resetForTests(server);
        BlockPos pos = h.absolutePos(new BlockPos(6, 1, 7));
        Structures.setPlanned(server, SiteType.NEXUS, pos.offset(0, 0, 200));
        ServerStage.set(server, 4);
        InfluenceZones.recount(server);
        RandomSource r = RandomSource.create(2);
        AABB area = new AABB(pos).inflate(8);
        BlockPos spawn = h.getLevel().getSharedSpawnPos();
        h.getLevel().setDefaultSpawnPos(pos.offset(50000, 0, 0), 0); // у спавна доля заражения другая (Н2)
        try {
            h.assertTrue(InfluenceZones.decide(h.getLevel(), pos, r) == InfluenceZones.Outcome.REPLACED, "у Нексуса — моб заражения");
            var made = h.getLevel().getEntitiesOfClass(net.minecraft.world.entity.Mob.class, area,
                    m -> dev.rezus.vivacore.army.Factions.isInfected(m) || dev.rezus.vivacore.army.Factions.isSporeMob(m));
            h.assertTrue(made.size() == 1, "моб Spore, а без неё — заражённая машина: " + made);
            made.forEach(m -> m.discard());
            Structures.setNexusDestroyed(server, true);
            for (int i = 0; i < 50; i++) {
                h.assertTrue(InfluenceZones.decide(h.getLevel(), pos, r) == InfluenceZones.Outcome.NORMAL, "Нексус уничтожен — обычные");
            }
            h.assertTrue(h.getLevel().getEntitiesOfClass(OrionMachine.class, area).isEmpty(), "зона заражения пуста");
        } finally {
            h.getLevel().setDefaultSpawnPos(spawn, 0);
            h.getLevel().getEntitiesOfClass(OrionMachine.class, area).forEach(m -> m.discard());
            ServerStage.set(server, 1);
            Structures.resetForTests(server);
        }
        h.succeed();
    }

    @GameTest(template = "empty", batch = "zones_math")
    public static void labCompositionByDistance(GameTestHelper h) {
        RandomSource r = RandomSource.create(3);
        for (int i = 0; i < 40; i++) {
            var near = LabZone.pick(2000, r);
            var far = LabZone.pick(25000, r);
            h.assertTrue(near != null && NEAR.contains(near.id), "ближе к ядру — тяжёлые: " + near);
            h.assertTrue(far != null && FAR.contains(far.id), "дальше — дроны и пехота: " + far);
        }
        h.succeed();
    }

    /** Задача 21: старые значения зон по умолчанию заменяются новыми, ручная правка Батыра остаётся. */
    @GameTest(template = "empty", batch = "zones_migrate")
    public static void oldZoneConfigMigrated(GameTestHelper h) {
        VivaConfig.ZONES_RADIUS.set(9500.0);
        VivaConfig.ZONES_DROP_PER_1000.set(0.1);
        VivaConfig.ZONES_CORE_RADIUS.set(1234.0); // «Батыр поменял руками»
        VivaConfig.ZONES_LAB_COMPOSITION.set(java.util.List.of("1000=infantry_heavy|mech_walker|sniper|tank",
                "4000=infantry_heavy|infantry_light|sniper", "9500=scout_drone|infantry_light|swarm_unit"));
        try {
            h.assertTrue(VivaConfig.migrateForTests(), "перенос сработал");
            h.assertTrue(near(VivaConfig.zonesRadius(), 29500) && near(VivaConfig.zonesDropPer1000(), 0.0322), "круг и спад — новые");
            h.assertTrue(near(VivaConfig.zonesCoreRadius(), 1234), "ручное значение не тронуто");
            h.assertTrue(VivaConfig.zonesLabComposition().get(2).startsWith("29500="), "состав — новые пояса");
            h.assertFalse(VivaConfig.migrateForTests(), "второй раз — ничего");
        } finally {
            VivaConfig.ZONES_CORE_RADIUS.set(VivaConfig.ZONES_CORE_RADIUS.getDefault());
        }
        h.succeed();
    }
}
