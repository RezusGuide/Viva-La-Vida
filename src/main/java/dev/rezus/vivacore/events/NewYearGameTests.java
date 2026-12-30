package dev.rezus.vivacore.events;

import com.mojang.authlib.GameProfile;
import dev.rezus.vivacore.VivaCore;
import dev.rezus.vivacore.village.NewYear;
import java.time.OffsetDateTime;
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
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * «Новый снег» (агент деревни, 23.12): даты и пояс, один раз за сезон и после перезапуска, подарок старосты один раз каждому, ёлка на пустом
 * месте и убирается только своё, салют в полночь один раз, снег кончается вместе с праздником.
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
        loaded(h, true);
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
            loaded(h, false);
        }
    }

    /** Площадь ищут, только когда загружено всё вокруг неё: держим эти чанки на время теста. */
    private static void loaded(GameTestHelper h, boolean on) {
        BlockPos c = h.absolutePos(new BlockPos(8, 0, 8));
        for (int x = c.getX() - 32 >> 4; x <= c.getX() + 32 >> 4; x++) for (int z = c.getZ() - 32 >> 4; z <= c.getZ() + 32 >> 4; z++) {
            h.getLevel().setChunkForced(x, z, on);
            if (on) h.getLevel().getChunk(x, z);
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
            // площадь заросла: дёрн, трава и высокая трава — после праздника всё это вернётся
            for (int x = 0; x < 16; x++) for (int z = 0; z < 16; z++) {
                h.setBlock(new BlockPos(x, 0, z), Blocks.GRASS_BLOCK);
                if (x == 4 && z == 4) continue;
                BlockPos g = h.absolutePos(new BlockPos(x, 1, z));
                if ((x + z) % 3 == 0) level.setBlock(g, Blocks.SHORT_GRASS.defaultBlockState(), 2);
                if ((x + z) % 3 == 1) net.minecraft.world.level.block.DoublePlantBlock.placeAt(level, Blocks.TALL_GRASS.defaultBlockState(), g, 2);
            }
            var before = SnowfallGameTests.snapshot(h);
            long now = at("2026-12-31T10:00:00+06:00");
            CompoundTag data = NewYearEvent.start(level.getServer(), now + 3600_000L, at("2027-01-01T00:00:00+06:00"), 2026).event().data();
            h.assertTrue(data.contains(NewYear.AT), "место под ёлку нашлось");
            level.setBlock(BlockPos.of(data.getLong(NewYear.AT)), Blocks.DIRT.defaultBlockState(), 2); // дёрн под стволом стал землёй
            BlockPos ground = BlockPos.of(data.getLong(NewYear.AT));
            h.assertTrue(Math.abs(ground.getX() - mine.getX()) > 4 || Math.abs(ground.getZ() - mine.getZ()) > 4, "вокруг ёлки проход: сундук не ближе трёх блоков");
            h.assertTrue(level.getBlockState(ground.above()).is(Blocks.SPRUCE_LOG) && level.getBlockState(ground.above(7)).is(Blocks.GLOWSTONE), "ствол и звезда");
            for (int y = 2; y <= 6; y++) for (Direction d : Direction.Plane.HORIZONTAL)
                h.assertTrue(!level.getBlockState(ground.above(y).relative(d)).isAir(), "ствол голый на высоте " + y + ", сторона " + d);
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
            h.assertTrue(!level.getBlockState(ground.offset(2, 1, 0)).is(Blocks.BELL), "бубенчик убран");
            h.assertTrue(level.getEntitiesOfClass(net.minecraft.world.entity.decoration.ItemFrame.class, new AABB(ground).inflate(4, 10, 4)).isEmpty(), "рамки убраны");
            level.setBlock(leaf, before.get(leaf), 2);
            SnowfallGameTests.same(h, before, "после праздника");
        });
        h.succeed();
    }

    /**
     * Ёлка прошлой версии (без хвои у верхушки) стоит, а jar обновили посреди праздника: убирается целиком по своему списку, а ветка, которую
     * игрок сам приставил к голой верхушке, остаётся.
     */
    @GameTest(template = "empty", batch = "newyear", timeoutTicks = 200)
    public static void newYearTreeOfOldVersion(GameTestHelper h) {
        with(h, at("2026-12-31T10:00:00+06:00"), () -> {
            ServerLevel level = h.getLevel();
            var before = SnowfallGameTests.snapshot(h);
            CompoundTag data = NewYearEvent.start(level.getServer(), at("2026-12-31T11:00:00+06:00"), at("2027-01-01T00:00:00+06:00"), 2026).event().data();
            h.assertTrue(data.contains(NewYear.AT), "место под ёлку нашлось");
            BlockPos ground = BlockPos.of(data.getLong(NewYear.AT));
            long[] at = data.getLongArray(NewYear.TREE);
            byte[] kinds = data.getByteArray(NewYear.KINDS);
            var cells = new java.util.ArrayList<Long>();
            var old = new java.io.ByteArrayOutputStream();
            for (int i = 0; i < at.length; i++) {
                BlockPos p = BlockPos.of(at[i]);
                if (p.getY() == ground.getY() + 6 && kinds[i] != 0) {
                    level.setBlock(p, Blocks.AIR.defaultBlockState(), 2);
                    continue;
                }
                cells.add(at[i]);
                old.write(kinds[i]);
            }
            h.assertTrue(at.length - cells.size() == 4, "у верхушки четыре ветки: " + (at.length - cells.size()));
            data.putLongArray(NewYear.TREE, cells);
            data.putByteArray(NewYear.KINDS, old.toByteArray());
            BlockPos own = ground.offset(1, 6, 0);
            level.setBlock(own, Blocks.SPRUCE_LEAVES.defaultBlockState().setValue(net.minecraft.world.level.block.LeavesBlock.PERSISTENT, true), 2);
            NewYear.finish(level.getServer(), data);
            h.assertTrue(level.getBlockState(own).is(Blocks.SPRUCE_LEAVES), "ветка игрока осталась");
            level.setBlock(own, before.get(own), 2);
            SnowfallGameTests.same(h, before, "после праздника от старой ёлки ничего не осталось");
        });
        h.succeed();
    }

    /**
     * Полночь: за 10 минут — зов к ёлке, в полночь — салют один раз; к концу дней — праздник кончается сам. Начинается здесь с середины, вечером
     * 31.12: так будет там, где его выключили на старой версии и включили обратно на новой.
     */
    @GameTest(template = "empty", batch = "newyear_midnight", timeoutTicks = 400)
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
        EventData.get(server).newYearSeason = -1; // праздника в этом сезоне не было
        boolean auto = NewYearEvent.autoInTests;
        NewYearEvent.autoInTests = true;
        NewYearEvent.auto(server);
        NewYearEvent.autoInTests = auto;
        var started = EventData.get(server).first(EventKind.NEWYEAR);
        long end = at("2027-01-03T00:00:00+06:00");
        h.assertTrue(started != null, "включили с середины — начался");
        CompoundTag data = started.data();
        h.assertTrue(data.getLong(NewYearEvent.END) == end && data.getLong(NewYearEvent.MIDNIGHT) == midnight, "конец и полночь — настоящие, а не от включения");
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
                    now[0] = end + 60_000L;
                })
                .thenWaitUntil(() -> h.assertTrue(!NewYearEvent.active(server), "конец сам"))
                .thenExecute(restore)
                .thenSucceed();
    }

    /** Чужое ёлка обходит: крышу и пол над пустотой, дверь рядом, дом игрока, поставленный им блок, стоящего на месте; место освободилось — встаёт. */
    @GameTest(template = "empty", batch = "newyear", timeoutTicks = 200)
    public static void newYearTreeAvoidsBuildings(GameTestHelper h) {
        with(h, at("2026-12-31T10:00:00+06:00"), () -> {
            ServerLevel level = h.getLevel();
            MinecraftServer server = level.getServer();
            BlockPos free = NewYear.spot(level);
            h.assertTrue(free != null, "пустая площадка годится");
            // плоская крыша: под ней пустота
            for (int x = 0; x < 16; x++) for (int z = 0; z < 16; z++) {
                h.setBlock(new BlockPos(x, 0, z), Blocks.STONE);
                h.setBlock(new BlockPos(x, 4, z), Blocks.OAK_PLANKS);
            }
            h.assertTrue(!inside(h, NewYear.spot(level)), "на крышу не встаёт");
            floor(h);
            // двери через каждые пять блоков: проход у двери не закрываем
            for (int x = 2; x < 16; x += 5) for (int z = 2; z < 16; z += 5) level.setBlock(h.absolutePos(new BlockPos(x, 1, z)), Blocks.OAK_DOOR.defaultBlockState(), 2);
            h.assertTrue(!inside(h, NewYear.spot(level)), "у дверей не встаёт");
            floor(h);
            // стойка для брони на месте: ждём
            var stand = new net.minecraft.world.entity.decoration.ArmorStand(level, free.getX() + 0.5, free.getY() + 1, free.getZ() + 0.5);
            level.addFreshEntity(stand);
            h.assertTrue(!free.equals(NewYear.spot(level)), "на стойку не встаёт");
            stand.discard();
            h.assertTrue(free.equals(NewYear.spot(level)), "ушла — место снова годится");
            // пустой двор здания и блок, поставленный игроком: по самим блокам их не отличить
            for (boolean block : new boolean[]{false, true}) {
                var box = block ? new net.minecraft.world.level.levelgen.structure.BoundingBox(free) : net.minecraft.world.level.levelgen.structure.BoundingBox.fromCorners(free.above(2), free.above(3));
                Runnable undo = NewYear.claim(server, box, block);
                try {
                    h.assertTrue(!free.equals(NewYear.spot(level)), block ? "на блок игрока не встаёт" : "в границах здания не встаёт");
                } finally {
                    undo.run();
                }
                h.assertTrue(free.equals(NewYear.spot(level)), "убрали — место снова годится");
            }
            // рамка с игрушкой из прошлого праздника в мир не возвращается
            EventManager.stop(server, EventKind.NEWYEAR);
            var frame = new net.minecraft.world.entity.decoration.ItemFrame(level, free.above(), Direction.UP);
            frame.addTag(NewYear.TOY_TAG);
            h.assertTrue(!level.addFreshEntity(frame), "рамка-игрушка без праздника не появляется");
        });
        h.succeed();
    }

    private static boolean inside(GameTestHelper h, BlockPos p) {
        return p != null && new AABB(h.absolutePos(BlockPos.ZERO)).expandTowards(15, 10, 15).contains(p.getCenter());
    }

    /**
     * В момент начала деревня не готова (никого нет, место занято) — ёлка появляется позже, раз в минуту проверяем. Снег не кончается раньше
     * праздника, а праздник, кончившись сам, выключает снегопад насовсем: событие, законченное посреди тика, в этом тике больше не идёт.
     */
    @GameTest(template = "empty", batch = "newyear_later", timeoutTicks = 1400)
    public static void newYearTreeLater(GameTestHelper h) {
        MinecraftServer server = h.getLevel().getServer();
        long now = at("2026-12-30T12:00:00+06:00");
        long[] time = {now};
        int season = EventData.get(server).newYearSeason;
        var clock = NewYearEvent.clock;
        EventManager.stop(server, EventKind.NEWYEAR);
        EventManager.stop(server, EventKind.WEATHER);
        floor(h);
        BlockPos point = h.absolutePos(new BlockPos(8, 1, 8));
        Runnable village = NewYear.lend(server, new BlockPos(point.getX() + 100_000, point.getY(), point.getZ()), // точка не загружена
                BoundingBox.fromCorners(h.absolutePos(new BlockPos(0, 0, 0)), h.absolutePos(new BlockPos(15, 10, 15))));
        NewYearEvent.clock = () -> time[0];
        var e = NewYearEvent.start(server, now + 3 * 3600_000L, at("2027-01-01T00:00:00+06:00"), 2026).event();
        h.assertTrue(e != null && !e.data().contains(NewYear.AT), "площадь не загружена — ёлки пока нет");
        village.run();
        loaded(h, true);
        Runnable village2 = NewYear.lend(server, point, BoundingBox.fromCorners(h.absolutePos(new BlockPos(0, 0, 0)), h.absolutePos(new BlockPos(15, 10, 15))));
        ActiveEvent snow = EventData.get(server).first(EventKind.WEATHER);
        h.assertTrue(snow != null, "снег идёт");
        snow.setRemaining(200); // проспали почти весь срок снега
        h.startSequence()
                .thenWaitUntil(() -> h.assertTrue(e.data().contains(NewYear.AT), "деревня загрузилась — ёлка есть"))
                .thenExecute(() -> {
                    h.assertTrue(EventData.get(server).byId(snow.id()) != null && Snowfall.on, "снег всё ещё идёт");
                    time[0] = at("2027-01-05T00:00:00+06:00"); // праздник кончается сам, посреди тика событий
                })
                .thenWaitUntil(() -> h.assertTrue(!EventManager.isActive(server, EventKind.NEWYEAR), "праздник кончился"))
                .thenIdle(3)
                .thenExecute(() -> {
                    h.assertTrue(!EventManager.isActive(server, EventKind.WEATHER), "кончились вместе");
                    h.assertTrue(!Snowfall.on && !WeatherEvent.snowEverywhere, "снегопад выключен насовсем");
                    NewYearEvent.clock = clock;
                    EventData.get(server).newYearSeason = season;
                    village2.run();
                    loaded(h, false);
                })
                .thenSucceed();
    }
}
