package dev.rezus.vivacore.events;

import dev.rezus.vivacore.VivaConfig;
import dev.rezus.vivacore.VivaCore;
import dev.rezus.vivacore.army.Army;
import dev.rezus.vivacore.gametest.TestPlayers;
import dev.rezus.vivacore.knowledge.Knowledge;
import dev.rezus.vivacore.knowledge.Learning;
import dev.rezus.vivacore.knowledge.TestKnowledge;
import dev.rezus.vivacore.orion.Orion;
import java.util.List;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** События по порогам знаний (задача 23, п. 1; номеров в «09 Тесты» нет): порог → первый раз, пауза, перезапуск, пул, армия. */
@GameTestHolder(VivaCore.MOD_ID)
@PrefixGameTestTemplate(false)
public final class StoryGameTests {
    private StoryGameTests() {}

    private static final String BATCH = "story_events";

    private static void with(GameTestHelper h, int stage, List<String> table, List<Knowledge> list, Runnable body) {
        MinecraftServer server = h.getLevel().getServer();
        EventManager.stop(server, null);
        Orion.reset(server);
        StoryData.get(server).reset();
        List<? extends String> was = VivaConfig.storyTable();
        boolean army = VivaConfig.armyEnabled();
        VivaConfig.STORY_TABLE.set(table);
        StoryEvents.inTests = true;
        try {
            TestKnowledge.with(server, stage, list, body);
        } finally {
            StoryEvents.inTests = false;
            VivaConfig.STORY_TABLE.set(was);
            VivaConfig.ARMY_ENABLED.set(army);
            EventManager.stop(server, null);
            StoryData.get(server).reset();
        }
        h.succeed();
    }

    /** Порог → предупреждение и отложенный старт → событие один раз; после перезапуска «первый раз» не повторяется. */
    @GameTest(template = "empty", batch = BATCH)
    public static void thresholdStartsOnce(GameTestHelper h) {
        Knowledge a = TestKnowledge.of("a", 2, "minecraft:bread"), b = TestKnowledge.of("b", 2, "minecraft:bow"),
                c = TestKnowledge.of("c", 2, "minecraft:apple"), d = TestKnowledge.of("d", 2, "minecraft:stick");
        with(h, 2, List.of("2|50|weather:snow|weather:snow", "3|0|meteor|meteor"), List.of(a, b, c, d), () -> {
            MinecraftServer server = h.getLevel().getServer();
            ServerPlayer p = TestPlayers.player(h);
            StoryData data = StoryData.get(server);
            Learning.learn(p, a);
            h.assertTrue(data.pending == null, "25 % — рано");
            Learning.learn(p, b);
            h.assertTrue("weather:snow".equals(data.pending), "50 % — событие отложено, а не сразу: " + data.pending);
            h.assertTrue(data.pendingAt == server.overworld().getGameTime() + VivaConfig.storyWarnMinutes() * 1200L, "через warnMinutes");
            h.assertTrue(!EventManager.isActive(server, EventKind.WEATHER), "ещё не началось");
            // перезапуск, пока событие отложено
            StoryData loaded = StoryData.load(data.save(new CompoundTag(), server.registryAccess()), server.registryAccess());
            h.assertTrue("weather:snow".equals(loaded.pending) && loaded.pendingAt == data.pendingAt && loaded.pendingKey.equals(data.pendingKey), "отложенное сохраняется");
            StoryEvents.launch(server);
            h.assertTrue(EventManager.isActive(server, EventKind.WEATHER) && data.done.contains("2/weather:snow"), "началось, «первый раз» засчитан");
            EventManager.stop(server, null);
            loaded = StoryData.load(data.save(new CompoundTag(), server.registryAccess()), server.registryAccess());
            h.assertTrue(loaded.done.equals(data.done) && loaded.pending == null, "после перезапуска помним, что «первый раз» был");
            data.lastEventDay = -1;
            Learning.learn(p, c);
            StoryEvents.check(server);
            h.assertTrue(data.pending == null, "второй раз «по сюжету» не запускается (и стадия 3 ещё закрыта): " + data.pending);
        });
    }

    /** Пауза: пороги и отложенное ждут, resume — предупреждает заново. Команды. */
    @GameTest(template = "empty", batch = BATCH)
    public static void pauseHolds(GameTestHelper h) {
        Knowledge a = TestKnowledge.of("a", 2, "minecraft:bread");
        with(h, 2, List.of("2|50|meteor|meteor"), List.of(a), () -> {
            MinecraftServer server = h.getLevel().getServer();
            var src = server.createCommandSourceStack().withSuppressedOutput();
            var run = server.getCommands().getDispatcher();
            StoryData data = StoryData.get(server);
            try {
                h.assertTrue(run.execute("viva admin event pause", src) == 1 && run.execute("viva admin event pause", src) == 0, "пауза — один раз");
                Learning.learn(TestPlayers.player(h), a);
                h.assertTrue(data.pending == null, "на паузе порог ждёт");
                h.assertTrue(run.execute("viva admin event resume", src) == 1 && "meteor".equals(data.pending), "после паузы — отложено");
                h.assertTrue(run.execute("viva admin event story", src) == 1, "таблица порогов");
                run.execute("viva admin event pause", src);
                data.pendingAt = 0;
                run.execute("viva admin event resume", src);
                h.assertTrue(data.pendingAt > server.overworld().getGameTime(), "после паузы время на подготовку — заново");
                run.execute("viva admin event pause", src);
                h.assertTrue(run.execute("viva admin event start weather rain 1", src) == 1, "ручной запуск на паузе работает");
            } catch (com.mojang.brigadier.exceptions.CommandSyntaxException e) {
                h.fail("команда не разобрана: " + e.getMessage());
            }
        });
    }

    /** Пул: только бывшие «первые разы», пауза в днях, минимум игроков, не больше одного большого сразу. */
    @GameTest(template = "empty", batch = BATCH)
    public static void dailyRoll(GameTestHelper h) {
        with(h, 2, List.of("1|0|fullmoon|fullmoon*0", "2|0|zombie|zombie,bloodmoon", "2|0|meteor|meteor"), List.of(), () -> {
            MinecraftServer server = h.getLevel().getServer();
            StoryData data = StoryData.get(server);
            RandomSource sure = new net.minecraft.world.level.levelgen.SingleThreadedRandomSource(7) {
                @Override
                public double nextDouble() {
                    return 0;
                }
            };
            int players = VivaConfig.storyMinPlayers();
            h.assertTrue(StoryEvents.pick(server, sure) == null, "пул пуст, пока «первых разов» не было");
            data.done.add("1/fullmoon");
            data.done.add("2/zombie");
            for (int i = 0; i < 40; i++) {
                String k = StoryEvents.pick(server, RandomSource.create(i)).kind();
                h.assertTrue(k.equals("zombie") || k.equals("bloodmoon"), "метеоритов ещё не было, вес луны 0: " + k);
            }
            h.assertTrue(!StoryEvents.roll(server, sure, players - 1), "игроков мало");
            long day = dev.rezus.vivacore.zhiva.ZhivaCloseness.day(server);
            data.lastEventDay = day;
            h.assertTrue(!StoryEvents.roll(server, sure, players), "событие было сегодня");
            data.lastEventDay = day - VivaConfig.storyGapDays();
            EventManager.start(server, EventKind.METEOR, 100, new CompoundTag());
            h.assertTrue(!StoryEvents.roll(server, sure, players), "идёт другое большое");
            EventManager.stop(server, null);
            h.assertTrue(StoryEvents.roll(server, sure, players) && "zombie".equals(data.pending) && data.pendingKey.isEmpty(), "бросок удачный: " + data.pending);
            h.assertTrue(!StoryEvents.roll(server, sure, players), "одно уже ждёт");
            EventManager.start(server, EventKind.METEOR, 100, new CompoundTag());
            StoryEvents.launch(server);
            h.assertTrue(data.pending != null && !EventManager.isActive(server, EventKind.ZOMBIE), "отложенное ждёт конца большого");
            EventManager.stop(server, null);
            StoryEvents.launch(server);
            h.assertTrue(EventManager.isActive(server, EventKind.ZOMBIE), "дождалось");
        });
    }

    /** Стадия 4: армия включается сама один раз; «Фабрика заметила» до этого порога работает и при выключенной армии. */
    @GameTest(template = "empty", batch = BATCH)
    public static void armyWakesItself(GameTestHelper h) {
        with(h, 4, List.of("4|0|army|"), List.of(), () -> {
            MinecraftServer server = h.getLevel().getServer();
            StoryData data = StoryData.get(server);
            VivaConfig.ARMY_ENABLED.set(false);
            CompoundTag wake = new CompoundTag();
            wake.putBoolean(NoticedEvent.WAKE, true);
            h.assertTrue(!Army.isActive(server), "армия выключена");
            EventManager.start(server, EventKind.NOTICED, 100, wake);
            h.assertTrue(Army.isActive(server) && !VivaConfig.armyEnabled(), "на время «Фабрика заметила» армия действует");
            EventManager.stop(server, null);
            h.assertTrue(!Army.isActive(server), "потом снова спит");
            StoryEvents.check(server);
            h.assertTrue(Army.isActive(server) && data.done.contains("4/army"), "порог — армия включена");
            VivaConfig.ARMY_ENABLED.set(false); // выключил оператор
            StoryEvents.check(server);
            h.assertTrue(!Army.isActive(server), "сама второй раз не включается");
            // таблица по умолчанию разбирается целиком
            for (String line : VivaConfig.STORY_TABLE.getDefault()) h.assertTrue(StoryEvents.Row.parse(line) != null, "строка не разобрана: " + line);
            h.assertTrue(VivaConfig.STORY_TABLE.getDefault().contains("4|55|boss:mech_titan|boss:mech_titan"), "у Джаузы свой первый раз");
        });
    }
}
