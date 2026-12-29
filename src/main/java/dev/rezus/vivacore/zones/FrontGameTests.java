package dev.rezus.vivacore.zones;

import dev.rezus.vivacore.VivaConfig;
import dev.rezus.vivacore.VivaCore;
import dev.rezus.vivacore.gametest.TestPlayers;
import dev.rezus.vivacore.protection.SporeGuard;
import dev.rezus.vivacore.stage.ServerStage;
import dev.rezus.vivacore.structures.SiteType;
import dev.rezus.vivacore.structures.Structures;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Фронт заражения (Н2). Номеров в «09 Тесты» нет. */
@GameTestHolder(VivaCore.MOD_ID)
@PrefixGameTestTemplate(false)
public final class FrontGameTests {
    private FrontGameTests() {}

    /** Нексус в dx блоках от места теста, чистый фронт; после — всё как было. */
    static void world(GameTestHelper h, int dx, int stage, Consumer<BlockPos> body) {
        MinecraftServer server = h.getLevel().getServer();
        int before = ServerStage.get(server);
        BlockPos at = h.absolutePos(new BlockPos(3, 1, 3));
        Structures.resetForTests(server);
        Structures.setPlanned(server, SiteType.NEXUS, at.offset(dx, 0, 0));
        ServerStage.set(server, stage);
        Front.set(server, 0);
        BlockPos spawn = h.getLevel().getSharedSpawnPos();
        h.getLevel().setDefaultSpawnPos(at.offset(50000, 0, 0), 0); // на копии полной сборки тест стоит у самого спавна
        try {
            body.accept(at);
        } finally {
            h.getLevel().setDefaultSpawnPos(spawn, 0);
            Front.set(server, 0);
            ServerStage.set(server, before);
            Structures.resetForTests(server);
        }
        h.succeed();
    }

    private static boolean near(double a, double b) {
        return Math.abs(a - b) < 0.01;
    }

    /** В предел идут только мобы рядом с игроком: далёкий вечный место не занимает и остаётся, далёкий от фронта исчезает. */
    @GameTest(template = "empty", batch = "front")
    public static void farMobsLeaveRoom(GameTestHelper h) {
        var level = h.getLevel();
        var pos = h.absolutePos(new BlockPos(2, 1, 2)).getCenter();
        var bot = dev.rezus.vivacore.gametest.TestPlayers.player(h);
        java.util.List<net.minecraft.world.entity.Entity> two = new java.util.ArrayList<>(), far = new java.util.ArrayList<>();
        for (int i = 0; i < 2; i++) {
            var z = net.minecraft.world.entity.EntityType.ZOMBIE.create(level);
            z.setPos(pos);
            z.setPersistenceRequired();
            if (i == 1) z.addTag(Front.TAG);
            two.add(z);
            h.assertTrue(level.addFreshEntity(z), "моб встал");
        }
        level.players().add(bot);
        try {
            bot.setPos(pos.add(100, 0, 0));
            h.assertTrue(Front.count(level, two::contains, far) == 2 && far.isEmpty(), "рядом — считаются оба");
            two.get(0).addTag(Front.DWELLER);
            h.assertTrue(Front.count(level, two::contains, far) == 1 && far.isEmpty(), "обитатель постройки в предел не идёт");
            bot.setPos(pos.add(140, 0, 0));
            h.assertTrue(Front.count(level, two::contains, far) == 0, "далеко — места не занимают");
            h.assertTrue(far.equals(java.util.List.of(two.get(1))), "убирать только своего: " + far.size());
        } finally {
            level.players().remove(bot);
            two.forEach(net.minecraft.world.entity.Entity::discard);
        }
        h.succeed();
    }

    /** До 4-й стадии фронта нет; с 4-й растёт на 1 000 за игровой день и только при игроках. */
    @GameTest(template = "empty", batch = "front")
    public static void frontGrowsFromStageFour(GameTestHelper h) {
        world(h, 500, 3, at -> {
            MinecraftServer server = h.getLevel().getServer();
            Front.advance(server, 24000, true);
            h.assertTrue(Front.radius(server) == 0, "стадия 3 — фронта нет");
            ServerStage.set(server, 4);
            Front.advance(server, 20, true);
            double start = Front.radius(server);
            h.assertTrue(near(start, VivaConfig.frontStart()), "начало — " + start);
            Front.advance(server, 24000, false);
            h.assertTrue(near(Front.radius(server), start), "никого в сети — стоит");
            Front.advance(server, 24000, true);
            h.assertTrue(near(Front.radius(server), start + VivaConfig.frontPerDay()), "за день: " + Front.radius(server));
            Structures.setNexusDestroyed(server, true);
            h.assertTrue(Front.radius(server) == 0 && !Front.covers(h.getLevel(), at), "Нексус уничтожен — фронта нет");
        });
    }

    /** Доля: у Нексуса — все, к краю меньше, у спавна — редко, за фронтом — никого. */
    @GameTest(template = "empty", batch = "front")
    public static void frontShare(GameTestHelper h) {
        h.assertTrue(Front.share(100, 1000, false) == 1, "у Нексуса");
        h.assertTrue(Front.share(5000, 40000, false) > Front.share(20000, 40000, false), "ближе — больше");
        h.assertTrue(near(Front.share(39000, 40000, false), VivaConfig.frontEdgeShare()), "у края");
        h.assertTrue(near(Front.share(30000, 40000, true), VivaConfig.frontSpawnShare()), "у спавна");
        h.assertTrue(Front.share(41000, 40000, false) == 0 && Front.share(41000, 40000, true) == 0, "за фронтом");
        h.assertTrue(near(Front.mobShare(39000, 40000, false), VivaConfig.frontFarShare()), "мобы вдали от спавна — не реже farShare");
        h.assertTrue(near(Front.mobShare(30000, 40000, true), VivaConfig.frontSpawnShare()) && Front.mobShare(41000, 40000, false) == 0, "у спавна и за фронтом как было");
        h.succeed();
    }

    /** Заражённый блок встаёт только внутри фронта и никогда у спавна; ломать и ставить обычные блоки фронт не мешает. */
    @GameTest(template = "empty", batch = "front")
    public static void frontKeepsBlocksClean(GameTestHelper h) {
        List<? extends String> names = VivaConfig.protectionSporeNamespaces();
        List<String> withVanilla = new ArrayList<>(names);
        withVanilla.add("minecraft"); // в среде разработки Spore нет: её роль играет обычная земля
        ServerLevel level = h.getLevel();
        VivaConfig.PROTECTION_SPORE_NAMESPACES.set(withVanilla);
        try {
            world(h, 5000, 3, at -> {
                MinecraftServer server = level.getServer();
                h.assertTrue(deny(level, at) && deny(level, at.offset(5000, 0, 0)), "до 4-й стадии не заражается ничего, даже у Нексуса");
                ServerStage.set(server, 4);
                Front.set(server, 3000);
                h.assertTrue(deny(level, at) && !deny(level, at.offset(4000, 0, 0)), "вне фронта нет, внутри да");
                Front.set(server, 6000);
                h.assertTrue(!deny(level, at), "фронт дошёл");
                h.assertTrue(!SporeGuard.denies(level, at, Blocks.DIRT.defaultBlockState()), "не Spore — не наше дело");
                level.setDefaultSpawnPos(at.offset(900, 0, 0), 0);
                h.assertTrue(deny(level, at) && !Front.infects(level, at) && Front.covers(level, at), "900 блоков от спавна — мобы бывают, блоки нет");
            });
        } finally {
            VivaConfig.PROTECTION_SPORE_NAMESPACES.set(names);
        }
    }

    private static boolean deny(ServerLevel level, BlockPos pos) {
        boolean[] out = new boolean[1];
        SporeGuard.runAsSpore(() -> out[0] = SporeGuard.denies(level, pos, Blocks.DIRT.defaultBlockState()));
        return out[0];
    }

    /** Кого пускают в мир: до открытия — мобов у Нексуса, потом растущее — только внутри фронта, после Нексуса — никого. */
    @GameTest(template = "empty", batch = "front")
    public static void frontLetsIn(GameTestHelper h) {
        List<? extends String> names = VivaConfig.protectionSporeNamespaces(), growth = VivaConfig.frontGrowth();
        VivaConfig.PROTECTION_SPORE_NAMESPACES.set(List.of("minecraft")); // зомби — моб Spore, слизень — курган
        VivaConfig.FRONT_GROWTH.set(List.of("minecraft:slime"));
        try {
            world(h, 500, 3, at -> {
                ServerLevel level = h.getLevel();
                MinecraftServer server = level.getServer();
                h.assertTrue(in(h, EntityType.ZOMBIE, at) && !in(h, EntityType.SLIME, at), "стадия 3, 500 блоков от Нексуса — мобы да, курганы нет");
                Structures.setPlanned(server, SiteType.NEXUS, at.offset(1500, 0, 0));
                h.assertTrue(!in(h, EntityType.ZOMBIE, at), "стадия 3, 1 500 блоков — никого");
                ServerStage.set(server, 4);
                Front.set(server, 1000);
                h.assertTrue(in(h, EntityType.ZOMBIE, at) && !in(h, EntityType.SLIME, at), "вне фронта превращённый моб живёт, курган не встаёт");
                Front.set(server, 2000);
                h.assertTrue(in(h, EntityType.SLIME, at), "внутри фронта курган встаёт");
                Structures.setNexusDestroyed(server, true);
                h.assertTrue(!in(h, EntityType.ZOMBIE, at) && !in(h, EntityType.SLIME, at), "Нексус уничтожен — новых нет");
            });
        } finally {
            VivaConfig.PROTECTION_SPORE_NAMESPACES.set(names);
            VivaConfig.FRONT_GROWTH.set(growth);
        }
    }

    private static boolean in(GameTestHelper h, EntityType<?> type, BlockPos at) {
        var e = type.create(h.getLevel());
        e.setPos(at.getX() + 0.5, at.getY(), at.getZ() + 0.5);
        boolean added = h.getLevel().addFreshEntity(e);
        e.discard();
        return added;
    }

    /** Убитый игроком очаг отодвигает фронт, но не дальше начального радиуса; сам умерший — нет. */
    @GameTest(template = "empty", batch = "front")
    public static void hearthPushesFrontBack(GameTestHelper h) {
        world(h, 500, 4, at -> {
            MinecraftServer server = h.getLevel().getServer();
            var p = TestPlayers.player(h);
            double start = VivaConfig.frontStart(), push = VivaConfig.frontHearthPush();
            Front.set(server, start + push * 1.5);
            kill(h, null);
            h.assertTrue(near(Front.radius(server), start + push * 1.5), "умер сам — фронт стоит");
            kill(h, p);
            h.assertTrue(near(Front.radius(server), start + push * 0.5), "отступил: " + Front.radius(server));
            kill(h, p);
            h.assertTrue(near(Front.radius(server), start), "не дальше начала: " + Front.radius(server));
        });
    }

    private static void kill(GameTestHelper h, net.minecraft.server.level.ServerPlayer by) {
        var e = h.spawn(EntityType.ZOMBIE, new BlockPos(3, 1, 3));
        e.addTag(Front.HEARTH);
        var sources = h.getLevel().damageSources();
        e.hurt(by == null ? sources.lava() : sources.playerAttack(by), 1000);
        h.assertTrue(e.isDeadOrDying(), "очаг убит");
        e.discard();
    }
}
