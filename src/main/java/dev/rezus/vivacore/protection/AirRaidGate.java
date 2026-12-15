package dev.rezus.vivacore.protection;

import dev.rezus.vivacore.VivaConfig;
import dev.rezus.vivacore.VivaCore;
import dev.rezus.vivacore.stage.ServerStage;
import net.minecraft.server.MinecraftServer;

/**
 * Рейды воздушных кораблей Hostile Skies по стадии (тест 28: «крейсер со стадией»). Мод сам раз в N минут выбирает
 * группу игроков и ставит корабль с командой; до стадии {@code protection.hostileSkiesRaidStage} Viva Core пропускает
 * его тик выбора ({@code mixin/HostileSkiesRaidSpawnMixin}). Уже идущие рейды и команда оператора не трогаются.
 */
public final class AirRaidGate {
    private static Boolean lastLocked;

    private AirRaidGate() {}

    /** Закрыты ли автоматические рейды стадией. */
    public static boolean locked(MinecraftServer server) {
        boolean locked = ServerStage.get(server) < VivaConfig.hostileSkiesRaidStage();
        if (lastLocked == null || lastLocked != locked) {
            // строка в лог при смене — по ней видно, что миксин встал в мод (в dev Hostile Skies нет)
            VivaCore.LOGGER.info("Viva Core: рейды Hostile Skies {} (стадия {}, нужна {})", locked ? "закрыты" : "открыты",
                    ServerStage.get(server), VivaConfig.hostileSkiesRaidStage());
            lastLocked = locked;
        }
        return locked;
    }
}
