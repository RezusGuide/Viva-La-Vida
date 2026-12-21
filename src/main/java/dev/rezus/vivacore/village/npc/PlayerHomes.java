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
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * Дом игрока (Д1, часть 3.3): игрок отмечает его сам, смотря на дверь. Объём — пустые клетки от двери внутрь, двери — стены.
 * Жители туда сами не ходят и дверь не открывают; в гости приходят и стучат ({@link Life}).
 */
final class PlayerHomes {
    private PlayerHomes() {}

    /** Дом: чей, дверь (нижняя половина), где стоять снаружи, клетки внутри, в какой игровой день был последний визит. */
    static final class Home {
        final UUID owner;
        final BlockPos door, outside;
        final LongOpenHashSet cells;
        long visitDay = Long.MIN_VALUE / 2;

        Home(UUID owner, BlockPos door, BlockPos outside, LongOpenHashSet cells) {
            this.owner = owner;
            this.door = door.immutable();
            this.outside = outside.immutable();
            this.cells = cells;
        }

        boolean inside(BlockPos at) {
            return cells.contains(at.asLong());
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
        if (!(s.getBlock() instanceof DoorBlock)) return new Result("look", 0);
        BlockPos door = s.getValue(DoorBlock.HALF) == DoubleBlockHalf.UPPER ? looked.below() : looked.immutable();
        int need = ResidentConfig.get(ResidentConfig.HOME_REPUTATION);
        if (Reputation.get(p) < need) return new Result("reputation", need);
        int far = ResidentConfig.get(ResidentConfig.HOME_DISTANCE);
        if (Village.point(level.getServer()) == null || !Village.near(level.getServer(), GlobalPos.of(level.dimension(), door), far)) return new Result("far", far);
        if (Marks.village(level.getServer(), door)) return new Result("village", 0);
        ResidentData data = ResidentData.get(level.getServer());
        for (Home h : data.homes.values()) if (!h.owner.equals(p.getUUID()) && (h.inside(door) || h.door(door))) return new Result("taken", 0);

        Direction f = level.getBlockState(door).getValue(DoorBlock.FACING);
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

    /** Пустая клетка: сквозь неё можно пройти. Двери — стены, иначе объём утечёт через чёрный ход. */
    private static boolean empty(ServerLevel level, BlockPos at) {
        BlockState s = level.getBlockState(at);
        return !(s.getBlock() instanceof DoorBlock) && s.getCollisionShape(level, at).isEmpty();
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
