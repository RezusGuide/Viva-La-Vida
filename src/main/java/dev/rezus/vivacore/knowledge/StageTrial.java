package dev.rezus.vivacore.knowledge;

import dev.rezus.vivacore.compat.AStagesBridge;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.server.MinecraftServer;

/**
 * Испытание стадии (заметка 07): открывается, когда каждое знание стадии знает хотя бы один игрок сервера,
 * считая тех, кто сейчас не в игре.
 */
public final class StageTrial {
    private StageTrial() {}

    /** Знания стадии, которых нет ни у кого. */
    public static List<Knowledge> missing(MinecraftServer server, int stage) {
        return missing(KnowledgeManager.index(server).ofStage(stage), AStagesBridge.knownPlayers());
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

    /** Все знания стадии известны серверу. Стадия без единого знания испытания не открывает. */
    public static boolean isReady(MinecraftServer server, int stage) {
        return !KnowledgeManager.index(server).ofStage(stage).isEmpty() && missing(server, stage).isEmpty();
    }
}
