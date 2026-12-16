package dev.rezus.vivacore.army;

import dev.rezus.vivacore.VivaConfig;
import dev.rezus.vivacore.compat.SableCompat;
import java.util.EnumSet;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Вертолёт-босс «Табит» (модель вертолёта, крупнее и темнее). Атаки (числа — army.gunship и army.gunship_boss):
 * <ol>
 *   <li>очередь из пулемёта по наземным и летящим целям ({@link MachineCombat}, оружие GUNSHIP);</li>
 *   <li>самонаводящиеся ракеты: взрыв при касании сущности или блока, в воде — сразу ({@link OrionProjectile.Kind#MISSILE});</li>
 *   <li>бомбёжка: заход по прямой через цель, бомбы взрываются через 1 с после падения, сила как у TNT
 *       ({@link OrionProjectile.Kind#BOMB}; блоки ломают по правилу vivaArmyGriefing).</li>
 * </ol>
 * Игрок под землёй — вертолёт висит над ним и кладёт бомбы в одну точку, пробивая шахту. Игрок на дирижабле (корабль
 * Sable) — вертолёт кружит вокруг корабля, обстреливая его очередями и ракетами. Номера в «09 Тесты» нет — GunshipGameTests.
 */
public class Gunship extends AttackHelicopter {
    public enum Mode { PATROL, ORBIT, BOMB_RUN, SHAFT, AIRSHIP }

    private final ServerBossEvent bossBar = new ServerBossEvent(getDisplayName(), BossEvent.BossBarColor.RED,
            BossEvent.BossBarOverlay.NOTCHED_10);
    int missileCooldown = 60;
    int runCooldown = 200;
    /** Ракеты текущего пуска, ещё не выпущенные. */
    private int missilesLeft;
    private int missileGap;
    private int pod = 1;
    Mode mode = Mode.PATROL;

    public Gunship(EntityType<? extends Gunship> type, Level level, MachineType machine) {
        super(type, level, machine);
    }

    @Override
    protected void addMovementGoals() {
        goalSelector.addGoal(1, new GunshipGoal(this));
    }

    @Override
    public double fireRange() {
        return Math.max(super.fireRange(), 48);
    }

    @Override
    public double detectRange() {
        return Math.max(super.detectRange(), 96);
    }

    /** Босс не засыпает и не исчезает; отмена ОРИОНа — как у прочих (событие-босс помечается keepAfterCancel). */
    @Override
    public void aiStep() {
        super.aiStep();
        if (level().isClientSide()) return;
        bossBar.setProgress(getHealth() / getMaxHealth());
        if (tickCount % 20 == 0 && level() instanceof ServerLevel server) updateBossBar(server.players());
        if (isNoAi() || !isAlive()) return;
        if (missileCooldown > 0) missileCooldown--;
        if (runCooldown > 0) runCooldown--;
        missileTick();
    }

    // ---------------------------------------------------------------- атака B: ракеты

    private void missileTick() {
        LivingEntity t = getTarget();
        if (missilesLeft > 0) {
            if (t == null || !t.isAlive()) {
                missilesLeft = 0;
                return;
            }
            if (--missileGap <= 0) {
                launchMissile(t);
                missilesLeft--;
                missileGap = 6;
            }
            return;
        }
        if (t == null || !t.isAlive() || missileCooldown > 0) return;
        if (distanceTo(t) > VivaConfig.gunshipMissileRange()) return;
        // ракете прямая видимость не нужна, если цель на корабле (бьёт по кораблю) или наверху; под землёй — бомбы
        if (mode == Mode.SHAFT) return;
        if (mode != Mode.AIRSHIP && !hasLineOfSight(t)) return;
        missilesLeft = VivaConfig.gunshipMissileCount();
        missileGap = 0;
        missileCooldown = VivaConfig.gunshipMissileCooldown();
    }

    /** Одна самонаводящаяся ракета из пусковой (стволы 1 и 2 модели вертолёта). */
    OrionProjectile launchMissile(LivingEntity t) {
        if (!(level() instanceof ServerLevel server) || !ArmyLimits.canSpawnProjectile(server, position())) return null;
        pod = pod == 1 ? 2 : 1;
        Vec3 from = combat.muzzle(pod);
        Vec3 dir = t.getRootVehicle().getBoundingBox().getCenter().subtract(from).normalize();
        OrionProjectile p = OrionProjectile.create(server, this, OrionProjectile.Kind.MISSILE,
                (float) VivaConfig.gunshipMissileDamage(), (float) VivaConfig.gunshipMissilePower());
        p.homing(t, VivaConfig.gunshipMissileLifetime(), VivaConfig.gunshipMissileTurn(), 4);
        p.setPos(from);
        p.setDeltaMovement(dir.scale(VivaConfig.gunshipMissileSpeed()));
        server.addFreshEntity(p);
        server.playSound(null, from.x, from.y, from.z, SoundEvents.FIREWORK_ROCKET_LAUNCH, SoundSource.HOSTILE, 3f, 0.6f);
        triggerAnim("attack", "rocket");
        return p;
    }

    // ---------------------------------------------------------------- атака C: бомбы

    /** Сбросить бомбу из-под корпуса (или ровно над точкой at). */
    OrionProjectile dropBomb(@Nullable Vec3 at) {
        if (!(level() instanceof ServerLevel server)) return null;
        Vec3 from = at != null ? new Vec3(at.x, getY() - 0.5, at.z) : position().add(0, -0.5, 0);
        OrionProjectile b = OrionProjectile.create(server, this, OrionProjectile.Kind.BOMB, 0f, (float) VivaConfig.gunshipBombPower());
        b.bomb(VivaConfig.gunshipBombFuse());
        b.setPos(from);
        Vec3 v = at != null ? Vec3.ZERO : getDeltaMovement().multiply(1, 0, 1);
        b.setDeltaMovement(v.add(0, -0.2, 0));
        server.addFreshEntity(b);
        server.playSound(null, from.x, from.y, from.z, SoundEvents.DISPENSER_LAUNCH, SoundSource.HOSTILE, 2f, 0.5f);
        return b;
    }

    // ---------------------------------------------------------------- полоса здоровья

    void updateBossBar(List<ServerPlayer> candidates) {
        double r = VivaConfig.gunshipBossBar();
        for (ServerPlayer p : List.copyOf(bossBar.getPlayers())) {
            if (p.level() != level() || p.distanceToSqr(this) > r * r || !p.isAlive()) bossBar.removePlayer(p);
        }
        if (!isAlive()) return;
        for (ServerPlayer p : candidates) {
            if (p.distanceToSqr(this) <= r * r && p.isAlive()) bossBar.addPlayer(p);
        }
    }

    boolean bossBarShows(ServerPlayer p) {
        return bossBar.getPlayers().contains(p);
    }

    @Override
    public void setCustomName(@Nullable Component name) {
        super.setCustomName(name);
        bossBar.setName(getDisplayName());
    }

    @Override
    public void remove(RemovalReason reason) {
        bossBar.removeAllPlayers();
        super.remove(reason);
    }

    @Override
    public void die(net.minecraft.world.damagesource.DamageSource source) {
        super.die(source);
        bossBar.setProgress(0f);
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("vivacore:missile_cooldown", missileCooldown);
        tag.putInt("vivacore:run_cooldown", runCooldown);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        missileCooldown = tag.getInt("vivacore:missile_cooldown");
        runCooldown = tag.getInt("vivacore:run_cooldown");
        if (hasCustomName()) bossBar.setName(getDisplayName());
    }

    /** Цель под землёй: под ней (над головой) есть твёрдое — бомбы в одну точку. */
    static boolean underground(LivingEntity t) {
        BlockPos pos = t.blockPosition();
        return t.level().getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, pos.getX(), pos.getZ())
                > pos.getY() + 2;
    }

    /** Поведение босса: облёт, заходы с бомбами, шахта к подземному игроку, облёт дирижабля. */
    static final class GunshipGoal extends Goal {
        private final Gunship g;
        private double angle;
        private boolean clockwise;
        /** Заход: откуда (точка входа) и куда; бомб осталось, пауза до следующей. */
        @Nullable
        private Vec3 runFrom, runTo, runCenter;
        private int bombsLeft, bombGap, shaftTimer;

        GunshipGoal(Gunship g) {
            this.g = g;
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            return true;
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void start() {
            clockwise = g.getRandom().nextBoolean();
        }

        @Override
        public void tick() {
            LivingEntity t = g.getTarget();
            double speed = g.cruiseSpeed();
            if (t == null || !t.isAlive()) {
                g.mode = Mode.PATROL;
                runTo = null;
                BlockPos c = g.home() != null ? g.home() : g.blockPosition();
                double r = VivaConfig.heliPatrolRadius();
                angle += speed * 0.6 / r;
                g.flyTo(c.getX() + Math.cos(angle) * r, c.getZ() + Math.sin(angle) * r, speed * 0.6, VivaConfig.gunshipCruise());
                g.turnTo(Math.cos(angle + Math.PI / 2), Math.sin(angle + Math.PI / 2));
                return;
            }
            AABB ship = SableCompat.shipBox(t);
            if (ship != null) {
                airship(t, ship, speed);
                return;
            }
            if (underground(t)) {
                shaft(t, speed);
                return;
            }
            if (runTo != null || (g.runCooldown <= 0 && t.onGround())) {
                bombRun(t, speed);
                return;
            }
            orbit(t, speed);
        }

        /** Облёт цели носом к ней (как вертолёт), очередь и ракеты — сами. */
        private void orbit(LivingEntity t, double speed) {
            g.mode = Mode.ORBIT;
            double dx = t.getX() - g.getX(), dz = t.getZ() - g.getZ();
            double dist = Math.sqrt(dx * dx + dz * dz);
            double radius = VivaConfig.heliOrbitRadius() * 1.3;
            g.turnTo(dx, dz);
            if (dist > radius * 1.8) {
                g.flyTo(t.getX(), t.getZ(), speed, VivaConfig.gunshipCruise());
                angle = Math.atan2(-dz, -dx);
                return;
            }
            angle += (clockwise ? 1 : -1) * speed / radius;
            double lead = angle + (clockwise ? 0.35 : -0.35);
            g.flyTo(t.getX() + Math.cos(lead) * radius, t.getZ() + Math.sin(lead) * radius, speed, VivaConfig.gunshipCruise());
        }

        /** Атака C: прямая через цель, бомбы на отрезке длиной bombRunLength вокруг неё. */
        private void bombRun(LivingEntity t, double speed) {
            g.mode = Mode.BOMB_RUN;
            double half = VivaConfig.gunshipRunLength() / 2;
            if (runTo == null) {
                Vec3 dir = new Vec3(t.getX() - g.getX(), 0, t.getZ() - g.getZ());
                if (dir.lengthSqr() < 1) dir = new Vec3(1, 0, 0);
                dir = dir.normalize();
                runCenter = new Vec3(t.getX(), 0, t.getZ());
                runFrom = runCenter.subtract(dir.scale(half + 8));
                runTo = runCenter.add(dir.scale(half + 8));
                bombsLeft = VivaConfig.gunshipBombs();
                bombGap = 0;
            }
            Vec3 here = new Vec3(g.getX(), 0, g.getZ());
            Vec3 dir = runTo.subtract(runFrom).normalize();
            double along = here.subtract(runCenter).dot(dir); // < 0 — до цели, > 0 — после
            g.flyTo(runTo.x, runTo.z, speed * 1.4, VivaConfig.gunshipRunHeight());
            g.turnTo(dir.x, dir.z);
            if (Math.abs(along) <= half && bombsLeft > 0 && --bombGap <= 0) {
                g.dropBomb(null);
                bombsLeft--;
                bombGap = VivaConfig.gunshipBombGap();
            }
            if (along > half + 6 || here.distanceTo(runTo) < 4) {
                runTo = null;
                g.runCooldown = VivaConfig.gunshipRunCooldown();
            }
        }

        /** Игрок под землёй: висеть над ним и класть бомбы в одну точку — шахта вниз. */
        private void shaft(LivingEntity t, double speed) {
            g.mode = Mode.SHAFT;
            runTo = null;
            g.flyTo(t.getX(), t.getZ(), speed, VivaConfig.gunshipCruise() * 0.7);
            g.turnTo(t.getX() - g.getX(), t.getZ() - g.getZ());
            double dx = t.getX() - g.getX(), dz = t.getZ() - g.getZ();
            if (dx * dx + dz * dz < 9 && --shaftTimer <= 0) {
                g.dropBomb(new Vec3(t.getX(), 0, t.getZ()));
                shaftTimer = VivaConfig.gunshipShaftInterval();
            }
        }

        /** Цель на дирижабле: кружить вокруг корабля на его высоте, обстреливая (очередь и ракеты — сами). */
        private void airship(LivingEntity t, AABB ship, double speed) {
            g.mode = Mode.AIRSHIP;
            runTo = null;
            Vec3 c = ship.getCenter();
            double radius = Math.max(ship.getXsize(), ship.getZsize()) / 2 + VivaConfig.gunshipShipPadding();
            angle += (clockwise ? 1 : -1) * speed / radius;
            double lead = angle + (clockwise ? 0.3 : -0.3);
            g.flyToY(c.x + Math.cos(lead) * radius, c.z + Math.sin(lead) * radius, speed * 1.2, c.y + ship.getYsize() / 2 + 3);
            g.turnTo(t.getX() - g.getX(), t.getZ() - g.getZ());
        }
    }
}
