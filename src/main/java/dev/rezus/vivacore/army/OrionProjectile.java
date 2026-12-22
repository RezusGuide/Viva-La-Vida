package dev.rezus.vivacore.army;

import dev.rezus.vivacore.VivaConfig;
import dev.rezus.vivacore.VivaCore;
import javax.annotation.Nullable;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Снаряд машин ОРИОНа (задача 7). Летит по прямой без гравитации, живёт 100 тиков.
 * <ul>
 *   <li>BULLET — пуля: бьёт сущность, о блок гаснет (искры). Блоки не ломает и сквозь них не летит.</li>
 *   <li>PIERCING — сквозная (правило vivaArmyGriefing выключено): проходит до army.griefing.pierceBlocks
 *       лёгких блоков (тег vivacore:pierceable) и бьёт того, кто за стеной; блоки vivacore:blast_proof
 *       и все прочие её останавливают. Блоки не ломает.</li>
 *   <li>SHELL / ROCKET — взрывной (снаряд танка / ракета вертолёта): обычный ванильный взрыв с ломанием блоков
 *       (ExplosionInteraction.TNT — от mobGriefing не зависит; разрешает его наше правило vivaArmyGriefing).
 *       Ванильный взрыв проходит через ExplosionEvent.Detonate — приват OPAC вычищает из него свои блоки.</li>
 *   <li>MISSILE — самонаводящаяся ракета мех-титана: сначала летит по пуску, потом поворачивает к цели (к её
 *       транспорту, если цель в нём) не больше чем на turnDegrees за тик; взрывается как ROCKET.</li>
 * </ul>
 * Своих (та же сторона) не задевает.
 */
public class OrionProjectile extends Projectile {
    /** BOMB — бомба вертолёта-босса (падает, взрывается через запал после падения); SPORE — споровый снаряд заражения; DEBRIS — обломок, брошенный боссом события ({@link Reach}). */
    public enum Kind { BULLET, PIERCING, SHELL, ROCKET, MISSILE, BOMB, SPORE, DEBRIS }

    public static final TagKey<Block> PIERCEABLE = TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath(VivaCore.MOD_ID, "pierceable"));
    public static final TagKey<Block> BLAST_PROOF = TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath(VivaCore.MOD_ID, "blast_proof"));

    private static final EntityDataAccessor<Integer> KIND = SynchedEntityData.defineId(OrionProjectile.class, EntityDataSerializers.INT);
    private static final int LIFETIME = 100;

    private float damage;
    private float explosionPower;
    private ShotTrace.Pierce pierce = new ShotTrace.Pierce(0);
    /** Участок, в котором снаряд учтён в лимите ArmyLimits (null — не учтён). */
    private String countedSector;
    /** Самонаведение (MISSILE): цель, время жизни, поворот за тик, задержка до наведения. */
    @Nullable
    private Entity homing;
    private int lifetime = LIFETIME;
    private double turnDegrees;
    private int homingDelay;
    /** Бомба: тиков до взрыва после падения; −1 — ещё летит. */
    private int fuse = -1;
    private int fuseTicks = 20;

    public OrionProjectile(EntityType<? extends OrionProjectile> type, Level level) {
        super(type, level);
        setNoGravity(true);
    }

    public static OrionProjectile create(Level level, LivingEntity owner, Kind kind, float damage, float explosionPower) {
        OrionProjectile p = new OrionProjectile(ArmyEntities.PROJECTILE.get(), level);
        p.setOwner(owner);
        p.entityData.set(KIND, kind.ordinal());
        p.damage = damage;
        p.explosionPower = explosionPower;
        p.pierce = new ShotTrace.Pierce(kind == Kind.PIERCING ? VivaConfig.armyPierceBlocks() : 0);
        return p;
    }

    /**
     * Бомба (Kind.BOMB): падает с ускорением, на земле или в воде взрывается через fuseTicks. Номера в «09 Тесты» нет —
     * GunshipGameTests.bombFuse.
     */
    public OrionProjectile bomb(int fuseTicks) {
        this.fuseTicks = fuseTicks;
        this.lifetime = 600;
        setNoGravity(false);
        return this;
    }

    /** Бомба упала и горит запал. */
    public boolean landed() {
        return fuse >= 0;
    }

    /** Ракета титана наводится на цель (номера в «09 Тесты» нет — TitanGameTests.missileTurnsToTarget). */
    public OrionProjectile homing(Entity target, int lifetime, double turnDegrees, int delay) {
        this.homing = target;
        this.lifetime = lifetime;
        this.turnDegrees = turnDegrees;
        this.homingDelay = delay;
        return this;
    }

    @Nullable
    public Entity homingTarget() {
        return homing;
    }

    /**
     * Повернуть скорость к направлению toTarget не больше чем на maxDegrees, сохранив модуль (номера в «09 Тесты»
     * нет — TitanGameTests.missileTurnsToTarget).
     */
    public static Vec3 steer(Vec3 velocity, Vec3 toTarget, double maxDegrees) {
        double speed = velocity.length();
        if (speed < 1e-6 || toTarget.lengthSqr() < 1e-6) return velocity;
        Vec3 a = velocity.scale(1 / speed), b = toTarget.normalize();
        double angle = Math.acos(Math.max(-1, Math.min(1, a.dot(b))));
        double max = Math.toRadians(maxDegrees);
        if (angle <= max) return b.scale(speed);
        // сферическая интерполяция на долю max/angle
        double t = max / angle, sin = Math.sin(angle);
        if (sin < 1e-6) return velocity; // ровно назад — повернуть некуда однозначно
        Vec3 dir = a.scale(Math.sin((1 - t) * angle) / sin).add(b.scale(Math.sin(t * angle) / sin));
        return dir.normalize().scale(speed);
    }

    public Kind kind() {
        return Kind.values()[Math.max(0, Math.min(Kind.values().length - 1, entityData.get(KIND)))];
    }

    public float damage() {
        return damage;
    }

    public Set<BlockPos> piercedBlocks() {
        return Set.copyOf(pierce.pierced());
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(KIND, 0);
    }

    /** Замер (только dev-бенч): суммарное время тиков снарядов. */
    public static long tickNanos;

    @Override
    public void tick() {
        long t0 = Hitscan.STATS ? System.nanoTime() : 0;
        try {
            tickInner();
        } finally {
            if (Hitscan.STATS) tickNanos += System.nanoTime() - t0;
        }
    }

    private void tickInner() {
        super.tick();
        Vec3 from = position();
        Vec3 velocity = getDeltaMovement();
        Vec3 to = from.add(velocity);
        if (kind() == Kind.MISSILE && level().isClientSide() && tickCount % 2 == 0) {
            level().addParticle(net.minecraft.core.particles.ParticleTypes.CAMPFIRE_COSY_SMOKE, from.x, from.y, from.z, 0, 0.01, 0);
        }
        if (kind() == Kind.SPORE && level().isClientSide()) {
            level().addParticle(net.minecraft.core.particles.ParticleTypes.SPORE_BLOSSOM_AIR, from.x, from.y, from.z, 0, 0, 0);
        }
        if (kind() == Kind.BOMB) {
            bombTick(from, velocity);
            return;
        }
        if (!level().isClientSide()) {
            // ракета в воде детонирует сразу (номера в «09 Тесты» нет — GunshipGameTests.missileWater)
            if (kind() == Kind.MISSILE && (isInWater() || level().getFluidState(BlockPos.containing(to)).is(net.minecraft.tags.FluidTags.WATER))) {
                explode(position());
                discard();
                return;
            }
            if (tickCount > lifetime) {
                if (kind() == Kind.MISSILE) explode(position()); // ракета титана не исчезает молча
                discard();
                return;
            }
            if ((kind() == Kind.MISSILE || kind() == Kind.SPORE || kind() == Kind.DEBRIS) && homing != null && tickCount > homingDelay) {
                if (homing.isRemoved() || (homing instanceof LivingEntity l && !l.isAlive())) {
                    homing = null;
                } else {
                    Entity aim = homing.getRootVehicle();
                    Vec3 toAim = aim.getBoundingBox().getCenter().subtract(position());
                    velocity = steer(velocity, toAim, turnDegrees);
                    setDeltaMovement(velocity);
                    to = from.add(velocity);
                }
            }
            if (flak != null && flak.isAlive() && near(from, to, flak)) {
                explode(to);
                discard();
                return;
            }
            BlockHitResult blockHit = traceBlocks(level(), from, to);
            Vec3 end = blockHit != null ? blockHit.getLocation() : to;
            EntityHitResult entityHit = ProjectileUtil.getEntityHitResult(level(), this, from, end,
                    getBoundingBox().expandTowards(velocity).inflate(1.0), this::canHitEntity);
            if (entityHit != null) {
                hitEntity(entityHit);
                return;
            }
            if (blockHit != null) {
                hitBlock(blockHit);
                return;
            }
        }
        setPos(to);
        if (velocity.horizontalDistanceSqr() > 1e-7) {
            setYRot((float) (Math.atan2(velocity.x, velocity.z) * (180 / Math.PI)));
        }
    }

    /** Снаряд танка по летящему: рвётся, пролетая рядом, — прямое попадание по элитрам почти невозможно. */
    @Nullable
    private Entity flak;
    private static final double FLAK_RADIUS = 2.5;

    OrionProjectile flak(Entity target) {
        flak = target;
        return this;
    }

    private static boolean near(Vec3 from, Vec3 to, Entity e) {
        Vec3 c = e.getBoundingBox().getCenter(), d = to.subtract(from);
        double t = d.lengthSqr() < 1e-9 ? 0 : Math.max(0, Math.min(1, c.subtract(from).dot(d) / d.lengthSqr()));
        return from.add(d.scale(t)).distanceToSqr(c) <= FLAK_RADIUS * FLAK_RADIUS;
    }

    /** Бомба: падение (гравитация), посадка на блок или в воду, запал, взрыв как у TNT (блоки — по vivaArmyGriefing). */
    private void bombTick(Vec3 from, Vec3 velocity) {
        if (fuse >= 0) {
            setDeltaMovement(Vec3.ZERO);
            if (level().isClientSide()) {
                if (tickCount % 2 == 0) level().addParticle(net.minecraft.core.particles.ParticleTypes.SMOKE, from.x, from.y + 0.3, from.z, 0, 0.05, 0);
                return;
            }
            if (--fuse <= 0) {
                explode(position());
                discard();
            }
            return;
        }
        velocity = new Vec3(velocity.x * 0.99, velocity.y * 0.99 - 0.06, velocity.z * 0.99);
        setDeltaMovement(velocity);
        Vec3 to = from.add(velocity);
        if (!level().isClientSide()) {
            if (tickCount > lifetime) {
                discard();
                return;
            }
            BlockHitResult blockHit = traceBlocks(level(), from, to);
            boolean water = !level().getFluidState(BlockPos.containing(to)).isEmpty();
            if (blockHit != null || water) {
                setPos(blockHit != null ? blockHit.getLocation().add(0, 0.1, 0) : to);
                setDeltaMovement(Vec3.ZERO);
                fuse = fuseTicks;
                level().playSound(null, getX(), getY(), getZ(), net.minecraft.sounds.SoundEvents.TNT_PRIMED,
                        net.minecraft.sounds.SoundSource.HOSTILE, 1.5f, 1.2f);
                return;
            }
        }
        setPos(to);
    }

    /** Блоки на пути from→to ({@link ShotTrace}: видит корабли Sable, точка — в мире). @return первый стоп-блок или null */
    BlockHitResult traceBlocks(Level level, Vec3 from, Vec3 to) {
        return ShotTrace.blocks(level, this, from, to, kind() == Kind.PIERCING ? pierce : null);
    }

    @Override
    protected boolean canHitEntity(Entity target) {
        Entity owner = getOwner();
        if (owner != null && (target == owner || Factions.sameSide(owner, target))) return false;
        // споры заражения своих (заражённые машины, мобы Spore) не задевают
        if (kind() == Kind.SPORE && (Factions.isInfected(target) || Factions.isSporeMob(target))) return false;
        // ракета титана бьёт и транспорт цели (самолёт, лодку, вагонетку), не только живых
        if (homing != null && target == homing.getRootVehicle()) return true;
        return super.canHitEntity(target) && target instanceof LivingEntity;
    }

    private void hitEntity(EntityHitResult hit) {
        setPos(hit.getLocation());
        Entity owner = getOwner();
        if (kind() == Kind.SPORE) {
            if (level() instanceof ServerLevel server) Infection.sporeHit(server, hit.getEntity(), owner, damage);
            discard();
            return;
        }
        if (kind() == Kind.DEBRIS) {
            if (level() instanceof ServerLevel server) Infection.debrisHit(server, hit.getEntity(), owner, damage);
            discard();
            return;
        }
        hit.getEntity().hurt(damageSources().mobProjectile(this, owner instanceof LivingEntity l ? l : null), damage);
        if (kind() == Kind.SHELL || kind() == Kind.ROCKET || kind() == Kind.MISSILE) {
            explode(hit.getLocation());
        } else {
            sparks(hit.getLocation(), 3);
        }
        discard();
    }

    /** Для тестов: блок, о который снаряд остановился (для кораблей Sable — позиция в участке). */
    BlockPos lastBlockHit;

    private void hitBlock(BlockHitResult hit) {
        lastBlockHit = hit.getBlockPos().immutable();
        setPos(hit.getLocation());
        if (kind() == Kind.SPORE && level() instanceof ServerLevel server) {
            server.sendParticles(net.minecraft.core.particles.ParticleTypes.SPORE_BLOSSOM_AIR, getX(), getY(), getZ(), 20, 0.5, 0.5, 0.5, 0.02);
            discard();
            return;
        }
        if (kind() == Kind.SHELL || kind() == Kind.ROCKET || kind() == Kind.MISSILE) {
            explode(hit.getLocation());
        } else {
            sparks(hit.getLocation(), 5);
        }
        discard();
    }

    /** Для тестов: взрыв этого снаряда в точке (с лимитом за тик). */
    void explodeAt(Vec3 at) {
        explode(at);
    }

    private void explode(Vec3 at) {
        if (level() instanceof ServerLevel server && !ArmyLimits.tryExplosion(server)) {
            damageOnly(server, at);
            return;
        }
        boolean griefing = ArmyRules.griefing(level());
        level().explode(this, damageSources().explosion(this, getOwner()), null, at.x, at.y, at.z, explosionPower, false,
                griefing ? Level.ExplosionInteraction.TNT : Level.ExplosionInteraction.NONE);
    }

    /**
     * Взрыв сверх лимита за тик (ArmyLimits): только урон сущностям в радиусе взрыва (2 × мощность), по ванильной
     * формуле без лучей видимости — без блоков, частиц, звука и отталкивания.
     */
    private void damageOnly(ServerLevel server, Vec3 at) {
        double radius = explosionPower * 2.0;
        if (radius <= 0) return;
        var source = damageSources().explosion(this, getOwner());
        for (LivingEntity e : server.getEntitiesOfClass(LivingEntity.class, new net.minecraft.world.phys.AABB(at, at).inflate(radius))) {
            double dist = Math.sqrt(e.distanceToSqr(at)) / radius;
            if (dist > 1.0) continue;
            double impact = 1.0 - dist;
            e.hurt(source, (float) ((impact * impact + impact) / 2.0 * 7.0 * radius + 1.0));
        }
    }

    @Override
    public void onAddedToLevel() {
        super.onAddedToLevel();
        if (level() instanceof ServerLevel server && countedSector == null) {
            countedSector = ArmyLimits.sector(server, position());
            ArmyLimits.projectileAdded(countedSector);
        }
    }

    @Override
    public void onRemovedFromLevel() {
        super.onRemovedFromLevel();
        if (countedSector != null) {
            ArmyLimits.projectileRemoved(countedSector);
            countedSector = null;
        }
    }

    private void sparks(Vec3 at, int count) {
        if (level() instanceof ServerLevel server) {
            server.sendParticles(ArmyParticles.SPARK.get(), at.x, at.y, at.z, count, 0.1, 0.1, 0.1, 0.05);
        }
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("Kind", entityData.get(KIND));
        tag.putFloat("Damage", damage);
        tag.putFloat("ExplosionPower", explosionPower);
        tag.putInt("PierceLeft", pierce.left);
        tag.putInt("Fuse", fuse);
        tag.putInt("FuseTicks", fuseTicks);
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        entityData.set(KIND, tag.getInt("Kind"));
        damage = tag.getFloat("Damage");
        explosionPower = tag.getFloat("ExplosionPower");
        pierce = new ShotTrace.Pierce(tag.getInt("PierceLeft"));
        if (tag.contains("Fuse")) {
            fuse = tag.getInt("Fuse");
            fuseTicks = tag.getInt("FuseTicks");
        }
        if (kind() == Kind.BOMB) {
            lifetime = 600;
            setNoGravity(false);
        }
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return distance < 128 * 128;
    }
}
