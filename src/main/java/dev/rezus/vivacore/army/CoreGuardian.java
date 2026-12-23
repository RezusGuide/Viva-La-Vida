package dev.rezus.vivacore.army;

import dev.rezus.vivacore.VivaConfig;
import java.util.EnumSet;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.PlayState;
import software.bernie.geckolib.animation.RawAnimation;

/**
 * Страж ядра «Бетельгейзе»: охраняет ядро лаборатории (не уходит от места появления дальше army.core_guardian.guardian.leash),
 * числа — army.core_guardian.*. Оружие:
 * <ul>
 *   <li>пушка правой руки — залп снарядов (взрывные при vivaArmyGriefing, иначе сквозные), как у танка;</li>
 *   <li>удар об землю вблизи — замах, урон по кругу и отбрасывание;</li>
 *   <li>по летящей цели — самонаводящаяся ракета из ядра.</li>
 * </ul>
 * Фазы по здоровью: 1 — щиты закрыты; 2 — щиты раскрыты, рёв, зовёт машины ОРИОНа рядом, залп длиннее и чаще;
 * 3 — ядро открыто: быстрее ходит, перезарядки вдвое короче, урон ×1,3. Номера в «09 Тесты» нет — GuardianGameTests.
 */
public class CoreGuardian extends OrionMachine {
    private static final EntityDataAccessor<Integer> PHASE = SynchedEntityData.defineId(CoreGuardian.class, EntityDataSerializers.INT);
    private static final ResourceLocation RAGE = ResourceLocation.fromNamespaceAndPath(dev.rezus.vivacore.VivaCore.MOD_ID, "guardian_rage");
    private static final RawAnimation WALK = RawAnimation.begin().thenLoop("animation.core_guardian.walk");
    private static final RawAnimation[] IDLE = {
            RawAnimation.begin().thenLoop("animation.core_guardian.phase1_idle"),
            RawAnimation.begin().thenLoop("animation.core_guardian.phase2_idle"),
            RawAnimation.begin().thenLoop("animation.core_guardian.phase3_idle")};
    private static final RawAnimation DEATH = RawAnimation.begin().thenPlayAndHold("animation.core_guardian.death");

    int cannonCooldown = 20;
    int volleyLeft;
    private int volleyGap;
    int slamCooldown;
    /** Замах удара: ≥ 0 — идёт, по нулю удар. */
    int slamTimer = -1;
    int missileCooldown;

    public CoreGuardian(EntityType<? extends CoreGuardian> type, Level level, MachineType machine) {
        super(type, level, machine);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(PHASE, 1);
    }

    public int phase() {
        return Mth.clamp(entityData.get(PHASE), 1, 3);
    }

    /** Перезарядки по фазе: 1 — полные, 2 — ×0,75, 3 — ×0,5. */
    private double cooldownFactor() {
        return switch (phase()) {
            case 2 -> 0.75;
            case 3 -> 0.5;
            default -> 1.0;
        };
    }

    private float damageFactor() {
        return phase() == 3 ? 1.3f : 1f;
    }

    @Override
    protected void addMovementGoals() {
        goalSelector.addGoal(1, new GuardGoal(this));
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    // ---------------------------------------------------------------- бой

    @Override
    public void aiStep() {
        super.aiStep();
        if (level().isClientSide() || !isAlive() || isNoAi()) return;
        updatePhase();
        if (cannonCooldown > 0) cannonCooldown--;
        if (slamCooldown > 0) slamCooldown--;
        if (missileCooldown > 0) missileCooldown--;
        if (slamTimer >= 0) {
            if (--slamTimer < 0) slam();
            return;
        }
        LivingEntity t = getTarget();
        if (t == null || !t.isAlive() || !Factions.isTarget(this, t)) {
            volleyLeft = 0;
            return;
        }
        double dist = distanceTo(t);
        if (slamCooldown <= 0 && canSlam(t)) {
            startSlam();
            return;
        }
        boolean see = hasLineOfSight(t);
        if (Tactics.airborne(t, VivaConfig.titanFlyingHeight()) && missileCooldown <= 0 && see && dist <= fireRange() * 2) {
            launchMissile(t);
            missileCooldown = (int) Math.max(1, VivaConfig.guardianMissileCooldown() * cooldownFactor());
        }
        if (volleyLeft > 0) {
            if (--volleyGap <= 0) {
                fireShell(t);
                volleyLeft--;
                volleyGap = VivaConfig.machineBurstGap(machine());
            }
        } else if (cannonCooldown <= 0 && see && dist <= fireRange()) {
            volleyLeft = VivaConfig.machineBurst(machine()) + (phase() - 1);
            volleyGap = 0;
            cannonCooldown = (int) Math.max(1, VivaConfig.machineCooldown(machine()) * cooldownFactor());
            triggerAnim("attack", "attack_cannon");
        }
    }

    /** Цель рядом и на одном уровне — удар об землю. */
    boolean canSlam(LivingEntity t) {
        double dx = t.getX() - getX(), dz = t.getZ() - getZ();
        return Math.sqrt(dx * dx + dz * dz) <= VivaConfig.guardianSlamRange() + getBbWidth() / 2
                && Math.abs(t.getY() - getY()) < 3;
    }

    void startSlam() {
        slamTimer = VivaConfig.guardianSlamWindup();
        volleyLeft = 0;
        getNavigation().stop();
        triggerAnim("attack", "attack_slam");
        level().playSound(null, getX(), getY(), getZ(), SoundEvents.RAVAGER_ATTACK, SoundSource.HOSTILE, 2f, 0.5f);
    }

    /** Удар об землю: урон по кругу (к краю — до половины) и отбрасывание; своих не задевает. @return задетых */
    int slam() {
        if (!(level() instanceof ServerLevel server)) return 0;
        slamCooldown = (int) Math.max(1, VivaConfig.guardianSlamCooldown() * cooldownFactor());
        double r = VivaConfig.guardianSlamRadius();
        int hit = 0;
        for (LivingEntity e : server.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(r, 2, r),
                e -> Factions.canBeTarget(this, e) && !Factions.sameSide(this, e))) {
            double d = Math.sqrt(e.distanceToSqr(getX(), e.getY(), getZ()));
            if (d > r + getBbWidth() / 2) continue;
            float k = (float) Math.max(0.5, 1.0 - d / (r + getBbWidth() / 2) * 0.5);
            if (e.hurt(damageSources().mobAttack(this), (float) VivaConfig.guardianSlamDamage() * k * damageFactor())) hit++;
            Vec3 push = e.position().subtract(position()).multiply(1, 0, 1);
            if (push.lengthSqr() < 1e-4) push = new Vec3(1, 0, 0);
            double kb = VivaConfig.guardianSlamKnockback();
            e.push(push.normalize().x * kb, 0.45 * kb, push.normalize().z * kb);
            e.hurtMarked = true;
        }
        BlockState ground = server.getBlockState(blockPosition().below());
        if (!ground.isAir()) {
            server.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, ground), getX(), getY() + 0.1, getZ(),
                    80, r * 0.5, 0.1, r * 0.5, 0.2);
        }
        server.sendParticles(ParticleTypes.EXPLOSION, getX(), getY() + 0.3, getZ(), 3, r * 0.3, 0.1, r * 0.3, 0);
        server.playSound(null, getX(), getY(), getZ(), SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 2f, 0.6f);
        combat.shotsFired++;
        return hit;
    }

    private void fireShell(LivingEntity t) {
        boolean griefing = ArmyRules.griefing(level());
        combat.fire(t.getRootVehicle().getBoundingBox().getCenter(), 0,
                griefing ? OrionProjectile.Kind.SHELL : OrionProjectile.Kind.PIERCING,
                (float) VivaConfig.machineDamage(machine()) * damageFactor(), (float) VivaConfig.guardianShellPower(),
                VivaConfig.machineProjectileSpeed(machine()), VivaConfig.machineSpread(machine()), null);
    }

    /** Самонаводящаяся ракета из ядра по летящей цели. */
    @Nullable
    OrionProjectile launchMissile(LivingEntity t) {
        if (!(level() instanceof ServerLevel server)) return null;
        Vec3 from = combat.muzzle(1);
        if (!ArmyLimits.canSpawnProjectile(server, from)) return null;
        Vec3 dir = t.getRootVehicle().getBoundingBox().getCenter().subtract(from).normalize();
        OrionProjectile p = OrionProjectile.create(server, this, OrionProjectile.Kind.MISSILE,
                (float) VivaConfig.guardianMissileDamage() * damageFactor(), 1.5f);
        p.homing(t, VivaConfig.guardianMissileLifetime(), 8, 4);
        p.setPos(from);
        p.setDeltaMovement(dir.scale(1.2).add(0, 0.3, 0));
        server.addFreshEntity(p);
        server.playSound(null, from.x, from.y, from.z, SoundEvents.FIREWORK_ROCKET_LAUNCH, SoundSource.HOSTILE, 2.5f, 0.7f);
        combat.shotsFired++;
        return p;
    }

    // ---------------------------------------------------------------- фазы

    void updatePhase() {
        float hp = getHealth() / getMaxHealth();
        int want = hp <= VivaConfig.guardianPhase3() ? 3 : hp <= VivaConfig.guardianPhase2() ? 2 : 1;
        if (want > phase()) setPhase(want);
    }

    /** Новая фаза: рёв и анимация; во 2-й — зов машин ОРИОНа рядом, в 3-й — быстрее ходит. */
    void setPhase(int p) {
        entityData.set(PHASE, p);
        if (!(level() instanceof ServerLevel server)) return;
        triggerAnim("attack", p == 2 ? "phase2_open" : "phase3_break");
        server.playSound(null, getX(), getY(), getZ(), SoundEvents.RAVAGER_ROAR, SoundSource.HOSTILE, 4f, 0.5f);
        server.playSound(null, getX(), getY(), getZ(), SoundEvents.BEACON_POWER_SELECT, SoundSource.HOSTILE, 3f, 0.5f);
        server.sendParticles(ArmyParticles.SPARK.get(), getX(), getY(0.6), getZ(), 40, 1, 1, 1, 0.3);
        LivingEntity t = getTarget();
        if (p == 2 && t != null && t.isAlive()) {
            markAll(server, position(), VivaConfig.guardianCallRange(), t, VivaConfig.armyGrudgeTicks(), machine().infected);
        }
        if (p == 3) {
            var speed = getAttribute(Attributes.MOVEMENT_SPEED);
            if (speed != null && !speed.hasModifier(RAGE)) {
                speed.addPermanentModifier(new AttributeModifier(RAGE, 0.3, AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
            }
        }
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("vivacore:phase", phase());
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("vivacore:phase")) entityData.set(PHASE, Mth.clamp(tag.getInt("vivacore:phase"), 1, 3));
    }

    // ---------------------------------------------------------------- анимации

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "main", 5, state -> {
            CoreGuardian g = state.getAnimatable();
            if (g.isDeadOrDying()) return state.setAndContinue(DEATH);
            double moved = g.position().distanceToSqr(g.xo, g.yo, g.zo);
            return state.setAndContinue(moved > 1.0e-4 ? WALK : IDLE[g.phase() - 1]);
        }));
        AnimationController<CoreGuardian> attack = new AnimationController<>(this, "attack", 0, state -> PlayState.STOP);
        for (String name : new String[] {"attack_cannon", "attack_slam", "roar", "phase2_open", "phase3_break"}) {
            attack.triggerableAnim(name, RawAnimation.begin().thenPlay("animation.core_guardian." + name));
        }
        controllers.add(attack);
    }

    // ---------------------------------------------------------------- движение

    /** Охрана: идёт к цели (на удар), но не дальше поводка от места появления; без цели — возвращается. */
    static final class GuardGoal extends Goal {
        private final CoreGuardian g;
        private int repath, check, aside, straight, watch;
        private Vec3 seen = Vec3.ZERO;
        private Vec3 last = Vec3.ZERO;

        /** Путь есть, а за две секунды почти не сдвинулся: топчется — десять секунд идёт прямо. */
        private boolean stalled() {
            if (++watch < 40) return false;
            watch = 0;
            boolean still = g.position().distanceToSqr(seen) < 1;
            seen = g.position();
            if (still) straight = 200;
            return still;
        }

        /** Идти прямо: ступени по блоку, лес насквозь (при vivaArmyGriefing), упёрся — в обход. */
        private void stride(LivingEntity t) {
            g.setBase(Attributes.STEP_HEIGHT, 1.6);
            Vec3 dir = new Vec3(t.getX() - g.getX(), 0, t.getZ() - g.getZ()).normalize();
            if (aside > 0) {
                aside--;
                dir = dir.yRot(1.05f * (aside / 60 % 2 == 0 ? 1 : -1));
            }
            Vec3 to = g.position().add(dir.scale(4));
            g.getMoveControl().setWantedPosition(to.x, g.getY(), to.z, 1.0);
            if (g.tickCount % 4 == 0) MechTitan.crushAhead(g, dir, false);
            if (++check < 20) return;
            check = 0;
            if (g.position().distanceToSqr(last) < 0.25) {
                MechTitan.crushAhead(g, dir, true);
                if (aside == 0) aside = 120;
            }
            last = g.position();
        }

        GuardGoal(CoreGuardian g) {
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
        public void tick() {
            if (g.slamTimer >= 0) {
                g.getNavigation().stop();
                return;
            }
            BlockPos home = g.home() != null ? g.home() : g.blockPosition();
            Vec3 homeAt = Vec3.atBottomCenterOf(home);
            // босс события сторожить нечего — идёт на игрока
            double leash = g.getPersistentData().contains(dev.rezus.vivacore.events.BossHuntEvent.TAG) ? 1000 : VivaConfig.guardianLeash();
            LivingEntity t = g.getTarget();
            if (t != null && t.isAlive()) {
                g.getLookControl().setLookAt(t, 30f, 30f);
                g.setYBodyRot(g.yHeadRot);
                boolean inLeash = t.position().distanceTo(homeAt) <= leash + 4;
                if (inLeash && !g.canSlam(t)) {
                    if (--repath <= 0) {
                        repath = 10;
                        g.getNavigation().moveTo(t, 1.0);
                    }
                    // тело широкое: на холмах и в лесу путь часто не строится — тогда идёт прямо, как титан
                    if (leash < 1000 || g.distanceTo(t) <= 12) straight = 0; // в лаборатории всё как было
                    else if (g.getNavigation().isDone() || straight > 0 || stalled()) {
                        if (straight > 0) straight--;
                        g.getNavigation().stop();
                        stride(t);
                    }
                    return;
                }
                if (!inLeash && g.position().distanceTo(homeAt) > 3) {
                    if (--repath <= 0) {
                        repath = 20;
                        g.getNavigation().moveTo(homeAt.x, homeAt.y, homeAt.z, 1.0);
                    }
                    return;
                }
                g.getNavigation().stop();
                return;
            }
            if (g.position().distanceTo(homeAt) > 2 && --repath <= 0) {
                repath = 40;
                g.getNavigation().moveTo(homeAt.x, homeAt.y, homeAt.z, 0.8);
            }
        }
    }
}
