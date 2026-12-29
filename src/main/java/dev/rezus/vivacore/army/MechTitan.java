package dev.rezus.vivacore.army;

import dev.rezus.vivacore.VivaConfig;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.decoration.HangingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.VehicleEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.PlayState;
import software.bernie.geckolib.animation.RawAnimation;

/**
 * Мех-титан «Джауза» — рейдовый босс ОРИОНа ростом 30 блоков (модель art/titan/make_titan.py, масштаб 7,5).
 * Все числа — конфиг army.mech_titan.* (номера в «09 Тесты» нет — проверка: TitanGameTests).
 * <ul>
 *   <li>Урон с любой дистанции: титан сразу берёт обидчика в цель и либо идёт к нему, либо (луч готов и цель
 *       в beam.range) начинает зарядку.</li>
 *   <li>Луч: зарядка beam.chargeTicks со звуком и тонким лучом-прицелом, потом луч бьёт в последнее место, где титан
 *       видел цель (её транспорт — машину, самолёт, лодку — если цель в нём), сквозь блоки, beam.fireTicks тиков;
 *       урон раз в beam.hitIntervalTicks; купол щита Viva луч обрезает и греется. Потом перезарядка beam.cooldownTicks.</li>
 *   <li>Залп missiles.count самонаводящихся ракет из блоков на плечах.</li>
 *   <li>Топот: цель рядом и на земле — удар ногой, урон и отбрасывание вокруг ноги.</li>
 *   <li>Пулемёт на левой руке — только по летящей цели (элитры, полёт, летящий транспорт, высоко над землёй).</li>
 *   <li>Без заражённой версии; программа ОРИОНа его не отключает; без игроков не исчезает.</li>
 *   <li>Смерть: рассыпается (анимация death, взрывы и обломки 5 с), в конце — лут и опыт.</li>
 * </ul>
 */
public class MechTitan extends OrionMachine {
    public enum Phase { IDLE, CHARGING, FIRING }

    private static final EntityDataAccessor<Integer> PHASE = SynchedEntityData.defineId(MechTitan.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Vector3f> BEAM_END = SynchedEntityData.defineId(MechTitan.class, EntityDataSerializers.VECTOR3);

    private static final RawAnimation WALK = RawAnimation.begin().thenLoop("animation.mech_titan.walk");
    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("animation.mech_titan.idle");
    private static final RawAnimation CHARGE = RawAnimation.begin().thenLoop("animation.mech_titan.charge");
    private static final RawAnimation BEAM = RawAnimation.begin().thenLoop("animation.mech_titan.beam");
    private static final RawAnimation DEATH = RawAnimation.begin().thenPlayAndHold("animation.mech_titan.death");

    /** Правая стопа (px модели) — сюда бьёт топот. */
    private static final float[] STOMP_FOOT = {-9f, 0f, -3f};

    private final ServerBossEvent bossBar = new ServerBossEvent(getDisplayName(), BossEvent.BossBarColor.RED,
            BossEvent.BossBarOverlay.NOTCHED_10);

    int beamTimer;
    int beamCooldown;
    int missileCooldown;
    int missilesLeft;
    private int missileTimer;
    int stompCooldown;
    /** Тиков до удара ногой (−1 — топота нет). */
    int stompTimer = -1;
    private int gunCooldown;
    private int gunBurstLeft;
    private int gunBurstTimer;
    /** Последнее место, где титан видел цель (центр её транспорта, если она в нём). */
    @Nullable
    Vec3 lastSeen;
    /** Конец луча (зафиксирован в момент выстрела). */
    @Nullable
    Vec3 beamEnd;
    @Nullable
    private DamageSource pendingLoot;
    /** Клиент: тик, на котором сменилась фаза (для зарядки на рендере). */
    private int phaseChangedAt;

    public MechTitan(EntityType<? extends MechTitan> type, Level level, MachineType machine) {
        super(type, level, machine);
        this.xpReward = 500;
    }

    // ---------------------------------------------------------------- размеры

    /** GameTest: титан в 30 блоков не помещается в площадку теста — там он маленький (6 блоков, масштаб 1,5). */
    boolean compact() {
        return level() != null && level().getServer() instanceof net.minecraft.gametest.framework.GameTestServer;
    }

    @Override
    public net.minecraft.world.entity.EntityDimensions getDefaultDimensions(net.minecraft.world.entity.Pose pose) {
        if (compact()) return net.minecraft.world.entity.EntityDimensions.scalable(3f, 6f);
        return super.getDefaultDimensions(pose);
    }

    @Override
    public float modelScale() {
        return compact() ? 1.5f : super.modelScale();
    }

    @Override
    protected void applyConfig(boolean heal) {
        super.applyConfig(heal);
        setBase(Attributes.STEP_HEIGHT, VivaConfig.titanStepHeight());
    }

    // ---------------------------------------------------------------- синхронизация

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(PHASE, 0);
        builder.define(BEAM_END, new Vector3f());
    }

    public Phase phase() {
        return Phase.values()[Mth.clamp(entityData.get(PHASE), 0, Phase.values().length - 1)];
    }

    private void setPhase(Phase p) {
        entityData.set(PHASE, p.ordinal());
    }

    /** Конец луча (для рендера). */
    public Vec3 beamEndSynced() {
        Vector3f v = entityData.get(BEAM_END);
        return new Vec3(v.x, v.y, v.z);
    }

    /** Клиент: сколько тиков идёт текущая фаза. */
    public int phaseTicks() {
        return tickCount - phaseChangedAt;
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (PHASE.equals(key)) phaseChangedAt = tickCount;
    }

    /** Позиция лучевого ядра (ствол 0) с интерполяцией — для рендера. */
    public Vec3 coreAt(float partialTick) {
        return combat.muzzleAt(partialTick);
    }

    // ---------------------------------------------------------------- цели и урон

    /** Обидчика титан преследует далеко (army.mech_titan.pursuitRange). */
    @Override
    double keepRange() {
        return Math.max(super.keepRange(), VivaConfig.titanPursuitRange());
    }

    @Override
    protected void addMovementGoals() {
        goalSelector.addGoal(0, new StanceGoal(this));
        goalSelector.addGoal(1, new StrideGoal(this));
        goalSelector.addGoal(2, new PatrolGoal(this));
    }

    /** Ломает ли титан этот блок шагом: лес, листва, растения, стекло, рыхлая земля и песок; у скалы (stuck) — и камень. */
    static boolean crushable(BlockState state, net.minecraft.world.level.BlockGetter level, BlockPos pos, boolean hard) {
        if (state.isAir() || !state.getFluidState().isEmpty() || state.is(OrionProjectile.BLAST_PROOF)) return false;
        float speed = state.getDestroySpeed(level, pos);
        if (speed < 0) return false;
        if (softBlock(state) || state.is(net.minecraft.tags.BlockTags.LOGS) || state.is(net.minecraft.tags.BlockTags.MINEABLE_WITH_AXE)
                || state.is(net.minecraft.tags.BlockTags.IMPERMEABLE)) {
            return true; // стекло — в теге impermeable
        }
        return speed <= (hard ? VivaConfig.titanCrushHardness() : 0.8f);
    }

    /**
     * Проломить коробку перед титаном (на шаг вперёд, во весь рост выше stepHeight): только при vivaArmyGriefing,
     * через LivingDestroyBlockEvent (приваты и защита построек), без выпадения, не больше crushPerTick блоков.
     * @return сколько сломано
     */
    int crushAhead(Vec3 dir, boolean hard) {
        return crushAhead(this, dir, hard);
    }

    static int crushAhead(OrionMachine m, Vec3 dir, boolean hard) {
        if (!(m.level() instanceof ServerLevel server) || !ArmyRules.griefing(server)) return 0;
        AABB box = m.getBoundingBox().move(dir.x * 1.2, 0, dir.z * 1.2).deflate(0.05, 0, 0.05);
        double floor = m.getY() + (hard ? 0 : m.maxUpStep() + 0.5); // ниже — ступенька, её титан перешагнёт сам
        int limit = VivaConfig.titanCrushPerTick(), n = 0;
        for (BlockPos p : BlockPos.betweenClosed(Mth.floor(box.minX), Mth.floor(Math.max(box.minY, floor)), Mth.floor(box.minZ),
                Mth.floor(box.maxX), Mth.floor(box.maxY), Mth.floor(box.maxZ))) {
            if (n >= limit) break;
            BlockState state = server.getBlockState(p);
            if (!crushable(state, server, p, hard)) continue;
            if (!net.neoforged.neoforge.event.EventHooks.onEntityDestroyBlock(m, p, state)) continue;
            server.destroyBlock(p, false, m);
            n++;
        }
        return n;
    }

    /** Программа ОРИОНа рейдового босса не отключает — с ним надо справиться самим. */
    @Override
    protected void updateSleep() {
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    /**
     * Урон с любой дистанции: обидчик сразу становится целью; если луч готов и цель в его дальности — зарядка.
     * Падение, удушье в блоках, утопление и давка титану не страшны.
     */
    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (source.is(DamageTypeTags.IS_FALL) || source.is(DamageTypes.IN_WALL) || source.is(DamageTypes.CRAMMING)
                || source.is(DamageTypeTags.IS_DROWNING)) {
            return false;
        }
        boolean hurt = super.hurt(source, amount);
        if (hurt && isAlive() && source.getEntity() instanceof LivingEntity attacker && Factions.canBeTarget(this, attacker)
                && phase() == Phase.IDLE) {
            setTarget(attacker);
            if (beamCooldown <= 0 && stompTimer < 0 && distanceTo(attacker) <= VivaConfig.titanBeamRange()) {
                startCharge(attacker);
            }
        }
        return hurt;
    }

    /** Куда бьёт оружие: центр транспорта цели (машина, самолёт, лодка) или самой цели. */
    static Vec3 aimPoint(Entity target) {
        return target.getRootVehicle().getBoundingBox().getCenter();
    }

    /**
     * Цель «летит»: элитры или полёт игрока; либо её транспорт не на земле и под ним пусто на flyingHeight блоков.
     */
    static boolean airborne(Entity target, double flyingHeight) {
        return Tactics.airborne(target, flyingHeight);
    }

    // ---------------------------------------------------------------- тик

    @Override
    public void aiStep() {
        super.aiStep();
        if (level().isClientSide() || !isAlive()) return;
        bossBar.setProgress(getHealth() / getMaxHealth());
        if (tickCount % 20 == 0 && level() instanceof ServerLevel server) updateBossBar(server.players());
        if (!isNoAi()) titanTick();
        footsteps();
    }

    void titanTick() {
        if (beamCooldown > 0) beamCooldown--;
        if (missileCooldown > 0) missileCooldown--;
        if (stompCooldown > 0) stompCooldown--;
        if (gunCooldown > 0) gunCooldown--;
        LivingEntity target = getTarget();
        boolean valid = target != null && target.isAlive() && Factions.isTarget(this, target);
        // залп идёт до конца, даже если титан тем временем заряжает луч
        if (missilesLeft > 0 && --missileTimer <= 0) launchMissile(valid ? target : null);
        switch (phase()) {
            case CHARGING -> tickCharge(valid ? target : null);
            case FIRING -> tickFire();
            case IDLE -> {
                if (stompTimer >= 0) {
                    if (--stompTimer <= 0) {
                        stompTimer = -1;
                        stomp();
                    }
                    return;
                }
                if (!valid) {
                    gunBurstLeft = 0;
                    return;
                }
                double dist = distanceTo(target);
                if (stompCooldown <= 0 && canStomp(target)) {
                    startStomp();
                    return;
                }
                if (beamCooldown <= 0 && dist <= VivaConfig.titanBeamRange() && !canStomp(target)) {
                    startCharge(target);
                    return;
                }
                if (missilesLeft <= 0 && missileCooldown <= 0 && dist <= VivaConfig.titanMissileRange() && hasLineOfSight(target)) {
                    missilesLeft = VivaConfig.titanMissileCount();
                    missileTimer = 0;
                    missileCooldown = VivaConfig.titanMissileCooldown();
                    triggerAnim("attack", "missiles");
                }
                if (airborne(target, VivaConfig.titanFlyingHeight()) && dist <= VivaConfig.titanGunRange() && hasLineOfSight(target)) {
                    gunTick(target);
                } else {
                    gunBurstLeft = 0;
                }
            }
        }
    }

    // ---------------------------------------------------------------- луч

    void startCharge(LivingEntity target) {
        setPhase(Phase.CHARGING);
        beamTimer = VivaConfig.titanBeamChargeTicks();
        lastSeen = aimPoint(target);
        stompTimer = -1;
        gunBurstLeft = 0;
        setLaserTarget(target.getId());
        getNavigation().stop();
        sound(SoundEvents.WARDEN_SONIC_CHARGE, 0.5f);
        sound(SoundEvents.BEACON_ACTIVATE, 0.5f);
    }

    private void tickCharge(@Nullable LivingEntity target) {
        if (target != null && (hasLineOfSight(target) || distanceTo(target) < 12)) {
            lastSeen = aimPoint(target); // видит — ведёт прицел; спрятался — луч ударит туда, где видел в последний раз
            setLaserTarget(target.getId());
        } else {
            setLaserTarget(-1);
        }
        int total = VivaConfig.titanBeamChargeTicks();
        int done = total - beamTimer;
        if (done > 0 && done % 20 == 0) {
            sound(SoundEvents.BEACON_POWER_SELECT, 0.5f + 1.2f * done / Math.max(1, total));
        }
        if (level() instanceof ServerLevel server && tickCount % 2 == 0) {
            Vec3 core = combat.muzzle(0);
            double spread = 1.5 * (1.0 - (double) done / Math.max(1, total)) + 0.2;
            server.sendParticles(ParticleTypes.ELECTRIC_SPARK, core.x, core.y, core.z, 4, spread, spread, spread, 0.05);
        }
        if (--beamTimer <= 0) fireBeam();
    }

    void fireBeam() {
        Vec3 from = combat.muzzle(0);
        Vec3 aim = lastSeen != null ? lastSeen : from.add(getLookAngle().scale(32));
        Vec3 dir = aim.subtract(from);
        if (dir.lengthSqr() < 1e-6) dir = getLookAngle();
        beamEnd = aim.add(dir.normalize().scale(VivaConfig.titanBeamOvershoot()));
        entityData.set(BEAM_END, beamEnd.toVector3f());
        setLaserTarget(-1);
        setPhase(Phase.FIRING);
        beamTimer = VivaConfig.titanBeamFireTicks();
        sound(SoundEvents.WARDEN_SONIC_BOOM, 0.6f);
        sound(SoundEvents.GENERIC_EXPLODE.value(), 0.5f);
    }

    private void tickFire() {
        if (beamEnd == null) {
            endBeam();
            return;
        }
        Vec3 from = combat.muzzle(0);
        int elapsed = VivaConfig.titanBeamFireTicks() - beamTimer;
        if (elapsed % VivaConfig.titanBeamHitInterval() == 0 && level() instanceof ServerLevel server) {
            // купол щита Viva обрезает луч на границе и греется (как от пуль)
            Vec3 end = dev.rezus.vivacore.shield.Shields.clipShot(server, from, beamEnd);
            entityData.set(BEAM_END, end.toVector3f());
            beamHit(from, end);
            server.sendParticles(ParticleTypes.EXPLOSION, end.x, end.y, end.z, 2, 0.6, 0.6, 0.6, 0);
            sound(SoundEvents.BEACON_AMBIENT, 0.6f);
        }
        if (tickCount % 2 == 0 && level() instanceof ServerLevel server) {
            Vec3 end = beamEndSynced();
            server.sendParticles(ParticleTypes.LAVA, end.x, end.y, end.z, 3, 0.5, 0.3, 0.5, 0);
            server.sendParticles(ArmyParticles.SPARK.get(), end.x, end.y, end.z, 6, 0.6, 0.6, 0.6, 0.2);
        }
        if (--beamTimer <= 0) endBeam();
    }

    private void endBeam() {
        setPhase(Phase.IDLE);
        beamCooldown = VivaConfig.titanBeamCooldown();
        beamEnd = null;
    }

    /** Урон всем на отрезке луча (радиус beam.radius): живым не своей стороны и транспорту. @return сколько задето */
    int beamHit(Vec3 from, Vec3 to) {
        double r = VivaConfig.titanBeamRadius();
        LivingEntity target = getTarget();
        Entity targetRide = target != null ? target.getRootVehicle() : null;
        List<Entity> hit = new ArrayList<>();
        for (Entity e : level().getEntities(this, new AABB(from, to).inflate(r), e -> beamHittable(e, targetRide))) {
            AABB box = e.getBoundingBox().inflate(r);
            if (box.contains(from) || box.clip(from, to).isPresent()) hit.add(e);
        }
        for (Entity e : hit) {
            beamHurt(e);
            e.igniteForSeconds(2f);
        }
        combat.shotsFired++;
        return hit.size();
    }

    /** Урон луча. Игроку — доля полного здоровья мимо брони, чтобы броня поздних стадий луч не обесценивала (решение Батыра 30.12). */
    static final net.minecraft.resources.ResourceKey<net.minecraft.world.damagesource.DamageType> BEAM_DAMAGE = net.minecraft.resources.ResourceKey.create(
            net.minecraft.core.registries.Registries.DAMAGE_TYPE, net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(dev.rezus.vivacore.VivaCore.MOD_ID, "titan_beam"));

    /** Одно попадание луча. */
    void beamHurt(Entity e) {
        if (e instanceof net.minecraft.world.entity.player.Player p) {
            p.hurt(damageSources().source(BEAM_DAMAGE, this), (float) (p.getMaxHealth() * VivaConfig.titanBeamPlayerShare() * VivaConfig.titanBeamHitInterval() / 20));
        } else {
            e.hurt(damageSources().mobAttack(this), (float) VivaConfig.titanBeamDamage());
        }
    }

    private boolean beamHittable(Entity e, @Nullable Entity targetRide) {
        if (e == this || !e.isAlive() || Factions.sameSide(this, e) || e instanceof HangingEntity) return false;
        if (e instanceof LivingEntity) return Factions.canBeTarget(this, e);
        return e instanceof VehicleEntity || e.isVehicle() || e == targetRide;
    }

    // ---------------------------------------------------------------- ракеты

    private void launchMissile(@Nullable LivingEntity target) {
        int count = VivaConfig.titanMissileCount();
        int index = count - missilesLeft;
        missilesLeft--;
        missileTimer = VivaConfig.titanMissileInterval();
        if (!(level() instanceof ServerLevel server)) return;
        Vec3 from = combat.muzzle(1 + index % 6);
        if (!ArmyLimits.canSpawnProjectile(server, from)) return;
        float yaw = yBodyRot * Mth.DEG_TO_RAD;
        Vec3 forward = new Vec3(-Mth.sin(yaw), 0, Mth.cos(yaw));
        Vec3 dir = new Vec3(0, 1, 0).add(forward.scale(0.45))
                .add((getRandom().nextDouble() - 0.5) * 0.3, 0, (getRandom().nextDouble() - 0.5) * 0.3).normalize();
        OrionProjectile p = OrionProjectile.create(server, this, OrionProjectile.Kind.MISSILE,
                (float) VivaConfig.titanMissileDamage(), (float) VivaConfig.titanMissilePower());
        if (target != null) {
            p.homing(target, VivaConfig.titanMissileLifetime(), VivaConfig.titanMissileTurn(), VivaConfig.titanMissileHomingDelay());
        } else {
            p.homing(null, VivaConfig.titanMissileLifetime(), 0, 0);
        }
        p.setPos(from);
        p.setDeltaMovement(dir.scale(VivaConfig.titanMissileSpeed()));
        server.addFreshEntity(p);
        server.sendParticles(ArmyParticles.MUZZLE_FLASH.get(), from.x, from.y, from.z, 1, 0, 0, 0, 0);
        server.sendParticles(ParticleTypes.CLOUD, from.x, from.y, from.z, 4, 0.3, 0.3, 0.3, 0.02);
        sound(SoundEvents.FIREWORK_ROCKET_LAUNCH, 0.6f);
        combat.shotsFired++;
    }

    // ---------------------------------------------------------------- топот

    boolean canStomp(LivingEntity target) {
        double dx = target.getX() - getX(), dz = target.getZ() - getZ();
        double trigger = VivaConfig.titanStompTrigger() * (compact() ? 0.3 : 1.0);
        return dx * dx + dz * dz <= trigger * trigger && Math.abs(target.getY() - getY()) < 4
                && !airborne(target, VivaConfig.titanFlyingHeight());
    }

    private void startStomp() {
        stompTimer = VivaConfig.titanStompWindup();
        stompCooldown = VivaConfig.titanStompCooldown();
        getNavigation().stop();
        triggerAnim("attack", "stomp");
        sound(SoundEvents.IRON_GOLEM_ATTACK, 0.4f);
    }

    /** Удар ногой: урон и отбрасывание всем не своей стороны у земли в радиусе stomp.radius. @return сколько задето */
    int stomp() {
        Vec3 foot = combat.point(STOMP_FOOT[0], STOMP_FOOT[1], STOMP_FOOT[2]);
        double r = VivaConfig.titanStompRadius() * (compact() ? 0.3 : 1.0);
        int n = 0;
        for (LivingEntity e : level().getEntitiesOfClass(LivingEntity.class, new AABB(foot, foot).inflate(r, 3, r),
                e -> e != this && Factions.canBeTarget(this, e))) {
            double dx = e.getX() - foot.x, dz = e.getZ() - foot.z;
            double d = Math.sqrt(dx * dx + dz * dz);
            if (d > r || Math.abs(e.getY() - foot.y) > 3) continue;
            double k = d <= r * 0.5 ? 1.0 : 1.0 - 0.5 * (d - r * 0.5) / (r * 0.5);
            e.hurt(damageSources().mobAttack(this), (float) (VivaConfig.titanStompDamage() * k));
            Vec3 push = d < 1e-3 ? new Vec3(1, 0, 0) : new Vec3(dx / d, 0, dz / d);
            double kb = VivaConfig.titanStompKnockback() * k;
            e.push(push.x * kb, 0.5 + 0.3 * kb, push.z * kb);
            e.hurtMarked = true;
            n++;
        }
        if (level() instanceof ServerLevel server) {
            BlockState ground = server.getBlockState(net.minecraft.core.BlockPos.containing(foot.x, foot.y - 0.5, foot.z));
            if (ground.isAir()) ground = Blocks.DIRT.defaultBlockState();
            var dust = new BlockParticleOption(ParticleTypes.BLOCK, ground);
            for (int i = 0; i < 48; i++) {
                double a = i * Math.PI * 2 / 48, rr = r * (0.4 + 0.6 * getRandom().nextDouble());
                server.sendParticles(dust, foot.x + Math.cos(a) * rr, foot.y + 0.2, foot.z + Math.sin(a) * rr, 3, 0.3, 0.1, 0.3, 0.15);
            }
            server.sendParticles(ParticleTypes.EXPLOSION, foot.x, foot.y + 0.5, foot.z, 3, 1.5, 0.3, 1.5, 0);
        }
        sound(SoundEvents.GENERIC_EXPLODE.value(), 0.5f);
        sound(SoundEvents.ANVIL_LAND, 0.4f);
        combat.shotsFired++;
        return n;
    }

    // ---------------------------------------------------------------- пулемёт

    private void gunTick(LivingEntity target) {
        if (gunBurstLeft > 0) {
            if (--gunBurstTimer <= 0) {
                fireGun(target);
                gunBurstLeft--;
                gunBurstTimer = VivaConfig.machineBurstGap(machine);
            }
        } else if (gunCooldown <= 0) {
            gunBurstLeft = VivaConfig.machineBurst(machine);
            gunBurstTimer = 0;
            gunCooldown = VivaConfig.machineCooldown(machine);
            triggerAnim("attack", "gun");
        }
    }

    private void fireGun(LivingEntity target) {
        if (!(level() instanceof ServerLevel server)) return;
        Vec3 from = combat.muzzle(7);
        Vec3 dir = aimPoint(target).subtract(from);
        Hitscan.fire(server, this, from, Hitscan.spread(getRandom(), dir, VivaConfig.machineSpread(machine)),
                VivaConfig.titanGunRange(), (float) VivaConfig.machineDamage(machine), null, ArmyNetwork.KIND_BULLET);
        server.sendParticles(ArmyParticles.MUZZLE_FLASH.get(), from.x, from.y, from.z, 1, 0, 0, 0, 0);
        level().playSound(null, from.x, from.y, from.z, SoundEvents.IRON_GOLEM_HURT, SoundSource.HOSTILE,
                (float) Math.min(4.0, VivaConfig.titanSoundVolume()), 1.8f);
        combat.shotsFired++;
    }

    // ---------------------------------------------------------------- шаги, звук, полоса босса

    private void footsteps() {
        if (tickCount % 30 != 0 || !onGround() || position().distanceToSqr(xo, yo, zo) < 1e-4) return;
        sound(SoundEvents.IRON_GOLEM_STEP, 0.35f);
        if (level() instanceof ServerLevel server) {
            BlockState ground = server.getBlockState(blockPosition().below());
            if (!ground.isAir()) {
                Vec3 foot = combat.point((tickCount / 30) % 2 == 0 ? -9f : 9f, 0f, -3f);
                server.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, ground), foot.x, foot.y + 0.1, foot.z,
                        20, 1.5, 0.1, 1.5, 0.1);
            }
        }
    }

    @Override
    protected void playStepSound(net.minecraft.core.BlockPos pos, BlockState state) {
        // шаги — свои, раз в шаг модели (footsteps)
    }

    private void sound(SoundEvent event, float pitch) {
        level().playSound(null, getX(), getY(0.6), getZ(), event, SoundSource.HOSTILE,
                (float) VivaConfig.titanSoundVolume(), pitch);
    }

    /** Полоса здоровья — игрокам в радиусе bossBarRange (candidates — игроки мира). */
    void updateBossBar(List<ServerPlayer> candidates) {
        double r = VivaConfig.titanBossBarRange();
        for (ServerPlayer p : List.copyOf(bossBar.getPlayers())) {
            if (p.level() != level() || p.distanceToSqr(this) > r * r || !p.isAlive()) bossBar.removePlayer(p);
        }
        for (ServerPlayer p : candidates) {
            if (p.distanceToSqr(this) <= r * r && p.isAlive()) bossBar.addPlayer(p);
        }
    }

    /** Для тестов: видит ли игрок полосу здоровья. */
    boolean bossBarShows(ServerPlayer p) {
        return bossBar.getPlayers().contains(p);
    }

    @Override
    public void setCustomName(@Nullable Component name) {
        super.setCustomName(name);
        bossBar.setName(getDisplayName());
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (hasCustomName()) bossBar.setName(getDisplayName());
        beamCooldown = tag.getInt("vivacore:beam_cooldown");
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("vivacore:beam_cooldown", beamCooldown);
    }

    @Override
    public void remove(RemovalReason reason) {
        bossBar.removeAllPlayers();
        super.remove(reason);
    }

    // ---------------------------------------------------------------- смерть: рассыпается, потом лут

    /** Лут и опыт — в конце обрушения (tickDeath), а не в момент смерти. */
    @Override
    protected void dropAllDeathLoot(ServerLevel level, DamageSource source) {
        pendingLoot = source;
    }

    @Override
    protected void tickDeath() {
        deathTime++;
        if (!(level() instanceof ServerLevel server) || isRemoved()) return;
        bossBar.setProgress(0f);
        AABB box = getBoundingBox();
        if (deathTime % 6 == 0 && deathTime < machine.deathTicks) {
            double x = Mth.lerp(getRandom().nextDouble(), box.minX, box.maxX);
            double y = Mth.lerp(getRandom().nextDouble() * Math.max(0.2, 1.0 - deathTime / (double) machine.deathTicks), box.minY, box.maxY);
            double z = Mth.lerp(getRandom().nextDouble(), box.minZ, box.maxZ);
            server.sendParticles(ParticleTypes.EXPLOSION, x, y, z, 2, 0.5, 0.5, 0.5, 0);
            server.sendParticles(ArmyParticles.DEBRIS.get(), x, y, z, 12, 1.0, 1.0, 1.0, 0.2);
            server.sendParticles(ArmyParticles.SPARK.get(), x, y, z, 8, 0.6, 0.6, 0.6, 0.15);
            server.playSound(null, x, y, z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE,
                    (float) Math.max(1.0, VivaConfig.titanSoundVolume() * 0.5), 0.6f + getRandom().nextFloat() * 0.3f);
        }
        if (deathTime >= machine.deathTicks) {
            Vec3 c = box.getCenter();
            var plate = new BlockParticleOption(ParticleTypes.BLOCK, Blocks.IRON_BLOCK.defaultBlockState());
            server.sendParticles(plate, c.x, box.minY + 1, c.z, 300, box.getXsize() * 0.4, 1.0, box.getZsize() * 0.4, 0.3);
            server.sendParticles(ArmyParticles.DEBRIS.get(), c.x, box.minY + 2, c.z, 120, box.getXsize() * 0.4, 1.5, box.getZsize() * 0.4, 0.3);
            server.sendParticles(ParticleTypes.EXPLOSION_EMITTER, c.x, box.minY + 2, c.z, 1, 0, 0, 0, 0);
            server.playSound(null, c.x, box.minY + 2, c.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE,
                    (float) VivaConfig.titanSoundVolume(), 0.45f);
            if (pendingLoot != null) {
                super.dropAllDeathLoot(server, pendingLoot);
                pendingLoot = null;
            }
            server.broadcastEntityEvent(this, (byte) 60);
            remove(RemovalReason.KILLED);
        }
    }

    // ---------------------------------------------------------------- GeckoLib

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "main", 5, state -> {
            MechTitan t = state.getAnimatable();
            if (t.isDeadOrDying()) return state.setAndContinue(DEATH);
            if (t.isNoAi()) return PlayState.STOP;
            switch (t.phase()) {
                case CHARGING -> {
                    return state.setAndContinue(CHARGE);
                }
                case FIRING -> {
                    return state.setAndContinue(BEAM);
                }
                default -> {
                }
            }
            double moved = t.position().distanceToSqr(t.xo, t.yo, t.zo);
            return state.setAndContinue(moved > 1.0e-4 ? WALK : IDLE);
        }));
        AnimationController<MechTitan> attack = new AnimationController<>(this, "attack", 0, state -> PlayState.STOP);
        for (String name : new String[] {"stomp", "missiles", "gun"}) {
            attack.triggerableAnim(name, RawAnimation.begin().thenPlay("animation.mech_titan." + name));
        }
        controllers.add(attack);
    }

    // ---------------------------------------------------------------- стойка во время луча и топота

    /**
     * Шаг титана: к цели напрямую, без поиска пути (путь для хитбокса 10×30 почти никогда не строится — титан стоял).
     * Лес, листву, стекло и рыхлую землю на пути проламывает; упёрся (за 20 тиков прошёл меньше 0,5 блока) — обходит
     * под углом ±60° и при vivaArmyGriefing ломает перед собой и камень (до crushHardness). Цель на земле — подходит
     * на топот, летящая — на 24 блока. Номера в «09 Тесты» нет — TitanGameTests.titanCrushesForest.
     */
    static final class StrideGoal extends Goal {
        private final MechTitan t;
        private Vec3 lastPos = Vec3.ZERO;
        private int checkIn = 20, sidestep, stuckCount;
        private double sideSign = 1;

        StrideGoal(MechTitan t) {
            this.t = t;
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            return t.getTarget() != null && t.getTarget().isAlive();
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void start() {
            lastPos = t.position();
            checkIn = 20;
            stuckCount = 0;
        }

        @Override
        public void tick() {
            LivingEntity target = t.getTarget();
            if (target == null) return;
            t.getLookControl().setLookAt(target, 30f, 30f);
            t.getNavigation().stop();
            double dx = target.getX() - t.getX(), dz = target.getZ() - t.getZ();
            double flat = Math.sqrt(dx * dx + dz * dz);
            double stop = airborne(target, VivaConfig.titanFlyingHeight()) ? 24 : VivaConfig.titanStompTrigger() * 0.7;
            if (flat <= stop) {
                lastPos = t.position();
                checkIn = 20;
                return;
            }
            Vec3 dir = new Vec3(dx / flat, 0, dz / flat);
            if (sidestep > 0) {
                sidestep--;
                double a = Math.toRadians(60) * sideSign;
                dir = new Vec3(dir.x * Math.cos(a) - dir.z * Math.sin(a), 0, dir.x * Math.sin(a) + dir.z * Math.cos(a));
            }
            Vec3 to = t.position().add(dir.scale(4));
            t.getMoveControl().setWantedPosition(to.x, t.getY(), to.z, 1.0);
            if (t.tickCount % 4 == 0) t.crushAhead(dir, false);
            if (--checkIn <= 0) {
                checkIn = 20;
                boolean stuck = t.position().distanceToSqr(lastPos) < 0.25;
                lastPos = t.position();
                if (stuck) {
                    stuckCount++;
                    t.crushAhead(dir, true); // скала — ломает и камень (при vivaArmyGriefing)
                    if (sidestep <= 0) {
                        sidestep = 60;
                        sideSign = stuckCount % 2 == 0 ? -1 : 1;
                    }
                } else {
                    stuckCount = 0;
                }
            }
        }
    }

    /** Пока титан заряжает, стреляет лучом или топает — стоит и разворачивается к точке прицела. */
    static final class StanceGoal extends Goal {
        private final MechTitan t;

        StanceGoal(MechTitan t) {
            this.t = t;
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK, Flag.JUMP));
        }

        @Override
        public boolean canUse() {
            return t.phase() != Phase.IDLE || t.stompTimer >= 0;
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void tick() {
            t.getNavigation().stop();
            t.setZza(0);
            if (t.phase() != Phase.CHARGING || t.lastSeen == null) return; // во время луча прицел зафиксирован
            double dx = t.lastSeen.x - t.getX(), dz = t.lastSeen.z - t.getZ();
            float want = (float) (Mth.atan2(dz, dx) * Mth.RAD_TO_DEG) - 90f;
            float yaw = Mth.approachDegrees(t.getYRot(), want, 4f);
            t.setYRot(yaw);
            t.setYBodyRot(yaw);
            t.setYHeadRot(yaw);
            t.getLookControl().setLookAt(t.lastSeen.x, t.lastSeen.y, t.lastSeen.z, 30f, 30f);
        }
    }
}
