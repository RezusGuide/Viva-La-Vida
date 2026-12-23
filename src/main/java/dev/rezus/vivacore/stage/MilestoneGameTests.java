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
            Orion.cancel(server, "test");
            Milestones.check(p);
            h.assertTrue(done(p, "orion") && !done(p, "earth"), "ОРИОН отменён, Земля ещё нет");
            Structures.setNexusDestroyed(server, true);
            Milestones.check(p);
            h.assertTrue(done(p, "nexus") && done(p, "earth"), "финал Земли");
            h.assertTrue(Milestones.site(server, SiteType.NEXUS) == null && Milestones.site(server, SiteType.LAB) != null, "метки Третьего трюма больше нет");
            h.assertTrue(List.copyOf(Milestones.ALL.keySet()).containsAll(List.of("elder", "bed", "order", "home", "cottage", "neighbour", "iron", "nether", "building", "night", "cogs", "press", "rod", "launch")), "список вех");
        } finally {
            Structures.resetForTests(server);
            Orion.reset(server);
            ServerStage.set(server, was);
        }
        h.succeed();
    }
}
