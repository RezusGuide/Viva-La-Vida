package dev.rezus.vivacore.army;

import dev.rezus.vivacore.VivaConfig;
import dev.rezus.vivacore.VivaCore;
import dev.rezus.vivacore.builder.Builder;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;

/**
 * Достать недосягаемого (заметка 30, Н6: «каждый враг ранит живого игрока на крыше, за углом и в полёте»). Моб Spore,
 * заражённая машина или босс события, который держит игрока целью и army.reach.delaySeconds не может его ранить,
 * бросает снаряд: заражение — споры, босс — обломок. Видит игрока — прямо в него, не видит — дугой через стену.
 * Под крышей и под землёй снаряд разобьётся о потолок: укрытие остаётся укрытием.
 * Номера в «09 Тесты» нет — ArmyBehaviorGameTests.reach*, стенд gametest/EnemyBench.
 */
public final class Reach {
    private Reach() {}

    /** Метка босса события в сохраняемых данных моба. */
    public static final String TAG = VivaCore.MOD_ID + ":reach";

    /** Моб → {тик, с которого он не может ранить цель; тик последней проверки}. */
    private static final Map<Mob, long[]> WAITING = new WeakHashMap<>();

    private static boolean throwsAt(Mob m, ServerPlayer p) {
        return m.isAlive() && !m.isNoAi() && m.getTarget() == p
                && (Factions.isSporeMob(m) || Factions.isInfected(m) || m.getPersistentData().contains(TAG));
    }

    /** Раз в секунду (Army.onServerTick). */
    public static void tick(MinecraftServer server) {
        if (!VivaConfig.reachEnabled()) return;
        for (ServerLevel level : server.getAllLevels()) {
            for (ServerPlayer p : level.players()) {
                if (Builder.untouchable(p) || !p.isAlive()) continue;
                for (Mob m : level.getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(VivaConfig.reachRange()), m -> throwsAt(m, p))) {
                    step(level, m, p);
                }
            }
        }
    }

    /** Одна проверка пары «моб — цель». @return брошен ли снаряд */
    static boolean step(ServerLevel level, Mob m, ServerPlayer p) {
        long now = level.getGameTime();
        long[] w = WAITING.get(m);
        if (w == null || now - w[1] > 100) {
            WAITING.put(m, new long[] {now, now});
            return false;
        }
        w[1] = now;
        long delay = VivaConfig.reachDelay() * 20L;
        if (now - w[0] < delay || !ArmyLimits.canSpawnProjectile(level, m.position())) return false;
        w[0] = now - Math.max(0, delay - VivaConfig.reachCooldown() * 20L); // промах — следующий бросок раньше
        launch(level, m, p);
        return true;
    }

    /** Ранил — значит, достаёт сам: отсчёт заново. */
    public static void onDamage(LivingDamageEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer p && event.getSource().getEntity() instanceof Mob m) {
            long[] w = WAITING.get(m);
            if (w != null) w[0] = p.level().getGameTime();
        }
    }

    static OrionProjectile launch(ServerLevel level, Mob m, ServerPlayer p) {
        boolean spores = Factions.isSporeMob(m) || Factions.isInfected(m);
        Vec3 from = m.getEyePosition();
        Vec3 to = p.getRootVehicle().getBoundingBox().getCenter().subtract(from);
        boolean sees = m.hasLineOfSight(p);
        // дугой: вверх и чуть назад (моб обычно упёрся в стену), потом поворот к цели
        Vec3 flat = to.multiply(1, 0, 1);
        Vec3 dir = sees ? to.normalize() : (flat.lengthSqr() < 1e-4 ? new Vec3(0, 1, 0) : flat.normalize().scale(-0.2).add(0, 1, 0).normalize());
        OrionProjectile s = OrionProjectile.create(level, m, spores ? OrionProjectile.Kind.SPORE : OrionProjectile.Kind.DEBRIS,
                (float) (spores ? VivaConfig.infectionDamage() : VivaConfig.reachBossDamage()), 0f);
        s.homing(p, 120, 12, sees ? 0 : 10);
        s.setPos(from.add(dir.scale(Math.max(0.6, m.getBbWidth() * 0.6))));
        s.setDeltaMovement(dir.scale(VivaConfig.reachSpeed()));
        level.addFreshEntity(s);
        level.playSound(null, from.x, from.y, from.z, spores ? SoundEvents.SLIME_ATTACK : SoundEvents.RAVAGER_ATTACK, SoundSource.HOSTILE, 1.5f, 0.6f);
        return s;
    }

    public static void onServerStopped() {
        WAITING.clear();
    }
}
