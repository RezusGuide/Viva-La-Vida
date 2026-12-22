package dev.rezus.vivacore.army;

import dev.rezus.vivacore.VivaConfig;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Тактика машин ОРИОНа (army.tactics.*): чтобы они воевали отрядом, а не шли толпой, как обычные мобы.
 * <ul>
 *   <li>Фланги: пехота и снайперы с общей целью занимают места вокруг неё (соседи — через spacingDegrees);
 *       тяжёлая техника идёт в лоб.</li>
 *   <li>Подавление ({@link MachineCombat}): цель скрылась — очереди туда, где её видели, пока фланги обходят.</li>
 *   <li>Отход: подбитая машина отходит, отстреливаясь, один раз вызывает подкрепление (тревога участка цели и
 *       сигнал своим) и чинится, если её не бьют; починившись — снова в бой.</li>
 *   <li>Пробой: штурмовик и мех, не видя цель за стеной, закладывают заряд в стену (только при vivaArmyGriefing).</li>
 *   <li>Адаптация ({@link Doctrine}): против бойца ближнего боя держат дистанцию, против стрелка уходят с линии
 *       огня, против подрывника рассредоточиваются.</li>
 * </ul>
 * Номера в «09 Тесты» нет — проверка: TacticsGameTests.
 */
public final class Tactics {
    private Tactics() {}

    /** Тактическое состояние одной машины. */
    static final class State {
        boolean retreating;
        boolean called;
        long lastHurt = -100_000;
        int blockedTicks;
        @Nullable
        BlockPos breachAt;
        int fuse;
        int breachCooldown;
        /** Сейсмодатчик: когда машина может поставить следующий. */
        long seismicReady;
        /** Осада: машина отходит от заряда и ждёт взрыва. */
        boolean waitingBlast;
    }

    // ---------------------------------------------------------------- цель «летит»

    /** Цель в воздухе: элитры или полёт; её транспорт не на земле и под ним пусто на height блоков. */
    public static boolean airborne(Entity target, double height) {
        if (target instanceof Player p && (p.getAbilities().flying || p.isFallFlying())) return true;
        if (target instanceof LivingEntity l && l.isFallFlying()) return true;
        // корабль Sable (самолёт, вертолёт, дирижабль): игрок стоит на его блоках — onGround, но летит, если под днищем
        // корабля пусто (блоки корабля в основном мире не лежат — луч вниз их не видит)
        var ship = dev.rezus.vivacore.compat.SableCompat.shipBox(target);
        if (ship != null) {
            Vec3 bottom = new Vec3(ship.getCenter().x, ship.minY - 0.1, ship.getCenter().z);
            var under = target.level().clip(new ClipContext(bottom, bottom.subtract(0, height, 0), ClipContext.Block.COLLIDER,
                    ClipContext.Fluid.ANY, target));
            return under.getType() == HitResult.Type.MISS;
        }
        Entity root = target.getRootVehicle();
        if (root.onGround() || root.isInWater() || root.isInLava()) return false;
        Vec3 from = root.position();
        var hit = root.level().clip(new ClipContext(from, from.subtract(0, height, 0), ClipContext.Block.COLLIDER,
                ClipContext.Fluid.ANY, root));
        return hit.getType() == HitResult.Type.MISS;
    }

    // ---------------------------------------------------------------- фланги и манёвры

    /** Кто воюет по флангам: наземные, не тяжёлые, не боссы, не рой. */
    static boolean flanker(OrionMachine m) {
        MachineType t = m.machine();
        return t.movement == MachineType.Movement.GROUND && !t.heavy && !t.boss() && t.weapon() != MachineType.Weapon.NONE;
    }

    /** Множитель угла места k в отряде: 0, +1, −1, +2, −2, … */
    static int slot(int index) {
        return index == 0 ? 0 : (index % 2 == 1 ? (index + 1) / 2 : -(index / 2));
    }

    /**
     * Куда идти машине, у которой есть цель (null — обычное поведение: подойти на дальность огня).
     * dist — расстояние до цели, fire — дальность огня.
     */
    @Nullable
    static Vec3 position(OrionMachine m, LivingEntity target, double dist, double fire) {
        if (!flanker(m) || dist > fire * 2) return null; // далеко — сперва подойти
        Doctrine.Style style = Doctrine.style(target);
        Vec3 t = target.position();
        Vec3 away = m.position().subtract(t).multiply(1, 0, 1);
        if (away.lengthSqr() < 1e-4) away = new Vec3(1, 0, 0);
        away = away.normalize();
        // против бойца ближнего боя: подошёл — отойти, не подпуская
        if (style == Doctrine.Style.MELEE && m.combat.canEngage(target) && dist < VivaConfig.tacticsKiteDistance()) {
            return t.add(away.scale(VivaConfig.tacticsKiteDistance() + 4));
        }
        // против стрелка: в зоне огня — шаги в сторону, меняя сторону
        if (style == Doctrine.Style.RANGED && dist <= fire && m.combat.canEngage(target)) {
            // сторона шага меняется раз в strafeTicks (у соседей — вразнобой, по id)
            int sign = ((m.level().getGameTime() / VivaConfig.tacticsStrafeTicks() + m.getId()) % 2 == 0) ? 1 : -1;
            Vec3 side = new Vec3(-away.z, 0, away.x).scale(sign * VivaConfig.tacticsStrafeStep());
            return m.position().add(side);
        }
        if (!VivaConfig.tacticsFlank()) return null;
        List<OrionMachine> squad = m.level().getEntitiesOfClass(OrionMachine.class,
                m.getBoundingBox().inflate(Math.max(16, VivaConfig.armyAlertRange())),
                a -> a.isAlive() && a.getTarget() == target && flanker(a) && Factions.sameSide(m, a) && !a.tactics.retreating);
        if (squad.size() < 2) return null;
        squad.sort(Comparator.comparingInt(Entity::getId));
        int index = squad.indexOf(m);
        if (index < 0) return null;
        // общее направление отряда от цели — по центру отряда, места — веером от него
        Vec3 center = Vec3.ZERO;
        for (OrionMachine a : squad) center = center.add(a.position());
        Vec3 base = center.scale(1.0 / squad.size()).subtract(t).multiply(1, 0, 1);
        if (base.lengthSqr() < 1e-4) base = away;
        double spacing = VivaConfig.tacticsFlankSpacing() * (style == Doctrine.Style.EXPLOSIVE ? VivaConfig.tacticsSpreadFactor() : 1.0);
        double angle = Math.atan2(base.z, base.x) + Math.toRadians(spacing * slot(index));
        double r = Math.max(4.0, fire * VivaConfig.tacticsFlankStandoff());
        return t.add(Math.cos(angle) * r, 0, Math.sin(angle) * r);
    }

    // ---------------------------------------------------------------- отход и ремонт

    /** Можно ли этой машине отходить: не заражённая (заражение не отступает), наземная, не босс. */
    static boolean canRetreat(OrionMachine m) {
        MachineType t = m.machine();
        return VivaConfig.tacticsRetreat() && !t.infected && !t.boss() && t.movement == MachineType.Movement.GROUND;
    }

    /** Раз в тик из aiStep: отход, вызов подкрепления, ремонт, пробой. */
    static void tick(OrionMachine m) {
        if (!(m.level() instanceof ServerLevel level) || !m.isAlive() || m.isNoAi()) return;
        State s = m.tactics;
        long now = level.getGameTime();
        float frac = m.getHealth() / m.getMaxHealth();
        if (!s.retreating && canRetreat(m) && frac < VivaConfig.tacticsRetreatHealth() && m.getTarget() != null) {
            startRetreat(m, level);
        }
        if (s.retreating) {
            if (frac >= VivaConfig.tacticsRepairUntil() || !canRetreat(m)) {
                s.retreating = false;
                s.called = false;
            } else if (now % 20 == 0 && now - s.lastHurt >= VivaConfig.tacticsRepairDelay()) {
                m.heal((float) (m.getMaxHealth() * VivaConfig.tacticsRepairPerSecond()));
                level.sendParticles(ArmyParticles.SPARK.get(), m.getX(), m.getY(0.6), m.getZ(), 4,
                        m.getBbWidth() * 0.3, m.getBbHeight() * 0.3, m.getBbWidth() * 0.3, 0.05);
            }
        }
        breachTick(m, level);
        if ((m.tickCount + m.getId()) % 40 == 0) Seismic.deployTick(m, level);
    }

    /** Начать отход: один раз вызвать подкрепление — тревога участку цели и сигнал своим в двойном радиусе. */
    static void startRetreat(OrionMachine m, ServerLevel level) {
        State s = m.tactics;
        s.retreating = true;
        LivingEntity target = m.getTarget();
        if (s.called || target == null) return;
        s.called = true;
        double alarm = VivaConfig.tacticsCallAlarm();
        if (alarm > 0) Alarm.raise(level, target.blockPosition(), alarm);
        double r = VivaConfig.armyAlertRange() * 2;
        for (OrionMachine ally : level.getEntitiesOfClass(OrionMachine.class, m.getBoundingBox().inflate(r),
                a -> a != m && a.isAlive() && Factions.sameSide(m, a) && (a.getTarget() == null || !a.getTarget().isAlive()))) {
            if (Factions.canBeTarget(ally, target)) ally.setTarget(target);
        }
        level.playSound(null, m.getX(), m.getY(), m.getZ(), SoundEvents.NOTE_BLOCK_BIT.value(), SoundSource.HOSTILE, 2f, 0.5f);
        if (target instanceof ServerPlayer sp && sp.distanceTo(m) < 64) {
            sp.displayClientMessage(Component.translatable("vivacore.army.call"), true);
        }
    }

    /** Отход: пока машина подбита — уйти от цели на retreat.distance, отстреливаясь (оружие тикает отдельно). */
    static final class RetreatGoal extends Goal {
        private final OrionMachine m;
        private int repath;

        RetreatGoal(OrionMachine m) {
            this.m = m;
            setFlags(EnumSet.of(Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            return m.tactics.retreating;
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void stop() {
            m.getNavigation().stop();
        }

        @Override
        public void tick() {
            LivingEntity target = m.getTarget();
            if (target != null) m.getLookControl().setLookAt(target, 30f, 30f);
            if (--repath > 0) return;
            repath = 20;
            Vec3 from = target != null ? target.position() : (m.home() != null ? Vec3.atCenterOf(m.home()) : m.position());
            Vec3 away = m.position().subtract(from).multiply(1, 0, 1);
            if (away.lengthSqr() < 1e-4) away = new Vec3(m.getRandom().nextDouble() - 0.5, 0, m.getRandom().nextDouble() - 0.5);
            double need = VivaConfig.tacticsRetreatDistance();
            if (target != null && m.distanceTo(target) >= need) {
                m.getNavigation().stop();
                return;
            }
            Vec3 to = from.add(away.normalize().scale(need));
            m.getNavigation().moveTo(to.x, to.y, to.z, 1.15);
        }
    }

    // ---------------------------------------------------------------- пробой стен

    /** Кто закладывает заряды: машины из списка army.tactics.breach.machines (штурмовик, мех, пехота; и заражённые). */
    static boolean breacher(OrionMachine m) {
        return m.machine().movement == MachineType.Movement.GROUND && VivaConfig.tacticsBreachMachines().contains(m.machine().id);
    }

    /** Цель под машиной (под землёй) — осада сверху. */
    static boolean below(OrionMachine m, LivingEntity target) {
        return target.getY() < m.getY() - 3;
    }

    /** Путь до цели есть (машина может дойти или спрыгнуть). Дорого — раз в 20 тиков. */
    static boolean reachable(OrionMachine m, LivingEntity target) {
        var path = m.getNavigation().createPath(target, 1);
        return path != null && path.canReach();
    }

    static void breachTick(OrionMachine m, ServerLevel level) {
        State s = m.tactics;
        if (s.breachCooldown > 0) s.breachCooldown--;
        if (s.breachAt != null) {
            s.waitingBlast = true;
            if (--s.fuse > 0) {
                if (s.fuse % 4 == 0) {
                    Vec3 c = Vec3.atCenterOf(s.breachAt);
                    level.sendParticles(ParticleTypes.SMOKE, c.x, c.y, c.z, 3, 0.3, 0.3, 0.3, 0.01);
                    level.sendParticles(ArmyParticles.SPARK.get(), c.x, c.y, c.z, 2, 0.3, 0.3, 0.3, 0.05);
                }
                return;
            }
            detonate(m, level, s.breachAt);
            s.breachAt = null;
            s.waitingBlast = false;
            return;
        }
        s.waitingBlast = false;
        if (!breacher(m) || !ArmyRules.griefing(level)) return;
        LivingEntity target = m.getTarget();
        if (target == null || !target.isAlive()) {
            s.blockedTicks = 0;
            return;
        }
        // осада: цель под землёй под машиной (рядом по горизонтали) — пробиваться вниз, пока не откроется путь
        boolean siege = below(m, target) && horizontal(m, target) <= VivaConfig.tacticsBreachRange();
        boolean wall = !siege && m.distanceTo(target) <= VivaConfig.tacticsBreachRange() && !m.hasLineOfSight(target);
        if (siege && (m.tickCount + m.getId()) % 20 == 0 && reachable(m, target)) {
            s.blockedTicks = 0; // путь открыт — спрыгнуть (ApproachTargetGoal, dropHeight)
            return;
        }
        if (!siege && !wall) {
            s.blockedTicks = 0;
            return;
        }
        if (++s.blockedTicks < VivaConfig.tacticsBreachDelay() || s.breachCooldown > 0) return;
        BlockPos block = blockingBlock(level, m, target);
        if (block == null) return;
        s.blockedTicks = 0;
        // в осаде — следующий заряд вскоре после взрыва; стена — с обычной перезарядкой
        s.breachCooldown = siege ? VivaConfig.tacticsBreachFuse() + 40 : VivaConfig.tacticsBreachCooldown();
        plant(m, level, block, target);
    }

    static double horizontal(OrionMachine m, LivingEntity target) {
        double dx = target.getX() - m.getX(), dz = target.getZ() - m.getZ();
        return Math.sqrt(dx * dx + dz * dz);
    }

    /** Первый твёрдый ломаемый блок между глазами машины и целью (не blast_proof). */
    @Nullable
    static BlockPos blockingBlock(Level level, OrionMachine m, LivingEntity target) {
        BlockHitResult hit = level.clip(new ClipContext(m.getEyePosition(), target.getEyePosition(), ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE, m));
        if (hit.getType() != HitResult.Type.BLOCK) return null;
        BlockPos pos = hit.getBlockPos();
        BlockState state = level.getBlockState(pos);
        if (state.is(OrionProjectile.BLAST_PROOF) || state.getDestroySpeed(level, pos) < 0) return null;
        return pos;
    }

    /** Заложить заряд: запал fuseTicks, шипение и дым; цель видит сообщение. */
    static void plant(OrionMachine m, ServerLevel level, BlockPos wall, @Nullable LivingEntity target) {
        State s = m.tactics;
        s.breachAt = wall.immutable();
        s.fuse = VivaConfig.tacticsBreachFuse();
        s.waitingBlast = true;
        level.playSound(null, wall, SoundEvents.TNT_PRIMED, SoundSource.HOSTILE, 1.5f, 0.8f);
        // заряд летит от машины к месту (в стену у ног или в яму) — дуга искр
        Vec3 from = m.getEyePosition(), to = Vec3.atCenterOf(wall);
        for (int i = 1; i <= 8; i++) {
            double t = i / 8.0;
            Vec3 p = from.lerp(to, t).add(0, Math.sin(t * Math.PI) * 1.5, 0);
            level.sendParticles(ArmyParticles.SPARK.get(), p.x, p.y, p.z, 1, 0, 0, 0, 0);
        }
        m.getNavigation().stop();
        if (target instanceof ServerPlayer sp) sp.displayClientMessage(Component.translatable("vivacore.army.breach"), true);
    }

    private static void detonate(OrionMachine m, ServerLevel level, BlockPos wall) {
        if (!ArmyRules.griefing(level)) return; // правило выключили, пока горел запал
        Vec3 c = Vec3.atCenterOf(wall);
        if (!ArmyLimits.tryExplosion(level)) return;
        // ванильный взрыв — через ExplosionEvent.Detonate: приваты вычищают свои блоки; свои машины взрыв не ранит
        level.explode(m, m.damageSources().explosion(m, m), null, c.x, c.y, c.z,
                (float) VivaConfig.tacticsBreachPower(), false, Level.ExplosionInteraction.TNT);
    }

    /** Заложив заряд, машина отходит от него на siege.retreatDistance и ждёт взрыва (не стоит в воронке). */
    static final class BlastCoverGoal extends Goal {
        private final OrionMachine m;
        private int repath;

        BlastCoverGoal(OrionMachine m) {
            this.m = m;
            setFlags(EnumSet.of(Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            return m.tactics.waitingBlast && m.tactics.breachAt != null;
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void stop() {
            m.getNavigation().stop();
        }

        @Override
        public void tick() {
            BlockPos at = m.tactics.breachAt;
            if (at == null || --repath > 0) return;
            repath = 10;
            Vec3 c = Vec3.atCenterOf(at);
            Vec3 away = m.position().subtract(c).multiply(1, 0, 1);
            double need = VivaConfig.tacticsSiegeRetreat();
            if (away.length() >= need) {
                m.getNavigation().stop();
                return;
            }
            if (away.lengthSqr() < 1e-3) away = new Vec3(m.getRandom().nextDouble() - 0.5, 0, m.getRandom().nextDouble() - 0.5);
            Vec3 to = c.add(away.normalize().scale(need + 1));
            int y = m.level().getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Mth.floor(to.x), Mth.floor(to.z));
            m.getNavigation().moveTo(to.x, Math.min(y, m.getY() + 2), to.z, 1.2);
        }
    }

    /** Для тестов: тактическое состояние. */
    static boolean retreating(OrionMachine m) {
        return m.tactics.retreating;
    }

    /** Угол между двумя точками вокруг центра, градусы (для тестов флангов). */
    static double angleBetween(Vec3 center, Vec3 a, Vec3 b) {
        double aa = Math.atan2(a.z - center.z, a.x - center.x), bb = Math.atan2(b.z - center.z, b.x - center.x);
        return Math.abs(Mth.wrapDegrees(Math.toDegrees(aa - bb)));
    }
}
