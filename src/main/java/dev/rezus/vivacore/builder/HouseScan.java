package dev.rezus.vivacore.builder;

import dev.rezus.vivacore.VivaConfig;
import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.Set;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * Подсказка строителю: кровати, тёмные места, закрыт ли дом. Только подсказка — решает Батыр. Комнаты обходятся по
 * воздуху, двери, калитки и люки ведут в следующую комнату. Комната, откуда видно небо, — улица или крыльцо и не
 * считается; если такая первая — дом не закрыт.
 */
public final class HouseScan {
    private HouseScan() {}

    /** @param cells сколько клеток воздуха внутри */
    public record Result(int beds, int dark, int rooms, int cells, boolean closed) {}

    public static Result scan(ServerLevel level, BlockPos start) {
        Set<BlockPos> beds = new HashSet<>(), seen = new HashSet<>();
        ArrayDeque<BlockPos> doors = new ArrayDeque<>();
        int dark = 0, rooms = 0, cells = 0, limit = VivaConfig.builderScanCells();
        doors.add(start.immutable());
        boolean first = true, closed = true;
        while (!doors.isEmpty() && cells < limit) {
            BlockPos from = doors.poll();
            if (seen.contains(from) || !open(level, from)) {
                if (first) closed = false;
                first = false;
                continue;
            }
            Room r = room(level, from, seen, limit - cells);
            if (r.outside && !first) continue;
            if (r.outside) closed = false;
            first = false;
            rooms++;
            cells += r.cells;
            dark += r.dark;
            beds.addAll(r.beds);
            if (!r.outside) doors.addAll(r.next);
        }
        return new Result(beds.size(), dark, rooms, cells, closed);
    }

    private static final class Room {
        final Set<BlockPos> beds = new HashSet<>(), next = new HashSet<>();
        int cells, dark;
        boolean outside;
    }

    private static Room room(ServerLevel level, BlockPos from, Set<BlockPos> seen, int limit) {
        Room r = new Room();
        ArrayDeque<BlockPos> queue = new ArrayDeque<>();
        queue.add(from);
        seen.add(from);
        while (!queue.isEmpty()) {
            BlockPos p = queue.poll();
            // карта высот, а не свет: под стеклянной крышей неба «не видно»
            if (++r.cells > limit || p.getY() >= level.getHeight(Heightmap.Types.MOTION_BLOCKING, p.getX(), p.getZ())) {
                r.outside = true;
                return r;
            }
            if (level.getBrightness(LightLayer.BLOCK, p) == 0 && level.getBlockState(p.below()).isFaceSturdy(level, p.below(), Direction.UP)) r.dark++;
            for (Direction d : Direction.values()) {
                BlockPos n = p.relative(d);
                if (seen.contains(n)) continue;
                if (!level.isLoaded(n)) {
                    r.outside = true;
                    return r;
                }
                BlockState s = level.getBlockState(n);
                if (s.getBlock() instanceof BedBlock) {
                    r.beds.add(s.getValue(BedBlock.PART) == BedPart.HEAD ? n : n.relative(BedBlock.getConnectedDirection(s)));
                } else if (passage(s)) {
                    r.next.add(n.relative(d));
                } else if (open(level, n)) {
                    seen.add(n);
                    queue.add(n);
                }
            }
        }
        return r;
    }

    private static boolean passage(BlockState s) {
        return s.getBlock() instanceof DoorBlock || s.getBlock() instanceof FenceGateBlock || s.getBlock() instanceof TrapDoorBlock;
    }

    /** Клетка, в которой можно быть: воздух, трава, ковёр. */
    private static boolean open(ServerLevel level, BlockPos p) {
        BlockState s = level.getBlockState(p);
        if (passage(s)) return false;
        var shape = s.getCollisionShape(level, p);
        return shape.isEmpty() || shape.max(Direction.Axis.Y) <= 0.2;
    }

    /** Ближайшая кровать не дальше r блоков; null — нет. */
    @Nullable
    static BlockPos bed(ServerLevel level, BlockPos center, int r) {
        BlockPos best = null;
        for (BlockPos p : BlockPos.betweenClosed(center.offset(-r, -r / 2, -r), center.offset(r, r / 2, r))) {
            if (!level.isLoaded(p) || best != null && best.distSqr(center) <= p.distSqr(center)) continue;
            BlockState s = level.getBlockState(p);
            if (s.getBlock() instanceof BedBlock && s.getValue(BedBlock.PART) == BedPart.HEAD) best = p.immutable();
        }
        return best;
    }

    /** Осмотр дома, у которого стоит строитель: сперва комната, где он сам, на улице — комната с кроватью. */
    static Result near(ServerLevel level, BlockPos feet, @Nullable BlockPos bed) {
        Result here = scan(level, feet);
        if (here.closed() || bed == null) return here;
        for (Direction d : Direction.values()) {
            BlockPos side = bed.relative(d);
            if (level.isLoaded(side) && open(level, side)) return scan(level, side);
        }
        return here;
    }
}
