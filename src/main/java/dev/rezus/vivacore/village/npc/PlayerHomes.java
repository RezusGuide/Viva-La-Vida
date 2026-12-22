package dev.rezus.vivacore.village.npc;

import dev.rezus.vivacore.village.Marks;
import dev.rezus.vivacore.village.Reputation;
import dev.rezus.vivacore.village.Village;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import java.util.ArrayDeque;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * Дом игрока (Д1, часть 3.3): игрок отмечает его сам, смотря на вход — дверь, калитку или люк вместо двери. Объём — пустые клетки от входа
 * внутрь (лестницы и люки в полу над ними — тоже объём), двери, калитки и прочие люки — стены. Жители туда сами не ходят; в гости приходят
 * и стучат ({@link Life}); жилец (Р7) живёт в своём.
 */
final class PlayerHomes {
    private PlayerHomes() {}

    /** Дом: чей, дверь (нижняя половина), где стоять снаружи, клетки внутри, в какой игровой день был последний визит. */
    static final class Home {
        final UUID owner;
        final BlockPos door, outside;
        LongOpenHashSet cells;
        long visitDay = Long.MIN_VALUE / 2;
        /** Рядом ставили или ломали блоки: объём пересчитать. */
        boolean dirty;

        Home(UUID owner, BlockPos door, BlockPos outside, LongOpenHashSet cells) {
            this.owner = owner;
            this.door = door.immutable();
            this.outside = outside.immutable();
            this.cells = cells;
        }

        boolean inside(BlockPos at) {
            return cells.contains(at.asLong());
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
        ResidentData data = ResidentData.get(level.getServer());
        for (Home h : data.homes.values()) if (!h.owner.equals(p.getUUID()) && (h.inside(door) || h.door(door))) return new Result("taken", 0);

        Direction f = level.getBlockState(door).getValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING);
        LongOpenHashSet a = fill(level, door.relative(f)), b = fill(level, door.relative(f.getOpposite()));
        LongOpenHashSet cells = a != null && b != null ? (a.contains(p.blockPosition().asLong()) ? b : a) : a != null ? a : b; // обе закрыты — дом по ту сторону, где игрока нет
        if (cells == null) return new Result("open", 0);
        BlockPos outside = cells == a ? door.relative(f.getOpposite()) : door.relative(f);
        for (Home h : data.homes.values()) if (!h.owner.equals(p.getUUID()) && cells.stream().anyMatch(c -> h.cells.contains((long) c))) return new Result("taken", 0);
        for (long c : cells) if (Marks.village(level.getServer(), BlockPos.of(c))) return new Result("village", 0);
        data.homes.put(p.getUUID(), new Home(p.getUUID(), door, outside, cells));
        data.homesChanged();
        show(p, cells);
        return new Result("marked", cells.size());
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
        if (s.getBlock() instanceof LadderBlock || Routes.floorHatch(level, at)) return true;
        if (level.getBlockState(at.below()).getBlock() instanceof FenceGateBlock) return false; // над калиткой — тоже вход: через неё не перелезть
        return !entrance(s) && s.getCollisionShape(level, at).isEmpty();
    }

    /** Раз в пять секунд: дом, у которого ставили или ломали блоки, пересчитать от входа. Не закрыт теперь — объём прежний. */
    static void refresh(ServerLevel level) {
        ResidentData data = ResidentData.get(level.getServer());
        boolean changed = false;
        for (Home h : data.homes.values()) {
            if (!h.dirty || !level.isLoaded(h.door)) continue;
            h.dirty = false;
            LongOpenHashSet now = fill(level, h.within());
            if (now != null && !now.equals(h.cells)) {
                h.cells = now;
                changed = true;
            }
        }
        if (changed) {
            data.homesChanged();
            Population.routes.forget();
        }
    }

    /** Блок поставили или сломали: чей это дом — пересчитать; дорогам — забыть клетки. */
    static void changed(ServerLevel level, BlockPos at) {
        Danger.rebuilt(level, at);
        ResidentData data = ResidentData.get(level.getServer());
        for (Home h : data.homes.values()) {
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
        return ResidentData.get(level.getServer()).homeCells().contains(at.asLong());
    }

    /**
     * Блок стоит в чьём-то доме: сам в объёме (твёрдое в объём не входит), над ним объём или объём с двух сторон. Стена так не считается: у неё
     * объём с одной стороны.
     */
    static boolean covers(ServerLevel level, BlockPos at) {
        var cells = ResidentData.get(level.getServer()).homeCells();
        if (cells.isEmpty()) return false;
        if (cells.contains(at.asLong()) || cells.contains(at.above().asLong())) return true;
        int n = 0;
        for (Direction d : Direction.Plane.HORIZONTAL) if (cells.contains(at.relative(d).asLong())) n++;
        return n >= 2;
    }

    /** Дом, в котором эта клетка или чья это дверь; null — ничей. */
    @Nullable
    static Home of(ServerLevel level, BlockPos at, boolean door) {
        for (Home h : ResidentData.get(level.getServer()).homes.values()) if (h.inside(at) || door && h.door(at)) return h;
        return null;
    }
}
