package dev.rezus.vivacore.missile;

import dev.rezus.vivacore.VivaConfig;
import java.util.List;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * Баллистическая ракета ОРИОНа (задача 22, продолжение, п. A). Сама не летает и не сохраняется: каждый тик её ставит на
 * место событие «Ядерный удар» ({@code events/NukeEvent}) — полёт считает событие, поэтому он не зависит ни от загрузки
 * чанков, ни от перезапуска сервера (пропала — событие ставит новую). Сущность нужна, чтобы её видели игроки и радары
 * Create: Radars (тег {@code create_radar:radar_missile} — категория «ракета») и чтобы в неё можно было попасть.
 * <p>
 * Обычные попадания ракету не останавливают. Сбивает только перехватчик: снаряд с меткой {@link #INTERCEPTOR_TAG}
 * (патрон Viva Core в автопушке CBC, {@code compat/CbcCompat}) или тип из {@code events.nuke.interceptorTypes},
 * который прошёл ближе {@code interceptRadius}. Номера в «09 Тесты» нет — {@code MissileGameTests}.
 */
public class BallisticMissile extends Entity {
    /** Метка сущности-снаряда: это перехватчик. */
    public static final String INTERCEPTOR_TAG = "vivacore_interceptor";
    /** Где искать снаряды вокруг ракеты: снаряд автопушки за тик пролетает до двух десятков блоков. */
    private static final double SCAN = 24;

    private static final EntityDataAccessor<Boolean> DOWNED = SynchedEntityData.defineId(BallisticMissile.class, EntityDataSerializers.BOOLEAN);

    /** Сколько перехватчиков попало с прошлой проверки (забирает событие). */
    private int hits;

    public BallisticMissile(EntityType<? extends BallisticMissile> type, Level level) {
        super(type, level);
        noPhysics = true;
        setNoGravity(true);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(DOWNED, false);
    }

    /** Сбита: падает и дымит. */
    public boolean downed() {
        return entityData.get(DOWNED);
    }

    public void setDowned(boolean v) {
        entityData.set(DOWNED, v);
    }

    /** Поставить в точку полёта (сервер, раз в тик). Скорость нужна радарам для упреждения. */
    public void fly(Vec3 pos, Vec3 velocity) {
        setPos(pos);
        setDeltaMovement(velocity);
        setYRot((float) (Mth.atan2(velocity.x, velocity.z) * Mth.RAD_TO_DEG));
        setXRot((float) (Mth.atan2(velocity.y, velocity.horizontalDistance()) * Mth.RAD_TO_DEG));
        hasImpulse = true;
        if (!downed() && level() instanceof ServerLevel server) hits += scan(server);
    }

    /** Забрать накопленные попадания перехватчиков. */
    public int takeHits() {
        int n = hits;
        hits = 0;
        return n;
    }

    /** Перехватчики рядом: засчитать и убрать. */
    private int scan(ServerLevel server) {
        double r = VivaConfig.interceptRadius();
        Vec3 c = getBoundingBox().getCenter();
        int n = 0;
        for (Projectile p : server.getEntitiesOfClass(Projectile.class, getBoundingBox().inflate(SCAN), BallisticMissile::isInterceptor)) {
            Vec3 now = p.position(), was = new Vec3(p.xo, p.yo, p.zo);
            if (distance(was, now, c) > r && distance(now, now.add(p.getDeltaMovement()), c) > r) continue;
            n++;
            p.discard();
            server.sendParticles(ParticleTypes.EXPLOSION, c.x, c.y, c.z, 3, 0.6, 0.6, 0.6, 0);
            server.playSound(null, c.x, c.y, c.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 4f, 1.4f);
        }
        return n;
    }

    /** Расстояние от точки до отрезка a–b. */
    static double distance(Vec3 a, Vec3 b, Vec3 p) {
        Vec3 ab = b.subtract(a);
        double len = ab.lengthSqr();
        double t = len < 1e-9 ? 0 : Mth.clamp(p.subtract(a).dot(ab) / len, 0, 1);
        return a.add(ab.scale(t)).distanceTo(p);
    }

    public static boolean isInterceptor(Entity e) {
        if (!e.isAlive()) return false;
        if (e.getTags().contains(INTERCEPTOR_TAG)) return true;
        List<? extends String> types = VivaConfig.interceptorTypes();
        return !types.isEmpty() && types.contains(BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()).toString());
    }

    /**
     * Любое попадание. Урон ракета не получает; но если рядом перехватчик (снаряд CBC при прямом попадании гаснет раньше,
     * чем событие его увидит, а источник урона CBC снаряд не называет) — засчитать его.
     */
    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (level() instanceof ServerLevel server && !downed()) {
            int n = scan(server);
            hits += n;
            if (n == 0) server.sendParticles(ParticleTypes.CRIT, getX(), getY(), getZ(), 12, 0.5, 0.5, 0.5, 0.2);
        }
        return false;
    }

    @Override
    public void tick() {
        super.tick();
        if (!level().isClientSide()) return;
        Vec3 v = getDeltaMovement(), back = v.lengthSqr() < 1e-6 ? new Vec3(0, 1, 0) : v.normalize().scale(-2.5);
        for (int i = 0; i < 4; i++) {
            double k = i / 4.0;
            level().addAlwaysVisibleParticle(downed() ? ParticleTypes.LARGE_SMOKE : ParticleTypes.CAMPFIRE_SIGNAL_SMOKE, true,
                    getX() + back.x - v.x * k, getY() + back.y - v.y * k, getZ() + back.z - v.z * k, 0, 0.01, 0);
            if (!downed()) level().addAlwaysVisibleParticle(ParticleTypes.FLAME, true, getX() + back.x - v.x * k, getY() + back.y - v.y * k,
                    getZ() + back.z - v.z * k, 0, 0, 0);
        }
    }

    @Override
    public boolean isPickable() {
        return true;
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    /** Видно издалека, а не только по размеру сущности. */
    @Override
    public boolean shouldRenderAtSqrDistance(double sqr) {
        return sqr < 512 * 512;
    }

    @Override
    public boolean canChangeDimensions(Level from, Level to) {
        return false;
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {}

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {}
}
