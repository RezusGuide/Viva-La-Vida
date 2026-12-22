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
import java.util.function.Predicate;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.ButtonBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Маршруты по деревне: шаг по отмеченной дорожке стоит 1, по земле — {@code groundCost}, поэтому житель идёт по дороге, пока крюк
 * того стоит; спешит — всё по 1, и выходит кратчайший путь. Клетка — место, где можно стоять. Ищем понемногу каждый тик, по одному
 * маршруту; что узнали о клетках, помним до следующего осмотра деревни.
 * <p>Р7: дом игрока проходим только тем, кому разрешено ({@link Search#allowed}: жильцу — его дом, гостю — дом хозяина). Проходы: двери,
 * калитки, люк вместо двери, железная дверь с кнопкой рядом, приставная лестница и люк над ней. Клетки у опасного ({@link Danger}) не годятся.
 */
final class Routes {
    /** Клетка: осмотрена, есть пол, это дорожка, тело проходит, это проход (дверь, калитка, люк), в доме игрока, лестница, рядом опасно. */
    private static final int KNOWN = 1, FLOOR = 2, ROAD = 4, OPEN = 8, DOOR = 16, HOME = 32, CLIMB = 64, DANGER = 128;
    private static final int LEG = 10, KEEP = 200_000;
    /** Шаг вверх или вниз: яма в дорожке дороже, чем обойти её сбоку. */
    private static final float STEP = 1;
    private static final float DIAGONAL = Mth.SQRT_OF_TWO;

    private final Long2ByteOpenHashMap cells = new Long2ByteOpenHashMap();
    final Danger danger = new Danger();
    private final ArrayDeque<Search> queue = new ArrayDeque<>();
    private int roads = -1;
    private long forgetAt;

    /** Заявка на маршрут. Готова — {@link #done}; пути нет — route пуст (null). */
    static final class Search {
        final BlockPos from, to;
        final boolean hurry;
        /** Клетки домов игроков, по которым можно идти; null — ни по каким. */
        @Nullable
        final LongOpenHashSet allowed;
        /** Ближе всего к цели, докуда дошёл поиск: для «пробной прогулки». */
        long best;
        float bestLeft = Float.MAX_VALUE;
        private final Long2FloatOpenHashMap cost = new Long2FloatOpenHashMap();
        private final Long2LongOpenHashMap back = new Long2LongOpenHashMap();
        private final LongOpenHashSet closed = new LongOpenHashSet();
        private final PriorityQueue<Step> open = new PriorityQueue<>((a, b) -> Float.compare(a.sum, b.sum));
        private boolean started, exact;
        private float ground;
        boolean done, cancelled;
        @Nullable
        List<BlockPos> route;

        Search(BlockPos from, BlockPos to, boolean hurry, @Nullable LongOpenHashSet allowed) {
            this.from = from.immutable();
            this.to = to.immutable();
            this.hurry = hurry;
            this.allowed = allowed;
        }
    }

    private record Step(long at, float sum) {}

    Search ask(BlockPos from, BlockPos to, boolean hurry) {
        return ask(from, to, hurry, null);
    }

    Search ask(BlockPos from, BlockPos to, boolean hurry, @Nullable LongOpenHashSet allowed) {
        Search s = new Search(from, to, hurry, allowed);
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
        return now(level, from, to, hurry, null);
    }

    @Nullable
    List<BlockPos> now(ServerLevel level, BlockPos from, BlockPos to, boolean hurry, @Nullable LongOpenHashSet allowed) {
        return search(level, from, to, hurry, allowed).route;
    }

    private Search search(ServerLevel level, BlockPos from, BlockPos to, boolean hurry, @Nullable LongOpenHashSet allowed) {
        refresh(level);
        Search s = new Search(from, to, hurry, allowed);
        while (!s.done) run(level, s, 1000);
        return s;
    }

    /** Дорогу перегородили или сломали: всё, что помним о клетках, могло устареть. */
    void forget() {
        cells.clear();
        danger.forget();
    }

    // ---------------------------------------------------------------- пробная прогулка

    /** Итог пробной прогулки: путь или причина и место помехи. */
    record Trial(@Nullable List<BlockPos> route, String reason, @Nullable BlockPos where) {
        boolean ok() {
            return route != null;
        }
    }

    /**
     * «Пробная прогулка» (Р7): пройти сейчас от from до to, по домам из allowed. Не вышло — почему и где: у ближайшей к цели клетки, до которой
     * дошёл поиск, смотрим соседей в сторону цели. Причины: danger (рядом опасное), redstone (железная дверь без кнопки), low (низко), closed (стена
     * или закрыто), far (поиск кончился раньше).
     */
    Trial trial(ServerLevel level, BlockPos from, BlockPos to, @Nullable LongOpenHashSet allowed) {
        forget();
        Search s = search(level, from, to, true, allowed);
        if (s.route != null) return new Trial(s.route, "ok", null);
        if (!s.started || s.bestLeft == Float.MAX_VALUE) return new Trial(null, "start", from);
        if (s.closed.size() >= ResidentConfig.get(ResidentConfig.ROUTE_CELLS)) return new Trial(null, "far", BlockPos.of(s.best));
        BlockPos at = BlockPos.of(s.best);
        int margin = ResidentConfig.get(ResidentConfig.DANGER_MARGIN);
        BlockPos danger = null, iron = null, low = null;
        for (BlockPos p : BlockPos.betweenClosed(at.offset(-2, -1, -2), at.offset(2, 2, 2))) {
            if (left(p, to) >= left(at, to) + 1) continue; // только в сторону цели
            BlockState st = level.getBlockState(p);
            if (danger == null && danger().near(level, p, margin)) {
                BlockPos b = danger().block(level, p, margin);
                danger = b != null ? b : p.immutable();
            }
            if (iron == null && st.getBlock() instanceof DoorBlock d && !d.type().canOpenByHand()) iron = p.immutable();
            if (low == null && st.getCollisionShape(level, p).isEmpty() && Spots.solid(level, p.below())
                    && !level.getBlockState(p.above()).getCollisionShape(level, p.above()).isEmpty()) low = p.immutable(); // ноги проходят, голова — нет
            // ступенька вверх, а над головой до неё потолок: житель ростом 1,8 не поднимется
            BlockPos head = at.above(2);
            if (low == null && p.getY() == at.getY() + 1 && Spots.floor(level, p) && !level.getBlockState(head).getCollisionShape(level, head).isEmpty()) low = head.immutable();
        }
        if (danger != null) return new Trial(null, "danger", danger);
        if (iron != null) return new Trial(null, "redstone", iron);
        if (low != null) return new Trial(null, "low", low);
        return new Trial(null, "closed", at);
    }

    private Danger danger() {
        return danger;
    }

    /** Клетка у опасного: маршрут через неё не ляжет. */
    boolean risky(ServerLevel level, BlockPos at) {
        return has(level, at, DANGER);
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
            float l = left(at, s.to) + Math.abs(at.getY() - s.to.getY());
            if (l < s.bestLeft) {
                s.bestLeft = l;
                s.best = step.at;
            }
            if (s.exact ? at.equals(s.to) : near(at, s.to)) {
                s.route = trace(s, step.at);
                s.done = true;
                break;
            }
            // с лестницы вбок — только где под ногами пол (низ лестницы, люк над ней), не с середины
            if (has(level, at, FLOOR)) for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) if (dx != 0 || dz != 0) step(level, s, at, dx, dz);
            climb(level, s, at);
        }
        return Math.max(1, n);
    }

    private boolean begin(ServerLevel level, Search s) {
        s.started = true;
        s.ground = s.hurry || roads == 0 ? 1 : ResidentConfig.get(ResidentConfig.GROUND_COST).floatValue();
        s.exact = has(level, s.to, FLOOR);
        BlockPos from = null;
        for (BlockPos p : new BlockPos[]{s.from, s.from.above(), s.from.below()}) if (from == null && (has(level, p, FLOOR) || has(level, p, CLIMB)) && allowed(level, s, p)) from = p;
        if (from == null) for (BlockPos p : BlockPos.betweenClosed(s.from.offset(-1, -1, -1), s.from.offset(1, 1, 1)))
            if (from == null && has(level, p, FLOOR) && allowed(level, s, p)) from = p.immutable();
        if (from == null) return false;
        s.cost.put(from.asLong(), 0);
        s.open.add(new Step(from.asLong(), left(from, s.to)));
        return true;
    }

    private void step(ServerLevel level, Search s, BlockPos at, int dx, int dz) {
        boolean diagonal = dx != 0 && dz != 0;
        // наискосок — только по ровному, мимо свободных углов и не через дверь
        if (diagonal && (!corner(level, at.offset(dx, 0, 0)) || !corner(level, at.offset(0, 0, dz)) || has(level, at, DOOR) || has(level, at, CLIMB))) return;
        for (int dy = 1; dy >= -2; dy--) {
            if (diagonal && dy != 0) continue;
            BlockPos to = at.offset(dx, dy, dz);
            if (!has(level, to, FLOOR) || diagonal && (has(level, to, DOOR) || has(level, to, CLIMB)) || !allowed(level, s, to)) continue;
            if (dy > 0 && !has(level, at.above(), OPEN)) continue; // над головой низко
            if (dy < 0 && !has(level, at.offset(dx, 0, dz), OPEN) || dy < -1 && !has(level, at.offset(dx, -1, dz), OPEN)) continue;
            long key = to.asLong();
            if (s.closed.contains(key)) return;
            float price = (has(level, to, ROAD) ? 1 : s.ground) * (diagonal ? DIAGONAL : 1) + Math.abs(dy) * STEP;
            offer(s, at, to, price);
            return;
        }
    }

    private void offer(Search s, BlockPos at, BlockPos to, float price) {
        long key = to.asLong();
        float sum = s.cost.get(at.asLong()) + price;
        if (s.cost.containsKey(key) && s.cost.get(key) <= sum) return;
        s.cost.put(key, sum);
        s.back.put(key, at.asLong());
        s.open.add(new Step(key, sum + left(to, s.to)));
    }

    /** По лестнице: вверх — на лестницу или в свободную клетку над ней, вниз — на лестницу (в том числе сквозь люк над ней). */
    private void climb(ServerLevel level, Search s, BlockPos at) {
        BlockPos up = at.above(), down = at.below();
        if (has(level, at, CLIMB) && (has(level, up, CLIMB) || has(level, up, OPEN)) && allowed(level, s, up) && !s.closed.contains(up.asLong()))
            offer(s, at, up, 2 * STEP);
        if (has(level, down, CLIMB) && allowed(level, s, down) && !s.closed.contains(down.asLong())) offer(s, at, down, 2 * STEP);
    }

    /** Клетка в доме игрока — только если этот дом разрешён. */
    private boolean allowed(ServerLevel level, Search s, BlockPos at) {
        return !has(level, at, HOME) || s.allowed != null && s.allowed.contains(at.asLong());
    }

    private boolean corner(ServerLevel level, BlockPos at) {
        return has(level, at, OPEN) && !has(level, at, DOOR) && !has(level, at, CLIMB) && !has(level, at, HOME);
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

    private boolean has(ServerLevel level, BlockPos at, int what) {
        long key = at.asLong();
        byte c = cells.get(key);
        if (c == 0) {
            if (!level.isLoaded(at)) return false; // не запоминаем: загрузится
            cells.put(key, c = (byte) look(level, at));
        }
        return (c & what) != 0;
    }

    private int look(ServerLevel level, BlockPos at) {
        int c = KNOWN;
        BlockState s = level.getBlockState(at);
        boolean door = door(s) && door(level.getBlockState(at.above())) || hatch(level, at) || gate(level, at) || iron(level, at) != null;
        boolean climb = climb(level, at);
        if (door || climb && s.getBlock() instanceof TrapDoorBlock) c |= DOOR;
        if ((door || climb && s.getBlock() instanceof TrapDoorBlock) && keepOut(level, at)) return c; // табличка «Не входить»: как стена
        if (climb) c |= CLIMB;
        if (PlayerHomes.inside(level, at)) c |= HOME;
        if (danger.near(level, at, ResidentConfig.get(ResidentConfig.DANGER_MARGIN))) return c | DANGER;
        if (door || climb || Spots.free(level, at)) c |= OPEN;
        else return c;
        BlockPos below = at.below();
        if ((Spots.solid(level, below) || floorHatch(level, below)) && !Marks.hole(level, at)) c |= FLOOR;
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

    /** Калитка: житель откроет и закроет за собой. Над ней свободно: жители ростом почти в два блока. */
    static boolean gate(ServerLevel level, BlockPos at) {
        return level.getBlockState(at).getBlock() instanceof FenceGateBlock && level.getBlockState(at.above()).getCollisionShape(level, at.above()).isEmpty();
    }

    /** Лестница или деревянный люк прямо над лестницей (люк в полу): по ним лезут. */
    static boolean climb(ServerLevel level, BlockPos at) {
        return ladder(level.getBlockState(at)) || floorHatch(level, at);
    }

    /** Приставная лестница: всё с тегом {@code minecraft:climbable} (лестницы модов, лианы), кроме строительных лесов — по ним ходят, как по полу. */
    static boolean ladder(BlockState s) {
        return s.is(net.minecraft.tags.BlockTags.CLIMBABLE) && !(s.getBlock() instanceof net.minecraft.world.level.block.ScaffoldingBlock);
    }

    /** Деревянный люк в полу над лестницей: закрытый — пол, открытый — лаз. */
    static boolean floorHatch(ServerLevel level, BlockPos at) {
        BlockState s = level.getBlockState(at);
        return s.getBlock() instanceof TrapDoorBlock && s.is(net.minecraft.tags.BlockTags.WOODEN_TRAPDOORS) && ladder(level.getBlockState(at.below()));
    }

    /** Железная дверь (нижняя половина), а рядом кнопка: житель нажмёт. Кнопки нет — дверь заперта редстоуном, не проходит. */
    @Nullable
    static BlockPos iron(ServerLevel level, BlockPos at) {
        BlockState s = level.getBlockState(at);
        if (!(s.getBlock() instanceof DoorBlock d) || d.type().canOpenByHand() || s.getValue(DoorBlock.HALF) != DoubleBlockHalf.LOWER) return null;
        for (BlockPos p : BlockPos.betweenClosed(at.offset(-1, 0, -1), at.offset(1, 1, 1))) if (level.getBlockState(p).getBlock() instanceof ButtonBlock) return p.immutable();
        for (Direction dir : Direction.Plane.HORIZONTAL) for (Direction side : Direction.Plane.HORIZONTAL) { // кнопка на стене у двери, на шаг в сторону
            BlockPos p = at.relative(dir).relative(side);
            if (level.getBlockState(p).getBlock() instanceof ButtonBlock || level.getBlockState(p.above()).getBlock() instanceof ButtonBlock)
                return level.getBlockState(p).getBlock() instanceof ButtonBlock ? p.immutable() : p.above().immutable();
        }
        return null;
    }

    /** У прохода табличка «Не входить» (слова — {@code keepOutWords}): на нём самом, на стене рядом или над ним. */
    static boolean keepOut(ServerLevel level, BlockPos at) {
        for (BlockPos p : BlockPos.betweenClosed(at.offset(-1, 0, -1), at.offset(1, 2, 1))) {
            if (!(level.getBlockState(p).getBlock() instanceof net.minecraft.world.level.block.SignBlock)) continue;
            if (level.getBlockEntity(p) instanceof net.minecraft.world.level.block.entity.SignBlockEntity sign && (says(sign.getFrontText()) || says(sign.getBackText())))
                return true;
        }
        return false;
    }

    private static boolean says(net.minecraft.world.level.block.entity.SignText text) {
        StringBuilder b = new StringBuilder();
        for (var line : text.getMessages(false)) b.append(line.getString()).append(' ');
        String s = b.toString().toLowerCase(java.util.Locale.ROOT).replace('ё', 'е').replaceAll("\\s+", " ");
        for (String w : ResidentConfig.get(ResidentConfig.KEEP_OUT)) {
            String word = w.toLowerCase(java.util.Locale.ROOT).replace('ё', 'е').trim();
            if (!word.isEmpty() && s.contains(word)) return true;
        }
        return false;
    }

    /** Проход, который житель сам открывает и закрывает: люк, калитка, железная дверь. Обычную дверь открывает навигация. */
    static boolean passage(ServerLevel level, BlockPos at) {
        return hatch(level, at) || gate(level, at) || floorHatch(level, at) || iron(level, at) != null;
    }

    private static boolean door(BlockState s) {
        return s.getBlock() instanceof DoorBlock d && d.type().canOpenByHand();
    }

    // ---------------------------------------------------------------- ходьба

    /** Здесь всё ещё можно пройти — смотрим на мир, а не в память. */
    boolean holds(ServerLevel level, BlockPos at) {
        return !level.isLoaded(at) || (look(level, at) & (FLOOR | CLIMB)) != 0;
    }

    /** Шаг по вертикали (лестница): та же клетка по x и z. */
    static boolean vertical(BlockPos a, BlockPos b) {
        return a.getX() == b.getX() && a.getZ() == b.getZ() && a.getY() != b.getY();
    }

    /**
     * Докуда идти одним отрезком: не дальше десяти клеток и почти по прямой, чтобы обычная навигация не срезала угол. Отрезок кончается на
     * проходе (люк, калитка — их открывают, подойдя) и перед лестницей (по ней житель лезет сам, без навигации).
     */
    static int leg(List<BlockPos> route, int at, Predicate<BlockPos> passage) {
        int end = Math.min(at + 1, route.size() - 1);
        if (end > at && (vertical(route.get(at), route.get(end)) || passage.test(route.get(end)))) return end;
        for (int j = end + 1; j < route.size() && j - at <= LEG; j++) {
            if (vertical(route.get(j - 1), route.get(j))) return end;
            BlockPos a = route.get(at), b = route.get(j);
            double dx = b.getX() - a.getX(), dz = b.getZ() - a.getZ(), len = Math.hypot(dx, dz);
            for (int i = at + 1; i < j; i++) {
                BlockPos p = route.get(i);
                if (len == 0 || Math.abs(dx * (p.getZ() - a.getZ()) - dz * (p.getX() - a.getX())) / len > 0.8) return end;
            }
            end = j;
            if (passage.test(b)) return end;
        }
        return end;
    }

    static int leg(List<BlockPos> route, int at) {
        return leg(route, at, p -> false);
    }
}
