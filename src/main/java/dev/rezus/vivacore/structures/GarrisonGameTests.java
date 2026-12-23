package dev.rezus.vivacore.structures;

import dev.rezus.vivacore.VivaConfig;
import dev.rezus.vivacore.VivaCore;
import dev.rezus.vivacore.army.MachineType;
import dev.rezus.vivacore.army.OrionMachine;
import dev.rezus.vivacore.army.Waves;
import dev.rezus.vivacore.gametest.TestPlayers;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Гарнизон фабрики (Н3): состав, посты, память о потерях, восстановление, дорога. Номера в «09 Тесты» нет. */
@GameTestHolder(VivaCore.MOD_ID)
@PrefixGameTestTemplate(false)
public final class GarrisonGameTests {
    private GarrisonGameTests() {}

    /** Состав из заметки: 4 вертолёта, «Табит», 4 танка, 12 пехоты, страж; танки и часть пехоты — за стенами. */
    @GameTest(template = "empty", batch = "sites_plan")
    public static void garrisonPosts(GameTestHelper h) {
        BoundingBox box = new BoundingBox(0, 60, 0, 63, 83, 63);
        BlockPos guardian = new BlockPos(35, 64, 30);
        List<BlockPos> inner = List.of(new BlockPos(17, 64, 7), new BlockPos(21, 64, 31), new BlockPos(31, 64, 14),
                new BlockPos(31, 64, 52), new BlockPos(42, 64, 31), new BlockPos(46, 64, 7));
        var roster = Garrison.roster(VivaConfig.GARRISON_ROSTER.getDefault());
        var posts = Garrison.layout(roster, box, guardian, inner);
        h.assertTrue(posts.size() == 22 && roster.size() == 22, "мест 22: " + posts.size());
        Set<String> keys = new HashSet<>();
        Set<BlockPos> places = new HashSet<>();
        int[] n = new int[MachineType.values().length];
        for (var p : posts) {
            h.assertTrue(keys.add(p.key()) && places.add(p.at()), "место и точка не повторяются: " + p);
            n[p.type().ordinal()]++;
            boolean inside = p.at().getX() >= 0 && p.at().getX() <= 63 && p.at().getZ() >= 0 && p.at().getZ() <= 63;
            if (p.type() == MachineType.TANK || p.type() == MachineType.HELICOPTER || p.type() == MachineType.SNIPER) h.assertTrue(!inside, "снаружи: " + p);
            if (p.type() == MachineType.INFANTRY_HEAVY) h.assertTrue(inside, "внутри: " + p);
        }
        h.assertTrue(n[MachineType.HELICOPTER.ordinal()] == 4 && n[MachineType.GUNSHIP.ordinal()] == 1 && n[MachineType.TANK.ordinal()] == 4
                && n[MachineType.INFANTRY_LIGHT.ordinal()] == 6 && n[MachineType.INFANTRY_HEAVY.ordinal()] == 4 && n[MachineType.SNIPER.ordinal()] == 2
                && n[MachineType.CORE_GUARDIAN.ordinal()] == 1, "состав по плану");
        h.assertTrue(posts.stream().anyMatch(p -> p.type() == MachineType.CORE_GUARDIAN && p.at().equals(guardian)), "страж — у ядра");
        RandomSource r = RandomSource.create(1);
        h.assertTrue(Garrison.roadGroup(16000, r).isEmpty(), "дальше 15 000 — никого");
        h.assertTrue(Garrison.roadGroup(12000, r).equals(List.of(MachineType.SCOUT_DRONE)), "дальняя дорога — один дрон");
        h.assertTrue(Garrison.roadGroup(3000, r).size() == 4, "ближе 6 000 — патруль");
        h.succeed();
    }

    /** Отступил и вернулся — убитых нет, подбитый ранен; за день возвращается одна машина и не на глазах у игрока. */
    @GameTest(template = "empty", batch = "garrison", timeoutTicks = 1200)
    public static void garrisonRemembersLosses(GameTestHelper h) {
        // посты могут попасть в соседний чанк — он должен тикать; ждём сами чанки, а не время: под нагрузкой 30 тиков не хватало
        BlockPos at = h.absolutePos(new BlockPos(1, 1, 1));
        forceAround(h, at, true);
        h.startSequence().thenWaitUntil(() -> {
            for (int x = -16; x <= 16; x += 16) for (int z = -16; z <= 16; z += 16)
                h.assertTrue(h.getLevel().isPositionEntityTicking(at.offset(x, 0, z)), "чанк ещё не готов: " + x + ", " + z);
        }).thenExecute(() -> losses(h));
    }

    private static void forceAround(GameTestHelper h, BlockPos at, boolean on) {
        for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) h.getLevel().setChunkForced((at.getX() >> 4) + x, (at.getZ() >> 4) + z, on);
    }

    private static void losses(GameTestHelper h) {
        var level = h.getLevel();
        var server = level.getServer();
        BlockPos c = h.absolutePos(new BlockPos(1, 1, 1));
        List<? extends String> roster = VivaConfig.garrisonRoster();
        int seconds = VivaConfig.garrisonReleaseSeconds();
        VivaConfig.GARRISON_ROSTER.set(List.of("infantry_light=2", "infantry_heavy=1", "sniper=1"));
        VivaConfig.GARRISON_RELEASE_SECONDS.set(1);
        int gap = VivaConfig.garrisonInfantryDistance();
        VivaConfig.GARRISON_INFANTRY_DISTANCE.set(1);
        Garrison.reset();
        Garrison.restoreAll(server);
        Garrison.Data d = Garrison.Data.get(server);
        d.day = -1;
        Structures.setPlacedForTests(server, SiteType.LAB, new BoundingBox(c.getX() - 1, c.getY(), c.getZ() - 1, c.getX() + 1, c.getY() + 3, c.getZ() + 1), c);
        try {
            ServerPlayer p = TestPlayers.player(h, new BlockPos(1, 1, 1));
            int before = Waves.countMachines(server);
            Garrison.step(level, List.of(p), 100);
            h.assertTrue(Garrison.live().size() == 4, "игрок рядом — все на постах: " + Garrison.live().keySet());
            h.assertTrue(Waves.countMachines(server) == before, "в лимит армии гарнизон не входит");
            for (OrionMachine m : Garrison.live().values()) {
                h.assertTrue(!m.shouldBeSaved() && !m.removeWhenFarAway(500), "в мир не сохраняется и сам не исчезает");
                m.setNoAi(true);
            }
            OrionMachine hurt = Garrison.live().get("infantry_heavy#0");
            hurt.setHealth(5);
            for (String k : new String[] {"sniper#0", "infantry_light#1"}) Garrison.live().get(k).kill();
            h.assertTrue(d.dead.equals(List.of("sniper#0", "infantry_light#1")), "убитые записаны по порядку: " + d.dead);
            Garrison.step(level, List.of(p), 100);
            h.assertTrue(Garrison.live().size() == 2, "на место убитых никто не встал");
            // отступил
            Garrison.step(level, List.of(), 100);
            Garrison.step(level, List.of(), 100);
            h.assertTrue(Garrison.live().isEmpty() && hurt.isRemoved(), "все ушли — машины убраны");
            // состояние переживает перезапуск
            Garrison.Data copy = Garrison.Data.load(d.save(new net.minecraft.nbt.CompoundTag(), server.registryAccess()), server.registryAccess());
            h.assertTrue(copy.dead.equals(d.dead) && copy.day == 100 && copy.health.get("infantry_heavy#0") == 5f, "записано: " + copy.dead + copy.health);
            // вернулся в тот же день
            Garrison.step(level, List.of(p), 100);
            h.assertTrue(Garrison.live().keySet().equals(Set.of("infantry_light#0", "infantry_heavy#0")), "вернулся — убитых нет: " + Garrison.live().keySet());
            h.assertTrue(Garrison.live().get("infantry_heavy#0").getHealth() == 5, "подбитый ранен");
            // новый день: один вернулся в строй, но не на глазах
            Garrison.step(level, List.of(p), 101);
            h.assertTrue(d.dead.equals(List.of("infantry_light#1")), "за день — одна машина, первая из убитых: " + d.dead);
            h.assertTrue(!Garrison.live().containsKey("sniper#0"), "рядом с игроком не появляется");
            Garrison.release();
            Garrison.step(level, List.of(p), 101);
            h.assertTrue(Garrison.live().size() == 3, "при новом подходе — на посту");
            h.succeed();
        } finally {
            forceAround(h, c, false);
            Garrison.release();
            Garrison.reset();
            Garrison.restoreAll(server);
            Structures.forget(server, SiteType.LAB);
            VivaConfig.GARRISON_ROSTER.set(roster);
            VivaConfig.GARRISON_RELEASE_SECONDS.set(seconds);
            VivaConfig.GARRISON_INFANTRY_DISTANCE.set(gap);
        }
    }
}
