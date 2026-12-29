package dev.rezus.vivacore.events;

import dev.rezus.vivacore.army.Factions;
import dev.rezus.vivacore.army.OrionMachine;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.FinalizeSpawnEvent;

/**
 * Общая точка ивентов на естественном спавне. Это FinalizeSpawnEvent, а не PositionCheck зон влияния: сюда моб приходит,
 * уже пройдя зоны, и отменённый здесь моб засчитывается ванилью в размер стаи — мобов не становится больше обычного.
 */
public final class EventSpawns {
    private EventSpawns() {}

    public static void onFinalizeSpawn(FinalizeSpawnEvent event) {
        MobSpawnType type = event.getSpawnType();
        if (type != MobSpawnType.NATURAL && type != MobSpawnType.REINFORCEMENT) return;
        Mob mob = event.getEntity();
        ServerLevel level = event.getLevel().getLevel();
        if (level.dimension() != Level.OVERWORLD || mob.getType().getCategory() != MobCategory.MONSTER
                || mob instanceof OrionMachine || Factions.isSporeMob(mob)) return;
        MinecraftServer server = level.getServer();
        if (EventData.get(server).isEmpty()) return;

        if (type == MobSpawnType.NATURAL && EventManager.isActive(server, EventKind.SPRING)) {
            event.setSpawnCancelled(true);
            return;
        }
        Mob result = mob;
        ActiveEvent zombies = EventData.get(server).first(EventKind.ZOMBIE);
        if (zombies != null && !ZombieEvent.keeps(mob)) {
            if (mob instanceof Zombie z) {
                mob.getPersistentData().putBoolean(ZombieEvent.TAG, true); // обычный зомби, кадавр, подмога — только пометка
                ZombieEvent.arm(z);
            } else if (type == MobSpawnType.NATURAL) {
                Zombie z = ZombieEvent.replacement(level, mob);
                if (z != null) {
                    event.setSpawnCancelled(true);
                    result = z;
                }
            }
            if (type == MobSpawnType.NATURAL) ZombieEvent.extra(level, result, zombies);
        }
        if (EventManager.isActive(server, EventKind.FULLMOON) && type == MobSpawnType.NATURAL) FullMoonEvent.onNightSpawn(level, result);
        if (BloodMoonEvent.risen(server)) BloodMoonEvent.empower(result);
        if (result != mob) level.addFreshEntityWithPassengers(result);
    }

    /** Из выгруженного чанка вернулся босс или зомби ивента, которого уже нет. */
    public static void onJoin(EntityJoinLevelEvent event) {
        if (!event.loadedFromDisk() || !(event.getEntity() instanceof Mob mob) || !(event.getLevel() instanceof ServerLevel level)) return;
        if (BossHuntEvent.staleOnLoad(level.getServer(), mob) || ZombieEvent.staleOnLoad(level.getServer(), mob)
                || NoticedEvent.staleOnLoad(level.getServer(), mob) || DefenceEvent.staleOnLoad(level.getServer(), mob)) event.setCanceled(true);
    }
}
