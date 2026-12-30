package dev.rezus.vivacore.village.npc;

import dev.rezus.vivacore.VivaCore;
import dev.rezus.vivacore.village.Elder;
import dev.rezus.vivacore.village.Marks;
import dev.rezus.vivacore.village.Village;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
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
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.pathfinder.Node;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * День одного жителя: что делать сейчас, куда для этого идти, поза и предмет. Решает раз в секунду (жители — в разные тики),
 * каждый тик — только обычное движение моба. Ничего не сохраняет: всё выводится из времени мира.
 */
final class Life {
    /** Номера дел вне распорядка. */
    private static final long NONE = Long.MIN_VALUE, HIDE = -1, WAIT = -2, CAMP = -3;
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
    /** Сидит на сиденье Create или на скамейке; куда плавно повернуться; куда смотрит, пока стоит на месте, и до какого времени. */
    private boolean seated;
    private float turnTo = Float.NaN;
    @Nullable
    private Vec3 glance;
    private long glanceUntil;
    /** Люки, которые житель открыл по пути: закроет за собой. */
    private final List<BlockPos> hatches = new ArrayList<>();
    /** Маршрут к близкому месту попросили, потому что напрямую не прошли. */
    private boolean closeAsk;
    /** Визит (часть 3.3): к кому, что сейчас — идёт, стучит, в гостях, уходит, — и когда это началось или кончится. */
    @Nullable
    private PlayerHomes.Home visit;
    private enum Phase { GO, KNOCK, IN, OUT }
    private Phase phase = Phase.GO;
    private long phaseAt, until, knockAt;
    private int knocks;
    /** Тесты: сколько секунд сидеть в гостях вместо {@code visitMinSeconds}…{@code visitMaxSeconds}; 0 — как в конфиге. */
    static int visitSeconds;
    private boolean straight;
    private Vec3 was = Vec3.ZERO;
    /** Р7: лезет по лестнице до этой клетки маршрута; -1 — не лезет. */
    private int climbTo = -1;
    /** Р7: в этот игровой день до своего дома не дойти — ночует в таверне. */
    private long exiled = Long.MIN_VALUE;
    /** Для тестов: сколько раз не дошёл (облачком) и сколько раз попал в механизм. */
    int lostTimes, jolts;

    /** Сегодня до своего дома не дойти: ночует в таверне. */
    boolean exiled(ServerLevel level) {
        return exiled == Math.floorDiv(level.getDayTime(), 24000L);
    }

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
        if (!Float.isNaN(turnTo)) { // поворачивается не рывком, а за несколько тиков
            float y = Mth.approachDegrees(r.getYRot(), turnTo, 14);
            r.setYRot(y);
            r.setYBodyRot(y);
            if (Mth.degreesDifferenceAbs(y, turnTo) < 1) turnTo = Float.NaN;
        }
        if (glance != null && there && guest == null) {
            if (r.level().getGameTime() < glanceUntil) r.getLookControl().setLookAt(glance.x, glance.y, glance.z, 6, 30);
            else glance = null;
        }
        if ((r.tickCount & 3) == 0 && (!hatches.isEmpty() || route != null && !there)) hatches((ServerLevel) r.level());
        if (there && deed != null && !r.isSleeping()) act();
        if (climbTo >= 0) {
            climb((ServerLevel) r.level());
            return;
        }
        if (route != null && !there && guest == null && at + 1 < route.size() && Routes.vertical(route.get(at), route.get(at + 1)) && reached(route.get(at), 0.8)) {
            climbTo = at + 1; // лестница: дальше сам, без навигации
            while (climbTo + 1 < route.size() && Routes.vertical(route.get(climbTo), route.get(climbTo + 1))) climbTo++;
            r.getNavigation().stop();
            return;
        }
        // следующий отрезок — на ходу, без остановки; проход (калитку, люк) и поворот у механизма — только дойдя до самой клетки: иначе срежет угол
        if (route != null && !there && guest == null && end < route.size() - 1 && reached(route.get(end), 1.5) && (reached(route.get(end), 0.6) || !tight((ServerLevel) r.level(), route.get(end)))) {
            at = end;
            end = leg((ServerLevel) r.level(), at);
            if (!Routes.vertical(route.get(at), route.get(end))) blocked(route.get(end));
        }
    }

    /** На этом отрезке есть проход или опасное рядом. */
    private boolean careful(ServerLevel level) {
        for (int i = at; i <= end && i < route.size(); i++) if (tight(level, route.get(i))) return true;
        return false;
    }

    private static boolean tight(ServerLevel level, BlockPos at) {
        return Routes.passage(level, at) || Population.routes.danger.near(level, at, ResidentConfig.get(ResidentConfig.DANGER_MARGIN) + 1);
    }

    /** Отрезок маршрута: кончается на проходе и перед лестницей. */
    private int leg(ServerLevel level, int from) {
        return Routes.leg(route, from, p -> Routes.passage(level, p));
    }

    /** Лезет по лестнице: держится середины столба, вверх — 0,2 блока за тик, вниз — сползает. Долез — дальше по маршруту. */
    private void climb(ServerLevel level) {
        if (route == null || climbTo >= route.size() || there) {
            climbTo = -1;
            return;
        }
        BlockPos top = route.get(climbTo);
        boolean up = top.getY() > route.get(at).getY();
        double cx = top.getX() + 0.5, cz = top.getZ() + 0.5;
        boolean done = up ? r.getY() >= top.getY() + 0.1 : r.getY() <= top.getY() + 0.1 && r.onGround(); // вверх — чуть выше пола: люк закроется под ним
        if (!done) {
            double ox = cx - r.getX(), oz = cz - r.getZ();
            boolean centred = ox * ox + oz * oz < 0.15 * 0.15; // сперва встать в столб: иначе голова упрётся в потолок рядом с лазом
            r.setDeltaMovement(Mth.clamp(ox * 0.4, -0.15, 0.15), centred ? (up ? 0.2 : -0.15) : r.getDeltaMovement().y, Mth.clamp(oz * 0.4, -0.15, 0.15));
            r.fallDistance = 0;
            if (++dead > 400) { // застрял в столбе: 20 секунд
                climbTo = -1;
                lost(level);
            }
            return;
        }
        dead = 0;
        if (up) { // вылез: люк под ним — закрыть, чтобы стоять на нём
            r.setDeltaMovement(Vec3.ZERO);
            for (var it = hatches.iterator(); it.hasNext(); ) {
                BlockPos p = it.next();
                BlockState st = level.getBlockState(p);
                if (p.getY() < r.getY() && st.getBlock() instanceof TrapDoorBlock && st.getValue(TrapDoorBlock.OPEN)) {
                    hatch(level, p, st, false);
                    it.remove();
                }
            }
        }
        at = climbTo;
        climbTo = -1;
        if (at + 1 < route.size()) {
            end = leg(level, at);
            if (!Routes.vertical(route.get(at), route.get(end))) blocked(route.get(end));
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
        if (p instanceof net.minecraft.server.level.ServerPlayer sp) { // знакомому рад, чужому удивляется, ворчун ворчит
            int rep = dev.rezus.vivacore.village.Reputation.get(sp);
            r.feel("grumbler".equals(r.who()) && r.getRandom().nextInt(3) == 0 ? Emotion.ANGRY : rep >= 45 ? Emotion.HAPPY : rep < 20 ? Emotion.SCARED : Emotion.NONE);
        }
        r.getNavigation().stop();
    }

    /** Сейчас с ним говорят. */
    boolean talking() {
        return r.level() instanceof ServerLevel level && talking(level);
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
        if (Smith.camps(level.getServer(), r.who())) want = CAMP;
        else if (Elder.isElder(r) && (!ResidentConfig.get(ResidentConfig.ELDER_WALKS) || Elder.awaited(level.getServer()))) want = WAIT;
        else if (now.slot() != Schedule.Slot.SLEEP && (Population.alarm(level) || time < e.home)) want = HIDE;
        else want = now.key();
        if (visit != null) { // визит не прерывают ни следующее дело, ни час — только тревога, ночь или хозяин ушёл
            if (want < 0 || now.slot() == Schedule.Slot.SLEEP || !(level.getPlayerByUUID(visit.host) instanceof Player p) || p.isRemoved()) endVisit(false);
            else want = key;
        }
        // заблудился до ночи и «отдыхает до следующего дела» — а следующее дело утром: в час сна ложится спать, не сидит всю ночь у кровати
        boolean restless = want >= 0 && deed == Deed.REST && now.slot() == Schedule.Slot.SLEEP;
        if (want != key && (key == NONE || !Population.rushing() || want < 0) || restless) begin(level, want, now, file);
        if (spot == null) return;
        if (there) stay(level, e);
        else go(level);
    }

    private void begin(ServerLevel level, long want, Schedule.Now now, ResidentFile file) {
        key = want;
        Deed next = want == WAIT ? Deed.WAIT : want == CAMP ? Deed.CAMP : want == HIDE ? Deed.REST : choose(level, now, file);
        start(next, find(level, next, RandomSource.create(r.who().hashCode() * 31L + want)));
        hurry = want == HIDE || want >= 0 && now.late() > 250; // опоздал больше чем на 15 игровых минут
        boolean snap = (fresh || Population.justCalmed(level)) && level.getNearestPlayer(r, ResidentConfig.get(ResidentConfig.SNAP_RADIUS)) == null;
        fresh = false;
        if (snap && spot != null) {
            put(spot.stand());
            arrive();
        }
    }

    private Deed choose(ServerLevel level, Schedule.Now now, ResidentFile file) {
        return switch (now.slot()) {
            case EXERCISE -> Deed.EXERCISE;
            case MEAL -> Deed.MEAL;
            case SHOP -> Deed.SHOPPING;
            case WALK -> Deed.WALK;
            case EVENING -> Deed.EVENING;
            case SLEEP -> Deed.SLEEP;
            case PERSONAL -> {
                // Р3: утром автор сегодняшней просьбы несёт её к доске (нет доски — на площадь), а не идёт по своим делам
                if (now.part() == 0 && now.hour() < 12 && !Elder.isElder(r) && Talks.asksToday(level, r.who())) yield Deed.BOARD;
                visit = Population.visitFor(level, r, now);
                if (visit != null) {
                    phase = Phase.GO;
                    yield Deed.VISIT;
                }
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
        closeAsk = false;
    }

    /** Кровать другая: дело начинается заново, уже от нового дома. */
    void moved() {
        rise();
        key = NONE;
    }

    private void rise() {
        if (r.isSleeping()) {
            r.stopSleeping();
            if (deed == Deed.SLEEP || deed == Deed.NAP) r.feel(Emotion.TIRED); // проснулся — ещё сонный
        }
        if (seated) { // с сиденья — встать, со скамейки — шаг вперёд
            seated = false;
            if (r.isPassenger()) r.stopRiding();
            else if (spot != null) r.teleportTo(spot.stand().getX() + 0.5, spot.stand().getY(), spot.stand().getZ() + 0.5);
        }
        glance = null;
        r.setPose(Pose.STANDING);
        r.setInSittingPose(false);
        r.getNavigation().stop();
    }

    @Nullable
    private Spots.Spot find(ServerLevel level, Deed d, RandomSource random) {
        if (d == Deed.VISIT) return visit == null ? null : new Spots.Spot(visit.outside, visit.door);
        PlayerHomes.Home lodge = Population.lodging(level, r.who());
        if (lodge != null) { // Р7: жилец вечером у себя (общие комнаты), спит в своей кровати; дорога пропала — в таверне
            boolean home = d == Deed.EVENING || d == Deed.REST || d == Deed.SLEEP || d == Deed.NAP;
            if (home && exiled == Math.floorDiv(level.getDayTime(), 24000L)) {
                Spots.Spot tavern = tavern(level, random);
                if (tavern != null) return tavern;
                return new Spots.Spot(Population.square(level, r.who()), null);
            }
            if (d == Deed.EVENING) {
                Spots.Spot in = room(level, lodge, random);
                if (in != null) return in;
            }
        }
        Spots.Spot found = place(level, d, random);
        return d == Deed.SHOPPING || d == Deed.TRADING ? Spots.atStall(level, found, d == Deed.TRADING, p -> Population.busy(level, r, p)) : found;
    }

    /** Место в таверне (на ночь, когда до дома не дойти). */
    @Nullable
    private Spots.Spot tavern(ServerLevel level, RandomSource random) {
        List<List<BoundingBox>> all = Marks.buildings(level.getServer(), Marks.Kind.TAVERN);
        if (all.isEmpty() || dev.rezus.vivacore.village.Builds.closed(level.getServer(), Marks.Kind.TAVERN)) return null;
        return Population.spots.pick(level, all.get(random.nextInt(all.size())), null, random);
    }

    /** Свободная клетка в доме жильца, не у опасного: там он сидит вечером. */
    @Nullable
    private Spots.Spot room(ServerLevel level, PlayerHomes.Home home, RandomSource random) {
        long[] cells = home.cells.toLongArray();
        int margin = ResidentConfig.get(ResidentConfig.DANGER_MARGIN) + 1;
        for (int i = 0; i < 40 && cells.length > 0; i++) {
            BlockPos at = BlockPos.of(cells[random.nextInt(cells.length)]);
            if (Spots.floor(level, at) && !Population.routes.danger.near(level, at, margin)) return new Spots.Spot(at, null);
        }
        return null;
    }

    private Spots.Spot place(ServerLevel level, Deed d, RandomSource random) {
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
                    BlockPos own = d == Deed.CAMP ? Smith.camp(level.getServer()) : Elder.home(level.getServer());
                    yield own == null ? null : new Spots.Spot(own, null);
                }
                case SQUARE -> new Spots.Spot(Population.square(level, r.who()), Village.point(level.getServer()));
                case ANIMALS -> animal(level, random);
                default -> {
                    Spots.Spot free = null;
                    for (int i = 0; i < 6 && (free == null || Population.busy(level, r, free.stand()) || dev.rezus.vivacore.village.Builds.site(level.getServer(), free.stand())); i++) {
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
        Deed.Place want = d.places.getFirst();
        if (kind == Marks.Kind.BANK && !Marks.buildings(level.getServer(), Marks.Kind.LIBRARY).isEmpty() // учёт книг: счёт — и в библиотеке
                && (Marks.buildings(level.getServer(), Marks.Kind.BANK).isEmpty() || random.nextInt(3) == 0)) {
            kind = Marks.Kind.LIBRARY;
            want = Deed.Place.BOOKS;
        }
        if (kind == Marks.Kind.BARN && random.nextBoolean()) return null; // половину дел — на грядках, где бы они ни были
        if (kind == null || dev.rezus.vivacore.village.Builds.closed(level.getServer(), kind)) return null; // строят новое (Р1): едят у костра, на площади
        List<List<BoundingBox>> all = Marks.buildings(level.getServer(), kind);
        if (all.isEmpty() && kind == Marks.Kind.BANK) all = Marks.buildings(level.getServer(), Marks.Kind.SHOP);
        if (all.isEmpty() || d == Deed.WALK && random.nextInt(3) != 0 && Population.spots.count(Deed.Place.PATH) > 0) return null; // гуляют и просто по дорожкам
        Spots.Spot free = null;
        for (int i = 0; i < 6 && (free == null || Population.busy(level, r, free.stand())); i++) {
            List<BoundingBox> boxes = all.get(random.nextInt(all.size()));
            Spots.Spot next = kind == Marks.Kind.SIGHT ? Population.spots.view(level, boxes, random) : Population.spots.pick(level, boxes, want, random);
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
        if (climbTo >= 0) { // лезет по лестнице: навигация выключена, застрял — решит climb()
            if (++travel >= ResidentConfig.get(ResidentConfig.TRAVEL_SECONDS)) lost(level);
            return;
        }
        stuck = r.position().distanceToSqr(was) < 0.25 ? stuck + 1 : 0;
        was = r.position();
        if (stuck >= 5 && dx * dx + dz * dz < 9 && Math.abs(r.getY() - to.getY()) < 1.6) { // у самого места, а подойти не дают соседи — уже на месте
            arrive();
            return;
        }
        if (search != null && !search.done) stuck = 0; // ждёт очереди на маршрут
        if (stuck >= ResidentConfig.get(ResidentConfig.STUCK_SECONDS) || ++travel >= ResidentConfig.get(ResidentConfig.TRAVEL_SECONDS)) {
            lost(level);
            return;
        }
        if (!routed(level, to)) return;
        BlockPos next = route == null ? to : route.get(end);
        if (r.getNavigation().isDone() && blocked(next)) {
            if (route == null && search == null && !straight && (visit == null || phase == Phase.GO)) { // близко, а напрямую не пройти — просим маршрут
                search = Population.routes.ask(r.blockPosition(), to, hurry, allowed(level));
                closeAsk = true;
                dead = 0;
            } else if (route == null && closeAsk) lost(level); // и маршрута нет: рядом всё закрыто, другие места там же — сразу домой
            else if (route == null) giveUp(level);
            else direct();
        }
    }

    /** Маршрут готов или не нужен; false — ещё ищется. Заодно смотрит на восемь клеток вперёд: перегородили — ищем заново. */
    private boolean routed(ServerLevel level, BlockPos to) {
        if (search == null) {
            if (to.closerThan(r.blockPosition(), 6) && Math.abs(to.getY() - r.getBlockY()) < 2) return true;
            search = Population.routes.ask(r.blockPosition(), to, hurry, allowed(level));
        }
        if (!search.done) return false;
        if (search.route != null && route == null && !straight) {
            route = search.route;
            at = 0;
            end = leg(level, 0);
        }
        if (route == null) return true;
        for (int i = near(); i < Math.min(route.size(), near() + 9); i++) {
            if (Population.routes.holds(level, route.get(i))) continue;
            Population.routes.forget();
            r.getNavigation().stop();
            forgetRoute();
            return false;
        }
        if (!reached(route.get(end), 16)) forgetRoute(); // унесло далеко в сторону
        return route != null;
    }

    /** По каким домам игроков ему можно идти: жильцу — по своему, гостю — по дому хозяина. */
    @Nullable
    private it.unimi.dsi.fastutil.longs.LongOpenHashSet allowed(ServerLevel level) {
        PlayerHomes.Home lodge = Population.lodging(level, r.who());
        if (visit == null || phase == Phase.GO) return lodge == null ? null : lodge.cells; // к двери — снаружи: через дом его пока не звали
        if (lodge == null || lodge == visit) return visit.cells;
        var both = new it.unimi.dsi.fastutil.longs.LongOpenHashSet(lodge.cells);
        both.addAll(visit.cells);
        return both;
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
        if (route != null && end < route.size() && to.equals(route.get(end)) && careful((ServerLevel) r.level())) {
            // Р7: у механизмов и в проходах — шаг в шаг по клеткам маршрута: обычная навигация срезает углы впритирку к пиле
            List<Node> nodes = new ArrayList<>();
            for (int i = at; i <= end; i++) {
                BlockPos p = route.get(i);
                Node n = new Node(p.getX(), p.getY(), p.getZ());
                n.type = PathType.WALKABLE;
                nodes.add(n);
            }
            r.walkSteps(new Path(nodes, to, true), ResidentConfig.get(hurry ? ResidentConfig.HURRY : ResidentConfig.WALK));
            dead = 0;
            return false;
        }
        // singleton, а не Set.of: после шага в шаг (walkSteps) у навигации нет цели, и ваниль спрашивает contains(null) — Set.of на это роняет сервер
        // клетка маршрута — уже та, где стоят: обычный createPath(BlockPos) поднял бы цель с двери (дверь для него твёрдая) на крышу
        Path path = r.getNavigation().createPath(java.util.Collections.singleton(to), 0);
        boolean nowhere = path == null || !path.canReach() && (path.getEndNode() == null || path.getEndNode().asBlockPos().distSqr(r.blockPosition()) < 3);
        dead = nowhere ? dead + 1 : 0;
        if (!nowhere) r.getNavigation().moveTo(path, ResidentConfig.get(hurry ? ResidentConfig.HURRY : ResidentConfig.WALK));
        return dead >= 3;
    }

    /** Дороги нет: рядом с местом — значит, негодно само место, его запомним. Есть другое такое же — идём туда, нет — домой. */
    private void giveUp(ServerLevel level) {
        BlockPos to = spot.stand(), at = r.blockPosition();
        if (homeLost(level)) return;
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
        lostTimes++;
        climbTo = -1;
        if (homeLost(level)) return;
        VivaCore.LOGGER.debug("Viva Core: житель {} не дошёл ({}): стоит {}, шёл в {}, {}", r.who(), deed.id(), r.blockPosition().toShortString(), spot.stand().toShortString(),
                route != null ? "по маршруту" : straight ? "напрямик после маршрута" : search != null && search.done ? "пути нет" : "без маршрута");
        if (visit != null) endVisit(true);
        Deed next = deed == Deed.SLEEP || deed == Deed.WAIT || deed == Deed.CAMP ? deed : Deed.REST;
        puff(level);
        start(next, find(level, next, r.getRandom()));
        put(spot == null ? Population.home(level, r.who()) : spot.stand());
        puff(level);
    }

    /**
     * Р7: жилец не может дойти до своего дома (перестроили, дорогу закрыли) — сегодня ночует в таверне, хозяину записка. Ничего не ломает.
     * Вернёт true, если это тот случай и он уже идёт в таверну.
     */
    private boolean homeLost(ServerLevel level) {
        PlayerHomes.Home lodge = Population.lodging(level, r.who());
        long day = Math.floorDiv(level.getDayTime(), 24000L);
        BlockPos bed = ResidentData.get(level.getServer()).entry(r.who()).bed;
        boolean homeward = spot != null && (lodge != null && (lodge.inside(spot.stand()) || lodge.inside(spot.stand().above())) || bed != null && spot.stand().closerThan(bed, 3));
        if (lodge == null || !homeward || exiled == day) return false;
        exiled = day;
        Population.routes.forget();
        for (java.util.UUID id : lodge.owners()) if (level.getPlayerByUUID(id) instanceof Player owner)
            owner.sendSystemMessage(Component.translatable("vivacore.resident.lodge.lost", r.getDisplayName()));
        r.feel(Emotion.TIRED);
        start(deed, find(level, deed, r.getRandom()));
        return true;
    }

    /** Попал в механизм (Р7): облачко, он у своей двери, ворчит; место запомнено, сюда больше не ходят. День не пропал. */
    void jolted(ServerLevel level) {
        jolts++;
        BlockPos hit = r.blockPosition();
        ResidentData data = ResidentData.get(level.getServer());
        data.avoid.add(hit.asLong());
        data.setDirty();
        Population.routes.forget();
        Population.spots.ban(hit, level.getGameTime());
        puff(level);
        PlayerHomes.Home lodge = Population.lodging(level, r.who());
        BlockPos door = lodge != null && level.isLoaded(lodge.door) ? (Spots.floor(level, lodge.within()) ? lodge.within() : lodge.outside) : Population.home(level, r.who());
        climbTo = -1;
        rise();
        put(door);
        puff(level);
        r.invulnerableTime = 20;
        r.feel(Emotion.ANGRY);
        if (r.look().cat()) level.playSound(null, door, SoundEvents.CAT_HISS, SoundSource.NEUTRAL, 0.6f, 1.1f);
        for (Player p : level.getEntitiesOfClass(Player.class, new AABB(door).inflate(16)))
            p.sendSystemMessage(Component.translatable("vivacore.resident.mechanism", r.getDisplayName()));
        key = NONE; // за дело — заново, день не пропал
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
        if (deed.item != null) hold(deed.building() == Marks.Kind.TAVERN && dev.rezus.vivacore.village.Builds.empty(r.level().getServer(), Marks.Kind.TAVERN) ? "minecraft:bowl" : deed.item); // запасы кончились — пустая миска
        if (deed == Deed.SLEEP) hold(""); // с удочкой в лапах не спят
        sit((ServerLevel) r.level());
        face();
        if (deed == Deed.MEAL && r.getRandom().nextInt(2) == 0) r.feel(seated ? Emotion.REST : Emotion.HAPPY);
        if (deed == Deed.MEAL && r.getRandom().nextInt(4) == 0) Speech.bubble(r, "feel.meal");
        switch (deed.pose) {
            case SIT -> r.setInSittingPose(!r.isPassenger());
            case STAND -> r.setInSittingPose(seated && !r.isPassenger());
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
        if (r.isPassenger()) { // на сиденье Create — сразу: повернуться на нём некуда
            r.setYRot(yaw);
            r.setYBodyRot(yaw);
            r.setYHeadRot(yaw);
        } else {
            turnTo = yaw;
        }
    }

    /** Место — сиденье Create: сесть; скамейка: сесть на неё. Занято или не вышло — стоит рядом. */
    private void sit(ServerLevel level) {
        BlockPos b = spot.block();
        if (b == null) return;
        if (Spots.seat(level.getBlockState(b)) && deed.pose == Deed.Pose.SIT) {
            if (com.simibubi.create.content.contraptions.actors.seat.SeatBlock.isSeatOccupied(level, b)) return;
            r.seating = true;
            com.simibubi.create.content.contraptions.actors.seat.SeatBlock.sitDown(level, b, r);
            r.seating = false;
            seated = r.isPassenger();
        } else if ((deed.pose == Deed.Pose.SIT || deed.building() == Marks.Kind.SIGHT) && Spots.bench(level, b)
                && level.getEntitiesOfClass(Resident.class, new AABB(b)).isEmpty()) { // у красивого места садятся на скамейку все
            r.teleportTo(b.getX() + 0.5, b.getY(), b.getZ() + 0.5);
            seated = true;
        }
    }

    /**
     * Проходы на пути (люк вместо двери, люк в полу над лестницей, калитка): открыть, когда рядом, и закрыть за собой, когда отошёл, — чтобы скот
     * не разбежался. Железная дверь — нажать кнопку рядом (закроется сама).
     */
    private void hatches(ServerLevel level) {
        if (route != null && !there) {
            int from = climbTo >= 0 ? at : near();
            for (int i = from; i < Math.min(route.size(), from + 4); i++) {
                BlockPos p = route.get(i);
                if (p.distToCenterSqr(r.position()) >= 6.25) continue;
                BlockState s = level.getBlockState(p);
                if ((Routes.hatch(level, p) || Routes.floorHatch(level, p)) && !s.getValue(TrapDoorBlock.OPEN)
                        || Routes.gate(level, p) && !s.getValue(net.minecraft.world.level.block.FenceGateBlock.OPEN)) {
                    hatch(level, p, s, true);
                    if (!hatches.contains(p)) hatches.add(p);
                } else if (s.getBlock() instanceof DoorBlock d && !d.type().canOpenByHand() && !s.getValue(DoorBlock.OPEN)) {
                    BlockPos button = Routes.iron(level, p);
                    BlockState b = button == null ? null : level.getBlockState(button);
                    if (b != null && b.getBlock() instanceof net.minecraft.world.level.block.ButtonBlock bb && !b.getValue(net.minecraft.world.level.block.ButtonBlock.POWERED)) {
                        bb.press(b, level, button, null);
                        r.swing(InteractionHand.MAIN_HAND);
                    }
                }
            }
        }
        for (var it = hatches.iterator(); it.hasNext(); ) {
            BlockPos p = it.next();
            if (p.distToCenterSqr(r.position()) < 6.25 && !there || climbTo >= 0) continue;
            BlockState s = level.getBlockState(p);
            boolean open = s.getBlock() instanceof TrapDoorBlock && s.getValue(TrapDoorBlock.OPEN)
                    || s.getBlock() instanceof net.minecraft.world.level.block.FenceGateBlock && s.getValue(net.minecraft.world.level.block.FenceGateBlock.OPEN);
            if (open && level.getEntitiesOfClass(net.minecraft.world.entity.LivingEntity.class, new AABB(p)).isEmpty()) hatch(level, p, s, false);
            it.remove();
        }
    }

    private static void hatch(ServerLevel level, BlockPos p, BlockState s, boolean open) {
        boolean gate = s.getBlock() instanceof net.minecraft.world.level.block.FenceGateBlock;
        level.setBlock(p, gate ? s.setValue(net.minecraft.world.level.block.FenceGateBlock.OPEN, open) : s.setValue(TrapDoorBlock.OPEN, open), 2);
        level.playSound(null, p, gate ? (open ? SoundEvents.FENCE_GATE_OPEN : SoundEvents.FENCE_GATE_CLOSE)
                : open ? SoundEvents.WOODEN_TRAPDOOR_OPEN : SoundEvents.WOODEN_TRAPDOOR_CLOSE, SoundSource.BLOCKS, 1, level.random.nextFloat() * 0.1f + 0.9f);
        level.gameEvent(null, open ? net.minecraft.world.level.gameevent.GameEvent.BLOCK_OPEN : net.minecraft.world.level.gameevent.GameEvent.BLOCK_CLOSE, p);
    }

    /** Раз в секунду на месте: сон, прогулка дальше, вернуться, если столкнули. */
    private void stay(ServerLevel level, ResidentData.Entry e) {
        if (r.isSleeping()) return;
        if (deed == Deed.VISIT && visit != null) {
            visiting(level);
            return;
        }
        if (deed == Deed.SLEEP && e.bed != null && level.isLoaded(e.bed)) {
            BlockState s = level.getBlockState(e.bed);
            if (!Population.bedFor(level, r.who(), s)) return;
            if (!s.getValue(BedBlock.OCCUPIED)) {
                if (r.position().distanceToSqr(Vec3.atCenterOf(e.bed)) < 9) r.startSleeping(e.bed);
            } else if (!taken(level, e.bed)) {
                s.setBedOccupied(level, e.bed, r, false); // в ней никого: сервер остановили ночью. Игрок в кровати — ждём рядом
            }
        } else if (deed == Deed.WALK && !seated && r.getRandom().nextInt(6) == 0) { // со скамейки не срывается
            start(Deed.WALK, find(level, Deed.WALK, r.getRandom()));
            return;
        }
        look(level);
        if (r.getRandom().nextInt(40) == 0 && level.isRainingAt(r.blockPosition().above(2))) r.feel(Emotion.TIRED); // мокнет
        if (!r.isSleeping() && spot != null && r.position().distanceToSqr(Vec3.atBottomCenterOf(spot.stand())) > 6) start(deed, spot);
    }

    /** Стоит на месте: иногда смотрит на соседа, на своё дело или просто по сторонам — несколько секунд. */
    private void look(ServerLevel level) {
        if (glance != null || r.isSleeping() || deed.pose == Deed.Pose.LIE || level.getNearestPlayer(r, 8) != null) return;
        RandomSource random = r.getRandom();
        Resident near = null;
        for (Resident o : level.getEntitiesOfClass(Resident.class, r.getBoundingBox().inflate(deed == Deed.CHATTING ? 6 : 3))) if (o != r) near = o;
        if (deed == Deed.CHATTING && near != null) { // в разговоре — на собеседника, всё время
            glance = near.getEyePosition();
            glanceUntil = level.getGameTime() + 40;
            return;
        }
        if (random.nextInt(5) != 0) return;
        Vec3 eye = r.getEyePosition();
        if (near != null && random.nextInt(3) == 0) glance = near.getEyePosition();
        else if (spot.look() != null && random.nextInt(2) == 0) glance = Vec3.atCenterOf(spot.look());
        else {
            float yaw = (Float.isNaN(turnTo) ? r.getYRot() : turnTo) + (random.nextFloat() - 0.5f) * 140;
            glance = eye.add(-Mth.sin(yaw * Mth.DEG_TO_RAD) * 4, (random.nextFloat() - 0.6f) * 2, Mth.cos(yaw * Mth.DEG_TO_RAD) * 4);
        }
        glanceUntil = level.getGameTime() + 40 + random.nextInt(60);
    }

    // ---------------------------------------------------------------- в гостях

    /** Раз в секунду на месте: стучит, ждёт, заходит, сидит, выходит. */
    private void visiting(ServerLevel level) {
        long now = level.getGameTime();
        boolean open = level.getBlockState(visit.door).getBlock() instanceof DoorBlock && level.getBlockState(visit.door).getValue(DoorBlock.OPEN);
        switch (phase) {
            case GO -> {
                phase = Phase.KNOCK;
                phaseAt = now;
                knock(now);
                say(level, "knock");
            }
            case KNOCK -> {
                if (open) {
                    say(level, "enter");
                    r.feel(Emotion.HAPPY);
                    phase = Phase.IN;
                    int min = ResidentConfig.get(ResidentConfig.VISIT_MIN), max = Math.max(min, ResidentConfig.get(ResidentConfig.VISIT_MAX));
                    until = now + 20L * (visitSeconds > 0 ? visitSeconds : min + r.getRandom().nextInt(max - min + 1));
                    walk(inside(level));
                } else if (now - phaseAt >= ResidentConfig.get(ResidentConfig.KNOCK_WAIT) * 20L) {
                    say(level, "away"); // не открыли — ничего не стоит, просто уходит
                    r.feel(Emotion.TIRED);
                    Speech.bubble(r, "feel.locked");
                    endVisit(true);
                } else if (now - knockAt >= ResidentConfig.get(ResidentConfig.KNOCK_EVERY) * 20L) {
                    knock(now);
                }
            }
            case IN -> {
                if (level.getPlayerByUUID(visit.host) instanceof Player owner) r.getLookControl().setLookAt(owner);
                if (!open || now >= until) { // закрыли дверь — выходит сам, сам её и откроет
                    if (open) {
                        say(level, "leave");
                        r.feel(Emotion.HAPPY);
                    }
                    phase = Phase.OUT;
                    walk(new Spots.Spot(visit.outside, null));
                } else if (r.getRandom().nextInt(10) == 0) {
                    walk(inside(level)); // осматривается
                } else if (r.getRandom().nextInt(25) == 0) {
                    say(level, "chat" + (1 + r.getRandom().nextInt(3)));
                }
            }
            case OUT -> endVisit(true);
        }
    }

    private void knock(long now) {
        knockAt = now;
        knocks = 3;
    }

    /** Свободное место в доме; нет такого — у двери изнутри. */
    private Spots.Spot inside(ServerLevel level) {
        long[] cells = visit.cells.toLongArray();
        for (int i = 0; i < 40 && cells.length > 0; i++) {
            BlockPos at = BlockPos.of(cells[r.getRandom().nextInt(cells.length)]);
            if (Spots.floor(level, at)) return new Spots.Spot(at, null);
        }
        return new Spots.Spot(visit.door.relative(Direction.getNearest(visit.door.getX() - visit.outside.getX(), 0, visit.door.getZ() - visit.outside.getZ())), null);
    }

    /** Пойти внутри визита: дело то же, место другое. */
    private void walk(Spots.Spot to) {
        forgetRoute();
        r.setPose(Pose.STANDING);
        spot = to;
        there = false;
        stuck = travel = dead = 0;
    }

    /** Визит кончился. again — сразу взяться за дело по часам; нет — житель уже чем-то занят (облачком дома). */
    private void endVisit(boolean again) {
        if (visit == null) return;
        visit = null;
        if (r.who().equals(Population.visitor)) Population.visitor = null;
        if (again) key = NONE;
    }

    /** Слова хозяину, если он рядом: свои у жителя ({@code resident.<кто>.visit.<что>.1–3}), нет своих — общие. */
    private void say(ServerLevel level, String what) {
        if (!(level.getPlayerByUUID(visit.host) instanceof Player p) || p.distanceToSqr(r) >= 24 * 24) return;
        p.sendSystemMessage(Component.translatable("vivacore.resident.visit.say", r.getDisplayName(), Component.translatable(visitLine(r.who(), what, r.getRandom()))));
    }

    /** Ключ слов в гостях: свои, иначе общие. */
    static String visitLine(String who, String what, net.minecraft.util.RandomSource random) {
        String own = Speech.own(who, "visit." + what, random);
        return own != null ? own : "vivacore.resident.visit." + what;
    }

    /** Для тестов: куда идёт и что там. */
    String where() {
        return spot == null ? "-" : spot.stand().toShortString() + " у " + (spot.block() == null ? "-" : spot.block().toShortString() + " " + r.level().getBlockState(spot.block()).getBlock())
                + (there ? " на месте" : " идёт") + (seated ? " сидит" : "") + " маршрут " + (route == null ? "нет" : route.size());
    }

    boolean visiting() {
        return visit != null;
    }

    /** Для тестов: что сейчас в визите — go, knock, in, out; пусто — не в гостях. */
    String visitPhase() {
        return visit == null ? "" : phase.name().toLowerCase(java.util.Locale.ROOT);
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
        if (knocks > 0 && visit != null && (r.tickCount + r.getId()) % 6 == 0) { // тук-тук-тук: как зомби в деревянную дверь, но тише
            knocks--;
            r.swing(InteractionHand.MAIN_HAND, true);
            r.level().playSound(null, visit.door, SoundEvents.ZOMBIE_ATTACK_WOODEN_DOOR, SoundSource.NEUTRAL, 0.3f, 1.3f + random.nextFloat() * 0.2f);
            return;
        }
        if (random.nextInt(50) != 0) return;
        if (r.emotion() == Emotion.NONE) { // дело само вызывает чувство: болтают — смеются, ворчун сердится, вкусно, красиво
            Emotion e = switch (deed) {
                case CHATTING -> random.nextInt(3) == 0 ? Emotion.HAPPY : Emotion.NONE;
                case GRUMBLING -> random.nextInt(3) == 0 ? Emotion.ANGRY : Emotion.NONE;
                case MEAL -> random.nextInt(5) == 0 ? Emotion.REST : Emotion.NONE;
                case EVENING, NAP, STARGAZING -> random.nextInt(6) == 0 ? Emotion.TIRED : Emotion.NONE;
                case FLOWERS, PAINTING, GARDENING, WALK -> random.nextInt(8) == 0 ? Emotion.HAPPY : Emotion.NONE;
                case FISHING -> random.nextInt(10) == 0 ? Emotion.HAPPY : Emotion.NONE; // клюёт!
                default -> Emotion.NONE;
            };
            if (e != Emotion.NONE) r.feel(e);
        }
        if (deed.swings) r.swing(InteractionHand.MAIN_HAND, true);
        if (deed.sound != null && (r.look().cat() || !deed.sound.getLocation().getPath().startsWith("entity.cat"))) r.level().playSound(null, r, deed.sound, SoundSource.NEUTRAL, 0.35f, 0.9f + random.nextFloat() * 0.3f);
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
