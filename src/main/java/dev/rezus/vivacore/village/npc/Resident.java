package dev.rezus.vivacore.village.npc;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.OpenDoorGoal;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.Cat;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * Житель деревни: фелин на двух лапах. Наследник ванильного {@link Cat} ради трёх вещей: криперы убегают от класса
 * {@code Cat}, фантомы его боятся, а {@code VillageCats} уже делает таких котов бессмертными. Остальное кошачье
 * (приручение, котята, охота, поводок, кормление) выключено. День жителя — {@link Life}.
 */
public final class Resident extends Cat {
    private static final EntityDataAccessor<CompoundTag> LOOK = SynchedEntityData.defineId(Resident.class, EntityDataSerializers.COMPOUND_TAG);
    private static final EntityDataAccessor<Byte> EMOTION = SynchedEntityData.defineId(Resident.class, EntityDataSerializers.BYTE);
    /** Облачко (Р3): «ключ#время» — время, чтобы та же фраза второй раз тоже пришла. */
    private static final EntityDataAccessor<String> SAY = SynchedEntityData.defineId(Resident.class, EntityDataSerializers.STRING);
    /** Клиент: когда пришло последнее облачко (время мира клиента). */
    public long saidAt = Long.MIN_VALUE;

    /** Кто это: id файла жителя. */
    private String who = "";
    private ResidentLook look = ResidentLook.DEFAULT;
    private final Life life = new Life(this);
    /** Когда чувство пройдёт (время мира); и можно ли сесть на сиденье: обычно житель ни на что не садится. */
    private long feelUntil;
    boolean seating;

    public Resident(EntityType<? extends Resident> type, Level level) {
        super(type, level);
        setPersistenceRequired();
        if (getNavigation() instanceof GroundPathNavigation nav) nav.setCanOpenDoors(true);
    }

    /**
     * Обычная наземная навигация при пересчёте пути (рядом открылась дверь) ищет путь к {@code createPath(BlockPos)}, а та поднимает цель, пока
     * под ней «твёрдое»: из ямы под домом старосты цель уезжала на этаж выше, и он ходил по кругу. Здесь цель — ровно та клетка, что просили.
     */
    @Override
    protected net.minecraft.world.entity.ai.navigation.PathNavigation createNavigation(Level level) {
        return new GroundPathNavigation(this, level) {
            @Override
            public net.minecraft.world.level.pathfinder.Path createPath(net.minecraft.core.BlockPos pos, int accuracy) {
                return createPath(java.util.Collections.singleton(pos), accuracy);
            }

            @Override
            public boolean moveTo(@javax.annotation.Nullable net.minecraft.world.level.pathfinder.Path path, double speed) {
                if (path != steps) steps = null; // свой путь сменили обычным
                return super.moveTo(path, speed);
            }

            // путь по клеткам маршрута (Р7) не пересчитывать: обычный пересчёт ведёт к прежней цели и срезает углы у механизмов
            @Override
            public void recomputePath() {
                if (steps == null || getPath() != steps) super.recomputePath();
            }
        };
    }

    /** Путь, проложенный по клеткам маршрута; null — обычный. */
    @javax.annotation.Nullable
    private net.minecraft.world.level.pathfinder.Path steps;

    /** Идти шаг в шаг по этим клеткам (Р7). */
    void walkSteps(net.minecraft.world.level.pathfinder.Path path, double speed) {
        steps = path;
        getNavigation().moveTo(path, speed);
    }

    Life life() {
        return life;
    }

    /** Набрал урона: {@code VillageCats} уносит его домой. */
    public void sentHome() {
        if (level() instanceof ServerLevel level) life.sentHome(level);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder data) {
        super.defineSynchedData(data);
        data.define(LOOK, new CompoundTag());
        data.define(EMOTION, (byte) 0);
        data.define(SAY, "");
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (LOOK.equals(key)) look = ResidentLook.fromTag(entityData.get(LOOK));
        if (SAY.equals(key) && level().isClientSide()) saidAt = level().getGameTime();
    }

    /** Что чувствует сейчас; на клиенте — тоже. */
    public Emotion emotion() {
        return Emotion.of(entityData.get(EMOTION));
    }

    /** Почувствовать на seconds секунд (0 — сколько обычно). Значок над головой — сразу. Спит — не замечает. */
    public void feel(Emotion e, int seconds) {
        if (!(level() instanceof ServerLevel level) || isSleeping() && e != Emotion.SCARED) return;
        entityData.set(EMOTION, (byte) e.ordinal());
        feelUntil = level.getGameTime() + 20L * (seconds > 0 ? seconds : e.seconds);
    }

    public void feel(Emotion e) {
        feel(e, 0);
    }

    /** Облачко над головой: ключ реплики, текст — на языке каждого, кто рядом. */
    public void say(String key) {
        if (level() instanceof ServerLevel level) entityData.set(SAY, key + "#" + level.getGameTime());
    }

    /** Ключ последнего облачка; пусто — молчал. */
    public String said() {
        String s = entityData.get(SAY);
        int i = s.lastIndexOf('#');
        return i < 0 ? s : s.substring(0, i);
    }

    public String who() {
        return who;
    }

    public ResidentLook look() {
        return look;
    }

    /** Стать жителем id: имя, облик и предмет в лапе — из его файла. */
    void become(String id, ResidentLook value) {
        who = id;
        look = value;
        entityData.set(LOOK, value.toTag());
        setCustomName(Component.translatable("vivacore.resident." + id + ".name"));
        var scale = getAttribute(Attributes.SCALE);
        if (scale != null) scale.setBaseValue(value.size());
        ResourceLocation item = value.hand().isEmpty() ? null : ResourceLocation.tryParse(value.hand());
        setItemSlot(EquipmentSlot.MAINHAND, item == null ? ItemStack.EMPTY : new ItemStack(BuiltInRegistries.ITEM.get(item)));
        setDropChance(EquipmentSlot.MAINHAND, 0);
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putString("resident", who);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        String id = tag.getString("resident");
        if (!id.isEmpty()) become(id, Residents.look(id)); // облик — всегда из файла: поменяли файл — поменялся житель
    }

    // ---------------------------------------------------------------- от кота остаётся только класс

    /** Сиденье Create сажает всякого, кто на него наступил; житель в пути проходит мимо — садится он, только когда пришёл. */
    @Override
    public void setInSittingPose(boolean sit) {
        if (sit && !seating && life != null && !life.there()) return;
        super.setInSittingPose(sit);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new OpenDoorGoal(this, true) {
            @Override
            public boolean canUse() { // дверь дома игрока сам не открывает: только выходя изнутри
                return super.canUse() && Population.mayOpen(Resident.this, doorPos);
            }
        });
        goalSelector.addGoal(8, new LookAtPlayerGoal(this, Player.class, 8) {
            @Override
            public boolean canUse() {
                return !hasPose(Pose.SLEEPING) && super.canUse();
            }

            @Override
            public boolean canContinueToUse() {
                return !hasPose(Pose.SLEEPING) && super.canContinueToUse();
            }
        });
    }

    @Override
    protected void reassessTameGoals() {} // дикий кот бегает от игроков, житель — нет

    @Override
    public void customServerAiStep() { // не super: кот приседает и бежит по скорости, позы жителя ставит его дело
        if (feelUntil != 0 && level().getGameTime() >= feelUntil) {
            feelUntil = 0;
            entityData.set(EMOTION, (byte) 0);
        }
        life.tick();
    }

    @Override
    public void tick() {
        if (level().isClientSide()) {
            super.tick();
            return;
        }
        long from = System.nanoTime();
        super.tick();
        Population.spend(System.nanoTime() - from);
    }

    @Override
    public void aiStep() {
        updateSwingTime();
        super.aiStep();
    }

    /** Кровать освобождаем, только если жителя убирают насовсем: при выгрузке чанка он в ней и остаётся. */
    @Override
    public void remove(RemovalReason reason) {
        if (reason.shouldDestroy() && isSleeping() && !level().isClientSide()) stopSleeping();
        super.remove(reason);
    }

    @Override
    public InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND || hasPose(Pose.SLEEPING)) return InteractionResult.PASS;
        if (!level().isClientSide()) { // окно разговора (Р3); «Чужак» и «Изгой» — молчит и не оборачивается
            if (!(player instanceof net.minecraft.server.level.ServerPlayer sp) || who.equals(Smith.ID) || !Talks.silent(sp)) life.talk(player);
            if (look.cat()) playSound(SoundEvents.CAT_AMBIENT, 0.6f, getVoicePitch()); // не коты не мяукают (Р5)
            if (player instanceof net.minecraft.server.level.ServerPlayer sp && Population.owns(this)) Talks.open(sp, this);
        }
        return InteractionResult.sidedSuccess(level().isClientSide());
    }

    @Override
    public boolean isFood(ItemStack stack) {
        return false;
    }

    @Override
    public boolean canMate(Animal other) {
        return false;
    }

    @Override
    public boolean canBeLeashed() {
        return false;
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        return false;
    }

    @Override
    public boolean startRiding(Entity vehicle, boolean force) {
        return seating && super.startRiding(vehicle, force); // лодка и вагонетка не увезут; садится сам, когда дело велит (сиденье Create)
    }

    @Override
    public boolean canUsePortal(boolean allowPassengers) {
        return false;
    }

    static net.minecraft.world.entity.ai.attributes.AttributeSupplier attributes() {
        return Cat.createAttributes().add(Attributes.FOLLOW_RANGE, 64).add(Attributes.STEP_HEIGHT, 1).build(); // 64 — отрезок пути: меньше — не хватает на выход из дома и обход, дальше идёт частями
    }

    static EntityType<Resident> type(String id) {
        return EntityType.Builder.<Resident>of(Resident::new, net.minecraft.world.entity.MobCategory.MISC)
                .sized(0.6f, 1.8f).eyeHeight(1.6f).clientTrackingRange(8).build(id);
    }

}
