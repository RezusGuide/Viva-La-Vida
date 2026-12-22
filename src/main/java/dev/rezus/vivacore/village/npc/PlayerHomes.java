package dev.rezus.vivacore.village.npc;

import dev.rezus.vivacore.home.HomeData;
import dev.rezus.vivacore.village.Marks;
import dev.rezus.vivacore.village.Reputation;
import dev.rezus.vivacore.village.Village;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.LongArrayTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * Стены домов игроков (Д1, часть 3.3): у дома с печатью вход находится сам ({@link #find}), дом без печати игрок отмечает, смотря на вход —
 * дверь, калитку или люк вместо двери. Объём — пустые клетки от входа внутрь (лестницы и люки в полу над ними — тоже объём), двери, калитки и
 * прочие люки — стены. Жители туда сами не ходят; в гости приходят и стучат ({@link Life}); жилец (Р7) живёт в своём. Чей дом и есть ли на
 * нём печать — {@link HomeData}, там же всё и хранится.
 */
public final class PlayerHomes {
    private PlayerHomes() {}

    /** Стены дома: дверь (нижняя половина), где стоять снаружи, клетки внутри, в какой игровой день был последний визит. */
    public static final class Home {
        /** Чей это дом: хозяева, печать. Ставит {@link HomeData}; у только что найденных стен — null. */
        @Nullable
        public HomeData.Home home;
        /** Кто из хозяев принимает гостя. */
        @Nullable
        UUID host;
        final BlockPos door, outside;
        LongOpenHashSet cells;
        long visitDay = Long.MIN_VALUE / 2;
        /** Рядом ставили или ломали блоки: объём пересчитать. */
        boolean dirty;

        Home(BlockPos door, BlockPos outside, LongOpenHashSet cells) {
            this.door = door.immutable();
            this.outside = outside.immutable();
            this.cells = cells;
        }

        boolean inside(BlockPos at) {
            return cells.contains(at.asLong());
        }

        public LongOpenHashSet cells() {
            return cells;
        }

        List<UUID> owners() {
            return home == null ? List.of() : home.members();
        }

        /** Те же стены нашли заново: счёт визитов прежний. */
        public void visited(Home was) {
            visitDay = was.visitDay;
        }

        public boolean overlaps(Home o) {
            LongOpenHashSet small = cells.size() < o.cells.size() ? cells : o.cells, big = small == cells ? o.cells : cells;
            for (long c : small) if (big.contains(c)) return true;
            return false;
        }

        /** Не дальше d клеток от объёма или двери (по каждой оси). */
        public boolean near(BlockPos at, int d) {
            if (cheb(door, at) <= d) return true;
            for (long c : cells) if (cheb(BlockPos.of(c), at) <= d) return true;
            return false;
        }

        private static int cheb(BlockPos a, BlockPos b) {
            return Math.max(Math.abs(a.getX() - b.getX()), Math.max(Math.abs(a.getY() - b.getY()), Math.abs(a.getZ() - b.getZ())));
        }

        public CompoundTag save() {
            CompoundTag t = new CompoundTag();
            t.putLong("door", door.asLong());
            t.putLong("outside", outside.asLong());
            t.put("cells", new LongArrayTag(cells.toLongArray()));
            t.putLong("visit", visitDay);
            return t;
        }

        public static Home load(CompoundTag t) {
            Home h = new Home(BlockPos.of(t.getLong("door")), BlockPos.of(t.getLong("outside")), new LongOpenHashSet(t.getLongArray("cells")));
            h.visitDay = t.getLong("visit");
            return h;
        }

        @Override
        public boolean equals(Object o) {
            return o instanceof Home h && door.equals(h.door) && outside.equals(h.outside) && cells.equals(h.cells);
        }

        @Override
        public int hashCode() {
            return door.hashCode();
        }

        /** Клетка внутри у входа. */
        BlockPos within() {
            return door.offset(door.getX() - outside.getX(), 0, door.getZ() - outside.getZ());
        }

        /** Дверь этого дома: любая, что примыкает к объёму. */
        boolean door(BlockPos at) {
            for (Direction d : Direction.values()) if (cells.contains(at.relative(d).asLong())) return true;
            return false;
        }
    }

    /** Чем кончилась отметка: ключ ответа и число для него (клеток, репутации или блоков). */
    record Result(String key, Object arg) {}

    // ---------------------------------------------------------------- отметка

    static Result mark(ServerPlayer p, @Nullable BlockPos looked) {
        ServerLevel level = p.serverLevel();
        if (level.dimension() != Level.OVERWORLD) return new Result("world", 0);
        if (looked == null) return new Result("look", 0);
        BlockState s = level.getBlockState(looked);
        if (!entrance(s)) return new Result("look", 0);
        BlockPos door = s.getBlock() instanceof DoorBlock && s.getValue(DoorBlock.HALF) == DoubleBlockHalf.UPPER ? looked.below() : looked.immutable();
        if (s.getBlock() instanceof FenceGateBlock && !level.getBlockState(door.above()).getCollisionShape(level, door.above()).isEmpty())
            return new Result("gate", 0); // жители ростом почти в два блока: под блоком над калиткой не пройдут
        int need = ResidentConfig.get(ResidentConfig.HOME_REPUTATION);
        if (Reputation.get(p) < need) return new Result("reputation", need);
        int far = ResidentConfig.get(ResidentConfig.HOME_DISTANCE);
        if (Village.point(level.getServer()) == null || !Village.near(level.getServer(), GlobalPos.of(level.dimension(), door), far)) return new Result("far", far);
        if (Marks.village(level.getServer(), door)) return new Result("village", 0);
        HomeData data = homes(level.getServer());
        List<Home> others = data.walled().stream().filter(h -> !h.members().contains(p.getUUID())).map(HomeData.Home::walls).toList();
        for (Home h : others) if (h.inside(door) || h.door(door)) return new Result("taken", 0);

        Direction f = level.getBlockState(door).getValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING);
        LongOpenHashSet a = fill(level, door.relative(f)), b = fill(level, door.relative(f.getOpposite()));
        LongOpenHashSet cells = a != null && b != null ? (a.contains(p.blockPosition().asLong()) ? b : a) : a != null ? a : b; // обе закрыты — дом по ту сторону, где игрока нет
        if (cells == null) return new Result("open", 0);
        BlockPos outside = cells == a ? door.relative(f.getOpposite()) : door.relative(f);
        Home walls = new Home(door, outside, cells);
        for (Home h : others) if (h.overlaps(walls)) return new Result("taken", 0);
        for (long c : cells) if (Marks.village(level.getServer(), BlockPos.of(c))) return new Result("village", 0);
        data.mark(p.getUUID(), walls);
        Population.routes.forget();
        show(p, cells);
        return new Result("marked", cells.size());
    }

    // ---------------------------------------------------------------- дом с печатью: вход ищем сами

    /**
     * Стены дома, где это место (кровать хозяина, место строителя — в доме или у его двери). null — дом не закрыт, входа нет, чанк не загружен
     * или это здание деревни.
     */
    @Nullable
    public static Home find(ServerLevel level, BlockPos at) {
        if (level.dimension() != Level.OVERWORLD || !level.isLoaded(at)) return null;
        List<BlockPos> from = new ArrayList<>(List.of(at, at.above()));
        for (Direction d : Direction.Plane.HORIZONTAL) from.addAll(List.of(at.relative(d), at.relative(d).above()));
        List<BlockPos> doors = new ArrayList<>(); // снаружи у двери — сам дом за ней
        for (BlockPos p : BlockPos.betweenClosed(at.offset(-5, -2, -5), at.offset(5, 3, 5))) if (level.isLoaded(p) && way(level, p) != null) doors.add(p.immutable());
        doors.sort(Comparator.comparingDouble(p -> p.distSqr(at)));
        for (BlockPos door : doors.subList(0, Math.min(4, doors.size()))) {
            Direction f = way(level, door);
            from.addAll(List.of(door.relative(f), door.relative(f.getOpposite())));
        }
        LongOpenHashSet tried = new LongOpenHashSet();
        for (BlockPos p : from) {
            if (tried.contains(p.asLong()) || !level.isLoaded(p)) continue;
            LongOpenHashSet cells = fill(level, p);
            if (cells == null) continue;
            tried.addAll(cells);
            Home h = entry(level, cells);
            if (h != null) return h;
        }
        return null;
    }

    /** Куда ведёт вход: дверь (нижняя половина), калитка или люк вместо двери; null — здесь не войти. */
    @Nullable
    private static Direction way(ServerLevel level, BlockPos at) {
        BlockState s = level.getBlockState(at);
        if (!entrance(s) || Routes.floorHatch(level, at)) return null;
        if (s.getBlock() instanceof DoorBlock ? s.getValue(DoorBlock.HALF) == DoubleBlockHalf.UPPER : !level.getBlockState(at.above()).getCollisionShape(level, at.above()).isEmpty()) return null;
        return s.getValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING);
    }

    /** Вход в этот объём: дверь лучше калитки, снаружи — пол; из равных — ближний к деревне: гости идут оттуда. */
    @Nullable
    private static Home entry(ServerLevel level, LongOpenHashSet cells) {
        BlockPos point = Village.point(level.getServer());
        Home best = null;
        double least = Double.MAX_VALUE;
        for (long c : cells) {
            BlockPos in = BlockPos.of(c);
            if (Marks.village(level.getServer(), in)) return null;
            for (Direction d : Direction.Plane.HORIZONTAL) {
                BlockPos door = in.relative(d), outside = door.relative(d);
                Direction f = way(level, door);
                if (f == null || f.getAxis() != d.getAxis() || cells.contains(outside.asLong())) continue;
                double cost = (level.getBlockState(door).getBlock() instanceof DoorBlock ? 0 : 1e6) + (Spots.floor(level, outside) ? 0 : 1e7)
                        + (point == null ? 0 : Math.sqrt(point.distSqr(door)));
                if (cost >= least) continue;
                least = cost;
                best = new Home(door, outside, cells);
            }
        }
        return best;
    }

    /** Поискать стены одобренному дому, у которого их нет. */
    public static void attach(ServerLevel level, HomeData.Home home) {
        if (level.dimension() != Level.OVERWORLD || home.walls() != null || home.closed() || home.pos() == null || home.pos().dimension() != Level.OVERWORLD) return;
        Home walls = find(level, home.pos().pos());
        if (walls != null && homes(level.getServer()).attach(home, walls)) Population.routes.forget();
    }

    /** Записи домов; старые отметки из записей жителей к этому времени уже перенесены. */
    static HomeData homes(MinecraftServer server) {
        ResidentData.get(server);
        return HomeData.get(server);
    }

    /** Пустые клетки от start; null — вышли под открытое небо или их больше {@code homeCells}: дом не закрыт. */
    @Nullable
    static LongOpenHashSet fill(ServerLevel level, BlockPos start) {
        int max = ResidentConfig.get(ResidentConfig.HOME_CELLS);
        LongOpenHashSet cells = room(level, start, max);
        if (cells == null) return null;
        // Р7: комнаты за внутренними дверями, калитками и люками — тоже дом, если сами закрыты. Чёрный ход ведёт наружу — не дом, но и не дыра.
        LongOpenHashSet tried = new LongOpenHashSet();
        for (boolean grew = true; grew; ) {
            grew = false;
            for (long c : cells.toLongArray()) for (Direction d : Direction.values()) {
                BlockPos pass = BlockPos.of(c).relative(d), beyond = pass.relative(d);
                if (!entrance(level.getBlockState(pass)) || cells.contains(beyond.asLong()) || !tried.add(beyond.asLong())) continue;
                LongOpenHashSet more = room(level, beyond, max - cells.size());
                if (more != null) {
                    cells.addAll(more);
                    grew = true;
                }
            }
        }
        return cells;
    }

    /** Одна комната: пустые клетки от start, двери — стены. null — под открытым небом или больше max. */
    @Nullable
    private static LongOpenHashSet room(ServerLevel level, BlockPos start, int max) {
        LongOpenHashSet seen = new LongOpenHashSet();
        ArrayDeque<BlockPos> queue = new ArrayDeque<>();
        if (!empty(level, start)) return null;
        queue.add(start);
        seen.add(start.asLong());
        while (!queue.isEmpty()) {
            BlockPos at = queue.poll();
            if (!level.isLoaded(at) || at.getY() >= level.getHeight(Heightmap.Types.MOTION_BLOCKING, at.getX(), at.getZ()) || seen.size() > max) return null;
            for (Direction d : Direction.values()) {
                BlockPos n = at.relative(d);
                if (!seen.contains(n.asLong()) && empty(level, n)) {
                    seen.add(n.asLong());
                    queue.add(n);
                }
            }
        }
        return seen;
    }

    /** Вход в дом: дверь, калитка или люк (стоят вертикально, у них есть сторона). */
    static boolean entrance(BlockState s) {
        return s.getBlock() instanceof DoorBlock || s.getBlock() instanceof FenceGateBlock || s.getBlock() instanceof TrapDoorBlock;
    }

    /**
     * Пустая клетка: сквозь неё можно пройти. Двери, калитки и люки — стены, иначе объём утечёт через чёрный ход; приставная лестница и люк в
     * полу над ней — проходят (это второй этаж того же дома).
     */
    private static boolean empty(ServerLevel level, BlockPos at) {
        BlockState s = level.getBlockState(at);
        if (Routes.ladder(s) || Routes.floorHatch(level, at)) return true;
        if (level.getBlockState(at.below()).getBlock() instanceof FenceGateBlock) return false; // над калиткой — тоже вход: через неё не перелезть
        return !entrance(s) && s.getCollisionShape(level, at).isEmpty();
    }

    /** Одобренные дома без стен, которые уже осмотрели: снова — когда рядом что-то построят. */
    static final it.unimi.dsi.fastutil.ints.IntOpenHashSet LOOKED = new it.unimi.dsi.fastutil.ints.IntOpenHashSet();

    /**
     * Раз в пять секунд: дом, у которого ставили или ломали блоки, пересчитать от входа. Не закрыт теперь — объём прежний. Одобренному дому без
     * стен — поискать их: один дом за раз.
     */
    static void refresh(ServerLevel level) {
        HomeData data = homes(level.getServer());
        for (HomeData.Home h : data.homes()) {
            if (h.walls() != null || h.closed() || h.pos() == null || h.pos().dimension() != Level.OVERWORLD || !level.isLoaded(h.pos().pos()) || !LOOKED.add(h.id())) continue;
            attach(level, h);
            break;
        }
        boolean changed = false;
        for (HomeData.Home home : data.walled()) {
            Home h = home.walls();
            if (!h.dirty || !level.isLoaded(h.door)) continue;
            h.dirty = false;
            LongOpenHashSet now = fill(level, h.within());
            if (now != null && !now.equals(h.cells)) {
                h.cells = now;
                changed = true;
            }
        }
        if (changed) {
            data.touch();
            Population.routes.forget();
        }
    }

    /** Блок поставили или сломали: чей это дом — пересчитать; дорогам — забыть клетки. */
    static void changed(ServerLevel level, BlockPos at) {
        Danger.rebuilt(level, at);
        for (HomeData.Home home : homes(level.getServer()).all()) {
            Home h = home.walls();
            if (h == null) {
                if (home.pos() != null && home.pos().pos().closerThan(at, 48)) LOOKED.remove(home.id());
                continue;
            }
            if (h.dirty) continue;
            boolean near = h.door.closerThan(at, 2);
            for (Direction d : Direction.values()) near |= h.inside(at.relative(d));
            if (near || h.inside(at)) {
                h.dirty = true;
                Population.routes.forget();
            }
        }
    }

    private static void show(ServerPlayer p, LongOpenHashSet cells) {
        int i = 0;
        for (long c : cells) {
            if (i++ % 3 != 0) continue; // хватит каждой третьей
            BlockPos at = BlockPos.of(c);
            p.serverLevel().sendParticles(p, ParticleTypes.HAPPY_VILLAGER, true, at.getX() + 0.5, at.getY() + 0.5, at.getZ() + 0.5, 1, 0, 0, 0, 0);
        }
    }

    // ---------------------------------------------------------------- для жителей

    /** Клетка в чьём-то доме. */
    static boolean inside(ServerLevel level, BlockPos at) {
        return homes(level.getServer()).cells().contains(at.asLong());
    }

    /**
     * Блок стоит в чьём-то доме: сам в объёме (твёрдое в объём не входит), над ним объём или объём с двух сторон. Стена так не считается: у неё
     * объём с одной стороны.
     */
    static boolean covers(ServerLevel level, BlockPos at) {
        var cells = homes(level.getServer()).cells();
        if (cells.isEmpty()) return false;
        if (cells.contains(at.asLong()) || cells.contains(at.above().asLong())) return true;
        int n = 0;
        for (Direction d : Direction.Plane.HORIZONTAL) if (cells.contains(at.relative(d).asLong())) n++;
        return n >= 2;
    }

    /** Дом, в котором эта клетка или чья это дверь; null — ничей. */
    @Nullable
    static Home of(ServerLevel level, BlockPos at, boolean door) {
        for (HomeData.Home home : homes(level.getServer()).walled()) {
            Home h = home.walls();
            if (h.inside(at) || door && h.door(at)) return h;
        }
        return null;
    }
}
