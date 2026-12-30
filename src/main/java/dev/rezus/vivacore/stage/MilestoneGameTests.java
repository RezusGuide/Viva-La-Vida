package dev.rezus.vivacore.stage;

import dev.rezus.vivacore.VivaCore;
import dev.rezus.vivacore.gametest.TestPlayers;
import dev.rezus.vivacore.orion.Orion;
import dev.rezus.vivacore.structures.SiteType;
import dev.rezus.vivacore.structures.Structures;
import dev.rezus.vivacore.zhiva.ZhivaStory;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Вехи для квестов и метки лаборатории с Третьим трюмом (номера в «09 Тесты» нет). */
@GameTestHolder(VivaCore.MOD_ID)
@PrefixGameTestTemplate(false)
public final class MilestoneGameTests {
    private MilestoneGameTests() {}

    private static boolean done(ServerPlayer p, String name) {
        var a = p.server.getAdvancements().get(Milestones.id(name));
        return a != null && p.getAdvancements().getOrStartProgress(a).isDone();
    }

    /** До стадии 4 меток нет; со стадией 4 — обе, строка в чат один раз; Нексус уничтожен — его метки нет. Вехи приходят по порядку. */
    @GameTest(template = "empty", batch = "milestones")
    public static void marksAndMilestones(GameTestHelper h) {
        MinecraftServer server = h.getLevel().getServer();
        int was = ServerStage.get(server);
        for (String name : Milestones.ALL.keySet()) h.assertTrue(server.getAdvancements().get(Milestones.id(name)) != null, "нет достижения " + name);
        try {
            Structures.resetForTests(server);
            Orion.reset(server);
            Structures.setPlanned(server, SiteType.LAB, new BlockPos(-17731, 0, 24160));
            Structures.setPlanned(server, SiteType.NEXUS, new BlockPos(16884, 0, -24715));
            ServerPlayer p = TestPlayers.player(h);
            ServerStage.set(server, 3);
            Milestones.check(p);
            h.assertTrue(Milestones.site(server, SiteType.LAB) == null && Milestones.site(server, SiteType.NEXUS) == null, "на стадии 3 меток нет");
            h.assertTrue(done(p, "stage_2") && done(p, "stage_3") && !done(p, "stage_4") && !done(p, "elder") && !done(p, "orion"), "вехи стадии 3");
            ServerStage.set(server, 4);
            Milestones.check(p);
            h.assertTrue(new BlockPos(-17731, 0, 24160).equals(Milestones.site(server, SiteType.LAB))
                    && new BlockPos(16884, 0, -24715).equals(Milestones.site(server, SiteType.NEXUS)), "на стадии 4 обе метки");
            h.assertTrue(done(p, "stage_4") && !done(p, "stage_5"), "веха стадии 4");
            h.assertTrue(!ZhivaStory.first(p, "sites.marked"), "о метках уже сказано");
            h.assertTrue(done(p, "bed") == (p.getRespawnPosition() != null) && !done(p, "cottage") && !done(p, "building") && !done(p, "night"), "вехи деревни");
            h.assertTrue(Milestones.far(server, server.overworld().getSharedSpawnPos().offset(18000, 0, 24100)) == 30000, "дорога до тысяч");
            // вошёл позже или умер: память переезжает вместе с игроком
            var codec = dev.rezus.vivacore.zhiva.ZhivaMemory.CODEC;
            var saved = codec.encodeStart(net.minecraft.nbt.NbtOps.INSTANCE, p.getData(dev.rezus.vivacore.VivaRegistries.ZHIVA_MEMORY)).getOrThrow();
            h.assertTrue(codec.parse(net.minecraft.nbt.NbtOps.INSTANCE, saved).getOrThrow().said().contains("sites.marked"), "после перезапуска о метках не повторяем");
            h.assertTrue(!done(p, "road"), "до лаборатории ещё не дошёл");
            Structures.setPlanned(server, SiteType.LAB, p.blockPosition().east(150));
            Milestones.check(p);
            h.assertTrue(done(p, "road"), "лаборатория рядом — дорога пройдена");
            Structures.setPlanned(server, SiteType.LAB, new BlockPos(-17731, 0, 24160));
            Orion.cancel(server, "test");
            Milestones.check(p);
            h.assertTrue(done(p, "orion") && !done(p, "earth"), "ОРИОН отменён, Земля ещё нет");
            Structures.setNexusDestroyed(server, true);
            Milestones.check(p);
            h.assertTrue(done(p, "nexus") && !done(p, "earth"), "оборона ещё впереди");
            dev.rezus.vivacore.events.Defence.setOver(server, true);
            Milestones.check(p);
            h.assertTrue(done(p, "earth"), "финал Земли");
            h.assertTrue(Milestones.site(server, SiteType.NEXUS) == null && Milestones.site(server, SiteType.LAB) != null, "метки Третьего трюма больше нет");
            h.assertTrue(List.copyOf(Milestones.ALL.keySet()).containsAll(List.of("elder", "bed", "order", "home", "cottage", "neighbour", "iron", "nether", "building", "night", "cogs", "press", "rod", "launch")), "список вех");
        } finally {
            Structures.resetForTests(server);
            Orion.reset(server);
            dev.rezus.vivacore.events.Defence.setOver(server, false);
            ServerStage.set(server, was);
        }
        h.succeed();
    }

    /** Портал из Незера точно по метке лаборатории выходит снаружи её стен, и пока её нет, и когда стоит; вдали — где просили. */
    @GameTest(template = "empty", batch = "site_portal")
    public static void portalStaysOutside(GameTestHelper h) {
        MinecraftServer server = h.getLevel().getServer();
        var level = server.overworld();
        var r = level.getRandom();
        BlockPos lab = new BlockPos(200_000 + r.nextInt(100_000), 70, 200_000 + r.nextInt(100_000));
        try {
            Structures.resetForTests(server);
            Structures.setPlanned(server, SiteType.LAB, lab);
            Structures.setPlanned(server, SiteType.NEXUS, lab.offset(50_000, 0, 0));
            var box = Structures.footprint(level, SiteType.LAB);
            BlockPos far = lab.offset(500, 0, 0);
            h.assertTrue(dev.rezus.vivacore.protection.SiteProtection.portalExit(level, far).equals(far), "вдали портал не двигаем");
            for (BlockPos at : List.of(lab, new BlockPos(box.minX(), 70, lab.getZ()), new BlockPos(lab.getX(), 70, box.maxZ() + 5))) {
                BlockPos to = dev.rezus.vivacore.protection.SiteProtection.portalExit(level, at);
                h.assertTrue(to.getX() < box.minX() - 20 || to.getX() > box.maxX() + 20 || to.getZ() < box.minZ() - 20 || to.getZ() > box.maxZ() + 20,
                        "точка " + at + " → " + to + " у стен " + box);
            }
            var made = level.getPortalForcer().createPortal(lab, net.minecraft.core.Direction.Axis.X);
            h.assertTrue(made.isPresent(), "портал не создан");
            BlockPos at = made.get().minCorner;
            h.assertTrue(!box.isInside(new BlockPos(at.getX(), 70, at.getZ())), "портал внутри постройки: " + at + ", " + box);
            h.assertTrue(level.getBlockState(at.below()).is(net.minecraft.world.level.block.Blocks.OBSIDIAN)
                    && level.getFluidState(at.below(2)).isEmpty() && !level.isEmptyBlock(at.below(2)), "портал не на суше: " + at + ", под ним " + level.getBlockState(at.below(2)));
            // второй вход: ведёт к тому же порталу, а не строит новый
            var border = level.getWorldBorder();
            var forcer = level.getPortalForcer();
            h.assertTrue(forcer.findClosestPortalPosition(lab, false, border).filter(p -> p.closerThan(at, 6)).isPresent(), "внешний портал не найден");
            // план сдвинули на готовый портал: он внутри — выходом больше не считается; вдали от построек всё по-ванильному
            Structures.setPlanned(server, SiteType.LAB, at);
            h.assertTrue(forcer.findClosestPortalPosition(at, false, border).isEmpty(), "портал внутри постройки остался выходом");
            Structures.setPlanned(server, SiteType.LAB, lab.offset(0, 0, 50_000));
            h.assertTrue(forcer.findClosestPortalPosition(at, false, border).filter(p -> p.closerThan(at, 6)).isPresent(), "вдали портал должен находиться");
        } finally {
            Structures.resetForTests(server);
        }
        h.succeed();
    }
}
