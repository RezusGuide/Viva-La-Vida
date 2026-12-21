package dev.rezus.vivacore.village.npc;

import dev.rezus.vivacore.VivaCore;
import dev.rezus.vivacore.village.Elder;
import dev.rezus.vivacore.village.Marks;
import dev.rezus.vivacore.village.Village;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.Cat;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * День одного жителя: что делать сейчас, куда для этого идти, поза и предмет. Решает раз в секунду (жители — в разные тики),
 * каждый тик — только обычное движение моба. Ничего не сохраняет: всё выводится из времени мира.
 */
final class Life {
    /** Номера дел вне распорядка. */
    private static final long NONE = Long.MIN_VALUE, HIDE = -1, WAIT = -2;
    /** Столько последних личных дел не повторяет: это примерно день. */
    private static final int REMEMBERS = 4;
    /** Сколько тиков стоит с собеседником, если тот не отошёл. */
    private static final int TALKS = 600;

    private final Resident r;
    private long key = NONE;
    @Nullable
    private Deed deed;
    @Nullable
    private Spots.Spot spot;
    private boolean there, hurry, fresh = true;
    private int stuck, travel, dead, tries;
    private final List<Deed> last = new ArrayList<>();
    @Nullable
    private Player guest;
    private long talkUntil;
    /** Маршрут: заявка, сам путь, где мы на нём и докуда текущий отрезок. Пути нет — идём напрямик обычной навигацией. */
    @Nullable
    private Routes.Search search;
    @Nullable
    private List<BlockPos> route;
    private int at, end;
    private boolean straight;
    private Vec3 was = Vec3.ZERO;

    Life(Resident r) {
        this.r = r;
    }

    String doing() {
        return deed == null ? "—" : deed.id() + (there ? "" : " →");
    }

    @Nullable
    Deed deed() {
        return deed;
    }

    /** Где он стоит или куда идёт; null — никуда. */
    @Nullable
    BlockPos stand() {
        return spot == null ? null : spot.stand();
    }

    boolean there() {
        return there;
    }

    /** Вызывается каждый тик ИИ. */
    void tick() {
        if ((r.tickCount + r.getId()) % 20 == 0) second((ServerLevel) r.level());
        if (there && deed != null && !r.isSleeping()) act();
        if (route != null && !there && guest == null && end < route.size() - 1 && reached(route.get(end), 1.5)) { // следующий отрезок — на ходу, без остановки
            at = end;
            end = Routes.leg(route, at);
            blocked(route.get(end));
        }
    }

    // ---------------------------------------------------------------- решение

    /** С ним заговорили: стоит рядом, пока собеседник не отойдёт. Старосту можно и разбудить. */
    void talk(Player p) {
        if (!Population.owns(r) || r.isSleeping() && !Elder.isElder(r)) return;
        if (r.isSleeping()) {
            rise();
            key = NONE; // договорит — ляжет снова
        }
        guest = p;
        talkUntil = r.level().getGameTime() + TALKS;
        r.getNavigation().stop();
    }

    private boolean talking(ServerLevel level) {
        if (guest != null && (level.getGameTime() > talkUntil || guest.isRemoved() || guest.distanceToSqr(r) > 36 || Population.alarm(level))) guest = null;
        return guest != null;
    }

    void second(ServerLevel level) {
        if (!ResidentConfig.get(ResidentConfig.ENABLED) || !Population.owns(r)) return;
        if (talking(level)) {
            r.getLookControl().setLookAt(guest);
            return;
        }
        ResidentData.Entry e = ResidentData.get(level.getServer()).entry(r.who());
        ResidentFile file = Residents.file(r.who());
        long time = level.getDayTime();
        Schedule.Now now = Schedule.now(time, file.shift(), ResidentConfig.get(ResidentConfig.SCHEDULE), ResidentConfig.get(ResidentConfig.PERSONAL_MINUTES));
        long want;
        if (Elder.isElder(r) && (!ResidentConfig.get(ResidentConfig.ELDER_WALKS) || Elder.awaited(level.getServer()))) want = WAIT;
        else if (now.slot() != Schedule.Slot.SLEEP && (Population.alarm(level) || time < e.home)) want = HIDE;
        else want = now.key();
        if (want != key && (key == NONE || !Population.rushing() || want < 0)) begin(level, want, now, file);
        if (spot == null) return;
        if (there) stay(level, e);
        else go(level);
    }

    private void begin(ServerLevel level, long want, Schedule.Now now, ResidentFile file) {
        key = want;
        Deed next = want == WAIT ? Deed.WAIT : want == HIDE ? Deed.REST : choose(now, file);
        start(next, find(level, next, RandomSource.create(r.who().hashCode() * 31L + want)));
        hurry = want == HIDE || want >= 0 && now.late() > 250; // опоздал больше чем на 15 игровых минут
        boolean snap = (fresh || Population.justCalmed(level)) && level.getNearestPlayer(r, ResidentConfig.get(ResidentConfig.SNAP_RADIUS)) == null;
        fresh = false;
        if (snap && spot != null) {
            put(spot.stand());
            arrive();
        }
    }

    private Deed choose(Schedule.Now now, ResidentFile file) {
        return switch (now.slot()) {
            case EXERCISE -> Deed.EXERCISE;
            case MEAL -> Deed.MEAL;
            case SHOP -> Deed.SHOPPING;
            case WALK -> Deed.WALK;
            case EVENING -> Deed.EVENING;
            case SLEEP -> Deed.SLEEP;
            case PERSONAL -> {
                Deed d = file.pick(r.who(), now.key(), now.hour(), last);
                if (d == null) yield Deed.WALK;
                last.add(d);
                if (last.size() > REMEMBERS) last.remove(0);
                yield d;
            }
        };
    }

    /** Встать, взять своё в лапу и пойти. */
    private void start(Deed next, @Nullable Spots.Spot to) {
        rise();
        hold(r.look().hand());
        deed = next;
        spot = to;
        there = false;
        stuck = travel = dead = tries = 0;
        forgetRoute();
    }

    private void forgetRoute() {
        if (search != null) search.cancelled = true;
        search = null;
        route = null;
        straight = false;
    }

    /** Кровать другая: дело начинается заново, уже от нового дома. */
    void moved() {
        rise();
        key = NONE;
    }

    private void rise() {
        if (r.isSleeping()) r.stopSleeping();
        r.setPose(Pose.STANDING);
        r.setInSittingPose(false);
        r.getNavigation().stop();
    }

    @Nullable
    private Spots.Spot find(ServerLevel level, Deed d, RandomSource random) {
        Spots.Spot marked = marked(level, d, random);
        if (marked != null) return marked;
        for (Deed.Place p : d.places) {
            Spots.Spot s = switch (p) {
                case HOME -> new Spots.Spot(Population.home(level, r.who()), null);
                case BED -> {
                    BlockPos bed = ResidentData.get(level.getServer()).entry(r.who()).bed;
                    yield bed == null ? null : new Spots.Spot(Population.home(level, r.who()), bed);
                }
                case OWN -> {
                    BlockPos own = Elder.home(level.getServer());
                    yield own == null ? null : new Spots.Spot(own, null);
                }
                case SQUARE -> new Spots.Spot(Population.square(level, r.who()), Village.point(level.getServer()));
                case ANIMALS -> animal(level, random);
                default -> {
                    Spots.Spot free = null;
                    for (int i = 0; i < 6 && (free == null || Population.busy(level, r, free.stand())); i++) {
                        Spots.Spot next = Population.spots.pick(level, p, random);
                        if (next == null) break;
                        free = next;
                    }
                    yield free;
                }
            };
            if (s != null) return s;
        }
        return null;
    }

    /** Место в отмеченном здании нужного типа. Такого нет — null, и место ищется само, по блокам. */
    @Nullable
    private Spots.Spot marked(ServerLevel level, Deed d, RandomSource random) {
        Marks.Kind kind = d.building();
        if (kind == null) return null;
        List<List<BoundingBox>> all = Marks.buildings(level.getServer(), kind);
        if (all.isEmpty() && kind == Marks.Kind.BANK) all = Marks.buildings(level.getServer(), Marks.Kind.SHOP);
        if (all.isEmpty() || d == Deed.WALK && random.nextInt(3) != 0 && Population.spots.count(Deed.Place.PATH) > 0) return null; // гуляют и просто по дорожкам
        Spots.Spot free = null;
        for (int i = 0; i < 6 && (free == null || Population.busy(level, r, free.stand())); i++) {
            List<BoundingBox> boxes = all.get(random.nextInt(all.size()));
            Spots.Spot next = kind == Marks.Kind.SIGHT ? Population.spots.view(level, boxes, random) : Population.spots.pick(level, boxes, d.places.getFirst(), random);
            if (next != null) free = next;
        }
        return free;
    }

    @Nullable
    private Spots.Spot animal(ServerLevel level, RandomSource random) {
        List<Animal> near = level.getEntitiesOfClass(Animal.class, new AABB(r.blockPosition()).inflate(32, 6, 32),
                a -> !(a instanceof Cat) && Spots.inside(level, a.blockPosition()));
        if (near.isEmpty()) return null;
        BlockPos at = near.get(random.nextInt(near.size())).blockPosition();
        BlockPos stand = Spots.stand(level, at, random);
        return stand == null ? null : new Spots.Spot(stand, at);
    }

    // ---------------------------------------------------------------- дорога

    private void go(ServerLevel level) {
        BlockPos to = spot.stand();
        double dx = r.getX() - to.getX() - 0.5, dz = r.getZ() - to.getZ() - 0.5;
        if (dx * dx + dz * dz < 1.4 && Math.abs(r.getY() - to.getY()) < 1.6) {
            arrive();
            return;
        }
        stuck = r.position().distanceToSqr(was) < 0.25 ? stuck + 1 : 0;
        was = r.position();
        if (search != null && !search.done) stuck = 0; // ждёт очереди на маршрут
        if (stuck >= ResidentConfig.get(ResidentConfig.STUCK_SECONDS) || ++travel >= ResidentConfig.get(ResidentConfig.TRAVEL_SECONDS)) {
            lost(level);
            return;
        }
        if (!routed(level, to)) return;
        BlockPos next = route == null ? to : route.get(end);
        if (r.getNavigation().isDone() && blocked(next)) {
            if (route == null) giveUp(level);
            else direct();
        }
    }

    /** Маршрут готов или не нужен; false — ещё ищется. Заодно смотрит на восемь клеток вперёд: перегородили — ищем заново. */
    private boolean routed(ServerLevel level, BlockPos to) {
        if (search == null) {
            if (to.closerThan(r.blockPosition(), 6)) return true;
            search = Population.routes.ask(r.blockPosition(), to, hurry);
        }
        if (!search.done) return false;
        if (search.route != null && route == null && !straight) {
            route = search.route;
            at = 0;
            end = Routes.leg(route, 0);
        }
        if (route == null) return true;
        for (int i = near(); i < Math.min(route.size(), near() + 9); i++) {
            if (Routes.holds(level, route.get(i))) continue;
            Population.routes.forget();
            r.getNavigation().stop();
            forgetRoute();
            return false;
        }
        if (!reached(route.get(end), 16)) forgetRoute(); // унесло далеко в сторону
        return route != null;
    }

    /** По маршруту навигация не прошла (блок, которого поиск не понял): дальше — напрямик, как раньше. */
    private void direct() {
        straight = true;
        route = null;
        dead = 0;
    }

    /** Ближайшая к жителю клетка текущего отрезка. */
    private int near() {
        int best = at;
        for (int i = at; i <= end; i++) if (route.get(i).distSqr(r.blockPosition()) < route.get(best).distSqr(r.blockPosition())) best = i;
        return best;
    }

    private boolean reached(BlockPos p, double d) {
        double dx = r.getX() - p.getX() - 0.5, dz = r.getZ() - p.getZ() - 0.5;
        return dx * dx + dz * dz < d * d && Math.abs(r.getY() - p.getY()) < Math.max(1.6, d);
    }

    /** Проложить путь. Три раза подряд он кончается там же, где житель стоит, — дороги нет. */
    private boolean blocked(BlockPos to) {
        Path path = r.getNavigation().createPath(to, 0);
        boolean nowhere = path == null || !path.canReach() && (path.getEndNode() == null || path.getEndNode().asBlockPos().distSqr(r.blockPosition()) < 3);
        dead = nowhere ? dead + 1 : 0;
        if (!nowhere) r.getNavigation().moveTo(path, ResidentConfig.get(hurry ? ResidentConfig.HURRY : ResidentConfig.WALK));
        return dead >= 3;
    }

    /** Дороги нет: рядом с местом — значит, негодно само место, его запомним. Есть другое такое же — идём туда, нет — домой. */
    private void giveUp(ServerLevel level) {
        BlockPos to = spot.stand(), at = r.blockPosition();
        if (spot.block() != null && Math.hypot(to.getX() - at.getX(), to.getZ() - at.getZ()) < 8) Population.spots.ban(spot.block(), level.getGameTime());
        int next = tries + 1;
        if (spot.block() == null || next > 3) {
            lost(level);
            return;
        }
        start(deed, find(level, deed, r.getRandom()));
        tries = next;
    }

    /** Не дошёл: облачко, дома. Сон — всё равно сон; остальное — отдыхает до следующего дела. */
    private void lost(ServerLevel level) {
        VivaCore.LOGGER.debug("Viva Core: житель {} не дошёл ({}): стоит {}, шёл в {}", r.who(), deed.id(), r.blockPosition().toShortString(), spot.stand().toShortString());
        Deed next = deed == Deed.SLEEP || deed == Deed.WAIT ? deed : Deed.REST;
        puff(level);
        start(next, find(level, next, r.getRandom()));
        put(spot == null ? Population.home(level, r.who()) : spot.stand());
        puff(level);
    }

    private void put(BlockPos at) {
        if (r.isSleeping()) r.stopSleeping();
        r.getNavigation().stop();
        r.setDeltaMovement(Vec3.ZERO);
        r.fallDistance = 0;
        r.teleportTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5);
    }

    private void puff(ServerLevel level) {
        level.sendParticles(ParticleTypes.POOF, r.getX(), r.getY() + 0.8, r.getZ(), 20, 0.3, 0.5, 0.3, 0.02);
    }

    // ---------------------------------------------------------------- на месте

    private void arrive() {
        there = true;
        travel = stuck = 0;
        r.getNavigation().stop();
        if (deed.item != null) hold(deed.item);
        if (deed == Deed.SLEEP) hold(""); // с удочкой в лапах не спят
        face();
        switch (deed.pose) {
            case SIT -> r.setInSittingPose(true);
            case CROUCH -> r.setPose(Pose.CROUCHING);
            case LIE -> r.setPose(Pose.SLEEPING);
            default -> { }
        }
    }

    private void face() {
        if (spot.look() == null) return;
        Vec3 to = Vec3.atCenterOf(spot.look()).subtract(r.position());
        if (to.horizontalDistanceSqr() < 0.01) return;
        float yaw = (float) Math.toDegrees(Math.atan2(to.z, to.x)) - 90;
        r.setYRot(yaw);
        r.setYBodyRot(yaw);
        r.setYHeadRot(yaw);
    }

    /** Раз в секунду на месте: сон, прогулка дальше, вернуться, если столкнули. */
    private void stay(ServerLevel level, ResidentData.Entry e) {
        if (r.isSleeping()) return;
        if (deed == Deed.SLEEP && e.bed != null && level.isLoaded(e.bed)) {
            BlockState s = level.getBlockState(e.bed);
            if (!Population.isBed(s)) return;
            if (!s.getValue(BedBlock.OCCUPIED)) {
                if (r.position().distanceToSqr(Vec3.atCenterOf(e.bed)) < 9) r.startSleeping(e.bed);
            } else if (!taken(level, e.bed)) {
                s.setBedOccupied(level, e.bed, r, false); // в ней никого: сервер остановили ночью. Игрок в кровати — ждём рядом
            }
        } else if (deed == Deed.WALK && r.getRandom().nextInt(6) == 0) {
            start(Deed.WALK, find(level, Deed.WALK, r.getRandom()));
            return;
        }
        if (!r.isSleeping() && spot != null && r.position().distanceToSqr(Vec3.atBottomCenterOf(spot.stand())) > 6) start(deed, spot);
    }

    private static boolean taken(ServerLevel level, BlockPos bed) {
        return !level.getEntitiesOfClass(LivingEntity.class, new AABB(bed).inflate(2), LivingEntity::isSleeping).isEmpty();
    }

    /** Мелочи сценки: взмах, звук, крошки, прыжок зарядки. */
    private void act() {
        RandomSource random = r.getRandom();
        if (deed.pose == Deed.Pose.HOP) {
            int beat = (r.tickCount + r.getId()) % 30;
            if (beat == 0) r.getJumpControl().jump();
            if (beat == 15) r.setPose(Pose.CROUCHING);
            if (beat == 25) r.setPose(Pose.STANDING);
            return;
        }
        if (random.nextInt(50) != 0) return;
        if (deed.swings) r.swing(InteractionHand.MAIN_HAND, true);
        if (deed.sound != null) r.level().playSound(null, r, deed.sound, SoundSource.NEUTRAL, 0.35f, 0.9f + random.nextFloat() * 0.3f);
        if (deed == Deed.MEAL && r.level() instanceof ServerLevel level && !r.getMainHandItem().isEmpty()) {
            Vec3 at = r.getEyePosition().add(r.getLookAngle().scale(0.4));
            level.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, r.getMainHandItem()), at.x, at.y - 0.6, at.z, 5, 0.1, 0.1, 0.1, 0.03);
        }
    }

    private void hold(String item) {
        ResourceLocation id = item.isEmpty() ? null : ResourceLocation.tryParse(item);
        r.setItemSlot(EquipmentSlot.MAINHAND, id == null ? ItemStack.EMPTY : new ItemStack(BuiltInRegistries.ITEM.get(id)));
    }

    /** Сильно досталось: {@code VillageCats} сейчас перенесёт его домой, до утра он не выйдет. */
    void sentHome(ServerLevel level) {
        if (Population.owns(r)) {
            ResidentData d = ResidentData.get(level.getServer());
            d.entry(r.who()).home = Math.floorDiv(level.getDayTime(), 24000L) * 24000L + 24000L;
            d.setDirty();
        }
        rise();
        key = NONE;
    }
}
