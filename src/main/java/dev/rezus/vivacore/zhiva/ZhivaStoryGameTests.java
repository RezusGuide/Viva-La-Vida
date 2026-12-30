package dev.rezus.vivacore.zhiva;

import dev.rezus.vivacore.VivaConfig;
import dev.rezus.vivacore.VivaCore;
import dev.rezus.vivacore.VivaRegistries;
import dev.rezus.vivacore.events.Defence;
import dev.rezus.vivacore.gametest.TestPlayers;
import dev.rezus.vivacore.journal.Journal;
import dev.rezus.vivacore.orion.Orion;
import dev.rezus.vivacore.stage.ServerStage;
import dev.rezus.vivacore.structures.Structures;
import java.util.List;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.locale.Language;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Жива с первой минуты, голос после правды, финал (docs/lore/new-texts.md; номеров в «09 Тесты» нет). */
@GameTestHolder(VivaCore.MOD_ID)
@PrefixGameTestTemplate(false)
public final class ZhivaStoryGameTests {
    private ZhivaStoryGameTests() {}

    private static final String BATCH = "zhiva_story";

    private static void with(GameTestHelper h, int stage, Runnable body) {
        MinecraftServer server = h.getLevel().getServer();
        int was = ServerStage.get(server);
        Orion.reset(server);
        Structures.setNexusDestroyed(server, false);
        ServerStage.set(server, stage);
        try {
            body.run();
        } finally {
            ServerStage.set(server, was);
            Orion.reset(server);
            Structures.setNexusDestroyed(server, false);
        }
        h.succeed();
    }

    /** Секунды игрока: сразу, без ожидания. */
    private static void seconds(ServerPlayer p, int n) {
        for (int i = 0; i < n; i++) ZhivaStory.tick(p);
    }

    private static boolean said(ServerPlayer p, String key) {
        return ZhivaStory.memory(p).said().contains(key);
    }

    /** Первая реплика — через несколько секунд, по одной, с паузой; помнит после перезахода; стадия — когда открылась. */
    @GameTest(template = "empty", batch = BATCH)
    public static void speaksFromFirstMinute(GameTestHelper h) {
        with(h, 2, () -> {
            MinecraftServer server = h.getLevel().getServer();
            ServerPlayer p = TestPlayers.player(h);
            ZhivaStory.login(p, 1000);
            seconds(p, 3);
            h.assertTrue(!said(p, "first.wake") && said(p, "stage.2"), "первые секунды молчит; прошлая стадия — не новость");
            seconds(p, 5);
            h.assertTrue(said(p, "first.wake"), "проснулся — первые слова");
            ServerStage.set(server, 3);
            ZhivaStory.session(p).due.put("first.house", 0);
            seconds(p, VivaConfig.zhivaGapSeconds() - 5);
            h.assertTrue(!said(p, "first.house") && !said(p, "stage.3"), "пауза между репликами");
            seconds(p, 6);
            h.assertTrue(said(p, "first.house") && !said(p, "stage.3"), "по одной: сперва повод, потом стадия");
            seconds(p, VivaConfig.zhivaGapSeconds() + 1);
            h.assertTrue(said(p, "stage.3"), "стадия 3 открылась — реплика");
            var tag = ZhivaMemory.CODEC.encodeStart(NbtOps.INSTANCE, ZhivaStory.memory(p)).getOrThrow();
            h.assertTrue(ZhivaMemory.CODEC.parse(NbtOps.INSTANCE, tag).getOrThrow().equals(ZhivaStory.memory(p)), "сохраняется");
            h.assertTrue(p.saveWithoutId(new CompoundTag()).toString().contains("first.wake"), "лежит у игрока");
        });
    }

    /** Без импланта молчит, и реплика ждёт; вернулась — говорит сама; ОРИОН и Нексус — по разу. */
    @GameTest(template = "empty", batch = BATCH)
    public static void silentWithoutImplantThenFinale(GameTestHelper h) {
        with(h, 4, () -> {
            MinecraftServer server = h.getLevel().getServer();
            ServerPlayer p = TestPlayers.player(h);
            ZhivaStory.login(p, 1000);
            seconds(p, 10);
            h.assertTrue(Zhiva.onCouch(p) && said(p, "couch.silence"), "после кушетки");
            Zhiva.removeImplant(p);
            Orion.cancel(server, "test");
            seconds(p, VivaConfig.zhivaGapSeconds() * 3);
            h.assertTrue(!said(p, "orion.cancelled"), "без импланта молчит");
            h.assertTrue(Zhiva.insertChip(p) == Zhiva.Result.OK && said(p, "return"), "чип вернулся — «темно было»");
            seconds(p, VivaConfig.zhivaGapSeconds() + 2);
            h.assertTrue(said(p, "orion.cancelled"), "и про ОРИОН теперь скажет");
            Structures.setNexusDestroyed(server, true);
            seconds(p, VivaConfig.zhivaGapSeconds() + 2);
            h.assertTrue(said(p, "nexus.destroyed"), "Нексус");
            ServerPlayer late = TestPlayers.player(h);
            seconds(late, 2);
            h.assertTrue(said(late, "orion.cancelled") && said(late, "nexus.destroyed"), "кто пришёл позже, тому это не новость");
        });
    }

    /** Мир, где конец войны объявили до финала обороны: в настоящем конце слова звучат снова, полученное остаётся. */
    @GameTest(template = "empty", batch = BATCH)
    public static void earlyFinaleIsToldAgain(GameTestHelper h) {
        with(h, 4, () -> {
            MinecraftServer server = h.getLevel().getServer();
            Orion.cancel(server, "test");
            Structures.setNexusDestroyed(server, true);
            Journal.Entry entry = Journal.entries().stream().filter(e -> e.source().equals(Journal.FINALE)).findFirst().orElseThrow();
            try {
                // память, как её оставила прошлая версия: всё сказано, отметки новой версии нет
                ServerPlayer p = TestPlayers.player(h), away = TestPlayers.player(h), calm = TestPlayers.player(h);
                for (ServerPlayer o : List.of(p, away)) {
                    old(o, "met", "first.wake", "orion.cancelled", "nexus.destroyed", "finale.earth", "elder.finale", "elder.orion", "elder.nexus");
                    Journal.open(o, entry);
                }
                old(calm, "met", "first.wake", "orion.cancelled", "elder.orion"); // код введён, Прото-разум ещё жив
                Defence.setOver(server, false);
                seconds(p, 3);
                seconds(calm, 3);
                h.assertTrue(!said(p, "finale.earth") && !said(p, "elder.finale"), "о победе сказали рано — забыто");
                h.assertTrue(said(p, "orion.cancelled") && said(p, "nexus.destroyed") && said(p, "elder.orion"), "остальное помнит");
                h.assertTrue(Journal.opened(p).contains(entry.id()), "запись осталась");
                h.assertTrue(ZhivaStory.elderEarly(p) && said(p, "peace.early") && !ZhivaStory.elderEarly(calm) && !said(calm, "peace.early"), "кому говорили — помнит");
                h.assertTrue(!Defence.underway(server), "машин ещё нет — староста молчит");
                h.assertTrue(said(calm, "orion.cancelled") && !ZhivaStory.earlyFinale(calm), "кому не объявляли, тому нечего возвращать");
                Defence.setOver(server, true);
                h.assertTrue(ZhivaStory.earlyFinale(p) && !ZhivaStory.earlyFinale(p), "о записи напомним один раз");
                ZhivaStory.first(p, "finale.earth");
                seconds(p, 3);
                h.assertTrue(said(p, "finale.earth"), "второй раз не забывает");
                seconds(away, 3); // пропустил всю оборону
                h.assertTrue(!said(away, "elder.finale") && ZhivaStory.earlyFinale(away), "кого не было, тот тоже услышит");
                ServerPlayer fresh = TestPlayers.player(h);
                seconds(fresh, 3);
                h.assertTrue(said(fresh, "finale.earth"), "новичку после победы это не новость");
            } finally {
                Defence.setOver(server, false);
            }
        });
    }

    private static void old(ServerPlayer p, String... said) {
        ZhivaMemory m = ZhivaMemory.EMPTY;
        for (String k : said) m = m.with(k);
        p.setData(VivaRegistries.ZHIVA_MEMORY, m);
    }

    /** «Тебя не было» — после трёх суток, снова и снова; усталость сбрасывают сон и еда. */
    @GameTest(template = "empty", batch = BATCH)
    public static void comesBackAndTires(GameTestHelper h) {
        with(h, 1, () -> {
            ServerPlayer p = TestPlayers.player(h);
            long day = 86_400_000L, t = 100 * day;
            ZhivaStory.login(p, t);
            h.assertTrue(!ZhivaStory.session(p).due.containsKey("back"), "первый вход");
            ZhivaStory.login(p, t + 2 * day);
            h.assertTrue(!ZhivaStory.session(p).due.containsKey("back"), "двое суток — рано");
            ZhivaStory.login(p, t + 2 * day + VivaConfig.zhivaBackDays() * day);
            h.assertTrue(ZhivaStory.session(p).due.containsKey("back"), "трое суток");
            ZhivaStory.Session s = ZhivaStory.session(p);
            for (String k : List.of("first.wake", "first.outside", "first.night", "first.name", "first.friend")) ZhivaStory.first(p, k);
            s.due.clear();
            s.awake = VivaConfig.zhivaWorkHours() * 3600 - 1;
            h.assertTrue(!"long_work".equals(ZhivaStory.next(p, s)), "рано");
            s.awake++;
            h.assertTrue("long_work".equals(ZhivaStory.next(p, s)), "два часа без сна и еды");
            ZhivaStory.slept(p);
            h.assertTrue(s.awake == 0 && s.due.containsKey("first.house"), "поспал — счёт заново, «теперь есть куда возвращаться»");
        });
    }

    /** После правды — ключ с .after, если он есть; у каждого уровня близости свои слова. Все тексты на месте. */
    @GameTest(template = "empty", batch = BATCH)
    public static void voiceAfterTruth(GameTestHelper h) {
        var lang = Language.getInstance();
        for (String k : List.of("event.nuke", "event.outbreak", "event.noticed", "event.army", "event.fullmoon", "bond.warn.noticed", "bond.warn.nuke", "orion.cancelled")) {
            String key = "vivacore.zhiva." + k;
            h.assertTrue(ZhivaVoice.voice(ZhivaState.REVEALED, key).equals(key + ".after") && ZhivaVoice.voice(ZhivaState.IMPLANTED, key).equals(key), key);
        }
        h.assertTrue(ZhivaVoice.voice(ZhivaState.REVEALED, "vivacore.zhiva.event.meteor").equals("vivacore.zhiva.event.meteor"), "нет .after — прежние слова");
        for (String k : List.of("first.wake", "first.outside", "first.name", "first.night", "first.house", "first.death", "first.friend", "first.village", "back",
                "long_work", "quiet", "stage.2", "stage.3", "stage.4", "stage.5", "couch.silence", "terminal.last_words", "return", "gift.confession",
                "nexus.destroyed", "finale.earth", "finale.earth.again", "defence.omen.again", "bond.level")) h.assertTrue(lang.has("vivacore.zhiva." + k), "нет текста " + k);
        for (int i = 1; i <= VivaConfig.BOND_LEVELS.getDefault().size(); i++) {
            h.assertTrue(ZhivaCloseness.levelWords(ZhivaState.IMPLANTED, i) != null, "нет слов уровня " + i);
        }
        h.assertTrue(ZhivaCloseness.levelWords(ZhivaState.REVEALED, 5).endsWith(".5.after") && ZhivaCloseness.levelWords(ZhivaState.IMPLANTED, 50) == null, "уровень 5 после правды — свои слова");
        ServerPlayer p = TestPlayers.player(h);
        p.setData(VivaRegistries.ZHIVA_BOND, ZhivaBond.DEFAULT.withPoints(1000));
        Zhiva.setState(p, ZhivaState.REVEALED);
        h.assertTrue(ZhivaCloseness.giveNow(p) && said(p, "gift.confession"), "первый подарок после правды — признание");
        h.succeed();
    }

    /** Лицо Живы совпадает со смыслом слов (inbox писателя 22.12): намёк уровня 5, пульс, Орион, признание. */
    @GameTest(template = "empty", batch = BATCH)
    public static void zhivaFacesMatchWords(GameTestHelper h) {
        h.assertTrue(ZhivaCloseness.levelOccasion(5).equals("worried") && ZhivaCloseness.levelOccasion(2).equals("happy"), "уровень 5 — грусть, другие — радость");
        h.assertTrue(ZhivaVoice.sayOccasion(ZhivaHelp.LOW_HEALTH).equals("fear") && ZhivaVoice.sayOccasion("vivacore.zhiva.phrase.raid_incoming").equals("care"), "низкое здоровье — страх");
        h.assertTrue(ZhivaStory.occasion("orion.cancelled").equals("care"), "Орион отменён — грусть");
        h.succeed();
    }
}
