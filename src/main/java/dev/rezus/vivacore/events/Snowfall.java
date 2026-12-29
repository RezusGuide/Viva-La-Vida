package dev.rezus.vivacore.events;

import com.mojang.serialization.Codec;
import dev.rezus.vivacore.VivaConfig;
import dev.rezus.vivacore.VivaCore;
import dev.rezus.vivacore.compat.SableCompat;
import dev.rezus.vivacore.compat.SnowRealMagicCompat;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import java.util.List;
import java.util.function.Supplier;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/**
 * Снег ивентов («Вечный снег», «Новый снег») — свой, без Snow Real Magic (29.12: игроки уже построили дома, мир менять нельзя). SRM подменял
 * чужие плиты, ступени, заборы и цветы заснеженными блоками, а таял снег случайно и лишь там, где стоят игроки.
 * <ul>
 *   <li>слой ложится только в пустую клетку под открытым небом, на обычный полный блок: не на сундуки и механизмы, не на люки и поршни,
 *   не на корабли Sable; ни один чужой блок не заменяется, соседи (наблюдатели, редстоун) обновлений не получают;</li>
 *   <li>каждая клетка записана в своём чанке ({@link Cells}); кончился снег — убирается ровно записанное, когда бы чанк ни загрузили;</li>
 *   <li>снег, который положил игрок, и лёд не трогаются.</li>
 * </ul>
 * Зовётся вместо обычных осадков из {@link dev.rezus.vivacore.mixin.ServerLevelSnowMixin}: на чанк — раз в ~16 тиков. SnowfallGameTests.
 */
public final class Snowfall {
    private Snowfall() {}

    /** Снег идёт (сервер): ставит {@link WeatherEvent}. */
    static volatile boolean on;
    @Nullable
    private static volatile Thread serverThread, renderThread;

    /** Только клиентам и без обновления соседей: наблюдатель у стены игрока не должен сработать от снега. */
    static final int FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
    /** Столько слоёв тает в чанке за один раз; через игровой день после снега остаток уходит сразу. */
    private static final int MELT = 6;
    /** Сколько игровых дней ищем снег старой версии (30 дней работы сервера). */
    static final long OLD_SNOW = 2160L * EventText.DAY;

    private static final DeferredRegister<AttachmentType<?>> TYPES = DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, VivaCore.MOD_ID);
    /** Клетки нашего снега в чанке. */
    static final Supplier<AttachmentType<Cells>> CELLS = TYPES.register("event_snow", () -> AttachmentType.builder(() -> new Cells())
            .serialize(Codec.INT_STREAM.xmap(s -> new Cells(new IntOpenHashSet(s.toArray())), c -> java.util.Arrays.stream(c.set.toIntArray())), c -> !c.set.isEmpty())
            .build());
    /** В чанке уже убран снег старой версии. */
    static final Supplier<AttachmentType<Boolean>> SWEPT = TYPES.register("old_snow_swept", () -> AttachmentType.builder(() -> false).serialize(Codec.BOOL).build());

    static final class Cells {
        final IntOpenHashSet set;

        Cells() {
            this(new IntOpenHashSet());
        }

        Cells(IntOpenHashSet set) {
            this.set = set;
        }
    }

    public static void register(IEventBus modBus, IEventBus bus) {
        TYPES.register(modBus);
        bus.addListener((ServerStartedEvent e) -> WeatherEvent.hush(e.getServer()));
        // игрок положил снег сам — клетка его, не убираем
        bus.addListener((BlockEvent.EntityPlaceEvent e) -> {
            if (e.getLevel() instanceof ServerLevel level && e.getPlacedBlock().is(Blocks.SNOW)) forget(level, e.getPos());
        });
        // снег старой версии, который ещё падал с деревьев, когда сервер остановили: иначе он ляжет уже после уборки чанка
        bus.addListener((EntityJoinLevelEvent e) -> {
            if (e.loadedFromDisk() && e.getEntity() instanceof FallingBlockEntity f && e.getLevel() instanceof ServerLevel level && level.dimension() == Level.OVERWORLD
                    && (f.getBlockState().is(Blocks.SNOW) || BuiltInRegistries.BLOCK.getKey(f.getBlockState().getBlock()).getNamespace().equals("snowrealmagic"))
                    && EventData.get(level.getServer()).oldSnow >= 0) e.setCanceled(true);
        });
    }

    // ---------------------------------------------------------------- кто спрашивает «холодно ли»

    static void serverThread(Thread t) {
        serverThread = t;
    }

    public static void renderThread() {
        renderThread = Thread.currentThread();
    }

    /**
     * «Холодно везде» — только для осадков в игре: поток сервера и отрисовка. Генератору мира отвечаем правду, иначе вся земля, открытая
     * за время снега, рождалась бы заснеженной навсегда.
     */
    public static boolean asks() {
        Thread t = Thread.currentThread();
        return t == serverThread || t == renderThread;
    }

    // ---------------------------------------------------------------- снегопад

    /** Осадки в колонке pos. true — обычные (ваниль, SRM) пропустить. */
    public static boolean precipitation(ServerLevel level, BlockPos pos) {
        boolean over = level.dimension() == Level.OVERWORLD;
        if (on && !over) return true; // «холодно» там тоже, но снег ивента — только в верхнем мире
        if (!over) return false;
        LevelChunk chunk = level.getChunkAt(pos);
        EventData data = EventData.get(level.getServer());
        if (data.oldSnow >= 0) sweepOld(level, chunk, data);
        if (on) {
            if (level.isRaining() && !SableCompat.inPlot(level, chunk.getPos())) lay(level, chunk, pos);
            return true;
        }
        Cells c = chunk.getExistingData(CELLS).orElse(null);
        if (c == null) return false;
        melt(level, chunk, c, level.getGameTime() - data.snowEnd > EventText.DAY ? Integer.MAX_VALUE : MELT);
        return true; // пока тает наш — новый не ложится
    }

    static void lay(ServerLevel level, LevelChunk chunk, BlockPos column) {
        BlockPos p = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING, column);
        if (!level.getBiome(p).value().hasPrecipitation() || level.isOutsideBuildHeight(p) || level.getBrightness(LightLayer.BLOCK, p) > 9) return;
        BlockState s = level.getBlockState(p);
        if (s.isAir()) {
            BlockPos below = p.below();
            BlockState ground = level.getBlockState(below), snow = Blocks.SNOW.defaultBlockState();
            if (!holds(ground) || !snow.canSurvive(level, p)) return;
            if (!level.setBlock(p, snow, FLAGS)) return;
            if (ground.hasProperty(BlockStateProperties.SNOWY)) level.setBlock(below, ground.setValue(BlockStateProperties.SNOWY, true), FLAGS);
            chunk.getData(CELLS).set.add(pack(p));
            chunk.setUnsaved(true);
        } else if (s.is(Blocks.SNOW) && ours(level, p)) {
            int layers = s.getValue(SnowLayerBlock.LAYERS);
            if (layers < max(level, p) && level.random.nextInt(layers * 2) == 0) level.setBlock(p, s.setValue(SnowLayerBlock.LAYERS, layers + 1), FLAGS);
        }
    }

    private static final List<Property<?>> MOVING = List.of(BlockStateProperties.OPEN, BlockStateProperties.POWERED, BlockStateProperties.EXTENDED,
            BlockStateProperties.TRIGGERED, BlockStateProperties.LIT);

    /** Держит ли блок снег ивента: без содержимого и не то, что открывается, двигается или звучит (сундук, люк, поршень, нотный блок). */
    static boolean holds(BlockState ground) {
        if (ground.hasBlockEntity()) return false;
        for (Property<?> p : MOVING) if (ground.hasProperty(p)) return false;
        return true;
    }

    /** До скольких слоёв: у двери — один (не мешает ни игроку, ни жителю); без SRM толще одного слоя трава под снегом умирает. */
    private static int max(ServerLevel level, BlockPos p) {
        int max = VivaConfig.weatherSnowLayers();
        if (max > 1 && !Boolean.TRUE.equals(SnowRealMagicCompat.read("sustainGrassIfLayerMoreThanOne"))) return 1;
        for (Direction d : Direction.Plane.HORIZONTAL) if (level.getBlockState(p.relative(d)).getBlock() instanceof DoorBlock) return 1;
        return max;
    }

    // ---------------------------------------------------------------- таяние

    static void melt(ServerLevel level, LevelChunk chunk, Cells c, int count) {
        var it = c.set.iterator();
        for (int n = 0; n < count && it.hasNext(); n++) {
            BlockPos p = unpack(chunk, it.nextInt());
            BlockState s = level.getBlockState(p);
            if (count != Integer.MAX_VALUE && s.is(Blocks.SNOW) && s.getValue(SnowLayerBlock.LAYERS) > 1) {
                level.setBlock(p, s.setValue(SnowLayerBlock.LAYERS, s.getValue(SnowLayerBlock.LAYERS) - 1), FLAGS);
                continue;
            }
            it.remove();
            uncover(level, p, s);
        }
        if (c.set.isEmpty()) chunk.removeData(CELLS);
        chunk.setUnsaved(true);
    }

    /** Убрать снег из клетки: голый слой — в воздух, снег SRM поверх чужого блока — вернуть сам блок. Не снег — не трогаем. */
    private static void uncover(ServerLevel level, BlockPos p, BlockState s) {
        BlockState raw = s.is(Blocks.SNOW) ? Blocks.AIR.defaultBlockState() : SnowRealMagicCompat.under(level, p, s);
        if (raw == null) return;
        level.setBlock(p, raw, FLAGS);
        BlockPos below = p.below();
        BlockState g = level.getBlockState(below);
        if (g.hasProperty(BlockStateProperties.SNOWY) && g.getValue(BlockStateProperties.SNOWY)) level.setBlock(below, g.setValue(BlockStateProperties.SNOWY, false), FLAGS);
    }

    // ---------------------------------------------------------------- снег версии от 25.12

    /**
     * Прошлая версия сыпала снег через SRM и ничего не записывала. Если обновились посреди её снега или оттепели — один раз на чанк
     * вернуть подменённые блоки и убрать слои под открытым небом в тёплых биомах, где свой снег не лежит.
     */
    private static void sweepOld(ServerLevel level, LevelChunk chunk, EventData data) {
        if (data.oldSnow == 0) { // только что обновились
            data.oldSnow = Math.max(1, level.getGameTime());
            data.setDirty();
        }
        if (level.getGameTime() - data.oldSnow > OLD_SNOW) {
            data.oldSnow = -1;
            data.setDirty();
            return;
        }
        if (chunk.getExistingData(SWEPT).orElse(false)) return;
        chunk.setData(SWEPT, true);
        if (SableCompat.inPlot(level, chunk.getPos())) return;
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int x = 0; x < 16; x++) for (int z = 0; z < 16; z++) {
            p.set(chunk.getPos().getBlockX(x), 0, chunk.getPos().getBlockZ(z));
            p.setY(level.getHeight(Heightmap.Types.MOTION_BLOCKING, p.getX(), p.getZ()) + 1);
            for (int i = 0; i < 7; i++, p.move(Direction.DOWN)) {
                BlockState s = chunk.getBlockState(p);
                if (s.isAir() || !level.getBiome(p).value().warmEnoughToRain(p)) continue;
                boolean cover = s.isCollisionShapeFullBlock(level, p);
                if (!ours(level, p)) uncover(level, p.immutable(), s);
                if (cover) break; // ниже — под крышей
            }
        }
    }

    // ---------------------------------------------------------------- записи

    /** Этот снег положил ивент. */
    public static boolean ours(ServerLevel level, BlockPos p) {
        Cells c = level.getChunkAt(p).getExistingData(CELLS).orElse(null);
        return c != null && c.set.contains(pack(p));
    }

    /** Забыть клетку: снег в ней больше не наш. */
    public static void forget(ServerLevel level, BlockPos p) {
        LevelChunk chunk = level.getChunkAt(p);
        Cells c = chunk.getExistingData(CELLS).orElse(null);
        if (c != null && c.set.remove(pack(p))) chunk.setUnsaved(true);
    }

    /** Убрать наш снег из клетки сейчас (под ёлку). */
    public static void clear(ServerLevel level, BlockPos p) {
        if (!ours(level, p)) return;
        forget(level, p);
        uncover(level, p, level.getBlockState(p));
    }

    private static int pack(BlockPos p) {
        return (p.getY() + 2048) << 8 | (p.getX() & 15) << 4 | p.getZ() & 15;
    }

    private static BlockPos unpack(LevelChunk chunk, int c) {
        return new BlockPos(chunk.getPos().getBlockX(c >> 4 & 15), (c >> 8) - 2048, chunk.getPos().getBlockZ(c & 15));
    }
}
