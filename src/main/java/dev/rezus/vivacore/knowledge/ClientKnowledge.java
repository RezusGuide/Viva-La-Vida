package dev.rezus.vivacore.knowledge;

import dev.rezus.vivacore.compat.AStagesClientBridge;
import dev.rezus.vivacore.stage.ServerStage;
import dev.rezus.vivacore.stage.Stages;

/** Знания на клиенте: индекс, присланный сервером, и свои стадии из AStages. Только клиент. */
public final class ClientKnowledge {
    private ClientKnowledge() {}

    private static volatile KnowledgeIndex index = KnowledgeIndex.EMPTY;

    public static KnowledgeIndex index() {
        return index;
    }

    public static void setIndex(KnowledgeIndex i) {
        index = i;
    }

    public static boolean knows(Knowledge k) {
        return AStagesClientBridge.hasPlayerStage(k.stageKey());
    }

    public static int serverStage() {
        for (int i = ServerStage.MAX; i > ServerStage.MIN; i--) if (AStagesClientBridge.hasServerStage(Stages.name(i))) return i;
        return ServerStage.MIN;
    }
}
