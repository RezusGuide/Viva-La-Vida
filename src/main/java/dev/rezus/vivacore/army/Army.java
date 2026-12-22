package dev.rezus.vivacore.army;

import dev.rezus.vivacore.VivaConfig;
import dev.rezus.vivacore.orion.Orion;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * Армия ОРИОНа: выключатели и события (тесты 24 и 27).
 * Армия активна, если включена (army.enabled / «/viva admin army on») и программа ОРИОНа не отменена.
 */
public final class Army {
    private Army() {}

    public static boolean isActive(MinecraftServer server) {
        return (VivaConfig.armyEnabled() || dev.rezus.vivacore.events.NoticedEvent.wakesArmy(server)) && !Orion.isProgramCancelled(server);
    }

    /**
     * Игрок убил машину ОРИОНа (не заражённую) → тревога участка игрока (а не машины: волна придёт к нему,
     * и граница участков между игроком и целью не теряет тревогу).
     */
    public static void onDeath(LivingDeathEvent event) {
        if (event.getEntity() instanceof OrionMachine g) dev.rezus.vivacore.structures.Garrison.killed(g);
        if (event.getEntity() instanceof OrionMachine m && !m.machine().infected
                && event.getSource().getEntity() instanceof Player killer && !dev.rezus.vivacore.builder.Builder.is(killer)
                && m.level() instanceof ServerLevel level) {
            Alarm.raise(level, killer.blockPosition(), VivaConfig.armyAlarmPerKill());
        }
    }

    /** Раз в секунду: спад тревоги в пустых участках и таймеры волн игроков. */
    public static void onServerTick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        Emp.tick(server); // глушение полёта — каждый тик
        if (server.getTickCount() % 20 != 0) return;
        var players = server.getPlayerList().getPlayers().stream().filter(p -> !dev.rezus.vivacore.builder.Builder.is(p)).toList();
        Alarm.decay(server, Alarm.occupied(players), 1.0);
        Waves.tickAll(server, players, 20);
        Infection.tick(server); // споры заражения по летящим
        Reach.tick(server); // кто не может достать игрока — кидает снаряд
        Perception.tick(server); // как враги замечают игрока по следу (корабль, небо, шум)
        Seismic.tick(server);   // сейсмодатчики слышат игроков под землёй
    }

    /** Память адаптации и глушения — до остановки сервера. */
    public static void onServerStopped(net.neoforged.neoforge.event.server.ServerStoppedEvent event) {
        Doctrine.onServerStopped();
        Emp.onServerStopped();
        Infection.onServerStopped();
        Reach.onServerStopped();
        Perception.onServerStopped();
        Seismic.onServerStopped();
    }

    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        // таймеры волн — на участок; уход игрока учтёт следующий tickAll
    }
}
