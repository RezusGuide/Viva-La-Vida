package dev.rezus.vivacore.army;

import dev.rezus.vivacore.VivaConfig;
import dev.rezus.vivacore.orion.Orion;
import java.util.EnumSet;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.entity.EntitySelector;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.PlayState;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

/**
 * Машина ОРИОНа (заметка «16 Враги-армия»). Общая основа всех машин: наземные — этот класс, летающие —
 * {@link FlyingMachine}, страж ядра — этот же класс с движением STATIC (стоит, смотрит на игрока; фазы — позже).
 * <p>
 * Поведение пока простое (без оружия — задача 7): патрулирует вокруг точки появления; заметив игрока (не в
 * творческом режиме и не наблюдателя), поворачивается к нему и подходит на дистанцию «огня» (конфиг), но не атакует.
 * После отмены программы ОРИОНа незаражённые машины отключаются (задача 11): в течение army.combat.shutdownSeconds
 * каждая в случайный момент проигрывает анимацию death и исчезает без дропа и опыта. Заражённых ведёт заражение —
 * они остаются. (Раньше машины «засыпали» с NoAI, и их добивали заражённые.)
 * Тяжёлые без игроков рядом исчезают через army.limits.heavyDespawnSeconds.
 * <p>
 * Анимации по состоянию: смерть → death; сон → стоп; движется → move (walk/move/fly); иначе → idle (idle/hover).
 * К костям модели по именам код не обращается.
 */
public class OrionMachine extends PathfinderMob implements GeoEntity {
    protected final MachineType machine;
    private final AnimatableInstanceCache geoCache = GeckoLibUtil.createInstanceCache(this);
    private final RawAnimation animMove, animIdle;
    @Nullable
    private final RawAnimation animDeath;

    /** Точка, вокруг которой машина патрулирует. Задаётся при появлении, сохраняется в NBT. */
    @Nullable
    protected BlockPos home;
    private boolean configApplied;
    /** Старое (до задачи 11) «усыпление» отменой программы — из сохранений: такую машину будим и отключаем. */
    private boolean sleptByOrion;
    /** Тик, на котором машина отключится после отмены программы (−1 — не назначен). */
    private long shutdownAt = -1;
    /** Машина отключилась (отмена программы): без дропа и опыта. */
    private boolean shutDown;
    /** Вызвана яйцом или командой, когда программа уже была отменена, — не отключается. */
    private boolean keepAfterCancel;
    private int noPlayerTicks;
    /** Оружие (задача 7). */
    final MachineCombat combat = new MachineCombat(this);
    /** Тактика: отход, ремонт, пробой, шаги уклонения ({@link Tactics}). */
    final Tactics.State tactics = new Tactics.State();
    /** Цель лазера снайпера (id сущности, −1 — нет) — синхронизируется клиенту, рисует луч. */
    private static final net.minecraft.network.syncher.EntityDataAccessor<Integer> LASER_TARGET =
            net.minecraft.network.syncher.SynchedEntityData.defineId(OrionMachine.class,
                    net.minecraft.network.syncher.EntityDataSerializers.INT);

    /** Больна, хотя тип здоровый: титан и вертолёт финала обороны ({@link dev.rezus.vivacore.events.Defence}). Клиенту — вид с наростами. */
    private static final net.minecraft.network.syncher.EntityDataAccessor<Boolean> SICK =
            net.minecraft.network.syncher.SynchedEntityData.defineId(OrionMachine.class,
                    net.minecraft.network.syncher.EntityDataSerializers.BOOLEAN);

    public OrionMachine(EntityType<? extends OrionMachine> type, Level level, MachineType machine) {
        super(type, level);
        this.machine = machine;
        this.animMove = RawAnimation.begin().thenLoop(machine.anim(machine.animMove));
        this.animIdle = RawAnimation.begin().thenLoop(machine.anim(machine.animIdle));
        this.animDeath = machine.animDeath == null ? null : RawAnimation.begin().thenPlayAndHold(machine.anim(machine.animDeath));
        this.xpReward = 5;
        addMachineGoals();
    }

    public MachineType machine() {
        return machine;
    }

    /** На стороне заражения: заражённый тип или больной босс. Здоровые машины и ОРИОН ей враги, мобы Spore — свои. */
    public boolean infected() {
        return machine.infected || sick();
    }

    /** Больной босс: рисуется моделью и текстурой «id_infected». */
    public boolean sick() {
        return entityData.get(SICK);
    }

    public void setSick(boolean sick) {
        entityData.set(SICK, sick);
    }

    /** Базовые атрибуты. Числа конфига ставятся при появлении ({@link #applyConfig}) — конфиг сервера ещё не загружен. */
    public static AttributeSupplier.Builder createAttributes(MachineType t) {
        return PathfinderMob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, t.defaultHealth)
                .add(Attributes.MOVEMENT_SPEED, Math.max(t.defaultSpeed, 0.01))
                .add(Attributes.FLYING_SPEED, Math.max(t.defaultSpeed, 0.01))
                .add(Attributes.ARMOR, t.defaultArmor)
                .add(Attributes.FOLLOW_RANGE, Math.max(t.defaultDetectRange, 16))
                .add(Attributes.KNOCKBACK_RESISTANCE, t.heavy || t.boss() ? 1.0 : 0.2)
                // задача 11: большая наземная техника переезжает ступеньку в блок (иначе при езде напрямую застревает)
                .add(Attributes.STEP_HEIGHT, t.heavy && t.movement == MachineType.Movement.GROUND ? 1.0 : 0.6);
    }

    /** registerGoals вызывается из конструктора Mob раньше, чем присвоено поле machine, — цели добавляем здесь. */
    @Override
    protected void registerGoals() {
    }

    private void addMachineGoals() {
        if (machine.movement == MachineType.Movement.STATIC) {
            goalSelector.addGoal(1, new LookAtPlayerGoal(this, Player.class, 24f));
            return;
        }
        addMovementGoals();
        goalSelector.addGoal(3, new LookAtPlayerGoal(this, Player.class, 16f));
        goalSelector.addGoal(4, new RandomLookAroundGoal(this));
        // и безоружные дроны тоже: заметив врага, они зовут своих рядом (alertAllies)
        targetSelector.addGoal(1, new FactionTargetGoal(this));
    }

    /** Движение: подойти к цели и патруль. У вертолёта — своё. */
    protected void addMovementGoals() {
        // отход подбитой машины (сам решает Tactics.tick; заражённые и боссы не отходят)
        if (machine.movement == MachineType.Movement.GROUND && !machine.infected && !machine.boss()) {
            goalSelector.addGoal(0, new Tactics.RetreatGoal(this));
        }
        if (machine.movement == MachineType.Movement.GROUND && !machine.boss()) {
            goalSelector.addGoal(0, new Tactics.BlastCoverGoal(this)); // отойти от своего заряда
        }
        goalSelector.addGoal(1, new ApproachTargetGoal(this));
        goalSelector.addGoal(2, new PatrolGoal(this));
    }

    /**
     * Осада подземного игрока: машина спрыгивает в пробитую шахту с высоты до army.tactics.breach.dropHeight (путь с таким
     * перепадом ищется только когда цель ниже) и не разбивается — машина. Номера в «09 Тесты» нет — TacticsGameTests.siege*.
     */
    @Override
    public int getMaxFallDistance() {
        var t = getTarget();
        if (machine.movement == MachineType.Movement.GROUND && t != null && t.getY() < getY() - 2) {
            return Math.max(super.getMaxFallDistance(), VivaConfig.tacticsSiegeDrop());
        }
        return super.getMaxFallDistance();
    }

    @Override
    public boolean causeFallDamage(float distance, float multiplier, net.minecraft.world.damagesource.DamageSource source) {
        if (machine.movement == MachineType.Movement.GROUND && distance <= VivaConfig.tacticsSiegeDrop() + 1) return false;
        return super.causeFallDamage(distance, multiplier, source);
    }

    /** Дистанция огня (конфиг army.&lt;id&gt;.fireRange). */
    public double fireRange() {
        return VivaConfig.machineFireRange(machine);
    }

    /** Дальность обнаружения (конфиг army.&lt;id&gt;.detectRange). */
    public double detectRange() {
        return VivaConfig.machineDetectRange(machine);
    }

    /** Множитель разброса пуль. */
    public double spreadFactor() {
        return 1.0;
    }

    // ---------------------------------------------------------------- свои и обидчики

    /** Кто недавно ударил машину: на army.combat.grudgeTicks он — цель, даже если его нет в списках сторон. */
    @Nullable
    private java.util.UUID grudge;
    private long grudgeUntil;

    /** Этот недавно напал на машину. */
    boolean hasGrudge(net.minecraft.world.entity.Entity e) {
        return grudge != null && level().getGameTime() < grudgeUntil && grudge.equals(e.getUUID());
    }

    void remember(net.minecraft.world.entity.LivingEntity attacker) {
        grudge = attacker.getUUID();
        grudgeUntil = level().getGameTime() + VivaConfig.armyGrudgeTicks();
    }

    // ---------------------------------------------------------------- наводка: армия знает, где цель

    /**
     * Цель, о которой армия знает (обидчик издалека, дрон-наводчик, сейсмодатчик, /viva test army): машина держит её
     * на любой дистанции и без прямой видимости и идёт к ней. Номера в «09 Тесты» нет — TacticsGameTests.mark*.
     */
    @Nullable
    private java.util.UUID mark;
    private long markUntil;

    /** Отметить цель на ticks тиков; без цели (или цель скрылась) — сразу переключиться на отмеченную. */
    public void mark(net.minecraft.world.entity.LivingEntity target, int ticks) {
        if (!Factions.canBeTarget(this, target)) return;
        long now = level().getGameTime();
        if (!target.getUUID().equals(mark)) markUntil = 0;
        mark = target.getUUID();
        markUntil = Math.max(markUntil, now + ticks);
        var current = getTarget();
        if (current == null || !current.isAlive() || current == target || !hasLineOfSight(current)) setTarget(target);
    }

    /** Цель отмечена для этой машины. */
    public boolean isMarked(@Nullable net.minecraft.world.entity.Entity e) {
        return e != null && mark != null && level().getGameTime() < markUntil && mark.equals(e.getUUID());
    }

    /**
     * Сообщить машинам одной стороны (infected — заражённым, иначе ОРИОНу) в радиусе r, где цель (наводчик,
     * сейсмодатчик, обидчик издалека). @return скольким машинам сообщено
     */
    public static int markAll(ServerLevel level, net.minecraft.world.phys.Vec3 center, double r,
                              net.minecraft.world.entity.LivingEntity target, int ticks, boolean infected) {
        int n = 0;
        for (OrionMachine m : level.getEntitiesOfClass(OrionMachine.class, new net.minecraft.world.phys.AABB(center, center).inflate(r),
                a -> a.isAlive() && !a.isNoAi() && a.infected() == infected)) {
            if (!Factions.canBeTarget(m, target)) continue;
            m.mark(target, ticks);
            n++;
        }
        return n;
    }

    /** На какой дистанции машина держит уже выбранную цель. */
    double keepRange() {
        return Math.max(detectRange(), VivaConfig.armyAlertRange()) * 1.25;
    }

    /**
     * Показать цель своим рядом (army.combat.alertRange): тем, кто её сам не видит, — раньше из группы стреляли только
     * те, у кого враг был на прямой видимости, остальные стояли.
     */
    void alertAllies(net.minecraft.world.entity.LivingEntity target) {
        double r = VivaConfig.armyAlertRange();
        if (r <= 0) return;
        boolean offender = hasGrudge(target);
        for (OrionMachine ally : level().getEntitiesOfClass(OrionMachine.class, getBoundingBox().inflate(r),
                a -> a != this && a.isAlive() && !a.isNoAi() && Factions.sameSide(this, a))) {
            if (ally.getTarget() != null && ally.getTarget().isAlive()) continue;
            if (offender) ally.remember(target);
            if (Factions.isTarget(ally, target) && ally.distanceTo(target) <= ally.keepRange()) ally.setTarget(target);
        }
    }

    @Override
    protected void defineSynchedData(net.minecraft.network.syncher.SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(LASER_TARGET, -1);
        builder.define(SICK, false);
    }

    public int laserTarget() {
        return entityData.get(LASER_TARGET);
    }

    void setLaserTarget(int id) {
        if (entityData.get(LASER_TARGET) != id) entityData.set(LASER_TARGET, id);
    }

    public MachineCombat combat() {
        return combat;
    }

    /** Щит тяжёлого штурмовика: урон спереди (сектор shieldHalfAngle) умножается на frontDamageMultiplier. */
    @Override
    public boolean hurt(net.minecraft.world.damagesource.DamageSource source, float amount) {
        if (machine.shielded() && isHitFromFront(source)) {
            amount *= (float) VivaConfig.heavyFrontMultiplier();
        }
        // свои ракеты и снаряды не ранят ни стрелка, ни союзников: раньше вертолёт подрывал себя взрывом под собой
        if (source.is(net.minecraft.tags.DamageTypeTags.IS_EXPLOSION) && source.getEntity() instanceof OrionMachine m
                && (m == this || Factions.sameSide(this, m))) {
            return false;
        }
        boolean hurt = super.hurt(source, amount);
        if (hurt) {
            tactics.lastHurt = level().getGameTime();
            // армия запоминает, чем игрок бьёт её машины (у заражения — та же память)
            if (source.getEntity() instanceof net.minecraft.server.level.ServerPlayer player) {
                Doctrine.record(player, this, source);
            }
        }
        if (hurt && isAlive() && machine.movement != MachineType.Movement.STATIC
                && source.getEntity() instanceof net.minecraft.world.entity.LivingEntity attacker && Factions.canBeTarget(this, attacker)) {
            remember(attacker);
            if (getTarget() == null || !getTarget().isAlive()) setTarget(attacker);
            alertAllies(attacker);
            // удар издалека (снайпер, лук, пушка) — машина сразу знает, откуда стреляли, и своим сообщает:
            // ОРИОН опаснее ванильных мобов, которые на удар вне обзора не реагируют
            if (VivaConfig.tacticsFarAggro() && level() instanceof ServerLevel server) {
                int ticks = VivaConfig.armyGrudgeTicks();
                mark(attacker, ticks);
                if (distanceTo(attacker) > detectRange() || !hasLineOfSight(attacker)) {
                    markAll(server, position(), VivaConfig.tacticsFarAggroRange(), attacker, ticks, infected());
                    // заражённые машины поднимают и мобов заражения (Spore) — та же система
                    if (infected()) Infection.alertSpore(server, position(), attacker);
                }
            }
        }
        return hurt;
    }

    public boolean isHitFromFront(net.minecraft.world.damagesource.DamageSource source) {
        Vec3 from = source.getSourcePosition();
        if (from == null) return false;
        Vec3 to = from.subtract(position()).multiply(1, 0, 1);
        if (to.lengthSqr() < 1e-6) return false;
        float yaw = yBodyRot * Mth.DEG_TO_RAD;
        Vec3 forward = new Vec3(-Mth.sin(yaw), 0, Mth.cos(yaw));
        double cos = forward.dot(to.normalize());
        return cos >= Math.cos(Math.toRadians(VivaConfig.heavyShieldAngle()));
    }

    /**
     * Смерть: обломки и искры; если убийца — моб Spore или заражённая машина, с шансом army.infection.convertChance
     * на месте машины ОРИОНа встаёт её заражённая версия (дрон, лёгкая и тяжёлая пехота, мех).
     */
    @Override
    public void die(net.minecraft.world.damagesource.DamageSource source) {
        super.die(source);
        if (!(level() instanceof ServerLevel server)) return;
        server.sendParticles(ArmyParticles.DEBRIS.get(), getX(), getY(0.5), getZ(), 14,
                getBbWidth() * 0.4, getBbHeight() * 0.3, getBbWidth() * 0.4, 0.15);
        server.sendParticles(ArmyParticles.SPARK.get(), getX(), getY(0.5), getZ(), 10,
                getBbWidth() * 0.3, getBbHeight() * 0.3, getBbWidth() * 0.3, 0.1);
        MachineType variant = machine.infectedVariant();
        net.minecraft.world.entity.Entity killer = source.getEntity();
        if (variant != null && !machine.infected && (Factions.isSporeMob(killer) || Factions.isInfected(killer))
                && getRandom().nextDouble() < VivaConfig.armyInfectionChance()) {
            OrionMachine infected = ArmyEntities.type(variant).create(server);
            if (infected != null) {
                infected.moveTo(getX(), getY(), getZ(), getYRot(), getXRot());
                infected.finalizeSpawn(server, server.getCurrentDifficultyAt(blockPosition()), MobSpawnType.CONVERSION, null);
                server.addFreshEntity(infected);
                lastConversion = infected;
            }
        }
    }

    /** Для тестов: заражённая машина, вставшая на месте этой. */
    @Nullable
    public OrionMachine lastConversion;

    @Override
    @Nullable
    public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, MobSpawnType spawnType,
                                        @Nullable SpawnGroupData data) {
        applyConfig(true);
        boolean byHand = spawnType == MobSpawnType.SPAWN_EGG || spawnType == MobSpawnType.COMMAND || spawnType == MobSpawnType.DISPENSER;
        if (byHand) {
            // яйцо или команда при уже отменённой программе: машину вызвали нарочно, отключать её не за что
            keepAfterCancel = Orion.isProgramCancelled(level.getLevel().getServer());
            leaveBlocks(level);
        }
        home = blockPosition();
        if (machine.boss()) {
            setPersistenceRequired();
        }
        return super.finalizeSpawn(level, difficulty, spawnType, data);
    }

    /**
     * Яйцо проверяет место по точке, а хитбокс техники — до 5 блоков: у склона или дерева машина появлялась внутри блоков
     * и задыхалась. Ищем ближайшее свободное место: выше и в стороны.
     */
    public void leaveBlocks(ServerLevelAccessor level) {
        if (level.noCollision(this)) return;
        for (int up = 0; up <= 12; up++) {
            for (int r = 0; r <= 4; r++) {
                for (int a = 0; a < (r == 0 ? 1 : 8); a++) {
                    double x = Math.round(Math.cos(a * Math.PI / 4) * r), z = Math.round(Math.sin(a * Math.PI / 4) * r);
                    if (level.noCollision(this, getBoundingBox().move(x, up, z))) {
                        setPos(getX() + x, getY() + up, getZ() + z);
                        return;
                    }
                }
            }
        }
    }

    /** Хитбокс из конфига army.&lt;id&gt;.hitboxWidth / hitboxHeight (размер типа сущности задан до загрузки конфига). */
    @Override
    public net.minecraft.world.entity.EntityDimensions getDefaultDimensions(net.minecraft.world.entity.Pose pose) {
        return net.minecraft.world.entity.EntityDimensions.scalable((float) VivaConfig.machineHitboxWidth(machine),
                (float) VivaConfig.machineHitboxHeight(machine));
    }

    /** Масштаб модели и стволов (конфиг army.&lt;id&gt;.scale). */
    public float modelScale() {
        return (float) VivaConfig.machineScale(machine);
    }

    /** Здоровье, скорость, броня и дальность из конфига army.&lt;id&gt;. */
    protected void applyConfig(boolean heal) {
        configApplied = true;
        refreshDimensions();
        setBase(Attributes.MAX_HEALTH, VivaConfig.machineHealth(machine));
        double speed = Math.max(VivaConfig.machineSpeed(machine), 0.0);
        setBase(Attributes.MOVEMENT_SPEED, machine.movement == MachineType.Movement.FLYING ? speed / 2 : speed);
        setBase(Attributes.FLYING_SPEED, speed);
        setBase(Attributes.ARMOR, VivaConfig.machineArmor(machine));
        setBase(Attributes.FOLLOW_RANGE, Math.max(detectRange(), 1));
        if (heal || getHealth() > getMaxHealth()) setHealth(getMaxHealth());
    }

    protected void setBase(Holder<Attribute> attribute, double value) {
        AttributeInstance instance = getAttribute(attribute);
        if (instance != null && instance.getBaseValue() != value) instance.setBaseValue(value);
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (level().isClientSide()) {
            return;
        }
        if (!configApplied) applyConfig(false);
        if (tickCount % 100 == 0 && (Math.abs(getBbWidth() - VivaConfig.machineHitboxWidth(machine)) > 1e-3
                || Math.abs(getBbHeight() - VivaConfig.machineHitboxHeight(machine)) > 1e-3)) {
            refreshDimensions(); // конфиг поменяли на ходу
        }
        if (home == null) home = blockPosition();
        if (!isNoAi() && isAlive()) {
            combat.tick();
            Tactics.tick(this);
        } else {
            setLaserTarget(-1);
        }
        if (tickCount % 20 == 0 || shutdownAt >= 0) {
            updateSleep();
            tickHeavyDespawn();
        }
    }

    /**
     * Задача 11: отмена программы ОРИОНа отключает незаражённые машины — каждой назначается случайный момент в пределах
     * army.combat.shutdownSeconds, тогда она «умирает» (анимация death) без дропа и опыта. Сброс флага оператором до
     * этого момента отменяет отключение.
     */
    protected void updateSleep() {
        if (infected() || keepAfterCancel || !(level() instanceof ServerLevel server) || !isAlive()) return;
        if (sleptByOrion) {
            sleptByOrion = false; // машина из старого сохранения, усыплённая NoAI
            setNoAi(false);
        }
        boolean cancelled = Orion.isProgramCancelled(server.getServer());
        long now = server.getGameTime();
        if (!cancelled) {
            shutdownAt = -1;
            return;
        }
        if (shutdownAt < 0) {
            int window = Math.max(0, VivaConfig.armyShutdownSeconds()) * 20;
            shutdownAt = now + (window == 0 ? 0 : getRandom().nextInt(window + 1));
        }
        if (now >= shutdownAt) shutDown();
    }

    /** Отключить машину сейчас: анимация death, без дропа и опыта. */
    public void shutDown() {
        if (shutDown || !isAlive()) return;
        shutDown = true;
        getNavigation().stop();
        setTarget(null);
        kill();
    }

    /** Место в гарнизоне фабрики ({@link dev.rezus.vivacore.structures.Garrison}) или null. В мир такая машина не сохраняется. */
    @Nullable
    private String garrison;

    public void garrison(String slot) {
        garrison = slot;
    }

    @Nullable
    public String garrison() {
        return garrison;
    }

    @Override
    public boolean shouldBeSaved() {
        return garrison == null && super.shouldBeSaved();
    }

    public void setHome(BlockPos at) {
        home = at;
    }

    /** Без цели облетает точку home по кругу. */
    public boolean isAirPatrol() {
        return false;
    }

    /** Отмена программы ОРИОНа эту машину не отключает (босс ивента). */
    public void keepAfterCancel() {
        keepAfterCancel = true;
    }

    public boolean isShutDown() {
        return shutDown;
    }

    @Override
    protected boolean shouldDropLoot() {
        return !shutDown && super.shouldDropLoot();
    }

    @Override
    public boolean shouldDropExperience() {
        return !shutDown && super.shouldDropExperience();
    }

    private void tickHeavyDespawn() {
        if (!machine.heavy || machine.boss() || garrison != null) return; // босс (титан) не исчезает без игроков
        boolean player = level().getNearestPlayer(this, 64) != null || inFight();
        noPlayerTicks = player ? 0 : noPlayerTicks + 20;
        if (noPlayerTicks >= VivaConfig.armyHeavyDespawn() * 20) {
            discard();
        }
    }

    // ---------------------------------------------------------------- смерть с анимацией

    @Override
    protected void tickDeath() {
        deathTime++;
        if (deathTime >= machine.deathTicks && !level().isClientSide() && !isRemoved()) {
            level().broadcastEntityEvent(this, (byte) 60); // облачко, как у ванильной смерти
            remove(RemovalReason.KILLED);
        }
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        return !machine.boss() && garrison == null && !inFight();
    }

    /** Держит живого игрока целью: посреди боя машина не исчезает (Н3). */
    private boolean inFight() {
        return getTarget() instanceof Player p && p.isAlive() && distanceTo(p) < 128;
    }

    @Override
    protected boolean shouldDespawnInPeaceful() {
        return false;
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (home != null) tag.put("vivacore:home", NbtUtils.writeBlockPos(home));
        tag.putBoolean("vivacore:slept_by_orion", sleptByOrion);
        tag.putBoolean("vivacore:keep_after_cancel", keepAfterCancel);
        if (sick()) tag.putBoolean("vivacore:sick", true);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        NbtUtils.readBlockPos(tag, "vivacore:home").ifPresent(p -> home = p);
        sleptByOrion = tag.getBoolean("vivacore:slept_by_orion");
        keepAfterCancel = tag.getBoolean("vivacore:keep_after_cancel");
        setSick(tag.getBoolean("vivacore:sick"));
    }

    @Nullable
    public BlockPos home() {
        return home;
    }

    // ---------------------------------------------------------------- GeckoLib

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "main", 5, state -> {
            OrionMachine m = state.getAnimatable();
            if (m.isDeadOrDying()) {
                return m.animDeath != null ? state.setAndContinue(m.animDeath) : PlayState.STOP;
            }
            if (m.isNoAi()) {
                return PlayState.STOP;
            }
            double moved = m.position().distanceToSqr(m.xo, m.yo, m.zo);
            return state.setAndContinue(moved > 1.0e-4 ? m.animMove : m.animIdle);
        }));
        // выстрелы: сервер вызывает triggerAnim("attack", "shoot" | "rocket"), GeckoLib передаёт клиентам
        AnimationController<OrionMachine> attack = new AnimationController<>(this, "attack", 0, state -> PlayState.STOP);
        if (machine.shootAnim() != null) {
            attack.triggerableAnim(machine.shootAnim(), RawAnimation.begin().thenPlay(machine.anim(machine.shootAnim())));
        }
        if (machine.weapon() == MachineType.Weapon.HELICOPTER) {
            attack.triggerableAnim("rocket", RawAnimation.begin().thenPlay(machine.anim("rocket")));
        }
        controllers.add(attack);
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return geoCache;
    }

    // ---------------------------------------------------------------- цели

    /** Танк и мех (наземная тяжёлая техника): большой хитбокс, обычный путь часто не строится — едут напрямую. */
    boolean drivesDirect() {
        return machine.heavy && machine.movement == MachineType.Movement.GROUND;
    }

    /**
     * Задача 11: при включённом vivaArmyGriefing танк и мех ломают на пути листву, траву, цветы, саженцы и снег — как
     * разоритель листву. Блоки — в хитбоксе, сдвинутом на блок вперёд; каждое разрушение проходит через
     * LivingDestroyBlockEvent (его фильтруют защита построек и приваты).
     */
    void breakSoftBlocksAhead() {
        float yaw = getYRot() * Mth.DEG_TO_RAD;
        breakSoftBlocks(getBoundingBox().move(-Mth.sin(yaw), 0, Mth.cos(yaw)).deflate(0.05, 0, 0.05));
    }

    /** Мягкое внутри коробки — то же правило и та же защита. */
    void breakSoftBlocks(net.minecraft.world.phys.AABB ahead) {
        if (!(level() instanceof ServerLevel server) || !ArmyRules.griefing(server)) return;
        for (BlockPos p : BlockPos.betweenClosed(Mth.floor(ahead.minX), Mth.floor(ahead.minY), Mth.floor(ahead.minZ),
                Mth.floor(ahead.maxX), Mth.floor(ahead.maxY), Mth.floor(ahead.maxZ))) {
            var state = server.getBlockState(p);
            if (!softBlock(state)) continue;
            if (!net.neoforged.neoforge.event.EventHooks.onEntityDestroyBlock(this, p, state)) continue;
            server.destroyBlock(p, true, this);
        }
    }

    /** Мягкое, что ломает едущая техника: листва, заменяемые растения и снежный слой, цветы, саженцы, снег. */
    static boolean softBlock(net.minecraft.world.level.block.state.BlockState state) {
        if (state.isAir() || !state.getFluidState().isEmpty()) return false;
        return state.is(net.minecraft.tags.BlockTags.LEAVES) || state.is(net.minecraft.tags.BlockTags.FLOWERS)
                || state.is(net.minecraft.tags.BlockTags.SAPLINGS) || state.is(net.minecraft.world.level.block.Blocks.SNOW_BLOCK)
                || state.is(net.minecraft.world.level.block.Blocks.POWDER_SNOW) || state.canBeReplaced();
    }

    /** Целевая высота над землёй для патруля (летающие переопределяют). */
    protected double patrolY(int x, int z) {
        return level().getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
    }

    /** Патруль: случайная точка в радиусе army.patrolRadius вокруг точки появления. */
    static final class PatrolGoal extends Goal {
        private final OrionMachine m;

        PatrolGoal(OrionMachine m) {
            this.m = m;
            setFlags(EnumSet.of(Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            return m.getNavigation().isDone() && m.getRandom().nextInt(reducedTickDelay(40)) == 0;
        }

        @Override
        public boolean canContinueToUse() {
            return m.getNavigation().isInProgress();
        }

        @Override
        public void start() {
            BlockPos center = m.home != null ? m.home : m.blockPosition();
            int radius = VivaConfig.armyPatrolRadius();
            double angle = m.getRandom().nextDouble() * Math.PI * 2;
            double dist = m.getRandom().nextDouble() * radius;
            int x = Mth.floor(center.getX() + Math.cos(angle) * dist);
            int z = Mth.floor(center.getZ() + Math.sin(angle) * dist);
            m.getNavigation().moveTo(x + 0.5, m.patrolY(x, z), z + 0.5, 0.8);
        }
    }

    /** Есть цель — повернуться к ней и держаться на дистанции «огня» (подходить, если дальше). */
    static final class ApproachTargetGoal extends Goal {
        private final OrionMachine m;
        private int repath;
        /** Сколько ещё тиков ехать к цели напрямую (путь не нашёлся). */
        private int direct;
        /** Тактическая точка (Tactics.position) или null — подходить как обычно. */
        @Nullable
        private Vec3 tactical;
        /** Проверок подряд (раз в 10 тиков), когда цель не достать огнём. */
        private int blind;
        /** Рой упёрся в стену — столько тиков ещё набирать высоту. */
        private int climb;

        ApproachTargetGoal(OrionMachine m) {
            this.m = m;
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            return m.getTarget() != null && m.getTarget().isAlive();
        }

        @Override
        public void stop() {
            m.getNavigation().stop();
            tactical = null;
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void tick() {
            var target = m.getTarget();
            if (target == null) return;
            m.getLookControl().setLookAt(target, 30f, 30f);
            if (m.machine.movement == MachineType.Movement.GROUND || m.machine.movement == MachineType.Movement.FLYING) {
                m.setYBodyRot(m.yHeadRot);
            }
            double fire = m.fireRange();
            double dist = m.distanceTo(target);
            // тактика: фланги, дистанция против ближнего боя, уклонение от стрелка (Tactics.position)
            // считаем раз в 10 тиков (поиск отряда), в остальные — последняя точка
            if ((m.tickCount + m.getId()) % 10 == 0) {
                blind = m.combat.canEngage(target) ? 0 : blind + 1;
                // стоит на своём месте, но цели две секунды не видно (угол, стена) — место не годится, идти к цели
                tactical = blind >= 4 ? null : Tactics.position(m, target, dist, fire);
            }
            if (tactical != null) {
                direct = 0;
                if (m.position().distanceToSqr(tactical) > 2.5 * 2.5) {
                    if (--repath <= 0) {
                        repath = 10;
                        m.getNavigation().moveTo(tactical.x, tactical.y, tactical.z, 1.0);
                    }
                } else {
                    m.getNavigation().stop();
                }
                return;
            }
            if (m.machine.weapon() == MachineType.Weapon.SWARM) {
                // рой — облако: летит прямо на цель без поиска пути (путь до тела цели часто не строится)
                m.getNavigation().stop();
                if (m.horizontalCollision || !m.hasLineOfSight(target)) climb = 20;
                double up = climb > 0 ? Math.max(target.getY(0.5), m.getY() + 6) : target.getY(0.5);
                if (climb > 0) climb--;
                m.getMoveControl().setWantedPosition(target.getX(), up, target.getZ(), 1.0);
                if (climb == 0 && Tactics.airborne(target, 3)) {
                    // ванильное ускорение в воздухе — 0,02 за тик, за летящим не успеть: рой разгоняется сам, с упреждением
                    double max = VivaConfig.machineSpeed(m.machine) * VivaConfig.swarmAirChase();
                    double lead = Math.min(10, m.distanceTo(target) / Math.max(0.1, max)) + 1;
                    Vec3 to = target.position().add(target.getKnownMovement().scale(lead)).subtract(m.position());
                    m.setDeltaMovement(m.getDeltaMovement().lerp(to.normalize().scale(Math.min(to.length(), max)), 0.4));
                }
                return;
            }
            if (dist > fire || !m.combat.canEngage(target)) {
                if (direct > 0) {
                    // большой хитбокс (танк, мех): пути нет — едем к цели напрямую, ломая мягкое на пути
                    direct--;
                    m.getMoveControl().setWantedPosition(target.getX(), target.getY(), target.getZ(), 1.0);
                    if (m.tickCount % 5 == 0) m.breakSoftBlocksAhead();
                    return;
                }
                if (--repath <= 0) {
                    repath = 10;
                    // летающие держатся выше цели; рой — прямо на цель (наниты бьют при касании)
                    boolean above = m.machine.movement == MachineType.Movement.FLYING && m.machine.weapon() != MachineType.Weapon.SWARM;
                    double y = above ? target.getY() + VivaConfig.armyPatrolHeight() : target.getY(0.3);
                    double tx = target.getX(), tz = target.getZ();
                    if (!above && Tactics.airborne(target, 3)) { // летит — наземная машина едет под него
                        y = m.level().getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Mth.floor(tx), Mth.floor(tz));
                    }
                    // цель дальше, чем ищет путь навигация (отмеченная), — идти к ней точками на поверхности
                    double reach = Math.max(8, m.getAttributeValue(Attributes.FOLLOW_RANGE) - 4);
                    if (dist > reach) {
                        Vec3 dir = new Vec3(tx - m.getX(), 0, tz - m.getZ()).normalize().scale(reach);
                        tx = m.getX() + dir.x;
                        tz = m.getZ() + dir.z;
                        y = above ? m.patrolY(Mth.floor(tx), Mth.floor(tz))
                                : m.level().getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Mth.floor(tx), Mth.floor(tz));
                    }
                    boolean found = m.getNavigation().moveTo(tx, y, tz, 1.0);
                    var path = m.getNavigation().getPath();
                    if (m.drivesDirect() && (!found || path == null || !path.canReach())) {
                        m.getNavigation().stop();
                        direct = VivaConfig.armyDirectDriveTicks();
                    }
                }
            } else {
                direct = 0;
                m.getNavigation().stop();
            }
        }
    }

    /** Выбор цели по спискам сторон (army.targets.*): ближайшая видимая в дальности обнаружения. Раз в 10 тиков. */
    static final class FactionTargetGoal extends Goal {
        private final OrionMachine m;

        FactionTargetGoal(OrionMachine m) {
            this.m = m;
            setFlags(EnumSet.of(Flag.TARGET));
        }

        @Override
        public boolean canUse() {
            // цели Mob оценивает только в тики с чётным (tickCount + id) — проверка с учётом id, иначе у машин
            // с нечётным id выбор цели не срабатывал бы никогда
            if ((m.tickCount + m.getId()) % 10 != 0) return false;
            var current = m.getTarget();
            if (current != null && current.isAlive() && ((Factions.isTarget(m, current)
                    && m.distanceTo(current) <= m.keepRange()) || (m.isMarked(current) && Factions.canBeTarget(m, current)))) {
                return false;
            }
            double range = m.detectRange();
            net.minecraft.world.entity.LivingEntity best = null;
            double bestDist = Double.MAX_VALUE;
            for (var e : m.level().getEntitiesOfClass(net.minecraft.world.entity.LivingEntity.class,
                    m.getBoundingBox().inflate(range), e -> Factions.isTarget(m, e))) {
                double d = m.distanceToSqr(e);
                if (d < bestDist && d <= range * range && (m.getSensing().hasLineOfSight(e) || m.combat.canEngage(e))) {
                    best = e;
                    bestDist = d;
                }
            }
            m.setTarget(best);
            if (best != null) m.alertAllies(best);
            return false;
        }
    }
}
