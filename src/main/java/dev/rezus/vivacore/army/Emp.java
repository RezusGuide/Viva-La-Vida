package dev.rezus.vivacore.army;

import dev.rezus.vivacore.VivaConfig;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * ЭМИ ОРИОНа (army.tactics.emp): дрон-разведчик глушит полёт. Игрока сбивает с элитр и jamTicks не даёт раскрыть их
 * снова (с медленным падением, чтобы не убить падением); летящий транспорт (самолёт, вертолёт другого мода) jamTicks
 * теряет ход — скорость за тик умножается на vehicleDamping, он снижается. Номера в «09 Тесты» нет —
 * TacticsGameTests.empGrounds*.
 */
public final class Emp {
    private Emp() {}

    /** Заглушённые: игрок или транспорт → тик, до которого глушение. */
    private static final Map<UUID, Long> JAMMED = new HashMap<>();
    private static final Map<UUID, ServerLevel> LEVELS = new HashMap<>();

    /** Импульс по цели: игрок (и его транспорт, если он в нём). @return был ли кого глушить */
    public static boolean pulse(ServerLevel level, Entity source, Player target) {
        if (!VivaConfig.tacticsEmp()) return false;
        long until = level.getGameTime() + VivaConfig.tacticsEmpJamTicks();
        Entity root = target.getRootVehicle();
        boolean any = false;
        if (target.isFallFlying()) {
            target.stopFallFlying();
            jam(level, target, until);
            if (VivaConfig.tacticsEmpSlowFalling()) {
                target.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, VivaConfig.tacticsEmpJamTicks() + 40, 0));
            }
            any = true;
        }
        if (root != target) {
            jam(level, root, until);
            root.setDeltaMovement(root.getDeltaMovement().scale(0.3));
            root.hurtMarked = true;
            any = true;
        }
        if (!any) return false;
        Vec3 at = root.getBoundingBox().getCenter();
        level.sendParticles(ParticleTypes.ELECTRIC_SPARK, at.x, at.y, at.z, 40, 1.0, 0.8, 1.0, 0.2);
        level.sendParticles(ParticleTypes.FLASH, at.x, at.y, at.z, 1, 0, 0, 0, 0);
        level.playSound(null, at.x, at.y, at.z, SoundEvents.BEACON_DEACTIVATE, SoundSource.HOSTILE, 3f, 0.6f);
        level.playSound(null, source.getX(), source.getY(), source.getZ(), SoundEvents.BEACON_POWER_SELECT, SoundSource.HOSTILE, 2f, 1.8f);
        if (target instanceof ServerPlayer sp) sp.displayClientMessage(Component.translatable("vivacore.army.emp"), true);
        return true;
    }

    /** Заглушить до тика until (ЭМИ ОРИОНа, споры заражения). */
    static void jam(ServerLevel level, Entity e, long until) {
        JAMMED.put(e.getUUID(), until);
        LEVELS.put(e.getUUID(), level);
    }

    public static boolean isJammed(Entity e) {
        Long until = JAMMED.get(e.getUUID());
        return until != null && e.level().getGameTime() < until;
    }

    /** Каждый тик: заглушённый игрок не раскроет элитры, транспорт теряет ход. */
    public static void tick(MinecraftServer server) {
        if (JAMMED.isEmpty()) return;
        Iterator<Map.Entry<UUID, Long>> it = JAMMED.entrySet().iterator();
        while (it.hasNext()) {
            var entry = it.next();
            ServerLevel level = LEVELS.get(entry.getKey());
            Entity e = level != null ? level.getEntity(entry.getKey()) : null;
            if (e == null || level.getGameTime() >= entry.getValue()) {
                it.remove();
                LEVELS.remove(entry.getKey());
                continue;
            }
            apply(e);
        }
    }

    /** Глушение на один тик (отдельно — для тестов: тестовый игрок не в мире). */
    static void apply(Entity e) {
        if (e instanceof Player p) {
            if (p.isFallFlying()) p.stopFallFlying();
            return;
        }
        Vec3 v = e.getDeltaMovement();
        double k = VivaConfig.tacticsEmpVehicleDamping();
        e.setDeltaMovement(v.x * k, Math.min(v.y * k, -0.04), v.z * k);
        e.hurtMarked = true;
    }

    /** Для тестов: заглушить без импульса. */
    static void jamForTest(ServerLevel level, Entity e, int ticks) {
        jam(level, e, level.getGameTime() + ticks);
    }

    public static void onServerStopped() {
        JAMMED.clear();
        LEVELS.clear();
    }
}
