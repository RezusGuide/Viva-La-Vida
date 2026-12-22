package dev.rezus.vivacore.zhiva;

import dev.rezus.vivacore.VivaConfig;
import dev.rezus.vivacore.VivaCore;
import dev.rezus.vivacore.VivaRegistries;
import dev.rezus.vivacore.events.EventData;
import dev.rezus.vivacore.events.EventKind;
import dev.rezus.vivacore.events.EventManager;
import dev.rezus.vivacore.gametest.TestPlayers;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Близость с Живой и окно реплик (задача 19, п. 11–12; номера в «09 Тесты» нет). */
@GameTestHolder(VivaCore.MOD_ID)
@PrefixGameTestTemplate(false)
public final class ZhivaBondGameTests {
    private ZhivaBondGameTests() {}

    private static void check(GameTestHelper h, boolean ok, String what) {
        if (!ok) h.fail(what);
    }

    private static void state(ServerPlayer p, ZhivaState s) {
        p.setData(VivaRegistries.ZHIVA, p.getData(VivaRegistries.ZHIVA).withState(s));
    }

    /** Уровни по порогам конфига, набор портретов по состоянию и выбору игрока. */
    @GameTest(template = "empty", batch = "zhiva_bond")
    public static void bondLevels(GameTestHelper h) {
        var levels = VivaConfig.bondLevels();
        int first = levels.get(0), second = levels.get(1), last = levels.get(levels.size() - 1);
        check(h, ZhivaCloseness.level(0) == 0 && ZhivaCloseness.level(first - 1) == 0, "до первого порога — уровень 0");
        check(h, ZhivaCloseness.level(first) == 1 && ZhivaCloseness.level(second) == 2, "пороги 1 и 2");
        check(h, ZhivaCloseness.level(last + 1000) == levels.size(), "выше последнего порога — последний уровень");
        check(h, ZhivaCloseness.nextThreshold(first) == second && ZhivaCloseness.nextThreshold(last) == -1, "следующий порог");
        check(h, ZhivaCloseness.look(ZhivaState.IMPLANTED, false).equals("before"), "до правды — старые портреты");
        check(h, ZhivaCloseness.look(ZhivaState.REVEALED, false).equals("after"), "после правды — новые");
        check(h, ZhivaCloseness.look(ZhivaState.REVEALED, true).equals("before"), "игрок вернул старый облик");
        h.succeed();
    }

    /** Очки копятся всегда; пока имплант вынут — монет нет; с Живой — монеты до дневного лимита. */
    @GameTest(template = "empty", batch = "zhiva_bond")
    public static void bondPointsCoinsSilence(GameTestHelper h) {
        String oldItem = VivaConfig.bondCoinItem();
        int oldCap = VivaConfig.bondCoinDailyCap(), oldPer = VivaConfig.bondCoinsPerLevel(), oldLevel = VivaConfig.bondCoinLevel();
        try {
            VivaConfig.BOND_COIN_ITEM.set("minecraft:gold_nugget");
            VivaConfig.BOND_COIN_LEVEL.set(1);
            VivaConfig.BOND_COINS_PER_LEVEL.set(2);
            VivaConfig.BOND_COIN_DAILY_CAP.set(3);
            ServerPlayer p = TestPlayers.player(h);
            int first = VivaConfig.bondLevels().get(0), per = VivaConfig.bondPointsPerKnowledge();
            p.setData(VivaRegistries.ZHIVA_BOND, ZhivaBond.DEFAULT.withPoints(first));
            state(p, ZhivaState.REMOVED);
            ZhivaCloseness.onLearned(p, dev.rezus.vivacore.knowledge.Knowledge.Kind.SKILL);
            check(h, ZhivaCloseness.bond(p).points() == first + per, "очки копятся и без импланта");
            check(h, p.getInventory().countItem(Items.GOLD_NUGGET) == 0, "без импланта монет нет");
            check(h, !ZhivaCloseness.gift(p), "без импланта подарков нет");
            state(p, ZhivaState.IMPLANTED);
            ZhivaCloseness.onLearned(p, dev.rezus.vivacore.knowledge.Knowledge.Kind.SKILL);
            check(h, p.getInventory().countItem(Items.GOLD_NUGGET) == 2, "уровень 1 × 2 монеты");
            ZhivaCloseness.onLearned(p, dev.rezus.vivacore.knowledge.Knowledge.Kind.SKILL);
            check(h, p.getInventory().countItem(Items.GOLD_NUGGET) == 3, "дневной лимит 3");
            ZhivaCloseness.onLearned(p, dev.rezus.vivacore.knowledge.Knowledge.Kind.SKILL);
            check(h, p.getInventory().countItem(Items.GOLD_NUGGET) == 3, "сверх лимита — ничего");
            check(h, ZhivaCloseness.bond(p).points() == first + 4 * per, "все четыре знания засчитаны");
            h.succeed();
        } finally {
            VivaConfig.BOND_COIN_ITEM.set(oldItem);
            VivaConfig.BOND_COIN_DAILY_CAP.set(oldCap);
            VivaConfig.BOND_COINS_PER_LEVEL.set(oldPer);
            VivaConfig.BOND_COIN_LEVEL.set(oldLevel);
        }
    }

    /** Подарок: только с уровня giftLevel, раз в игровой день, из таблицы vivacore:zhiva/gift_N. */
    @GameTest(template = "empty", batch = "zhiva_bond")
    public static void bondGiftDaily(GameTestHelper h) {
        ServerPlayer p = TestPlayers.player(h);
        state(p, ZhivaState.REVEALED);
        var levels = VivaConfig.bondLevels();
        int gl = VivaConfig.bondGiftLevel();
        if (gl > 1) {
            p.setData(VivaRegistries.ZHIVA_BOND, ZhivaBond.DEFAULT.withPoints(levels.get(gl - 2)));
            check(h, !ZhivaCloseness.gift(p), "ниже уровня подарка — ничего");
        }
        p.setData(VivaRegistries.ZHIVA_BOND, ZhivaBond.DEFAULT.withPoints(levels.get(levels.size() - 1)));
        // таблица может выкинуть пустой бросок — несколько попыток в разные «дни»
        boolean got = false;
        for (int i = 0; i < 8 && !got; i++) {
            p.setData(VivaRegistries.ZHIVA_BOND, ZhivaCloseness.bond(p).withGiftDay(-1));
            got = ZhivaCloseness.gift(p);
        }
        check(h, got, "подарок выдан");
        boolean empty = true;
        for (int i = 0; i < p.getInventory().getContainerSize(); i++) if (!p.getInventory().getItem(i).isEmpty()) empty = false;
        check(h, !empty, "подарок в инвентаре");
        check(h, !ZhivaCloseness.gift(p), "второй раз за день — нет");
        h.succeed();
    }

    /** Предупреждение перед ивентом: ниже уровня и без импланта — молчит; с уровнем — говорит, антиспам по ключу. */
    @GameTest(template = "empty", batch = "zhiva_bond")
    public static void bondWarnBeforeEvent(GameTestHelper h) {
        ServerPlayer p = TestPlayers.player(h);
        state(p, ZhivaState.IMPLANTED);
        int need = VivaConfig.bondWarnLevel();
        p.setData(VivaRegistries.ZHIVA_BOND, ZhivaBond.DEFAULT.withPoints(need <= 1 ? 0 : VivaConfig.bondLevels().get(need - 2)));
        check(h, need == 0 || !ZhivaCloseness.warn(p, "zombie", 5), "ниже уровня — без предупреждения");
        p.setData(VivaRegistries.ZHIVA_BOND, ZhivaBond.DEFAULT.withPoints(VivaConfig.bondLevels().get(Math.max(0, need - 1))));
        state(p, ZhivaState.REMOVED);
        check(h, !ZhivaCloseness.warn(p, "zombie", 5), "без импланта — молчит");
        state(p, ZhivaState.IMPLANTED);
        check(h, ZhivaCloseness.warn(p, "zombie", 5), "с уровнем — предупредила");
        check(h, !ZhivaCloseness.warn(p, "zombie", 5), "та же фраза сразу — антиспам");
        ZhivaVoice.forget(p.getUUID());
        h.succeed();
    }

    /** /viva admin event delay: запуск откладывается и сохраняется командой. */
    @GameTest(template = "empty", batch = "zhiva_bond")
    public static void eventDelayScheduled(GameTestHelper h) {
        var server = h.getLevel().getServer();
        EventData data = EventData.get(server);
        int before = data.pending().size();
        EventManager.delay(server, EventKind.SPRING, "2", 5);
        var added = data.pending().stream().filter(p -> p.command().equals("viva admin event start spring 2")).findFirst().orElse(null);
        check(h, data.pending().size() == before + 1 && added != null, "отложенный запуск записан");
        check(h, added.at() - server.overworld().getGameTime() == 5 * 1200L, "через 5 минут");
        data.unschedule(added);
        h.succeed();
    }
}
