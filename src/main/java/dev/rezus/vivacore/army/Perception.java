package dev.rezus.vivacore.army;

import dev.rezus.vivacore.VivaConfig;
import dev.rezus.vivacore.compat.SableCompat;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Как враги замечают игрока (army.perception) — одинаково у ОРИОНа и у заражения (машины и мобы Spore). Обычное зрение
 * машин (detectRange, прямая видимость) остаётся; сверх него раз в секунду по «следу» игрока:
 * <ul>
 *   <li>{@link Signature#VEHICLE} — в летящем или едущем корабле Sable (самолёт, вертолёт, дирижабль, летающий мотоцикл
 *       из блоков Aeronautics) или верхом на летящем транспорте: гул двигателя слышно на vehicleHearRange, без прямой
 *       видимости;</li>
 *   <li>{@link Signature#AIR} — на элитрах, на реактивном ранце, в полёте: силуэт в небе видно на airSightRange (нужна
 *       прямая видимость);</li>
 *   <li>{@link Signature#LOUD} — бежит или только что дрался: слышно на loudRange сквозь стены;</li>
 *   <li>{@link Signature#QUIET} — идёт или крадётся: только обычное зрение.</li>
 * </ul>
 * Заметившие враги знают, где игрок, markTicks тиков ({@link OrionMachine#mark}, мобам Spore — цель и запас дальности
 * преследования). Против летящих дальше действуют пулемёты и ракеты машин и споры заражения ({@link Infection#antiAir}).
 * Номера в «09 Тесты» нет — IntelGameTests.perception*.
 */
public final class Perception {
    private Perception() {}

    public enum Signature { QUIET, LOUD, AIR, VEHICLE }

    /** Игрок → тик, до которого не повторять сообщение «вас слышат/видят». */
    private static final Map<UUID, Long> NOTICED = new HashMap<>();

    /** Раз в секунду (Army.onServerTick). */
    public static void tick(MinecraftServer server) {
        if (!VivaConfig.perceptionEnabled()) return;
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (dev.rezus.vivacore.builder.Builder.untouchable(p) || !p.isAlive()) continue;
            perceive(p.serverLevel(), p);
        }
    }

    /** След игрока сейчас. */
    public static Signature signature(ServerPlayer p) {
        double h = VivaConfig.titanFlyingHeight();
        if (onCraft(p, h)) return Signature.VEHICLE;
        if (Tactics.airborne(p, h)) return Signature.AIR;
        boolean fought = p.tickCount - p.getLastHurtMobTimestamp() < 60 && p.getLastHurtMob() != null
                || p.tickCount - p.getLastHurtByMobTimestamp() < 60 && p.getLastHurtByMob() != null;
        if (p.isSprinting() || fought) return Signature.LOUD;
        return Signature.QUIET;
    }

    /** В корабле Sable, который летит или едет, или верхом на летящем транспорте. */
    static boolean onCraft(ServerPlayer p, double flyingHeight) {
        AABB ship = SableCompat.shipBox(p);
        if (ship != null) {
            if (Tactics.airborne(p, flyingHeight)) return true;
            Vec3 v = SableCompat.velocity(p.level(), p.position());
            return v != null && v.horizontalDistance() >= VivaConfig.perceptionShipSpeed();
        }
        Entity root = p.getRootVehicle();
        return root != p && !(root instanceof Mob) && Tactics.airborne(p, flyingHeight);
    }

    /** Насколько далеко врагам виден/слышен этот след (0 — только обычное зрение). */
    public static double range(Signature s) {
        return switch (s) {
            case VEHICLE -> VivaConfig.perceptionVehicleRange();
            case AIR -> VivaConfig.perceptionAirRange();
            case LOUD -> VivaConfig.perceptionLoudRange();
            case QUIET -> 0;
        };
    }

    /** Враги рядом замечают игрока по следу. @return сколько заметило */
    public static int perceive(ServerLevel level, ServerPlayer p) {
        Signature s = signature(p);
        double r = range(s);
        if (r <= 0) return 0;
        boolean needSight = s == Signature.AIR;
        int ticks = VivaConfig.perceptionMarkTicks();
        int n = 0;
        AABB box = p.getBoundingBox().inflate(r);
        for (Mob mob : level.getEntitiesOfClass(Mob.class, box,
                m -> m.isAlive() && !m.isNoAi() && (m instanceof OrionMachine || Factions.isSporeMob(m)))) {
            if (mob.distanceToSqr(p) > r * r) continue;
            if (needSight && !mob.hasLineOfSight(p)) continue;
            if (mob instanceof OrionMachine m) {
                if (!Factions.canBeTarget(m, p)) continue;
                boolean knew = m.isMarked(p);
                m.mark(p, ticks);
                if (!knew) n++;
            } else {
                if (mob.getTarget() != null && mob.getTarget().isAlive() && mob.getTarget() != p) continue;
                boolean knew = mob.getTarget() == p;
                Infection.followBonus(mob);
                mob.setTarget(p);
                if (!knew) n++;
            }
        }
        if (n > 0 && (s == Signature.VEHICLE || s == Signature.AIR)) notice(level, p, s);
        return n;
    }

    private static void notice(ServerLevel level, ServerPlayer p, Signature s) {
        long now = level.getGameTime();
        if (NOTICED.getOrDefault(p.getUUID(), 0L) > now) return;
        NOTICED.put(p.getUUID(), now + VivaConfig.perceptionNoticeSeconds() * 20L);
        p.displayClientMessage(Component.translatable(s == Signature.VEHICLE ? "vivacore.army.heard.vehicle" : "vivacore.army.heard.air"), true);
    }

    /** Для тестов: сбросить паузу сообщений. */
    static void forget(LivingEntity p) {
        NOTICED.remove(p.getUUID());
    }

    public static void onServerStopped() {
        NOTICED.clear();
    }
}
