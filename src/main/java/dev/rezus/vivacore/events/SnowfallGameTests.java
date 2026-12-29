package dev.rezus.vivacore.events;

import dev.rezus.vivacore.VivaCore;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Снег ивентов (29.12): чужих блоков не меняет, после себя убирает ровно своё, генератор мира о нём не знает. */
@GameTestHolder(VivaCore.MOD_ID)
@PrefixGameTestTemplate(false)
public final class SnowfallGameTests {
    private SnowfallGameTests() {}

    static Map<BlockPos, BlockState> snapshot(GameTestHelper h) {
        Map<BlockPos, BlockState> out = new LinkedHashMap<>();
        for (BlockPos p : BlockPos.betweenClosed(h.absolutePos(new BlockPos(0, 0, 0)), h.absolutePos(new BlockPos(15, 10, 15)))) out.put(p.immutable(), h.getLevel().getBlockState(p));
        return out;
    }

    static void same(GameTestHelper h, Map<BlockPos, BlockState> before, String when) {
        before.forEach((p, s) -> h.assertTrue(h.getLevel().getBlockState(p) == s, when + " изменился блок " + h.relativePos(p) + ": было " + s + ", стало " + h.getLevel().getBlockState(p)));
    }

    private static void snow(GameTestHelper h, int times) {
        ServerLevel level = h.getLevel();
        for (int i = 0; i < times; i++) for (int x = 0; x < 16; x++) for (int z = 0; z < 16; z++) {
            BlockPos p = h.absolutePos(new BlockPos(x, 0, z));
            Snowfall.lay(level, level.getChunkAt(p), p);
        }
    }

    private static void melt(GameTestHelper h, int count) {
        ServerLevel level = h.getLevel();
        for (int x = 0; x <= 16; x += 8) for (int z = 0; z <= 16; z += 8) {
            LevelChunk c = level.getChunkAt(h.absolutePos(new BlockPos(Math.min(x, 15), 0, Math.min(z, 15))));
            c.getExistingData(Snowfall.CELLS).ifPresent(cells -> Snowfall.melt(level, c, cells, count));
        }
    }

    /** На этих блоках снега быть не должно: с содержимым, двигаются, звучат, светят или под ними растёт. */
    private static final List<Block> NONE = List.of(Blocks.CHEST, Blocks.BARREL, Blocks.HOPPER, Blocks.SHULKER_BOX, Blocks.PISTON, Blocks.OBSERVER, Blocks.NOTE_BLOCK,
            Blocks.OAK_TRAPDOOR, Blocks.REDSTONE_LAMP, Blocks.FARMLAND, Blocks.RAIL, Blocks.TORCH, Blocks.OAK_PRESSURE_PLATE, Blocks.CACTUS);

    /** Двор игрока: всё, что меняется, — воздух на снег; потом — блок в блок как было. Снег игрока, лёд и содержимое сундука целы. */
    @GameTest(template = "empty", batch = "snowfall", timeoutTicks = 100)
    public static void snowTouchesNothing(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        NewYearGameTests.floor(h);
        List<Block> things = List.of(Blocks.OAK_SLAB, Blocks.OAK_STAIRS, Blocks.OAK_FENCE, Blocks.OAK_FENCE_GATE, Blocks.COBBLESTONE_WALL, Blocks.CHAIN,
                Blocks.CHEST, Blocks.BARREL, Blocks.HOPPER, Blocks.PISTON, Blocks.OBSERVER, Blocks.NOTE_BLOCK, Blocks.OAK_TRAPDOOR, Blocks.OAK_SAPLING,
                Blocks.POPPY, Blocks.SHORT_GRASS, Blocks.RAIL, Blocks.TORCH, Blocks.ICE, Blocks.GLASS, Blocks.OAK_LEAVES, Blocks.WHITE_CARPET, Blocks.LANTERN,
                Blocks.WATER, Blocks.SHULKER_BOX, Blocks.REDSTONE_LAMP, Blocks.OAK_PRESSURE_PLATE, Blocks.CACTUS);
        for (int i = 0; i < things.size(); i++) {
            int x = i % 7 * 2 + 1, z = i / 7 * 3 + 1;
            h.setBlock(new BlockPos(x, 0, z), Blocks.GRASS_BLOCK);
            level.setBlock(h.absolutePos(new BlockPos(x, 1, z)), things.get(i).defaultBlockState(), Snowfall.FLAGS);
        }
        BlockPos farm = h.absolutePos(new BlockPos(2, 0, 14)), theirs = h.absolutePos(new BlockPos(4, 1, 14)), grass = h.absolutePos(new BlockPos(6, 0, 14));
        level.setBlock(farm, Blocks.FARMLAND.defaultBlockState(), Snowfall.FLAGS);
        level.setBlock(theirs, Blocks.SNOW.defaultBlockState().setValue(SnowLayerBlock.LAYERS, 4), Snowfall.FLAGS);
        level.setBlock(grass, Blocks.GRASS_BLOCK.defaultBlockState(), Snowfall.FLAGS);
        var before = snapshot(h);
        snow(h, 30);
        int[] fell = {0};
        before.forEach((p, s) -> {
            BlockState now = level.getBlockState(p);
            if (now == s) return;
            boolean air = s.isAir() && now.is(Blocks.SNOW), turf = s.is(Blocks.GRASS_BLOCK) && now.is(Blocks.GRASS_BLOCK);
            h.assertTrue(air || turf, "снег заменил чужой блок " + h.relativePos(p) + ": " + s + " → " + now);
            if (!air) return;
            fell[0]++;
            BlockState ground = level.getBlockState(p.below());
            h.assertTrue(NONE.stream().noneMatch(ground::is), "снег лёг на " + ground);
        });
        h.assertTrue(fell[0] > 100, "снег лёг: " + fell[0]);
        h.assertTrue(level.getBlockState(grass.above()).is(Blocks.SNOW) && level.getBlockState(grass).getValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.SNOWY), "дёрн под снегом белый");
        melt(h, 6);
        h.assertTrue(before.entrySet().stream().anyMatch(e -> e.getValue().isAir() && level.getBlockState(e.getKey()).is(Blocks.SNOW)), "тает не разом");
        for (int i = 0; i < 2; i++) melt(h, Integer.MAX_VALUE);
        same(h, before, "после таяния");
        h.assertTrue(level.getChunkAt(farm).getExistingData(Snowfall.CELLS).isEmpty(), "записей в чанке не осталось");
        h.succeed();
    }

    /** Игрок положил снег на место нашего — он остаётся; поставил на нём камень — тоже. */
    @GameTest(template = "empty", batch = "snowfall", timeoutTicks = 100)
    public static void snowOfPlayerStays(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        NewYearGameTests.floor(h);
        snow(h, 1);
        BlockPos snow = h.absolutePos(new BlockPos(3, 1, 3)), stone = h.absolutePos(new BlockPos(5, 1, 5));
        h.assertTrue(Snowfall.ours(level, snow) && Snowfall.ours(level, stone), "снег наш");
        var p = h.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
        var shot = net.neoforged.neoforge.common.util.BlockSnapshot.create(level.dimension(), level, snow);
        net.neoforged.neoforge.event.EventHooks.onBlockPlace(p, shot, net.minecraft.core.Direction.UP);
        level.setBlock(stone, Blocks.STONE.defaultBlockState(), 3);
        for (int i = 0; i < 2; i++) melt(h, Integer.MAX_VALUE);
        h.assertTrue(level.getBlockState(snow).is(Blocks.SNOW), "снег игрока лежит");
        h.assertTrue(level.getBlockState(stone).is(Blocks.STONE), "камень игрока стоит");
        h.assertTrue(level.getBlockState(h.absolutePos(new BlockPos(7, 1, 7))).isAir(), "наш растаял");
        h.succeed();
    }

    /** Запись клеток переживает сохранение; осадки перехватываются, только пока снег идёт или лежит; генератору мира — обычная погода. */
    @GameTest(template = "empty", batch = "snowfall", timeoutTicks = 100)
    public static void snowRecordsAndWorldgen(GameTestHelper h) throws Exception {
        ServerLevel level = h.getLevel();
        MinecraftServer server = level.getServer();
        var c = new Snowfall.Cells(new it.unimi.dsi.fastutil.ints.IntOpenHashSet(new int[]{1, 77, 1_000_000}));
        var codec = com.mojang.serialization.Codec.INT_STREAM;
        h.assertTrue(codec.parse(NbtOps.INSTANCE, codec.encodeStart(NbtOps.INSTANCE, java.util.Arrays.stream(c.set.toIntArray())).getOrThrow()).getOrThrow().count() == 3, "клетки в сохранении");
        BlockPos at = h.absolutePos(new BlockPos(8, 0, 8));
        boolean on = Snowfall.on, cold = WeatherEvent.snowEverywhere;
        try {
            Snowfall.on = WeatherEvent.snowEverywhere = false;
            h.assertTrue(!Snowfall.precipitation(level, at), "нет снега ивента — осадки обычные");
            Snowfall.on = WeatherEvent.snowEverywhere = true;
            h.assertTrue(Snowfall.precipitation(level, at), "идёт снег ивента — SRM и ваниль молчат");
            Snowfall.serverThread(Thread.currentThread());
            var plains = server.registryAccess().registryOrThrow(Registries.BIOME).getOrThrow(Biomes.PLAINS);
            h.assertTrue(plains.coldEnoughToSnow(at), "в игре холодно везде");
            boolean[] gen = {true};
            Thread t = new Thread(() -> gen[0] = plains.coldEnoughToSnow(at));
            t.start();
            t.join();
            h.assertTrue(!gen[0], "генератору мира равнина тёплая: новая земля не рождается заснеженной");
        } finally {
            Snowfall.on = on;
            WeatherEvent.snowEverywhere = cold;
        }
        h.succeed();
    }

    /** С Snow Real Magic: подменённые им плита, ступени, забор и калитка возвращаются такими, как были, — и из старого снега, и из нашей клетки. */
    @GameTest(template = "empty", batch = "snowfall", timeoutTicks = 100)
    public static void srmBlocksComeBack(GameTestHelper h) throws Exception {
        if (!dev.rezus.vivacore.compat.SnowRealMagicCompat.available()) {
            h.succeed();
            return;
        }
        ServerLevel level = h.getLevel();
        NewYearGameTests.floor(h);
        var convert = Class.forName("snownee.snow.Hooks").getMethod("convert", net.minecraft.world.level.LevelAccessor.class, BlockPos.class, BlockState.class, int.class, int.class, boolean.class);
        List<BlockState> blocks = List.of(Blocks.OAK_SLAB.defaultBlockState(), Blocks.STONE_STAIRS.defaultBlockState().setValue(net.minecraft.world.level.block.StairBlock.FACING, net.minecraft.core.Direction.EAST),
                Blocks.OAK_FENCE.defaultBlockState(), Blocks.OAK_FENCE_GATE.defaultBlockState(), Blocks.POPPY.defaultBlockState());
        h.setBlock(new BlockPos(9, 0, 3), Blocks.GRASS_BLOCK);
        for (int i = 0; i < blocks.size(); i++) level.setBlock(h.absolutePos(new BlockPos(1 + i * 2, 1, 3)), blocks.get(i), Snowfall.FLAGS);
        var before = snapshot(h);
        int changed = 0;
        for (int i = 0; i < blocks.size(); i++) if ((boolean) convert.invoke(null, level, h.absolutePos(new BlockPos(1 + i * 2, 1, 3)), blocks.get(i), 1, 3, true)) changed++;
        h.assertTrue(changed == blocks.size(), "SRM подменил блоки: " + changed);
        EventData data = EventData.get(level.getServer());
        long was = data.oldSnow;
        boolean on = Snowfall.on;
        try {
            Snowfall.on = false;
            data.oldSnow = 0;
            for (int x = 0; x < 16; x += 5) {
                level.getChunkAt(h.absolutePos(new BlockPos(x, 0, 3))).removeData(Snowfall.SWEPT);
                Snowfall.precipitation(level, h.absolutePos(new BlockPos(x, 0, 3)));
            }
        } finally {
            Snowfall.on = on;
            data.oldSnow = was;
        }
        same(h, before, "старый снег SRM:");
        // падение снега у SRM выключено с первой снежинки и с самого запуска сервера, а не через секунду
        MinecraftServer server = level.getServer();
        CompoundTag snows = new CompoundTag();
        snows.putBoolean(WeatherEvent.SNOW, true);
        boolean cold = WeatherEvent.snowEverywhere, rain = level.isRaining();
        long end = data.snowEnd;
        try {
            Snowfall.on = false;
            data.snowEnd = 0;
            dev.rezus.vivacore.compat.SnowRealMagicCompat.restore();
            h.assertTrue(Boolean.TRUE.equals(dev.rezus.vivacore.compat.SnowRealMagicCompat.read("snowGravity")), "без праздника SRM — как настроен");
            h.assertTrue(Boolean.FALSE.equals(dev.rezus.vivacore.compat.SnowRealMagicCompat.read("snowNeverMelt")), "и тает как обычно");
            EventKind.WEATHER.logic.tick(server, new ActiveEvent(-1, EventKind.WEATHER, 100, 100, snows));
            h.assertTrue(Boolean.FALSE.equals(dev.rezus.vivacore.compat.SnowRealMagicCompat.read("snowGravity")), "пошёл снег — слои SRM не падают сразу");
            h.assertTrue(Boolean.TRUE.equals(dev.rezus.vivacore.compat.SnowRealMagicCompat.read("snowNeverMelt")), "SRM не топит наш снег сам");
            Snowfall.on = false;
            dev.rezus.vivacore.compat.SnowRealMagicCompat.restore();
            data.snowEnd = Math.max(1, level.getGameTime());
            net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(new net.neoforged.neoforge.event.server.ServerStartedEvent(server));
            h.assertTrue(Boolean.FALSE.equals(dev.rezus.vivacore.compat.SnowRealMagicCompat.read("snowGravity")), "запуск посреди таяния — слои SRM не падают");
        } finally {
            Snowfall.on = on;
            WeatherEvent.snowEverywhere = cold;
            data.snowEnd = end;
            if (!rain) server.overworld().setWeatherParameters(12000, 0, false, false);
            WeatherEvent.hush(server);
        }
        VivaCore.LOGGER.info("Viva Core GameTest: снег Snow Real Magic — подменённые блоки вернулись");
        h.succeed();
    }

    /** Обновились посреди снега старой версии: её слои убираются один раз на чанк; мир без её снега не трогаем. */
    @GameTest(template = "empty", batch = "snowfall", timeoutTicks = 100)
    public static void oldSnowSwept(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        MinecraftServer server = level.getServer();
        CompoundTag old = new CompoundTag();
        old.putLong("thawUntil", 5000);
        h.assertTrue(EventData.load(old, server.registryAccess()).oldSnow == 0, "шла оттепель старой версии — ищем её снег");
        h.assertTrue(EventData.load(new CompoundTag(), server.registryAccess()).oldSnow == -1, "снега не было — ничего не ищем");
        EventData data = EventData.get(server);
        h.assertTrue(EventData.load(data.save(new CompoundTag(), server.registryAccess()), server.registryAccess()).oldSnow == data.oldSnow, "после своей записи — как было");
        NewYearGameTests.floor(h);
        BlockPos top = h.absolutePos(new BlockPos(8, 1, 8)), roof = h.absolutePos(new BlockPos(10, 1, 8));
        for (BlockPos p : List.of(top, roof)) level.setBlock(p, Blocks.SNOW.defaultBlockState(), Snowfall.FLAGS);
        level.setBlock(roof.above(2), Blocks.STONE.defaultBlockState(), 2);
        BlockPos ice = top.offset(-1, 0, 0);
        level.setBlock(ice, Blocks.ICE.defaultBlockState(), Snowfall.FLAGS);
        LevelChunk chunk = level.getChunkAt(top), other = level.getChunkAt(roof);
        long was = data.oldSnow;
        boolean on = Snowfall.on;
        try {
            Snowfall.on = false;
            for (LevelChunk c : List.of(chunk, other)) c.removeData(Snowfall.SWEPT);
            data.oldSnow = -1;
            Snowfall.precipitation(level, top);
            h.assertTrue(level.getBlockState(top).is(Blocks.SNOW), "не искали — лежит");
            h.assertTrue(!stopped(level, Blocks.SNOW, true), "не искали — падающий снег не трогаем");
            data.oldSnow = 0;
            h.assertTrue(stopped(level, Blocks.SNOW, true), "падавший при остановке старый снег не приземлится после уборки");
            h.assertTrue(!stopped(level, Blocks.SNOW, false) && !stopped(level, Blocks.GRAVEL, true), "новый снег и чужой гравий падают как обычно");
            Snowfall.precipitation(level, top);
            Snowfall.precipitation(level, roof);
            h.assertTrue(level.getBlockState(top).isAir(), "старый снег убран");
            h.assertTrue(level.getBlockState(ice).is(Blocks.ICE), "лёд игрока не тает");
            h.assertTrue(level.getBlockState(roof).is(Blocks.SNOW), "под крышей — не наш, лежит");
            level.setBlock(top, Blocks.SNOW.defaultBlockState(), Snowfall.FLAGS);
            Snowfall.precipitation(level, top);
            h.assertTrue(level.getBlockState(top).is(Blocks.SNOW), "второй раз в том же чанке — не трогаем");
        } finally {
            Snowfall.on = on;
            data.oldSnow = was;
        }
        h.succeed();
    }

    /** Не пускаем ли мы этот падающий блок в мир. */
    private static boolean stopped(ServerLevel level, net.minecraft.world.level.block.Block b, boolean fromDisk) {
        var f = new net.minecraft.world.entity.item.FallingBlockEntity(net.minecraft.world.entity.EntityType.FALLING_BLOCK, level);
        CompoundTag t = new CompoundTag();
        t.put("BlockState", net.minecraft.nbt.NbtUtils.writeBlockState(b.defaultBlockState()));
        t.putInt("Time", 1);
        f.load(t);
        return net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(new net.neoforged.neoforge.event.entity.EntityJoinLevelEvent(f, level, fromDisk)).isCanceled();
    }
}
