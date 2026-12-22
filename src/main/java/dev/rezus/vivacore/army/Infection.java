package dev.rezus.vivacore.army;

import dev.rezus.vivacore.VivaConfig;
import dev.rezus.vivacore.VivaCore;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

/**
 * Заражение воюет на уровне ОРИОНа (army.infection_tactics):
 * <ul>
 *   <li>удар издалека: моб Spore, которого ранил кто-то вне его обзора, сразу берёт обидчика целью и поднимает мобов
 *       Spore рядом (им — бонус к дальности преследования), заражённые машины — то же через {@link OrionMachine#mark};</li>
 *   <li>по летящим: заражённые машины и мобы Spore стреляют споровыми снарядами (самонаведение) — попадание сбивает с элитр,
 *       не даёт раскрыть их снова и глушит летящий транспорт, как ЭМИ ОРИОНа ({@link Emp}).</li>
 * </ul>
 * Номера в «09 Тесты» нет — проверка: InfectionGameTests.
 */
public final class Infection {
    private Infection() {}

    private static final ResourceLocation FOLLOW_BONUS = ResourceLocation.fromNamespaceAndPath(VivaCore.MOD_ID, "spore_alert_follow");
    /** Стрелок (машина или моб Spore) → тик, когда может стрелять снова. */
    private static final Map<UUID, Long> COOLDOWN = new HashMap<>();

    // ---------------------------------------------------------------- удар издалека

    /** Обидчик ударил моба Spore: этот моб и мобы Spore рядом знают, где он. */
    public static void onIncomingDamage(LivingIncomingDamageEvent event) {
        if (!(event.getEntity().level() instanceof ServerLevel level) || !VivaConfig.tacticsFarAggro()) return;
        LivingEntity victim = event.getEntity();
        if (!Factions.isSporeMob(victim) || !(event.getSource().getEntity() instanceof LivingEntity attacker)) return;
        if (Factions.isSporeMob(attacker) || Factions.isInfected(attacker)) return;
        if (attacker instanceof Player p && dev.rezus.vivacore.builder.Builder.untouchable(p)) return;
        alertSpore(level, victim.position(), attacker);
        // и заражённые машины рядом
        OrionMachine.markAll(level, victim.position(), VivaConfig.tacticsFarAggroRange(), attacker, VivaConfig.armyGrudgeTicks(), true);
    }

    /** Мобы Spore в радиусе sporeAlertRange от center берут attacker целью. @return сколько поднято */
    public static int alertSpore(ServerLevel level, Vec3 center, LivingEntity attacker) {
        double r = VivaConfig.infectionSporeAlert();
        if (r <= 0) return 0;
        int n = 0;
        for (Mob mob : level.getEntitiesOfClass(Mob.class, new AABB(center, center).inflate(r), Factions::isSporeMob)) {
            if (!mob.isAlive() || mob.isNoAi()) continue;
            followBonus(mob);
            mob.setTarget(attacker);
            n++;
        }
        return n;
    }

    /** Мобу Spore — запас дальности преследования (иначе ванильный моб бросает цель за followRange). */
    static void followBonus(Mob mob) {
        var follow = mob.getAttribute(Attributes.FOLLOW_RANGE);
        if (follow != null && VivaConfig.infectionFollowBonus() > 0) {
            follow.addOrUpdateTransientModifier(new AttributeModifier(FOLLOW_BONUS, VivaConfig.infectionFollowBonus(),
                    AttributeModifier.Operation.ADD_VALUE));
        }
    }

    // ---------------------------------------------------------------- по летящим

    /** Раз в секунду (Army.onServerTick): по каждому летящему игроку стреляют заражённые рядом. */
    public static void tick(MinecraftServer server) {
        if (!VivaConfig.infectionAntiAir()) return;
        for (ServerLevel level : server.getAllLevels()) for (ServerPlayer p : level.players()) {
            if (dev.rezus.vivacore.builder.Builder.untouchable(p) || !p.isAlive()) continue;
            if (!Tactics.airborne(p, VivaConfig.titanFlyingHeight())) continue;
            antiAir(p.serverLevel(), p);
        }
    }

    /** Залп спорами по летящему игроку. @return сколько снарядов выпущено */
    public static int antiAir(ServerLevel level, Player target) {
        double r = VivaConfig.infectionRange();
        long now = level.getGameTime();
        Entity aim = target.getRootVehicle();
        List<Mob> shooters = new ArrayList<>(level.getEntitiesOfClass(Mob.class, aim.getBoundingBox().inflate(r),
                m -> m.isAlive() && !m.isNoAi() && (Factions.isInfected(m) || Factions.isSporeMob(m))
                        && COOLDOWN.getOrDefault(m.getUUID(), 0L) <= now && m.distanceTo(aim) <= r && m.hasLineOfSight(aim)));
        shooters.sort(java.util.Comparator.comparingDouble(m -> m.distanceToSqr(aim)));
        int fired = 0;
        for (Mob m : shooters) {
            if (fired >= VivaConfig.infectionShooters()) break;
            if (!ArmyLimits.canSpawnProjectile(level, m.position())) break;
            launch(level, m, target);
            COOLDOWN.put(m.getUUID(), now + VivaConfig.infectionCooldown());
            fired++;
        }
        if (COOLDOWN.size() > 4096) COOLDOWN.values().removeIf(t -> t <= now);
        return fired;
    }

    static OrionProjectile launch(ServerLevel level, Mob shooter, Player target) {
        Vec3 from = shooter.getEyePosition();
        Entity aim = target.getRootVehicle();
        Vec3 dir = aim.getBoundingBox().getCenter().subtract(from).normalize();
        OrionProjectile p = OrionProjectile.create(level, shooter, OrionProjectile.Kind.SPORE, (float) VivaConfig.infectionDamage(), 0f);
        p.homing(target, 100, VivaConfig.infectionTurn(), 0);
        p.setPos(from.add(dir.scale(Math.max(0.6, shooter.getBbWidth() * 0.6))));
        p.setDeltaMovement(dir.scale(VivaConfig.infectionSpeed()));
        level.addFreshEntity(p);
        level.playSound(null, from.x, from.y, from.z, SoundEvents.SLIME_ATTACK, SoundSource.HOSTILE, 1.5f, 0.6f);
        return p;
    }

    /** Попадание обломка босса: урон, сбивает с элитр. */
    static void debrisHit(ServerLevel level, Entity hit, Entity owner, float damage) {
        knockDown(level, hit, owner, damage, "vivacore.army.debris");
        Vec3 at = hit.getBoundingBox().getCenter();
        level.sendParticles(ArmyParticles.DEBRIS.get(), at.x, at.y, at.z, 12, 0.4, 0.4, 0.4, 0.1);
    }

    /** Попадание спор: урон, сбивает с элитр (как ЭМИ). */
    static void sporeHit(ServerLevel level, Entity hit, Entity owner, float damage) {
        knockDown(level, hit, owner, damage, "vivacore.army.spores");
        Vec3 at = hit.getBoundingBox().getCenter();
        level.sendParticles(ParticleTypes.SPORE_BLOSSOM_AIR, at.x, at.y, at.z, 30, 0.6, 0.6, 0.6, 0.02);
        level.sendParticles(ParticleTypes.CRIMSON_SPORE, at.x, at.y, at.z, 20, 0.6, 0.6, 0.6, 0.02);
    }

    private static void knockDown(ServerLevel level, Entity hit, Entity owner, float damage, String message) {
        Entity root = hit.getRootVehicle();
        Player rider = hit instanceof Player p ? p : (root.getFirstPassenger() instanceof Player p2 ? p2 : null);
        if (hit instanceof LivingEntity l) {
            l.hurt(level.damageSources().mobProjectile(owner, owner instanceof LivingEntity ol ? ol : null), damage);
        }
        // игрока на элитрах споры сбивают; транспорт не глушат (решение Батыра 16.12) — по пилоту только урон
        if (rider != null && rider.isFallFlying()) {
            rider.stopFallFlying();
            Emp.jam(level, rider, level.getGameTime() + VivaConfig.tacticsEmpJamTicks());
            if (VivaConfig.tacticsEmpSlowFalling()) {
                rider.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, VivaConfig.tacticsEmpJamTicks() + 40, 0));
            }
            rider.addEffect(new MobEffectInstance(MobEffects.CONFUSION, 80, 0));
            if (rider instanceof ServerPlayer sp) sp.displayClientMessage(Component.translatable(message), true);
        }
    }

    public static void onServerStopped() {
        COOLDOWN.clear();
    }
}
