package dev.rezus.vivacore.village.npc;

import dev.rezus.vivacore.village.Marks;
import it.unimi.dsi.fastutil.longs.Long2ByteOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2FloatOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2LongOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.PriorityQueue;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Маршруты по деревне: шаг по отмеченной дорожке стоит 1, по земле — {@code groundCost}, поэтому житель идёт по дороге, пока крюк
 * того стоит; спешит — всё по 1, и выходит кратчайший путь. Клетка — место, где можно стоять. Ищем понемногу каждый тик, по одному
 * маршруту; что узнали о клетках, помним до следующего осмотра деревни.
 */
final class Routes {
    /** Клетка: осмотрена, есть пол, это дорожка, тело проходит, это дверь. */
    private static final byte KNOWN = 1, FLOOR = 2, ROAD = 4, OPEN = 8, DOOR = 16;
    private static final int LEG = 10, KEEP = 200_000;
    /** Шаг вверх или вниз: яма в дорожке дороже, чем обойти её сбоку. */
    private static final float STEP = 1;
    private static final float DIAGONAL = Mth.SQRT_OF_TWO;

    private final Long2ByteOpenHashMap cells = new Long2ByteOpenHashMap();
    private final ArrayDeque<Search> queue = new ArrayDeque<>();
    private int roads = -1;
    private long forgetAt;

    /** Заявка на маршрут. Готова — {@link #done}; пути нет — route пуст (null). */
    static final class Search {
        final BlockPos from, to;
        final boolean hurry;
        private final Long2FloatOpenHashMap cost = new Long2FloatOpenHashMap();
        private final Long2LongOpenHashMap back = new Long2LongOpenHashMap();
        private final LongOpenHashSet closed = new LongOpenHashSet();
        private final PriorityQueue<Step> open = new PriorityQueue<>((a, b) -> Float.compare(a.sum, b.sum));
        private boolean started, exact;
        private float ground;
        boolean done, cancelled;
        @Nullable
        List<BlockPos> route;

        Search(BlockPos from, BlockPos to, boolean hurry) {
            this.from = from.immutable();
            this.to = to.immutable();
            this.hurry = hurry;
        }
    }

    private record Step(long at, float sum) {}

    Search ask(BlockPos from, BlockPos to, boolean hurry) {
        Search s = new Search(from, to, hurry);
        if (hurry) queue.addFirst(s);
        else queue.addLast(s);
        return s;
    }

    /** Раз в тик: не больше {@code routeSteps} клеток на всю деревню. */
    void tick(ServerLevel level) {
        if (queue.isEmpty()) return;
        refresh(level);
        for (int left = ResidentConfig.get(ResidentConfig.ROUTE_STEPS); left > 0 && !queue.isEmpty(); ) {
            Search s = queue.peek();
            if (!s.cancelled) left -= run(level, s, left);
            if (s.done || s.cancelled) queue.remove(s);
        }
    }

    /** Найти сразу — для тестов. */
    @Nullable
    List<BlockPos> now(ServerLevel level, BlockPos from, BlockPos to, boolean hurry) {
        refresh(level);
        Search s = new Search(from, to, hurry);
        while (!s.done) run(level, s, 1000);
        return s.route;
    }

    /** Дорогу перегородили или сломали: всё, что помним о клетках, могло устареть. */
    void forget() {
        cells.clear();
    }

    private void refresh(ServerLevel level) {
        int now = Marks.roads(level.getServer());
        if (now != roads || level.getGameTime() >= forgetAt || cells.size() > KEEP) {
            cells.clear();
            roads = now;
            forgetAt = level.getGameTime() + ResidentConfig.get(ResidentConfig.SCAN_MINUTES) * 1200L;
        }
    }

    // ---------------------------------------------------------------- поиск

    private int run(ServerLevel level, Search s, int steps) {
        if (!s.started && !begin(level, s)) {
            s.done = true;
            return 1;
        }
        int n = 0;
        while (n < steps) {
            Step step = s.open.poll();
            if (step == null || s.closed.size() >= ResidentConfig.get(ResidentConfig.ROUTE_CELLS)) {
                s.done = true;
                break;
            }
            if (!s.closed.add(step.at)) continue;
            n++;
            BlockPos at = BlockPos.of(step.at);
            if (s.exact ? at.equals(s.to) : near(at, s.to)) {
                s.route = trace(s, step.at);
                s.done = true;
                break;
            }
            for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) if (dx != 0 || dz != 0) step(level, s, at, dx, dz);
        }
        return Math.max(1, n);
    }

    private boolean begin(ServerLevel level, Search s) {
        s.started = true;
        s.ground = s.hurry || roads == 0 ? 1 : ResidentConfig.get(ResidentConfig.GROUND_COST).floatValue();
        s.exact = has(level, s.to, FLOOR);
        BlockPos from = null;
        for (BlockPos p : new BlockPos[]{s.from, s.from.above(), s.from.below()}) if (from == null && has(level, p, FLOOR)) from = p;
        if (from == null) for (BlockPos p : BlockPos.betweenClosed(s.from.offset(-1, -1, -1), s.from.offset(1, 1, 1))) if (from == null && has(level, p, FLOOR)) from = p.immutable();
        if (from == null) return false;
        s.cost.put(from.asLong(), 0);
        s.open.add(new Step(from.asLong(), left(from, s.to)));
        return true;
    }

    private void step(ServerLevel level, Search s, BlockPos at, int dx, int dz) {
        boolean diagonal = dx != 0 && dz != 0;
        // наискосок — только по ровному, мимо свободных углов и не через дверь
        if (diagonal && (!corner(level, at.offset(dx, 0, 0)) || !corner(level, at.offset(0, 0, dz)) || has(level, at, DOOR))) return;
        for (int dy = 1; dy >= -2; dy--) {
            if (diagonal && dy != 0) continue;
            BlockPos to = at.offset(dx, dy, dz);
            if (!has(level, to, FLOOR) || diagonal && has(level, to, DOOR)) continue;
            if (dy > 0 && !has(level, at.above(), OPEN)) continue; // над головой низко
            if (dy < 0 && !has(level, at.offset(dx, 0, dz), OPEN) || dy < -1 && !has(level, at.offset(dx, -1, dz), OPEN)) continue;
            long key = to.asLong();
            if (s.closed.contains(key)) return;
            float price = (has(level, to, ROAD) ? 1 : s.ground) * (diagonal ? DIAGONAL : 1) + Math.abs(dy) * STEP;
            float sum = s.cost.get(at.asLong()) + price;
            if (s.cost.containsKey(key) && s.cost.get(key) <= sum) return;
            s.cost.put(key, sum);
            s.back.put(key, at.asLong());
            s.open.add(new Step(key, sum + left(to, s.to)));
            return;
        }
    }

    private boolean corner(ServerLevel level, BlockPos at) {
        return has(level, at, OPEN) && !has(level, at, DOOR);
    }

    private static boolean near(BlockPos a, BlockPos b) {
        return Math.abs(a.getX() - b.getX()) <= 1 && Math.abs(a.getZ() - b.getZ()) <= 1 && Math.abs(a.getY() - b.getY()) <= 1;
    }

    /** Меньше этого не выйдет: по дороге напрямик. */
    private static float left(BlockPos a, BlockPos b) {
        int dx = Math.abs(a.getX() - b.getX()), dz = Math.abs(a.getZ() - b.getZ());
        return Math.max(dx, dz) + (DIAGONAL - 1) * Math.min(dx, dz);
    }

    private static List<BlockPos> trace(Search s, long at) {
        List<BlockPos> out = new ArrayList<>();
        out.add(BlockPos.of(at));
        while (s.back.containsKey(at)) out.add(BlockPos.of(at = s.back.get(at)));
        Collections.reverse(out);
        return out;
    }

    // ---------------------------------------------------------------- клетки

    private boolean has(ServerLevel level, BlockPos at, byte what) {
        long key = at.asLong();
        byte c = cells.get(key);
        if (c == 0) {
            if (!level.isLoaded(at)) return false; // не запоминаем: загрузится
            cells.put(key, c = look(level, at));
        }
        return (c & what) != 0;
    }

    private static byte look(ServerLevel level, BlockPos at) {
        byte c = KNOWN;
        boolean door = door(level.getBlockState(at)) && door(level.getBlockState(at.above())) || hatch(level, at);
        if (door) c |= DOOR;
        if (PlayerHomes.inside(level, at)) return c; // в дом игрока маршрут не ведёт
        if (door || Spots.free(level, at)) c |= OPEN;
        else return c;
        BlockPos below = at.below();
        if (Spots.solid(level, below) && !Marks.hole(level, at)) c |= FLOOR;
        if (Marks.road(level, below)) c |= ROAD;
        return c;
    }

    /** Люк вместо двери: деревянный, на уровне ног, закрытый верхний или откинутый; над ним свободно, под ним пол. Житель откроет. */
    static boolean hatch(ServerLevel level, BlockPos at) {
        BlockState s = level.getBlockState(at);
        return s.getBlock() instanceof TrapDoorBlock && s.is(net.minecraft.tags.BlockTags.WOODEN_TRAPDOORS)
                && (s.getValue(TrapDoorBlock.OPEN) || s.getValue(TrapDoorBlock.HALF) == Half.TOP)
                && level.getBlockState(at.above()).getCollisionShape(level, at.above()).isEmpty() && Spots.solid(level, at.below());
    }

    private static boolean door(BlockState s) {
        return s.getBlock() instanceof DoorBlock d && d.type().canOpenByHand();
    }

    // ---------------------------------------------------------------- ходьба

    /** Здесь всё ещё можно пройти — смотрим на мир, а не в память. */
    static boolean holds(ServerLevel level, BlockPos at) {
        return !level.isLoaded(at) || (look(level, at) & FLOOR) != 0;
    }

    /** Докуда идти одним отрезком: не дальше десяти клеток и почти по прямой, чтобы обычная навигация не срезала угол. */
    static int leg(List<BlockPos> route, int at) {
        int end = Math.min(at + 1, route.size() - 1);
        for (int j = end + 1; j < route.size() && j - at <= LEG; j++) {
            BlockPos a = route.get(at), b = route.get(j);
            double dx = b.getX() - a.getX(), dz = b.getZ() - a.getZ(), len = Math.hypot(dx, dz);
            for (int i = at + 1; i < j; i++) {
                BlockPos p = route.get(i);
                if (len == 0 || Math.abs(dx * (p.getZ() - a.getZ()) - dz * (p.getX() - a.getX())) / len > 0.8) return end;
            }
            end = j;
        }
        return end;
    }
}
