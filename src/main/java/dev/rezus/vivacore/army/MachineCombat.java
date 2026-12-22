package dev.rezus.vivacore.army;

import dev.rezus.vivacore.VivaConfig;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Оружие одной машины ОРИОНа (задача 7). Все числа — конфиг army.&lt;id&gt;.*.
 * Пули (очереди, пулемёт вертолёта, снайпер) — мгновенный выстрел {@link Hitscan} без сущности (задача 9, тест 38);
 * сущностями остаются ракеты, снаряд танка и сквозной снаряд тяжёлых — с лимитом {@link ArmyLimits}.
 * Стреляет только по своей цели (getTarget) при прямой видимости; тяжёлые взрывные снаряды при выключенном
 * vivaArmyGriefing становятся сквозными и могут бить через лёгкие блоки (не больше pierceBlocks).
 * <ul>
 *   <li>RIFLE / CANNON / MECH — очереди (у меха — поочерёдно из двух стволов);</li>
 *   <li>SNIPER — за laserTicks до выстрела на цель светит красный луч (синхронизируется клиенту), потом один выстрел;</li>
 *   <li>HELICOPTER — пулемёт очередями + ракеты по своей перезарядке (взрывные или сквозные);</li>
 *   <li>TANK — тяжёлый снаряд (взрывной или сквозной);</li>
 *   <li>SWARM — без снарядов: наниты бьют всех целей, касающихся роя, раз в cooldownTicks.</li>
 * </ul>
 */
public final class MachineCombat {
    private final OrionMachine m;
    private int cooldown;
    private int burstLeft;
    private int burstTimer;
    private int muzzleIndex;
    private int laserTimer;
    private int rocketCooldown;
    private int rocketPod;
    /** Танк: сколько тиков цель рядом, но за стеной. */
    private int wallTicks;
    /** Для тестов: сколько выстрелов сделано. */
    int shotsFired;
    /** Где и когда цель видели в последний раз (подавление — Tactics). */
    @javax.annotation.Nullable
    Vec3 lastSeen;
    long lastSeenAt = -100_000;
    /** Для тестов: сколько очередей ушло «в подавление» — по месту, где цель видели. */
    int suppressShots;

    MachineCombat(OrionMachine m) {
        this.m = m;
    }

    void tick() {
        MachineType t = m.machine();
        MachineType.Weapon weapon = t.weapon();
        // у титана своё оружие — MechTitan (номера в «09 Тесты» нет)
        if (weapon == MachineType.Weapon.NONE || weapon == MachineType.Weapon.TITAN || weapon == MachineType.Weapon.GUARDIAN) return;
        if (cooldown > 0) cooldown--;
        if (rocketCooldown > 0) rocketCooldown--;
        if (weapon == MachineType.Weapon.SWARM) {
            swarmTick(t);
            return;
        }
        LivingEntity target = m.getTarget();
        if (target == null || !target.isAlive() || !Factions.isTarget(m, target)
                || m.distanceTo(target) > m.fireRange() * 1.5 + 4) {
            stopLaser();
            burstLeft = 0;
            return;
        }
        if (m.hasLineOfSight(target)) {
            lastSeen = aimOf(target);
            lastSeenAt = m.level().getGameTime();
        }
        switch (weapon) {
            case SNIPER -> sniperTick(t, target);
            case TANK -> {
                boolean griefing = ArmyRules.griefing(m.level());
                boolean sees = canShoot(target, !griefing);
                wallTicks = sees || m.distanceTo(target) > VivaConfig.tacticsBreachRange() ? 0 : wallTicks + 1;
                if (cooldown <= 0 && griefing && wallTicks >= VivaConfig.tacticsBreachDelay()) {
                    // цель за стеной — снаряд в стену (как заряд пехоты; blast_proof не берёт)
                    net.minecraft.core.BlockPos wall = Tactics.blockingBlock(m.level(), m, target);
                    if (wall != null) {
                        fire(Vec3.atCenterOf(wall), 0, OrionProjectile.Kind.SHELL, (float) VivaConfig.machineDamage(t),
                                (float) VivaConfig.tankShellPower(), VivaConfig.machineProjectileSpeed(t), 0, "shoot");
                        cooldown = VivaConfig.machineCooldown(t);
                    }
                }
                if (cooldown <= 0 && sees) {
                    fire(lead(target, VivaConfig.machineProjectileSpeed(t)), 0, griefing ? OrionProjectile.Kind.SHELL : OrionProjectile.Kind.PIERCING,
                            (float) VivaConfig.machineDamage(t), (float) VivaConfig.tankShellPower(),
                            VivaConfig.machineProjectileSpeed(t), VivaConfig.machineSpread(t), "shoot");
                    cooldown = VivaConfig.machineCooldown(t);
                }
            }
            case HELICOPTER -> {
                boolean griefing = ArmyRules.griefing(m.level());
                if (rocketCooldown <= 0 && canShoot(target, !griefing)) {
                    rocketPod = rocketPod == 1 ? 2 : 1;
                    fire(aimOf(target), rocketPod, griefing ? OrionProjectile.Kind.ROCKET : OrionProjectile.Kind.PIERCING,
                            (float) VivaConfig.heliRocketDamage(), (float) VivaConfig.heliRocketPower(),
                            VivaConfig.heliRocketSpeed(), VivaConfig.machineSpread(t), "rocket");
                    rocketCooldown = VivaConfig.heliRocketCooldown();
                }
                burstTick(t, target, 0);
            }
            case GUNSHIP -> burstTick(t, target, 0); // по наземным и летящим; ракеты и бомбы — Gunship
            default -> burstTick(t, target, -1);
        }
    }

    /** Очереди: muzzle ≥ 0 — всегда этот ствол, −1 — по очереди все стволы модели. */
    private void burstTick(MachineType t, LivingEntity target, int muzzle) {
        Vec3 aim = burstAim(target);
        if (burstLeft > 0) {
            if (--burstTimer <= 0) {
                if (aim != null) {
                    int idx = muzzle >= 0 ? muzzle : (muzzleIndex++ % t.muzzles().length);
                    fire(aim, idx, OrionProjectile.Kind.BULLET, (float) VivaConfig.machineDamage(t), 0f,
                            VivaConfig.machineProjectileSpeed(t), VivaConfig.machineSpread(t), t.shootAnim());
                }
                burstLeft--;
                burstTimer = VivaConfig.machineBurstGap(t);
            }
        } else if (cooldown <= 0 && aim != null) {
            if (!canShoot(target, false)) suppressShots++;
            burstLeft = VivaConfig.machineBurst(t);
            burstTimer = 0;
            cooldown = VivaConfig.machineCooldown(t);
        }
    }

    private void sniperTick(MachineType t, LivingEntity target) {
        if (laserTimer > 0) {
            m.setLaserTarget(target.getId());
            if (--laserTimer == 0) {
                if (canShoot(target, false)) {
                    fire(aimOf(target), 0, OrionProjectile.Kind.BULLET, (float) VivaConfig.machineDamage(t), 0f,
                            VivaConfig.machineProjectileSpeed(t), VivaConfig.machineSpread(t), t.shootAnim());
                }
                cooldown = VivaConfig.machineCooldown(t);
                stopLaser();
            }
        } else if (cooldown <= 0 && canShoot(target, false)) {
            laserTimer = VivaConfig.sniperLaserTicks();
            m.setLaserTarget(target.getId());
        }
    }

    private void stopLaser() {
        laserTimer = 0;
        m.setLaserTarget(-1);
    }

    private void swarmTick(MachineType t) {
        if (cooldown > 0) return;
        cooldown = VivaConfig.machineCooldown(t);
        double r = VivaConfig.swarmAuraRadius();
        for (LivingEntity e : m.level().getEntitiesOfClass(LivingEntity.class, m.getBoundingBox().inflate(r),
                e -> Factions.isTarget(m, e))) {
            e.hurt(m.damageSources().mobAttack(m), (float) VivaConfig.machineDamage(t));
            shotsFired++;
        }
    }

    /** Точка прицела: центр цели (её транспорта). */
    static Vec3 aimOf(LivingEntity target) {
        return new Vec3(target.getX(), target.getY(0.6), target.getZ());
    }

    /** По летящему медленный снаряд пускается с упреждением — туда, где цель будет. */
    private Vec3 lead(LivingEntity target, double speed) {
        Vec3 aim = aimOf(target);
        if (!Tactics.airborne(target, 3)) return aim;
        return aim.add(target.getKnownMovement().scale(aim.distanceTo(m.getEyePosition()) / Math.max(0.1, speed)));
    }

    /** Середину цели закрывает край крыши или бруствер, а голову видно — целиться в голову. */
    private Vec3 clearAim(Vec3 from, Vec3 aim) {
        LivingEntity target = m.getTarget();
        if (target == null || aim.distanceToSqr(aimOf(target)) > 1e-6 || clear(from, aim)) return aim;
        Vec3 head = target.getEyePosition();
        return clear(from, head) ? head : aim;
    }

    private boolean clear(Vec3 from, Vec3 to) {
        return m.level().clip(new net.minecraft.world.level.ClipContext(from, to, net.minecraft.world.level.ClipContext.Block.COLLIDER,
                net.minecraft.world.level.ClipContext.Fluid.NONE, m)).getType() == net.minecraft.world.phys.HitResult.Type.MISS;
    }

    /**
     * Куда бить очередью: в цель, если видна; иначе (army.tactics.suppression) ещё suppression.ticks тиков — туда,
     * где её видели в последний раз: подавление, пока фланги обходят укрытие. null — не стрелять.
     */
    @javax.annotation.Nullable
    Vec3 burstAim(LivingEntity target) {
        if (canShoot(target, false)) return aimOf(target);
        if (VivaConfig.tacticsSuppression() && lastSeen != null
                && m.level().getGameTime() - lastSeenAt <= VivaConfig.tacticsSuppressTicks()) {
            return lastSeen;
        }
        return null;
    }

    /** Тяжёлые взрывные (танк, ракеты вертолёта) при выключенном vivaArmyGriefing — сквозные: видят цель за лёгкой стеной. */
    public boolean piercingCapable() {
        MachineType.Weapon w = m.machine().weapon();
        return (w == MachineType.Weapon.TANK || w == MachineType.Weapon.HELICOPTER) && !ArmyRules.griefing(m.level());
    }

    /** Цель достижима для оружия: прямая видимость или (для сквозных) только лёгкие блоки между. */
    public boolean canEngage(LivingEntity target) {
        return canShoot(target, piercingCapable());
    }

    /** Прямая видимость; allowPierce — ещё и сквозь лёгкие блоки (не больше pierceBlocks, без blast_proof). */
    boolean canShoot(LivingEntity target, boolean allowPierce) {
        if (m.hasLineOfSight(target)) return true;
        return allowPierce && pierceable(m.level(), m.getEyePosition(), target.getEyePosition(), VivaConfig.armyPierceBlocks());
    }

    /** Между from и to только лёгкие блоки (vivacore:pierceable, не blast_proof), не больше max. */
    static boolean pierceable(BlockGetter level, Vec3 from, Vec3 to, int max) {
        int[] count = {0};
        Boolean blocked = BlockGetter.traverseBlocks(from, to, level, (lvl, pos) -> {
            BlockState state = lvl.getBlockState(pos);
            VoxelShape shape = state.getCollisionShape(lvl, pos);
            if (shape.isEmpty() || shape.clip(from, to, pos) == null) return null;
            if (state.is(OrionProjectile.BLAST_PROOF) || !state.is(OrionProjectile.PIERCEABLE)) return Boolean.TRUE;
            return ++count[0] > max ? Boolean.TRUE : null;
        }, lvl -> Boolean.FALSE);
        return !blocked;
    }

    /** Мировая позиция ствола index (модель смотрит в −Z, +X — правая сторона модели). */
    Vec3 muzzle(int index) {
        float[][] all = m.machine().muzzles();
        float[] p = all[Math.max(0, Math.min(all.length - 1, index))];
        return point(p[0], p[1], p[2]);
    }

    /** Мировая позиция точки модели (px, как у стволов) — с поворотом корпуса и масштабом. */
    Vec3 point(float px, float py, float pz) {
        float[] p = {px, py, pz};
        float yaw = m.yBodyRot * Mth.DEG_TO_RAD;
        Vec3 forward = new Vec3(-Mth.sin(yaw), 0, Mth.cos(yaw));
        Vec3 right = new Vec3(-Mth.cos(yaw), 0, -Mth.sin(yaw));
        double s = m.modelScale() / 16.0; // модель рисуется с масштабом army.<id>.scale — стволы тоже
        double up = (p[1] + m.machine().modelOffsetPx()) * s;
        return m.position().add(right.scale(p[0] * s)).add(0, up, 0).add(forward.scale(-p[2] * s));
    }

    /** Позиция ствола на клиенте с интерполяцией (для луча снайпера). */
    public Vec3 muzzleAt(float partialTick) {
        Vec3 now = muzzle(0);
        return now.subtract(m.position()).add(m.getPosition(partialTick));
    }

    void fire(Vec3 aim, int muzzleIdx, OrionProjectile.Kind kind, float damage, float power,
                      double speed, double spread, String anim) {
        if (!(m.level() instanceof ServerLevel level)) return;
        Vec3 from = muzzle(muzzleIdx);
        Vec3 dir = clearAim(from, aim).subtract(from);
        if (kind == OrionProjectile.Kind.BULLET && VivaConfig.armyHitscanBullets()) {
            // пули — мгновенный выстрел без сущности (задача 9, тест 38)
            MachineType t = m.machine();
            byte tracer = t.weapon() == MachineType.Weapon.SNIPER ? ArmyNetwork.KIND_SNIPER : ArmyNetwork.KIND_BULLET;
            Hitscan.fire(level, m, from, Hitscan.spread(m.getRandom(), dir, spread * m.spreadFactor()),
                    m.fireRange() * VivaConfig.armyHitscanRangeFactor(), damage, null, tracer);
        } else {
            // ракеты, снаряд танка, сквозной снаряд тяжёлых — сущности, но не больше лимита на участок
            if (!ArmyLimits.canSpawnProjectile(level, from)) return;
            OrionProjectile p = OrionProjectile.create(level, m, kind, damage, power);
            p.setPos(from);
            if (kind == OrionProjectile.Kind.SHELL && m.getTarget() != null && Tactics.airborne(m.getTarget(), 3)) p.flak(m.getTarget());
            p.shoot(dir.x, dir.y, dir.z, (float) speed, (float) spread);
            level.addFreshEntity(p);
            level.sendParticles(ArmyParticles.MUZZLE_FLASH.get(), from.x, from.y, from.z, 1, 0, 0, 0, 0);
        }
        if (anim != null) {
            m.triggerAnim("attack", anim);
        }
        shotsFired++;
    }

    /** Для тестов. */
    public int shotsFired() {
        return shotsFired;
    }
}
