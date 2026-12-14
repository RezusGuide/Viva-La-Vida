package dev.rezus.vivacore.compat;

import com.alessandro.astages.infrastructure.capability.ClientPlayerStage;
import com.alessandro.astages.infrastructure.capability.ClientServerStage;

/** Стадии, которые AStages прислал на клиент: свои личные и стадии сервера. Только клиент. */
public final class AStagesClientBridge {
    private AStagesClientBridge() {}

    public static boolean hasPlayerStage(String stage) {
        return ClientPlayerStage.getClientStages().contains(stage);
    }

    public static boolean hasServerStage(String stage) {
        return ClientServerStage.getServerStages().contains(stage);
    }
}
