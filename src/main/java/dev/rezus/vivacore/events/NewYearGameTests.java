package dev.rezus.vivacore.events;

import com.mojang.authlib.GameProfile;
import dev.rezus.vivacore.VivaCore;
import dev.rezus.vivacore.village.NewYear;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.projectile.FireworkRocketEntity;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * «Новый снег» (агент деревни, 23.12): даты и пояс, один раз за сезон и после перезапуска, подарок старосты один раз каждому, ёлка на пустом
 * месте и убирается только своё, салют в полночь один раз, снег тает вместе с праздником, сугробы у дверей жителей, грядки.
 */
@GameTestHolder(VivaCore.MOD_ID)
@PrefixGameTestTemplate(false)
public final class NewYearGameTests {
    private NewYearGameTests() {}

    static long at(String iso) {
        return OffsetDateTime.parse(iso).toInstant().toEpochMilli();
    }

    /** Деревня — эта площадка 16×16 с каменным полом; часы — свои. Потом всё как было. */
    private static void with(GameTestHelper h, long now, Runnable body) {
        MinecraftServer server = h.getLevel().getServer();
        EventData ed = EventData.get(server);
        int season = ed.newYearSeason;
        var clock = NewYearEvent.clock;
        boolean weather = EventManager.isActive(server, EventKind.WEATHER);
        floor(h);
        Runnable village = NewYear.lend(server, h.absolutePos(new BlockPos(8, 1, 8)),
                BoundingBox.fromCorners(h.absolutePos(new BlockPos(0, 0, 0)), h.absolutePos(new BlockPos(15, 10, 15))));
        NewYearEvent.clock = () -> now;
        NewYearEvent.autoInTests = true;
        try {
            EventManager.stop(server, EventKind.NEWYEAR);
            body.run();
        } finally {
            EventManager.stop(server, EventKind.NEWYEAR);
            if (!weather) EventManager.stop(server, EventKind.WEATHER);
            NewYearEvent.clock = clock;
            NewYearEvent.autoInTests = false;
            ed.newYearSeason = season;
            ed.setDirty();
            village.run();
        }
    }

    /** Каменный пол 16×16 и воздух над ним: ёлка встанет в пределах площадки. */
    static void floor(GameTestHelper h) {
        for (int x = 0; x < 16; x++) for (int z = 0; z < 16; z++) {
            h.setBlock(new BlockPos(x, 0, z), Blocks.STONE);
            for (int y = 1; y <= 10; y++) h.setBlock(new BlockPos(x, y, z), Blocks.AIR);
        }
    }

    /** Окно дат: 30.12–02.01 включительно по UTC+6, сезон — год начала; полночь — 1 января по UTC+6. */
    @GameTest(template = "empty", batch = "newyear")
    public static void newYearDates(GameTestHelper h) {
        h.assertTrue(NewYearEvent.window(at("2026-12-29T23:59:00+06:00")) == null, "29.12 — ещё нет");
        NewYearEvent.Window a = NewYearEvent.window(at("2026-12-30T00:00:00+06:00"));
        h.assertTrue(a != null && a.season() == 2026, "30.12 00:00 — сезон 2026");
        h.assertTrue(NewYearEvent.window(at("2026-12-29T19:00:00+00:00")) != null, "по Гринвичу ещё 29-е, у нас уже 30-е");
        NewYearEvent.Window b = NewYearEvent.window(at("2027-01-02T23:59:00+06:00"));
        h.assertTrue(b != null && b.season() == 2026 && b.end() == at("2027-01-03T00:00:00+06:00"), "02.01 — тот же сезон, конец — в полночь на 3-е");
        h.assertTrue(NewYearEvent.window(at("2027-01-03T00:00:00+06:00")) == null, "03.01 — уже нет");
        h.assertTrue(a.midnight() == at("2027-01-01T00:00:00+06:00"), "салют — полночь 1 января по UTC+6");
        h.succeed();
    }

    /**
     * Сам по датам — один раз за сезон: остановили — не начинается снова, и после перезапуска тоже (сезон в сохранении). Снег — свой, тает
     * вместе с праздником. Подарок: каждому один раз, повтор — «уже», и после перезапуска — тоже.
     */
    @GameTest(template = "empty", batch = "newyear", timeoutTicks = 200)
    public static void newYearOnceAndGift(GameTestHelper h) {
        with(h, at("2026-12-30T12:00:00+06:00"), () -> {
            MinecraftServer server = h.getLevel().getServer();
            EventData ed = EventData.get(server);
            ed.newYearSeason = -1;
            boolean rain = EventManager.isActive(server, EventKind.WEATHER);
            NewYearEvent.auto(server);
            h.assertTrue(NewYearEvent.active(server) && ed.newYearSeason == 2026, "30.12 — начался сам, сезон 2026");
            h.assertTrue(rain || EventManager.isActive(server, EventKind.WEATHER), "снег идёт");
            NewYearEvent.auto(server);
            h.assertTrue(ed.events().stream().filter(e -> e.kind() == EventKind.NEWYEAR).count() == 1, "второй раз не начинается");

            ServerLevel level = h.getLevel();
            var p1 = FakePlayerFactory.get(level, new GameProfile(UUID.randomUUID(), "viva_ny_a"));
            var p2 = FakePlayerFactory.get(level, new GameProfile(UUID.randomUUID(), "viva_ny_b"));
            p1.getInventory().clearContent();
            p2.getInventory().clearContent();
            String first = key(NewYear.gift(p1)), again = key(NewYear.gift(p1)), other = key(NewYear.gift(p2));
            h.assertTrue(first.equals("vivacore.elder.newyear.gift") && again.equals("vivacore.elder.newyear.again") && other.equals("vivacore.elder.newyear.gift"),
                    "подарок, «уже», подарок другому: " + first + ", " + again + ", " + other);
            h.assertTrue(p1.getInventory().countItem(Items.FIREWORK_STAR) == 1 && p2.getInventory().countItem(Items.FIREWORK_STAR) == 1, "по одной игрушке");

            // перезапуск: что в сохранении
            EventData loaded = EventData.load(ed.save(new CompoundTag(), server.registryAccess()), server.registryAccess());
            ActiveEvent e = loaded.first(EventKind.NEWYEAR);
            h.assertTrue(loaded.newYearSeason == 2026 && e != null && e.data().getList(NewYear.GIFTED, Tag.TAG_INT_ARRAY).size() == 2, "сезон и двое одарённых — в сохранении");

            EventManager.stop(server, EventKind.NEWYEAR);
            h.assertTrue(rain == EventManager.isActive(server, EventKind.WEATHER), "кончился праздник — кончился и его снег (тает)");
            NewYearEvent.auto(server);
            h.assertTrue(!NewYearEvent.active(server), "остановили — в этом сезоне больше сам не начинается");
            h.assertTrue(NewYear.gift(p1) == null, "без праздника подарка нет");
        });
        // следующий год — снова
        with(h, at("2027-12-31T08:00:00+06:00"), () -> {
            MinecraftServer server = h.getLevel().getServer();
            EventData.get(server).newYearSeason = 2026;
            NewYearEvent.auto(server);
            h.assertTrue(NewYearEvent.active(server) && EventData.get(server).newYearSeason == 2027, "через год — новый сезон");
        });
        h.succeed();
    }

    static String key(net.minecraft.network.chat.Component c) {
        return c != null && c.getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents t ? t.getKey() : String.valueOf(c);
    }

    /** Ёлка: на пустом месте (мимо чужого блока), со звездой; после — убрано только своё: подменённая игроком ветка-камень и чужой блок стоят. */
    @GameTest(template = "empty", batch = "newyear", timeoutTicks = 200)
    public static void newYearTree(GameTestHelper h) {
        with(h, at("2026-12-31T10:00:00+06:00"), () -> {
            ServerLevel level = h.getLevel();
            BlockPos mine = h.absolutePos(new BlockPos(4, 1, 4)); // постройка игрока у площади
            level.setBlockAndUpdate(mine, Blocks.CHEST.defaultBlockState());
            CompoundTag data = new CompoundTag();
            NewYear.begin(level.getServer(), data);
            h.assertTrue(data.contains(NewYear.AT), "место под ёлку нашлось");
            BlockPos ground = BlockPos.of(data.getLong(NewYear.AT));
            h.assertTrue(Math.abs(ground.getX() - mine.getX()) > 2 || Math.abs(ground.getZ() - mine.getZ()) > 2, "ёлка не на сундуке");
            h.assertTrue(level.getBlockState(ground.above()).is(Blocks.SPRUCE_LOG) && level.getBlockState(ground.above(7)).is(Blocks.GLOWSTONE), "ствол и звезда");
            long garland = java.util.Arrays.stream(data.getLongArray(NewYear.TREE)).filter(l -> level.getBlockState(BlockPos.of(l)).getBlock().toString().contains("froglight")).count();
            h.assertTrue(garland >= 3, "гирлянды: " + garland);
            h.assertTrue(level.getBlockState(ground.offset(2, 1, 0)).is(Blocks.BELL), "бубенчик под веткой");
            var frames = level.getEntitiesOfClass(net.minecraft.world.entity.decoration.ItemFrame.class, new AABB(ground).inflate(4, 10, 4),
                    f -> f.getTags().contains(NewYear.TOY_TAG));
            h.assertTrue(frames.size() == 2 && frames.stream().anyMatch(f -> f.getItem().is(Items.COD)) && frames.stream().anyMatch(f -> f.getItem().is(Items.CAMEL_SPAWN_EGG)),
                    "рыба и верблюд в рамках: " + frames.size());
            h.assertTrue(frames.stream().allMatch(f -> f.isInvulnerable() && !f.hurt(level.damageSources().generic(), 10)), "рамку не сломать");
            BlockPos leaf = ground.offset(1, 2, 0);
            h.assertTrue(level.getBlockState(leaf).is(Blocks.SPRUCE_LEAVES) || level.getBlockState(leaf).getBlock().toString().contains("froglight"), "ветка на месте");
            level.setBlockAndUpdate(leaf, Blocks.STONE.defaultBlockState()); // игрок заменил ветку
            NewYear.finish(level.getServer(), data);
            h.assertTrue(level.getBlockState(ground.above()).isAir() && level.getBlockState(ground.above(7)).isAir(), "ёлки нет");
            h.assertTrue(level.getBlockState(leaf).is(Blocks.STONE) && level.getBlockState(mine).is(Blocks.CHEST), "чужое осталось");
            h.assertTrue(level.getBlockState(ground.offset(2, 1, 0)).isAir(), "бубенчик убран");
            h.assertTrue(level.getEntitiesOfClass(net.minecraft.world.entity.decoration.ItemFrame.class, new AABB(ground).inflate(4, 10, 4)).isEmpty(), "рамки убраны");
        });
        h.succeed();
    }

    /** Полночь: за 10 минут — зов к ёлке, в полночь — салют один раз; к концу дней — праздник кончается сам. */
    @GameTest(template = "empty", batch = "newyear", timeoutTicks = 400)
    public static void newYearMidnight(GameTestHelper h) {
        long midnight = at("2027-01-01T00:00:00+06:00");
        long[] now = {midnight - 5 * 60_000L};
        MinecraftServer server = h.getLevel().getServer();
        int season = EventData.get(server).newYearSeason;
        var clock = NewYearEvent.clock;
        floor(h);
        BlockPos point = h.absolutePos(new BlockPos(8, 1, 8)); // ёлка встанет на площадке, салют — над ней
        Runnable village = NewYear.lend(server, point, BoundingBox.fromCorners(h.absolutePos(new BlockPos(0, 0, 0)), h.absolutePos(new BlockPos(15, 10, 15))));
        Runnable restore = () -> {
            EventManager.stop(server, EventKind.NEWYEAR);
            NewYearEvent.clock = clock;
            EventData.get(server).newYearSeason = season;
            village.run();
        };
        EventManager.stop(server, EventKind.NEWYEAR);
        boolean weather = EventManager.isActive(server, EventKind.WEATHER);
        NewYearEvent.clock = () -> now[0];
        var started = NewYearEvent.start(server, midnight + 30 * 60_000L, midnight, 2026);
        h.assertTrue(started.event() != null, "начался");
        CompoundTag data = started.event().data();
        if (!weather) EventManager.stop(server, EventKind.WEATHER); // снег другим тестам не нужен
        AABB around = new AABB(point).inflate(16);
        h.startSequence()
                .thenWaitUntil(() -> h.assertTrue(data.getBoolean(NewYearEvent.SOON), "зов к ёлке"))
                .thenExecute(() -> {
                    h.assertTrue(!data.getBoolean(NewYearEvent.DONE), "до полуночи салюта нет");
                    now[0] = midnight + 60_000L;
                })
                .thenWaitUntil(() -> h.assertTrue(data.getBoolean(NewYearEvent.DONE), "полночь"))
                .thenExecute(() -> {
                    int rockets = h.getLevel().getEntitiesOfClass(FireworkRocketEntity.class, around).size();
                    h.assertTrue(rockets > 0, "салют");
                    now[0] = midnight + 31 * 60_000L;
                })
                .thenWaitUntil(() -> h.assertTrue(!NewYearEvent.active(server), "конец сам"))
                .thenExecute(restore)
                .thenSucceed();
    }

    /** Сугробы у дверей жителей — не выше двух слоёв с обеих сторон; дальше от двери — как есть. Грядка снега не держит. */
    @GameTest(template = "empty", batch = "newyear")
    public static void newYearDoorSnow(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        for (int x = 0; x < 16; x++) for (int z = 0; z < 16; z++) h.setBlock(new BlockPos(x, 0, z), Blocks.STONE);
        BlockPos door = h.absolutePos(new BlockPos(5, 1, 5));
        level.setBlock(door, Blocks.OAK_DOOR.defaultBlockState().setValue(DoorBlock.FACING, Direction.NORTH), 3);
        level.setBlock(door.above(), Blocks.OAK_DOOR.defaultBlockState().setValue(DoorBlock.FACING, Direction.NORTH)
                .setValue(DoorBlock.HALF, net.minecraft.world.level.block.state.properties.DoubleBlockHalf.UPPER), 3);
        var deep = Blocks.SNOW.defaultBlockState().setValue(SnowLayerBlock.LAYERS, 6);
        BlockPos out = door.north(), in = door.south(), far = h.absolutePos(new BlockPos(12, 1, 12));
        for (BlockPos p : List.of(out, in, far)) level.setBlock(p, deep, 3);
        int cut = NewYear.clearDoors(level, List.of(h.absolutePos(new BlockPos(5, 1, 8))));
        h.assertTrue(cut == 2, "подрезано у двери: " + cut);
        h.assertTrue(level.getBlockState(out).getValue(SnowLayerBlock.LAYERS) == NewYear.DOOR_LAYERS
                && level.getBlockState(in).getValue(SnowLayerBlock.LAYERS) == NewYear.DOOR_LAYERS, "по два слоя");
        h.assertTrue(level.getBlockState(far).getValue(SnowLayerBlock.LAYERS) == 6, "вдали от двери — как было");
        BlockPos farm = h.absolutePos(new BlockPos(2, 0, 2));
        level.setBlock(farm, Blocks.FARMLAND.defaultBlockState(), 3);
        h.assertTrue(!Blocks.SNOW.defaultBlockState().canSurvive(level, farm.above()), "на грядке снег не лежит");
        h.succeed();
    }
}
