package dev.rezus.vivacore.village.npc;

import dev.rezus.vivacore.VivaConfig;
import dev.rezus.vivacore.orders.OrderBoardBlock;
import dev.rezus.vivacore.shop.Stall;
import dev.rezus.vivacore.village.Village;
import it.unimi.dsi.fastutil.objects.Reference2ObjectOpenHashMap;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.AbstractFurnaceBlock;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Места деревни: грядки, цветы, вода, книги, огонь, дорожки. Деревню осматриваем по чанку за тик и редко, находки — в памяти.
 * Постройки, отмеченные игроками, добавит часть 3.2.
 */
final class Spots {
    private static final int KEEP = 64, UP = 40, DOWN = 16, DEEP = 9;
    private Map<Deed.Place, List<BlockPos>> found = new EnumMap<>(Deed.Place.class);
    private Map<Deed.Place, List<BlockPos>> next = new EnumMap<>(Deed.Place.class);
    private final Map<Deed.Place, Integer> seen = new EnumMap<>(Deed.Place.class);
    private final Map<BlockState, Optional<Deed.Place>> kinds = new Reference2ObjectOpenHashMap<>();
    private final Map<BlockPos, Long> banned = new HashMap<>();
    private final RandomSource random = RandomSource.create();
    private List<ChunkPos> todo = List.of();
    private int at;
    private long again;

    /** Один шаг осмотра: не больше чанка за тик. */
    void tick(ServerLevel level, BlockPos center) {
        long now = level.getGameTime();
        if (at < todo.size()) {
            scan(level, center, todo.get(at++));
            if (at == todo.size()) {
                found = next;
                next = new EnumMap<>(Deed.Place.class);
                again = now + ResidentConfig.get(ResidentConfig.SCAN_MINUTES) * 1200L;
            }
        } else if (now >= again) {
            start(center);
        }
    }

    private void start(BlockPos center) {
        kinds.clear(); // конфиг дорожек мог смениться
        banned.values().removeIf(t -> t < again);
        seen.clear();
        next.clear();
        at = 0;
        int r = (ResidentConfig.get(ResidentConfig.RADIUS) >> 4) + 1;
        todo = ChunkPos.rangeClosed(new ChunkPos(center), r).toList();
    }

    /** Осмотреть всё сразу — для тестов. */
    void scanAll(ServerLevel level, BlockPos center) {
        start(center);
        while (at < todo.size()) tick(level, center);
    }

    private void scan(ServerLevel level, BlockPos center, ChunkPos pos) {
        LevelChunk chunk = level.getChunkSource().getChunkNow(pos.x, pos.z);
        if (chunk == null) return;
        int r = ResidentConfig.get(ResidentConfig.RADIUS);
        int from = Math.max(level.getMinSection(), (center.getY() - DOWN) >> 4), to = Math.min(level.getMaxSection() - 1, (center.getY() + UP) >> 4);
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
        for (int s = from; s <= to; s++) {
            LevelChunkSection sec = chunk.getSection(level.getSectionIndexFromSectionY(s));
            if (sec.hasOnlyAir() || !sec.maybeHas(b -> kind(b) != null)) continue;
            for (int y = 0; y < 16; y++) for (int z = 0; z < 16; z++) for (int x = 0; x < 16; x++) {
                Deed.Place kind = kind(sec.getBlockState(x, y, z));
                if (kind == null) continue;
                m.set(pos.getMinBlockX() + x, (s << 4) + y, pos.getMinBlockZ() + z);
                if (Math.abs(m.getX() - center.getX()) > r || Math.abs(m.getZ() - center.getZ()) > r || !inside(level, m)) continue;
                if (kind == Deed.Place.WATER && !shore(level, m) || kind == Deed.Place.PATH && !free(level, m.above())) continue;
                if (level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, m.getX(), m.getZ()) - m.getY() > DEEP) continue; // подвал или пещера
                keep(kind, m.immutable());
            }
        }
    }

    /** Каждая находка — с равным шансом, но в памяти не больше KEEP каждого вида. */
    private void keep(Deed.Place kind, BlockPos at) {
        List<BlockPos> list = next.computeIfAbsent(kind, k -> new ArrayList<>());
        int n = seen.merge(kind, 1, Integer::sum);
        if (list.size() < KEEP) {
            list.add(at);
        } else {
            int i = random.nextInt(n);
            if (i < KEEP) list.set(i, at);
        }
    }

    static boolean inside(ServerLevel level, BlockPos at) {
        return Village.near(level.getServer(), GlobalPos.of(level.dimension(), at.immutable()), 0);
    }

    @Nullable
    private Deed.Place kind(BlockState s) {
        return kinds.computeIfAbsent(s, k -> Optional.ofNullable(of(k))).orElse(null);
    }

    @Nullable
    private static Deed.Place of(BlockState s) {
        if (s.isAir()) return null;
        if (s.getBlock() instanceof OrderBoardBlock) return Deed.Place.BOARD;
        if (s.is(Stall.BLOCK.get())) return Deed.Place.SHOP;
        if (s.is(BlockTags.CROPS)) return Deed.Place.CROPS;
        if (s.is(BlockTags.FLOWERS) && !s.is(BlockTags.LEAVES)) return Deed.Place.FLOWERS;
        if (s.is(Blocks.BOOKSHELF) || s.is(Blocks.CHISELED_BOOKSHELF) || s.is(Blocks.LECTERN)) return Deed.Place.BOOKS;
        if (s.is(BlockTags.CAMPFIRES) || s.getBlock() instanceof AbstractFurnaceBlock) return Deed.Place.FIRE;
        if (s.getBlock() instanceof ChestBlock || s.getBlock() instanceof BarrelBlock) return Deed.Place.STORAGE;
        if (s.is(Blocks.WATER)) return s.getFluidState().isSource() ? Deed.Place.WATER : null;
        return VivaConfig.REPUTATION_PATH_BLOCKS.get().contains(BuiltInRegistries.BLOCK.getKey(s.getBlock()).toString()) ? Deed.Place.PATH : null;
    }

    private static boolean shore(ServerLevel level, BlockPos at) {
        if (!level.getBlockState(at.above()).isAir()) return false;
        for (Direction d : Direction.Plane.HORIZONTAL) {
            BlockPos n = at.relative(d);
            if (level.isLoaded(n) && floor(level, n.above())) return true;
        }
        return false;
    }

    // ---------------------------------------------------------------- выбор

    int count(Deed.Place kind) {
        return found.getOrDefault(kind, List.of()).size();
    }

    /** Случайное место вида; null — такого в деревне нет или туда не встать. */
    @Nullable
    Spot pick(ServerLevel level, Deed.Place kind, RandomSource random) {
        List<BlockPos> list = found.getOrDefault(kind, List.of());
        for (int i = 0; i < 6 && !list.isEmpty(); i++) {
            BlockPos at = list.get(random.nextInt(list.size()));
            if (!level.isLoaded(at) || kind(level.getBlockState(at)) != kind) continue; // блока уже нет
            if (banned.getOrDefault(at, 0L) > level.getGameTime()) continue;
            BlockPos stand = kind != Deed.Place.PATH ? stand(level, at, random) : floor(level, at.above()) ? at.above() : null;
            if (stand != null) return new Spot(stand, kind == Deed.Place.PATH ? null : at, at);
        }
        return null;
    }

    /** Туда не дойти (труба на крыше, дорожка под землёй) — игровые сутки не предлагаем. */
    void ban(BlockPos block, long now) {
        banned.put(block, now + 24000);
    }

    /**
     * Где стоять и куда смотреть.
     *
     * @param block найденный блок; null — место не из осмотра (дом, площадь)
     */
    record Spot(BlockPos stand, @Nullable BlockPos look, @Nullable BlockPos block) {
        Spot(BlockPos stand, @Nullable BlockPos look) {
            this(stand, look, null);
        }
    }

    /** Свободное место рядом с блоком: две клетки воздуха над твёрдым полом. */
    @Nullable
    static BlockPos stand(ServerLevel level, BlockPos at, RandomSource random) {
        List<BlockPos> can = new ArrayList<>();
        for (int d = 1; d <= 2 && can.isEmpty(); d++) {
            for (int dx = -d; dx <= d; dx++) for (int dz = -d; dz <= d; dz++) for (int dy = -1; dy <= 1; dy++) {
                if (Math.max(Math.abs(dx), Math.abs(dz)) != d) continue;
                BlockPos p = at.offset(dx, dy, dz);
                if (level.isLoaded(p) && floor(level, p)) can.add(p);
            }
        }
        return can.isEmpty() ? null : can.get(random.nextInt(can.size()));
    }

    static boolean floor(ServerLevel level, BlockPos p) {
        BlockState below = level.getBlockState(p.below());
        VoxelShape shape = below.getCollisionShape(level, p.below());
        return free(level, p) && !shape.isEmpty() && shape.max(Direction.Axis.Y) >= 0.5 && below.getFluidState().isEmpty()
                && !below.is(BlockTags.CAMPFIRES) && !below.is(BlockTags.FENCES) && !below.is(BlockTags.WALLS) && !below.is(BlockTags.BEDS)
                && !below.is(Blocks.FARMLAND) && !below.is(Blocks.MAGMA_BLOCK) && !below.is(Blocks.CACTUS);
    }

    private static boolean free(ServerLevel level, BlockPos p) {
        VoxelShape rug = level.getBlockState(p).getCollisionShape(level, p);
        boolean low = rug.isEmpty() || rug.max(Direction.Axis.Y) <= 0.1; // ковёр — тоже пол
        return low && harmless(level.getBlockState(p)) && level.getBlockState(p.above()).getCollisionShape(level, p.above()).isEmpty()
                && harmless(level.getBlockState(p.above()));
    }

    private static boolean harmless(BlockState s) {
        return s.getFluidState().isEmpty() && !s.is(BlockTags.FIRE) && !s.is(BlockTags.CROPS);
    }
}
