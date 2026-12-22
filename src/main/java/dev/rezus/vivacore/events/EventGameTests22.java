package dev.rezus.vivacore.events;

import dev.rezus.vivacore.VivaConfig;
import dev.rezus.vivacore.VivaCore;
import dev.rezus.vivacore.army.Alarm;
import dev.rezus.vivacore.army.Army;
import dev.rezus.vivacore.army.OrionMachine;
import dev.rezus.vivacore.gametest.TestPlayers;
import dev.rezus.vivacore.orion.Orion;
import dev.rezus.vivacore.shield.Shields;
import dev.rezus.vivacore.stage.ServerStage;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * События задачи 22 (номера в «09 Тесты» нет): по тесту на событие, каждый — в своей пачке, в конце всё
 * останавливает. Игроков на GameTestServer нет — тестовых игроков передаём в функции события сами.
 */
@GameTestHolder(VivaCore.MOD_ID)
@PrefixGameTestTemplate(false)
public final class EventGameTests22 {
    private EventGameTests22() {}

    private static MinecraftServer clean(GameTestHelper h) {
        MinecraftServer server = h.getLevel().getServer();
        EventManager.stop(server, null);
        return server;
    }

    private static void loadAround(ServerLevel level, BlockPos at, int chunks) {
        for (int dx = -chunks; dx <= chunks; dx++) for (int dz = -chunks; dz <= chunks; dz++) level.getChunk((at.getX() >> 4) + dx, (at.getZ() >> 4) + dz);
    }

    private static void force(ServerLevel level, BlockPos at, int chunks, boolean on) {
        for (int dx = -chunks; dx <= chunks; dx++) for (int dz = -chunks; dz <= chunks; dz++) level.setChunkForced((at.getX() >> 4) + dx, (at.getZ() >> 4) + dz, on);
    }

    /**
     * Дождаться чанков вокруг и выполнить. {@link #loadAround} хватает для блоков, но не для поиска сущностей: getChunk отдаёт чанк
     * раньше, чем игра открывает его сущностей (ждёт соседей), и последний загруженный «пуст» до следующих тиков — на этом иногда
     * падал {@link #outbreak}.
     */
    private static void whenLoaded(GameTestHelper h, BlockPos at, int chunks, Runnable then) {
        ServerLevel level = h.getLevel();
        force(level, at, chunks, true);
        h.startSequence().thenWaitUntil(() -> {
            for (int dx = -chunks; dx <= chunks; dx++) for (int dz = -chunks; dz <= chunks; dz++)
                h.assertTrue(level.isPositionEntityTicking(at.offset(dx * 16, 0, dz * 16)), "чанк ещё не готов: " + dx + ", " + dz);
        }).thenExecute(() -> {
            try {
                then.run();
            } finally {
                force(level, at, chunks, false);
            }
        });
    }

    private static List<OrionMachine> machines(ServerLevel level, BlockPos at, int r) {
        return level.getEntitiesOfClass(OrionMachine.class, new AABB(at).inflate(r));
    }

    // 1. Зомби-апокалипсис: двери, растущие волны
    @GameTest(template = "empty", batch = "events22_zombie")
    public static void zombieGrows(GameTestHelper h) {
        MinecraftServer server = clean(h);
        ServerLevel level = h.getLevel();
        ActiveEvent e = EventManager.start(server, EventKind.ZOMBIE, 6 * EventText.DAY, new CompoundTag()).event();
        h.assertTrue(e != null, "зомби запускаются");
        Zombie z = EntityType.ZOMBIE.create(level);
        z.moveTo(h.absolutePos(new BlockPos(2, 1, 2)).getCenter());
        ZombieEvent.arm(z);
        h.assertTrue(!VivaConfig.zombieBreakDoors() || z.canBreakDoors(), "зомби ивента ломают двери");
        h.assertTrue(ZombieEvent.extra(level, z, e) == 0, "в первый день лишних нет");
        EventManager.advance(server, 4 * EventText.DAY);
        int want = (int) (VivaConfig.zombieExtraPerDay() * 4);
        int made = ZombieEvent.extra(level, z, e);
        h.assertTrue(made >= want && made <= want + 1, "на 5-й день волна больше: " + made + " / " + want);
        level.getEntitiesOfClass(Zombie.class, new AABB(z.blockPosition()).inflate(8)).forEach(Zombie::discard);
        clean(h);
        h.succeed();
    }

    // 2. Атака босса: Джауза и Bosses'Rise по стадиям
    @GameTest(template = "empty", batch = "events22_boss")
    public static void bossStages(GameTestHelper h) {
        clean(h);
        h.assertTrue(BossType.byId("mech_titan") != null, "Джауза в списке боссов");
        boolean rise = net.neoforged.fml.ModList.get().isLoaded("block_factorys_bosses");
        for (String id : List.of("yeti", "sandworm", "underworld_knight", "infernal_dragon")) {
            h.assertTrue(VivaConfig.bossTypes().stream().anyMatch(l -> l.startsWith(id + "=block_factorys_bosses:")), "босс Bosses'Rise в конфиге: " + id);
            h.assertTrue((BossType.byId(id) != null) == rise, "без мода строка пропускается, с ним — работает: " + id);
        }
        List<String> two = RandomEvents.bossesForStage(2).stream().map(BossType::id).toList();
        h.assertTrue(two.contains("ravager") && (two.contains("yeti") || !rise) && !two.contains("mech_titan") && !two.contains("infernal_dragon"), "стадия 2: " + two);
        h.assertTrue(RandomEvents.bossesForStage(4).stream().anyMatch(t -> t.id().equals("mech_titan")), "стадия 4 — Джауза");
        h.assertTrue(RandomEvents.bossStage("нет_такого") == 1, "без строки — стадия 1");
        h.succeed();
    }

    // 3. Ядерный удар: отсчёт, щиты, взрыв, радиация, отмена ОРИОНом
    @GameTest(template = "empty", batch = "events22_nuke", timeoutTicks = 200)
    public static void nuke(GameTestHelper h) {
        MinecraftServer server = clean(h);
        ServerLevel level = h.getLevel();
        Orion.reset(server);
        BlockPos target = h.absolutePos(BlockPos.ZERO).offset(4000, 0, 4000);
        ActiveEvent e = NukeEvent.start(server, "viva_test", target, 1).event();
        h.assertTrue(e != null && NukeEvent.phase(e) == NukeEvent.COUNTDOWN && e.total() == EventText.DAY, "отсчёт на день");
        h.assertTrue(EventManager.hud(server).entries().stream().anyMatch(x -> x.kind().equals("nuke") && x.icon().equals("nuke")), "плашка удара");
        h.assertTrue(NukeEvent.start(server, "viva_test", target.offset(100, 0, 0), 1).error() != null, "второй удар сразу — отказ");
        // щиты у цели: малый греется на shieldHeat
        BlockPos shield = target.offset(10, 0, 10);
        Shields.set(level, shield, 1);
        NukeEvent.arm(server, e);
        h.assertTrue(Shields.takeHeat(level, shield) == VivaConfig.nukeShieldHeat(), "щит у цели нагрет");
        h.assertTrue(VivaConfig.nukeShieldHeat() * 0.25 >= VivaConfig.shieldHeatMax(), "средний щит перегреется (× 0,25)");
        Shields.clear(level, shield);
        h.assertTrue(NukeEvent.phase(e) == NukeEvent.DETONATING, "взведён");
        // игроки в зоне и вне её
        ServerPlayer inside = TestPlayers.player(h, new BlockPos(1, 1, 1));
        inside.setPos(target.getX() + 100, target.getY() + 80, target.getZ());
        ServerPlayer outside = TestPlayers.player(h, new BlockPos(1, 1, 1));
        outside.setPos(target.getX() + VivaConfig.nukeRadiationRadius() + 50, 100, target.getZ());
        h.runAfterDelay(10, () -> {
            h.assertTrue(NukeEvent.phase(e) == NukeEvent.FALLOUT && e.total() == VivaConfig.nukeFalloutDays() * EventText.DAY, "взрыв был — теперь радиация: " + NukeEvent.phase(e));
            h.assertTrue(EventManager.hud(server).entries().stream().anyMatch(x -> x.icon().equals("fallout")), "плашка радиации");
            h.assertTrue(NukeEvent.expose(e, inside) && !NukeEvent.expose(e, outside), "в зоне — задет, вне — нет");
            if (NukeEvent.radiationEffect() == null) {
                h.assertTrue(inside.hasEffect(MobEffects.POISON) && inside.hasEffect(MobEffects.WEAKNESS), "без Create Nuclear — своё отравление");
            } else {
                h.assertTrue(inside.hasEffect(NukeEvent.radiationEffect()), "радиация Create Nuclear");
            }
            h.assertTrue(NukeEvent.glob("createnuclear:*anti_radiation_*", "createnuclear:white_anti_radiation_helmet")
                    && !NukeEvent.glob("alexscaves:hazmat_*", "minecraft:iron_helmet"), "шаблоны защиты");
            // отмена программы ОРИОНа отменяет удар (до взрыва) и новый не даёт
            EventManager.stop(server, null);
            ActiveEvent next = NukeEvent.start(server, "viva_test", target, 1).event();
            Orion.cancel(server, "test");
            h.assertTrue(NukeEvent.start(server, "x", target.offset(500, 0, 0), 1).error() != null, "после отмены новый удар — отказ");
            h.runAfterDelay(2, () -> {
                h.assertTrue(!EventManager.isActive(server, EventKind.NUKE) && next.data().getBoolean("orion"), "программа отменена — удар отменён");
                Orion.reset(server);
                clean(h);
                h.succeed();
            });
        });
    }

    // 5. Заражение рядом: до Spore — заражённые машины
    @GameTest(template = "empty", batch = "events22_outbreak", timeoutTicks = 1200)
    public static void outbreak(GameTestHelper h) {
        whenLoaded(h, h.absolutePos(new BlockPos(1, 1, 1)), 3, () -> {
            MinecraftServer server = clean(h);
            ServerLevel level = h.getLevel();
            ServerPlayer p = TestPlayers.player(h, new BlockPos(1, 1, 1));
            boolean spore = OutbreakEvent.sporeOpen(server);
            h.assertTrue(spore == (ServerStage.get(server) >= VivaConfig.sporeOpenStage()), "Spore — по стадии");
            int n = OutbreakEvent.wave(p);
            if (!spore) {
                List<OrionMachine> got = machines(level, p.blockPosition(), VivaConfig.outbreakMaxDistance() + 4);
                h.assertTrue(n == VivaConfig.outbreakCount() && got.size() >= n && got.stream().allMatch(m -> m.machine().infected), "заражённые машины: " + n + " / " + got.size());
                h.assertTrue(got.stream().allMatch(m -> m.distanceTo(p) >= VivaConfig.outbreakMinDistance() - 3), "не вплотную к игроку");
                got.forEach(OrionMachine::discard);
            }
            h.assertTrue(EventManager.start(server, EventKind.OUTBREAK, EventText.DAY, new CompoundTag()).event() != null, "запускается");
            h.assertTrue(EventManager.start(server, EventKind.SPRING, 100, new CompoundTag()).error() != null, "весна и заражение — конфликт");
            clean(h);
            h.succeed();
        });
    }

    // 6. Фабрика заметила: тревога и волна, только при активной армии
    @GameTest(template = "empty", batch = "events22_noticed", timeoutTicks = 1200)
    public static void noticed(GameTestHelper h) {
        whenLoaded(h, h.absolutePos(new BlockPos(1, 1, 1)), 3, () -> {
            MinecraftServer server = clean(h);
            ServerLevel level = h.getLevel();
            Orion.reset(server);
            ServerPlayer p = TestPlayers.player(h, new BlockPos(1, 1, 1));
            if (!Army.isActive(server)) {
                h.assertTrue(NoticedEvent.start(server, p, 5).error() != null, "армия выключена — отказ");
                h.succeed();
                return;
            }
            Alarm.set(level, p.blockPosition(), 0);
            ActiveEvent e = NoticedEvent.start(server, p, 5).event();
            h.assertTrue(e != null && e.total() == 5 * 1200, "запущено на 5 минут");
            h.assertTrue(Alarm.get(level, p.blockPosition()) >= VivaConfig.noticedAlarm(), "тревога участка: " + Alarm.get(level, p.blockPosition()));
            h.assertTrue(NoticedEvent.start(server, p, 5).error() != null, "тот же игрок — отказ");
            h.assertTrue(!machines(level, p.blockPosition(), 96).isEmpty(), "волна вышла");
            Orion.cancel(server, "test");
            h.runAfterDelay(25, () -> {
                h.assertTrue(!EventManager.isActive(server, EventKind.NOTICED), "программа отменена — тревога снята");
                Orion.reset(server);
                Alarm.set(level, p.blockPosition(), 0);
                machines(level, p.blockPosition(), 128).forEach(OrionMachine::discard);
                clean(h);
                h.succeed();
            });
        });
    }

    // 8. Метеориты: кратер с рудой по стадии и пришельцами; над щитом — сгорает
    @GameTest(template = "empty", batch = "events22_meteor", timeoutTicks = 600)
    public static void meteor(GameTestHelper h) {
        MinecraftServer server = clean(h);
        ServerLevel level = h.getLevel();
        h.assertTrue(MeteorEvent.core(1).contains(Blocks.IRON_ORE) && !MeteorEvent.core(1).contains(Blocks.ANCIENT_DEBRIS), "стадия 1 — железо");
        h.assertTrue(MeteorEvent.core(3).contains(Blocks.ANCIENT_DEBRIS) && MeteorEvent.core(5).contains(Blocks.ANCIENT_DEBRIS), "стадия 3+ — обломки");
        BlockPos near = h.absolutePos(new BlockPos(2, 1, 2)).offset(0, 0, 40);
        // пришельцев ищем поиском сущностей: чанк должен быть открыт (тест падал, когда раскладка тестов сдвигала его на край загруженного)
        whenLoaded(h, near, 2, () -> meteorFalls(h, server, level, near));
    }

    private static void meteorFalls(GameTestHelper h, MinecraftServer server, ServerLevel level, BlockPos near) {
        BlockPos at = level.getHeightmapPos(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, near);
        h.assertTrue(MeteorEvent.impact(level, at), "упал");
        Block heart = level.getBlockState(at.below(2)).getBlock();
        h.assertTrue(MeteorEvent.core(ServerStage.get(server)).contains(heart), "сердце метеорита по стадии: " + heart);
        List<OrionMachine> aliens = machines(level, at, 8);
        h.assertTrue(aliens.size() == VivaConfig.meteorAliens() && aliens.stream().allMatch(m -> m.machine().infected), "пришельцы: " + aliens.size());
        aliens.forEach(OrionMachine::discard);
        // над щитом
        BlockPos shielded = at.offset(60, 0, 0);
        Shields.set(level, shielded, 1);
        h.assertTrue(!MeteorEvent.impact(level, shielded) && Shields.takeHeat(level, shielded) > 0, "о щит сгорел, щит нагрет");
        Shields.clear(level, shielded);
        // падение по таймеру
        ActiveEvent e = EventManager.start(server, EventKind.METEOR, EventText.DAY, new CompoundTag()).event();
        ServerPlayer p = TestPlayers.player(h, new BlockPos(1, 1, 1));
        loadAround(level, p.blockPosition(), 5);
        BlockPos fall = MeteorEvent.launch(e, level, p);
        h.assertTrue(fall != null && e.data().getList(MeteorEvent.FALLING, 10).size() == 1, "летит");
        h.runAfterDelay(MeteorEvent.FALL_TICKS + 5, () -> {
            h.assertTrue(e.data().getList(MeteorEvent.FALLING, 10).isEmpty(), "долетел");
            machines(level, fall, 10).forEach(OrionMachine::discard);
            clean(h);
            h.succeed();
        });
    }

    // 9. Полнолуние: луна полная, ночные мобы сильнее
    @GameTest(template = "empty", batch = "events22_fullmoon", timeoutTicks = 60)
    public static void fullMoon(GameTestHelper h) {
        MinecraftServer server = clean(h);
        ServerLevel level = h.getLevel();
        long before = level.getDayTime();
        level.setDayTime(2 * EventText.DAY + 18000);
        h.assertTrue(level.getMoonPhase() == 2, "без события — фаза 2: " + level.getMoonPhase());
        EventManager.start(server, EventKind.FULLMOON, EventText.DAY, new CompoundTag());
        h.runAfterDelay(2, () -> {
            h.assertTrue(level.getMoonPhase() == 0 && FullMoonEvent.night(level), "луна полная");
            Zombie z = EntityType.ZOMBIE.spawn(level, h.absolutePos(new BlockPos(2, 1, 2)), MobSpawnType.NATURAL);
            h.assertTrue(z != null && Math.abs(z.getMaxHealth() - 20 * VivaConfig.fullMoonHealth()) < 0.01, "ночной моб сильнее: " + (z == null ? null : z.getMaxHealth()));
            level.getEntitiesOfClass(Zombie.class, new AABB(z.blockPosition()).inflate(4)).forEach(Zombie::discard);
            clean(h);
            h.assertTrue(level.getMoonPhase() == 2, "событие кончилось — фаза снова 2");
            level.setDayTime(before);
            h.succeed();
        });
    }

    // 10. Вечный дождь / снег
    @GameTest(template = "empty", batch = "events22_weather", timeoutTicks = 60)
    public static void weather(GameTestHelper h) {
        MinecraftServer server = clean(h);
        ServerLevel level = h.getLevel();
        BlockPos pos = h.absolutePos(new BlockPos(1, 1, 1));
        boolean coldBefore = level.getBiome(pos).value().coldEnoughToSnow(pos);
        ActiveEvent e = WeatherEvent.start(server, true, 2).event();
        h.assertTrue(e != null && e.total() == 2 * EventText.DAY && EventManager.hud(server).entries().get(0).icon().equals("snow"), "снег на 2 дня");
        h.assertTrue(WeatherEvent.start(server, false, 2).error() != null, "дождь вместе со снегом — отказ");
        h.runAfterDelay(3, () -> {
            h.assertTrue(level.getLevelData().isRaining() && level.getBiome(pos).value().coldEnoughToSnow(pos), "идёт снег, везде холодно");
            h.assertTrue(level.getLevelData().isThundering() == WeatherEvent.storm(), "буря — только в режиме storm");
            clean(h);
            h.assertTrue(!level.getLevelData().isRaining() && level.getBiome(pos).value().coldEnoughToSnow(pos) == coldBefore, "кончилось — ясно, биом как был");
            WeatherEvent.start(server, false, 1);
            h.runAfterDelay(3, () -> {
                h.assertTrue(level.getLevelData().isRaining() && !WeatherEvent.snowEverywhere, "дождь — без снега");
                clean(h);
                h.succeed();
            });
        });
    }

    // команды и случайный запуск
    @GameTest(template = "empty", batch = "events22_commands")
    public static void commandsAndRandom(GameTestHelper h) {
        MinecraftServer server = clean(h);
        Orion.reset(server);
        var src = server.createCommandSourceStack().withSuppressedOutput();
        var dispatcher = server.getCommands().getDispatcher();
        try {
            h.assertTrue(dispatcher.execute("viva admin event start weather snow 3", src) == 1, "weather snow");
            h.assertTrue(dispatcher.execute("viva admin event start fullmoon", src) == 1 && dispatcher.execute("viva admin event start meteor 2", src) == 1
                    && dispatcher.execute("viva admin event start outbreak", src) == 1, "луна, метеориты, заражение");
            h.assertTrue(dispatcher.execute("viva admin event start nuke here 2", src) == 1, "nuke here");
            h.assertTrue(dispatcher.execute("viva admin event list", src) == 5, "список из пяти");
            h.assertTrue(dispatcher.execute("viva admin event stop all", src) == 5, "остановлены");
        } catch (com.mojang.brigadier.exceptions.CommandSyntaxException e) {
            h.fail("команда не разобрана: " + e.getMessage());
        }
        h.assertTrue(dispatcher.parse("viva admin event start nuke Steve 3", src).getExceptions().isEmpty(), "nuke <игрок> разбирается");
        h.assertTrue(dispatcher.parse("viva admin event start noticed @p 10", src).getExceptions().isEmpty(), "noticed разбирается");
        EventManager.Started s = RandomEvents.start(server, StoryEvents.Spec.parse("weather:snow"), h.getLevel().random);
        h.assertTrue(s != null && s.event() != null && s.event().data().getBoolean(WeatherEvent.SNOW), "запуск без оператора: вечный снег");
        clean(h);
        h.succeed();
    }
}
