package dev.rezus.vivacore.army;

import dev.rezus.vivacore.VivaConfig;
import java.util.EnumSet;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

/**
 * Вертолёт «Беллатрикс». Раньше летал как пчела: ванильная навигация, 4 блока над землёй. Теперь — свой полёт:
 * взлетает на army.helicopter.flight.cruiseHeight над землёй, кружит носом к цели и стреляет вниз, раз в runInterval
 * заходит прямо над целью. Без цели облетает точку появления по кругу на той же высоте. Путь не ищет: в небе препятствий
 * нет, высоту держит по самой высокой точке впереди. Тест 24.
 */
public class AttackHelicopter extends FlyingMachine {
    /** Куда лететь: горизонтальная скорость и высота. null — висеть. */
    private Vec3 wantedVelocity = Vec3.ZERO;
    private double wantedY = Double.NaN;

    public AttackHelicopter(EntityType<? extends AttackHelicopter> type, Level level, MachineType machine) {
        super(type, level, machine);
    }

    @Override
    protected void addMovementGoals() {
        goalSelector.addGoal(1, new AttackRunGoal(this));
        goalSelector.addGoal(2, new CirclePatrolGoal(this));
    }

    /** Дальность с высоты не меньше flight.attackRange: в старых конфигах осталось наземное значение fireRange. */
    @Override
    public double fireRange() {
        return Math.max(super.fireRange(), VivaConfig.heliAttackRange());
    }

    @Override
    public double detectRange() {
        return Math.max(super.detectRange(), VivaConfig.heliSearchRange());
    }

    @Override
    public double spreadFactor() {
        return VivaConfig.heliSpreadFactor();
    }

    // ---------------------------------------------------------------- полёт

    /** Высота полёта в точке: над самой высокой землёй рядом и впереди; в Незере и пещерах — над целью под потолком. */
    double cruiseY(double height) {
        Level level = level();
        if (level.dimensionType().hasCeiling()) {
            LivingEntity t = getTarget();
            return (t != null ? t.getY() : home != null ? home.getY() : getY()) + Math.min(height, 10);
        }
        double ground = level.getMinBuildHeight();
        Vec3 ahead = wantedVelocity.horizontalDistanceSqr() < 1e-6 ? Vec3.ZERO : wantedVelocity.multiply(1, 0, 1).normalize();
        for (int d = 0; d <= 24; d += 8) {
            BlockPos p = BlockPos.containing(getX() + ahead.x * d, getY(), getZ() + ahead.z * d);
            if (level.hasChunkAt(p)) ground = Math.max(ground, level.getHeight(Heightmap.Types.MOTION_BLOCKING, p.getX(), p.getZ()));
        }
        return Math.min(ground + height, level.getMaxBuildHeight() - 8);
    }

    /** Лететь к точке (x, z) со скоростью speed на высоте height над землёй. */
    void flyTo(double x, double z, double speed, double height) {
        Vec3 d = new Vec3(x - getX(), 0, z - getZ());
        double len = d.length();
        wantedVelocity = len < 0.5 ? Vec3.ZERO : d.scale(Math.min(speed, len * 0.1) / len);
        wantedY = cruiseY(height);
    }

    /** Лететь к точке (x, z) на абсолютной высоте y (облёт дирижабля). */
    void flyToY(double x, double z, double speed, double y) {
        Vec3 d = new Vec3(x - getX(), 0, z - getZ());
        double len = d.length();
        wantedVelocity = len < 0.5 ? Vec3.ZERO : d.scale(Math.min(speed, len * 0.1) / len);
        wantedY = Math.min(y, level().getMaxBuildHeight() - 8);
    }

    /** Нос и корпус — по направлению (x, z) от вертолёта, плавно. */
    void turnTo(double dx, double dz) {
        if (dx * dx + dz * dz < 1e-4) return;
        float yaw = (float) (Mth.atan2(dz, dx) * Mth.RAD_TO_DEG) - 90f;
        float now = Mth.approachDegrees(getYRot(), yaw, 8f);
        setYRot(now);
        setYBodyRot(now);
        setYHeadRot(now);
    }

    @Override
    public void travel(Vec3 input) {
        if (isDeadOrDying() || isNoAi()) {
            super.travel(input); // подбитый — падает
            return;
        }
        if (!isControlledByLocalInstance()) return;
        Vec3 v = getDeltaMovement();
        double climb = VivaConfig.heliClimbSpeed();
        double vy = Double.isNaN(wantedY) ? 0 : Mth.clamp((wantedY - getY()) * 0.08, -climb, climb);
        // сначала вверх, потом вперёд: у земли горизонтальная скорость мала, чтобы не цеплять деревья и дома
        double low = Double.isNaN(wantedY) ? 0 : wantedY - getY();
        double forward = verticalCollision && !onGround() ? 1.0 : Mth.clamp(1.0 - (low - 6) / 10.0, 0.15, 1.0);
        Vec3 want = new Vec3(wantedVelocity.x * forward, horizontalCollision ? climb : vy, wantedVelocity.z * forward);
        setDeltaMovement(v.add(want.subtract(v).scale(0.12)));
        move(MoverType.SELF, getDeltaMovement());
        if (verticalCollision && !onGround() && tickCount % 5 == 0) breakSoftBlocks(getBoundingBox().move(0, 1, 0)); // крона над местом взлёта
        // упёрся в ствол или навес и не поднимается: босс-канонёрка так простояла все три минуты (docs/event-bench.md)
        stuck = low > 3 && getY() - lastY < 0.02 && getDeltaMovement().horizontalDistanceSqr() < 0.01 ? stuck + 1 : 0;
        lastY = getY();
        if (stuck > 60) {
            stuck = 0;
            double top = level().getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, getBlockX(), getBlockZ()) + 1;
            if (top > getY() && top - getY() < 48 && level().noCollision(this, getBoundingBox().move(0, top - getY(), 0))) setPos(getX(), top, getZ());
        }
    }

    private int stuck;
    private double lastY;

    /** Есть цель: круг носом к ней, раз в runInterval — заход над ней с обстрелом. */
    private static final class AttackRunGoal extends Goal {
        private final AttackHelicopter m;
        private double angle;
        private boolean clockwise;
        private int untilRun;
        /** Точка за целью, куда идёт заход; null — кружит. */
        private Vec3 runTo;

        AttackRunGoal(AttackHelicopter m) {
            this.m = m;
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            return m.getTarget() != null && m.getTarget().isAlive();
        }

        @Override
        public void start() {
            clockwise = m.getRandom().nextBoolean();
            untilRun = VivaConfig.heliRunInterval() / 2;
            runTo = null;
            m.getNavigation().stop();
        }

        @Override
        public void stop() {
            m.wantedVelocity = Vec3.ZERO;
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void tick() {
            LivingEntity t = m.getTarget();
            if (t == null) return;
            double dx = t.getX() - m.getX(), dz = t.getZ() - m.getZ();
            double radius = VivaConfig.heliOrbitRadius(), speed = m.cruiseSpeed();
            if (runTo != null) {
                // заход: ниже и прямо через цель, нос — по курсу
                m.flyTo(runTo.x, runTo.z, speed * 1.3, VivaConfig.heliCruiseHeight() * VivaConfig.heliRunHeightFactor());
                m.turnTo(runTo.x - m.getX(), runTo.z - m.getZ());
                if (new Vec3(runTo.x - m.getX(), 0, runTo.z - m.getZ()).length() < 4 || --untilRun <= 0) {
                    runTo = null;
                    untilRun = VivaConfig.heliRunInterval();
                }
                return;
            }
            m.turnTo(dx, dz);
            double dist = Math.sqrt(dx * dx + dz * dz);
            if (dist > radius * 1.8) {
                m.flyTo(t.getX(), t.getZ(), speed, VivaConfig.heliCruiseHeight());
                angle = Math.atan2(-dz, -dx);
                return;
            }
            angle += (clockwise ? 1 : -1) * speed / radius;
            // точка круга чуть впереди — летит по дуге, а не рывками
            double lead = angle + (clockwise ? 0.35 : -0.35);
            m.flyTo(t.getX() + Math.cos(lead) * radius, t.getZ() + Math.sin(lead) * radius, speed, VivaConfig.heliCruiseHeight());
            double lag = Mth.wrapDegrees(Math.toDegrees(angle - Math.atan2(-dz, -dx)));
            if (Math.abs(lag) > 60) angle = Math.atan2(-dz, -dx); // отстал (цель бежит) — счёт от себя
            if (--untilRun <= 0 && dist > 4) {
                runTo = new Vec3(t.getX() + dx / dist * radius, 0, t.getZ() + dz / dist * radius);
                untilRun = (int) (radius * 4 / Math.max(speed, 0.05));
            }
        }
    }

    /** Без цели: облёт точки появления по кругу. */
    private static final class CirclePatrolGoal extends Goal {
        private final AttackHelicopter m;
        private double angle;

        CirclePatrolGoal(AttackHelicopter m) {
            this.m = m;
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            return m.getTarget() == null;
        }

        @Override
        public void start() {
            BlockPos c = m.home != null ? m.home : m.blockPosition();
            angle = Math.atan2(m.getZ() - c.getZ(), m.getX() - c.getX());
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void tick() {
            BlockPos c = m.home != null ? m.home : m.blockPosition();
            double radius = m.patrolRadius(), speed = m.cruiseSpeed() * 0.6;
            angle += speed / radius;
            m.flyTo(c.getX() + Math.cos(angle + 0.3) * radius, c.getZ() + Math.sin(angle + 0.3) * radius, speed, VivaConfig.heliCruiseHeight());
            m.turnTo(m.wantedVelocity.x, m.wantedVelocity.z);
        }
    }

    @Override
    public boolean isAirPatrol() {
        return true;
    }

    /** Радиус облёта без цели; гарнизон облетает всю фабрику. */
    double patrolRadius() {
        return garrison() != null ? VivaConfig.garrisonHeliRadius() : VivaConfig.heliPatrolRadius();
    }

    /** Скорость — army.helicopter.speed, блоки за тик. */
    double cruiseSpeed() {
        return Math.max(0.05, VivaConfig.machineSpeed(machine));
    }
}
