package dev.rezus.vivacore.village.npc;

import com.simibubi.create.content.contraptions.actors.seat.SeatBlock;
import dev.rezus.vivacore.VivaConfig;
import dev.rezus.vivacore.orders.OrderBoardBlock;
import dev.rezus.vivacore.shop.Stall;
import dev.rezus.vivacore.village.Marks;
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
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.AbstractFurnaceBlock;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Места деревни: грядки, цветы, вода, книги, огонь, дорожки. Деревню осматриваем по чанку за тик и редко, находки — в памяти.
 * У отмеченного здания с типом место берём внутри его коробок ({@link #pick(ServerLevel, List, Deed.Place, RandomSource)}).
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
            start(level, center);
        }
    }

    private void start(ServerLevel level, BlockPos center) {
        kinds.clear(); // конфиг дорожек мог смениться
        banned.values().removeIf(t -> t < again);
        seen.clear();
        next.clear();
        at = 0;
        int r = (Village.extent(level.getServer(), ResidentConfig.get(ResidentConfig.RADIUS)) >> 4) + 1; // деревня растёт (Р6)
        todo = ChunkPos.rangeClosed(new ChunkPos(center), r).toList();
    }

    /** Осмотреть всё сразу — для тестов. */
    void scanAll(ServerLevel level, BlockPos center) {
        start(level, center);
        while (at < todo.size()) tick(level, center);
    }

    private void scan(ServerLevel level, BlockPos center, ChunkPos pos) {
        LevelChunk chunk = level.getChunkSource().getChunkNow(pos.x, pos.z);
        if (chunk == null) return;
        int r = Village.extent(level.getServer(), ResidentConfig.get(ResidentConfig.RADIUS));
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
                if (PlayerHomes.covers(level, m)) continue; // в чужом доме: без хозяина не заходят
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
        if (seat(s)) return Deed.Place.SEAT;
        if (s.is(BlockTags.CROPS)) return Deed.Place.CROPS;
        if (s.is(BlockTags.FLOWERS) && !s.is(BlockTags.LEAVES)) return Deed.Place.FLOWERS;
        if (s.is(Blocks.BOOKSHELF) || s.is(Blocks.CHISELED_BOOKSHELF) || s.is(Blocks.LECTERN)) return Deed.Place.BOOKS;
        if (s.getBlock() instanceof net.minecraft.world.level.block.AnvilBlock) return Deed.Place.ANVIL;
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
            if (banned(level, at)) continue;
            BlockPos stand = kind != Deed.Place.PATH ? stand(level, at, random) : floor(level, at.above()) ? at.above() : null;
            if (stand != null) return new Spot(stand, kind == Deed.Place.PATH ? null : at, at);
        }
        return null;
    }

    /**
     * Место в отмеченном здании: у блока нужного вида внутри, нет такого — любая клетка с полом, сначала под крышей, под открытым небом —
     * где ниже. null — внутри не встать.
     *
     * @param want какой блок искать; null — любое место
     */
    @Nullable
    Spot pick(ServerLevel level, List<BoundingBox> boxes, @Nullable Deed.Place want, RandomSource random) {
        List<BlockPos> list = want == null ? List.of() : found.getOrDefault(want, List.of()).stream().filter(p -> Marks.inside(boxes, p)).toList();
        for (int i = 0; i < 6 && !list.isEmpty(); i++) {
            BlockPos at = list.get(random.nextInt(list.size()));
            if (!level.isLoaded(at) || kind(level.getBlockState(at)) != want || banned(level, at)) continue;
            if (want == Deed.Place.SEAT && SeatBlock.isSeatOccupied(level, at)) continue;
            BlockPos stand = stand(level, at, random);
            if (stand != null && Marks.inside(boxes, stand)) return new Spot(stand, want == Deed.Place.SEAT ? table(level, at) : at, at);
        }
        BlockPos best = null;
        for (int i = 0; i < 200; i++) {
            BlockPos at = within(boxes, random);
            if (!level.isLoaded(at) || !floor(level, at) || banned(level, at)) continue;
            if (level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, at.getX(), at.getZ()) > at.getY() + 1) return new Spot(at, null, at);
            if (best == null || at.getY() < best.getY()) best = at;
        }
        return best == null ? null : new Spot(best, null, best);
    }

    /** Место, откуда видно красивое: скамейка в отметке — на неё, лицом вперёд; нет — рядом с отметкой или в ней, лицом к середине. */
    @Nullable
    Spot view(ServerLevel level, List<BoundingBox> boxes, RandomSource random) {
        for (BoundingBox b : boxes) {
            for (BlockPos c : BlockPos.betweenClosed(b.minX(), b.minY() - 1, b.minZ(), b.maxX(), b.maxY() + 1, b.maxZ())) {
                if (!level.isLoaded(c) || !bench(level, c) || banned(level, c)) continue;
                BlockPos seat = c.immutable();
                Direction front = front(level, seat);
                BlockPos stand = null;
                for (int dy : new int[]{0, -1, 1}) { // встать перед скамейкой, потом — сбоку
                    if (stand == null && floor(level, seat.relative(front).above(dy))) stand = seat.relative(front).above(dy);
                }
                if (stand == null) stand = stand(level, seat, random);
                if (stand != null) return new Spot(stand, seat.relative(front, 4), seat);
            }
        }
        List<BoundingBox> around = boxes.stream().map(b -> new BoundingBox(b.minX() - 3, b.minY() - 1, b.minZ() - 3, b.maxX() + 3, b.maxY(), b.maxZ() + 3)).toList();
        BlockPos middle = boxes.getFirst().getCenter();
        for (int i = 0; i < 200; i++) {
            BlockPos at = within(around, random);
            if (level.isLoaded(at) && floor(level, at) && !banned(level, at)) return new Spot(at, middle, at);
        }
        return null;
    }

    private static BlockPos within(List<BoundingBox> boxes, RandomSource random) {
        BoundingBox b = boxes.get(random.nextInt(boxes.size()));
        return new BlockPos(Mth.nextInt(random, b.minX(), b.maxX()), Mth.nextInt(random, b.minY(), b.maxY()), Mth.nextInt(random, b.minZ(), b.maxZ()));
    }

    private boolean banned(ServerLevel level, BlockPos at) {
        return banned.getOrDefault(at, 0L) > level.getGameTime();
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
        return stand(level, at, random, null);
    }

    /** То же; клетки дома allowed (жилец у своей кровати, Р7) годятся, остальные дома игроков — нет. */
    @Nullable
    static BlockPos stand(ServerLevel level, BlockPos at, RandomSource random, @Nullable it.unimi.dsi.fastutil.longs.LongOpenHashSet allowed) {
        List<BlockPos> can = new ArrayList<>();
        // сперва на том же полу, что и вещь, потом ниже; выше (на мебели, на соседнем ящике) — только если иначе никак
        for (int d = 1; d <= 2 && can.isEmpty(); d++) for (int dy : new int[]{0, -1, 1}) {
            if (!can.isEmpty()) break;
            for (int dx = -d; dx <= d; dx++) for (int dz = -d; dz <= d; dz++) {
                if (Math.max(Math.abs(dx), Math.abs(dz)) != d) continue;
                BlockPos p = at.offset(dx, dy, dz);
                if (level.isLoaded(p) && floor(level, p) && (allowed != null && allowed.contains(p.asLong()) || !PlayerHomes.inside(level, p))) can.add(p);
            }
        }
        return can.isEmpty() ? null : can.get(random.nextInt(can.size()));
    }

    static boolean floor(ServerLevel level, BlockPos p) {
        return free(level, p) && solid(level, p.below());
    }

    /** На этом блоке можно стоять. Выше целого блока (забор, калитка), узкое (фонарь, цепь) и на ножках (стол, кровать) — нет. */
    static boolean solid(ServerLevel level, BlockPos at) {
        BlockState below = level.getBlockState(at);
        VoxelShape shape = below.getCollisionShape(level, at);
        return !shape.isEmpty() && shape.max(Direction.Axis.Y) >= 0.5 && shape.max(Direction.Axis.Y) <= 1 && below.getFluidState().isEmpty()
                && (Block.isFaceFull(shape.getFaceShape(Direction.DOWN), Direction.DOWN) || stepTop(below, shape)) && !below.hasBlockEntity() && !seat(below) // не на сундуке, бочке, прилавке, сиденье
                && !below.is(BlockTags.CAMPFIRES) && !below.is(BlockTags.FENCES) && !below.is(BlockTags.WALLS) && !below.is(BlockTags.BEDS)
                && !below.is(Blocks.FARMLAND) && !below.is(Blocks.MAGMA_BLOCK) && !below.is(Blocks.CACTUS) && !furniture(below);
    }

    /** Верхняя плита и перевёрнутые ступеньки (Р7: лестницы из плит): снизу пусто, а сверху ровный пол. */
    private static boolean stepTop(BlockState s, VoxelShape shape) {
        return (s.getBlock() instanceof net.minecraft.world.level.block.SlabBlock || s.getBlock() instanceof net.minecraft.world.level.block.StairBlock)
                && Block.isFaceFull(shape.getFaceShape(Direction.UP), Direction.UP);
    }

    /** Стол или письменный стол из модов мебели бывают целым блоком: на них всё равно не встают. */
    private static boolean furniture(BlockState s) {
        String id = s.getBlock().builtInRegistryHolder().key().location().getPath();
        return id.endsWith("table") || id.endsWith("desk") || id.contains("_table_") || id.contains("_desk_");
    }

    /**
     * У прилавка лавки есть лицо ({@code HORIZONTAL_FACING} — к покупателю): покупатель встаёт перед ним, торговец — за ним, глядя на прилавок.
     * Клетки — прямо напротив, потом наискосок; покупателю — ещё ряд дальше. Занятые ({@code taken}) пропускаются; всё занято — покупатель всё
     * равно встаёт перед прилавком, рядом с другим, а не за ним. Не прилавок или встать негде — место как было.
     */
    static Spot atStall(ServerLevel level, @Nullable Spot s, boolean behind, java.util.function.Predicate<BlockPos> taken) {
        if (s == null || s.block() == null) return s;
        BlockState st = level.getBlockState(s.block());
        if (!st.is(Stall.BLOCK.get()) || !st.hasProperty(BlockStateProperties.HORIZONTAL_FACING)) return s;
        Direction face = st.getValue(BlockStateProperties.HORIZONTAL_FACING), side = behind ? face.getOpposite() : face;
        BlockPos crowded = null;
        for (int row = 1; row <= (behind ? 1 : 2); row++) {
            BlockPos front = s.block().relative(side, row);
            for (BlockPos c : new BlockPos[]{front, front.relative(face.getClockWise()), front.relative(face.getCounterClockWise())}) {
                for (int dy : new int[]{0, -1, 1}) {
                    BlockPos p = c.above(dy);
                    if (!level.isLoaded(p) || !floor(level, p) || PlayerHomes.inside(level, p)) continue;
                    if (!taken.test(p)) return new Spot(p, s.block(), s.block());
                    if (crowded == null) crowded = p;
                }
            }
        }
        return crowded != null && !behind ? new Spot(crowded, s.block(), s.block()) : s;
    }

    /** Сиденье Create: на него садятся ({@link SeatBlock#sitDown}). */
    static boolean seat(BlockState s) {
        return s.getBlock() instanceof SeatBlock;
    }

    /**
     * Скамейка: здесь можно сидеть. Внизу — верхняя половинка (люк, плита, ступенька сверху: верх на уровне блока), здесь пусто или
     * только откинутый люк-спинка, выше пусто.
     */
    static boolean bench(ServerLevel level, BlockPos c) {
        BlockState under = level.getBlockState(c.below()), here = level.getBlockState(c);
        boolean seat = under.getBlock() instanceof TrapDoorBlock && under.getValue(TrapDoorBlock.HALF) == Half.TOP && !under.getValue(TrapDoorBlock.OPEN)
                || under.getBlock() instanceof SlabBlock && under.getValue(SlabBlock.TYPE) == SlabType.TOP
                || under.getBlock() instanceof StairBlock && under.getValue(StairBlock.HALF) == Half.TOP;
        boolean back = here.getCollisionShape(level, c).isEmpty() || here.getBlock() instanceof TrapDoorBlock && here.getValue(TrapDoorBlock.OPEN);
        return seat && back && level.getBlockState(c.above()).getCollisionShape(level, c.above()).isEmpty();
    }

    /** Куда смотрит сидящий на скамейке: от спинки, иначе — туда, где у скамейки свободно. */
    static Direction front(ServerLevel level, BlockPos c) {
        BlockState here = level.getBlockState(c);
        if (here.getBlock() instanceof TrapDoorBlock) return here.getValue(TrapDoorBlock.FACING);
        for (Direction d : Direction.Plane.HORIZONTAL) if (floor(level, c.relative(d)) || floor(level, c.relative(d).below())) return d;
        return Direction.NORTH;
    }

    /** Стол у сиденья (на что смотреть): соседний блок с твёрдым верхом, не сиденье и не стена; нет — само сиденье. */
    private static BlockPos table(ServerLevel level, BlockPos seat) {
        for (Direction d : Direction.Plane.HORIZONTAL) {
            BlockPos p = seat.relative(d);
            BlockState s = level.getBlockState(p);
            if (!s.isAir() && !seat(s) && !s.isCollisionShapeFullBlock(level, p) && !s.getCollisionShape(level, p).isEmpty()) return p;
        }
        return seat;
    }

    static boolean free(ServerLevel level, BlockPos p) {
        VoxelShape rug = level.getBlockState(p).getCollisionShape(level, p);
        boolean low = rug.isEmpty() || rug.max(Direction.Axis.Y) <= 0.1; // ковёр — тоже пол
        return low && harmless(level.getBlockState(p)) && level.getBlockState(p.above()).getCollisionShape(level, p.above()).isEmpty()
                && harmless(level.getBlockState(p.above()));
    }

    private static boolean harmless(BlockState s) {
        return s.getFluidState().isEmpty() && !s.is(BlockTags.FIRE) && !s.is(BlockTags.CROPS);
    }
}
