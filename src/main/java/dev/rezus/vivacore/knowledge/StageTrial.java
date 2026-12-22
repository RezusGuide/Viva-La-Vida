package dev.rezus.vivacore.knowledge;

import dev.rezus.vivacore.VivaConfig;

import dev.rezus.vivacore.compat.AStagesBridge;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import dev.rezus.vivacore.stage.ServerStage;
import dev.rezus.vivacore.stage.Stages;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;

/**
 * Испытание стадии: открывается, когда серверу (хотя бы одному игроку, считая тех, кто не в игре) известно не меньше
 * {@code knowledge.trialPercent} % умений стадии (Батыр 15.12, задача 19, п. 10; с 22.12 — только умения, без встреч
 * и подвигов: docs/knowledge/part-b.md; раньше по заметке 07 — каждое знание). Так у игроков есть выбор, что изучать. Номера теста в «09 Тесты» нет — GameTest {@code stageTrial*}.
 */
public final class StageTrial {
    private StageTrial() {}

    /** Умения стадии, которых нет ни у кого. */
    public static List<Knowledge> missing(MinecraftServer server, int stage) {
        return missing(KnowledgeManager.index(server).skillsOf(stage), players(server));
    }

    /** Чьи знания считаются: все, кто бывал на сервере, кроме кота-строителя. */
    private static Collection<UUID> players(MinecraftServer server) {
        List<UUID> all = AStagesBridge.knownPlayers();
        all.removeIf(id -> dev.rezus.vivacore.builder.Builder.is(server, id));
        return all;
    }

    static List<Knowledge> missing(List<Knowledge> ofStage, Collection<UUID> players) {
        List<Knowledge> left = new ArrayList<>(ofStage);
        for (UUID id : players) {
            if (left.isEmpty()) break;
            Set<String> stages = AStagesBridge.playerStages(id);
            left.removeIf(k -> stages.contains(k.stageKey()));
        }
        return left;
    }

    /** Сколько знаний стадии нужно для испытания: доля от числа, вниз, не меньше 1 (60 % от 102 — 61). */
    public static int requiredFor(int total, int stage) {
        return required(total, VivaConfig.knowledgeTrialPercent(stage));
    }

    static int required(int total, int percent) {
        // вниз (Батыр 15.12, 20:37), но хотя бы одно знание
        return total <= 0 ? 0 : Math.max(1, (int) Math.floor(total * percent / 100.0 + 1e-9));
    }

    /** Порог пройден. Стадия без единого знания испытания не открывает. */
    static boolean ready(int known, int total, int percent) {
        return total > 0 && known >= required(total, percent);
    }

    /** Только для GameTest stageOneOpensItself. */
    static boolean autoInTests;

    /**
     * После нового знания: стадия из {@code knowledge.autoAdvanceStages} (по умолчанию 1) открывает следующую сама, как
     * только пройден порог — без команды оператора (Батыр 16.12). Номера теста в «09 Тесты» нет — GameTest
     * {@code stageOneOpensItself}.
     */
    public static boolean advanceIfReady(MinecraftServer server) {
        // на сервере тестов игроки прошлых прогонов знают почти всё: стадия прыгала бы посреди чужих тестов
        if (server instanceof net.minecraft.gametest.framework.GameTestServer && !autoInTests) return false;
        if (dev.rezus.vivacore.project.Project.advanceIfReady(server)) return true;
        if (dev.rezus.vivacore.project.RodTrial.advanceIfReady(server)) return true;
        if (dev.rezus.vivacore.builder.HomeTrial.advanceIfReady(server)) return true;
        int stage = ServerStage.get(server);
        if (stage >= ServerStage.MAX || !VivaConfig.knowledgeAutoAdvance(stage)
                || dev.rezus.vivacore.project.Project.holds(server, stage) || !isReady(server, stage)) return false;
        ServerStage.set(server, stage + 1);
        server.getPlayerList().broadcastSystemMessage(
                Component.translatable("vivacore.stage.auto_opened", Stages.title(stage), Stages.title(stage + 1)), false);
        dev.rezus.vivacore.VivaCore.LOGGER.info("Viva Core: стадия {} пройдена по знаниям, открыта стадия {}", stage, stage + 1);
        return true;
    }

    public static boolean isReady(MinecraftServer server, int stage) {
        return percentReached(server, stage, VivaConfig.knowledgeTrialPercent(stage));
    }

    /** Известно ли percent % умений стадии — пороги событий (задача 23, п. 1). */
    public static boolean percentReached(MinecraftServer server, int stage, int percent) {
        int total = KnowledgeManager.index(server).skillsOf(stage).size();
        return ready(total - missing(server, stage).size(), total, percent);
    }

    /** Сейчас известно, %. */
    public static int percent(MinecraftServer server, int stage) {
        int total = KnowledgeManager.index(server).skillsOf(stage).size();
        return total == 0 ? 0 : (total - missing(server, stage).size()) * 100 / total;
    }
}
