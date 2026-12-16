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
 * ЭМИ ОРИОНа (army.tactics.emp): дрон-разведчик сбивает игрока с элитр и jamTicks не даёт раскрыть их снова (с медленным
 * падением, чтобы не убить падением). Транспорт игроков (самолёты, дирижабли) не глушит — решение Батыра 16.12.
 * Номера в «09 Тесты» нет — TacticsGameTests.empGroundsGlider.
 */
public final class Emp {
    private Emp() {}

    /** Заглушённые: игрок или транспорт → тик, до которого глушение. */
    private static final Map<UUID, Long> JAMMED = new HashMap<>();
    private static final Map<UUID, ServerLevel> LEVELS = new HashMap<>();

    /** Импульс по игроку на элитрах. @return был ли кого глушить */
    public static boolean pulse(ServerLevel level, Entity source, Player target) {
        if (!VivaConfig.tacticsEmp() || !target.isFallFlying()) return false;
        long until = level.getGameTime() + VivaConfig.tacticsEmpJamTicks();
        target.stopFallFlying();
        jam(level, target, until);
        if (VivaConfig.tacticsEmpSlowFalling()) {
            target.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, VivaConfig.tacticsEmpJamTicks() + 40, 0));
        }
        Vec3 at = target.getBoundingBox().getCenter();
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

    /** Каждый тик: заглушённый игрок не раскроет элитры. */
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
        if (e instanceof Player p && p.isFallFlying()) p.stopFallFlying();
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
