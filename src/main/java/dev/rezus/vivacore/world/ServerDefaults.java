package dev.rezus.vivacore.world;

import dev.rezus.vivacore.VivaConfig;
import dev.rezus.vivacore.VivaCore;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.GameRules;
import net.neoforged.neoforge.event.server.ServerStartedEvent;

/**
 * Правила, которые сервер ставит сам при запуске. keepInventory — решение Батыра 15.12 (заметка 01: «keepInventory true,
 * модов на могилы нет»; ragdoll_corpse из сборки убран). Номера теста в «09 Тесты» нет — GameTest {@code keepInventoryOnStart}.
 */
public final class ServerDefaults {
    private ServerDefaults() {}

    public static void onServerStarted(ServerStartedEvent event) {
        apply(event.getServer());
    }

    public static void apply(MinecraftServer server) {
        if (!VivaConfig.worldKeepInventory()) return;
        GameRules.BooleanValue rule = server.getGameRules().getRule(GameRules.RULE_KEEPINVENTORY);
        if (!rule.get()) {
            rule.set(true, server);
            VivaCore.LOGGER.info("Viva Core: keepInventory включён (world.keepInventory)");
        }
    }
}
