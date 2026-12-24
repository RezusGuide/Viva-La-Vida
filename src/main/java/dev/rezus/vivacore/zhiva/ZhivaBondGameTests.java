package dev.rezus.vivacore.zhiva;

import dev.rezus.vivacore.VivaConfig;
import dev.rezus.vivacore.VivaCore;
import dev.rezus.vivacore.VivaRegistries;
import dev.rezus.vivacore.events.EventData;
import dev.rezus.vivacore.events.EventKind;
import dev.rezus.vivacore.events.EventManager;
import dev.rezus.vivacore.gametest.TestPlayers;
import dev.rezus.vivacore.knowledge.Knowledge;
import dev.rezus.vivacore.knowledge.KnowledgeManager;
import dev.rezus.vivacore.knowledge.TestKnowledge;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.util.List;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.world.item.ItemStack;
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

    private static void played(ServerPlayer p, long ticks) {
        p.getStats().setValue(p, Stats.CUSTOM.get(Stats.PLAY_TIME), (int) ticks);
    }

    private static final int MINUTE = 1200;

    /** Очки копятся всегда; пока имплант вынут — монет нет; с Живой — монеты до предела за час игры, свой у каждой стадии. */
    @GameTest(template = "empty", batch = "zhiva_bond")
    public static void bondPointsCoinsSilence(GameTestHelper h) {
        String oldItem = VivaConfig.bondCoinItem();
        try {
            VivaConfig.BOND_COIN_ITEM.set("minecraft:gold_nugget");
            ServerPlayer p = TestPlayers.player(h);
            played(p, 500 * MINUTE);
            int second = VivaConfig.bondLevels().get(1), per = VivaConfig.bondPointsPerKnowledge();
            p.setData(VivaRegistries.ZHIVA_BOND, ZhivaBond.DEFAULT.withPoints(second));
            state(p, ZhivaState.REMOVED);
            TestKnowledge.with(p.server, 1, List.of(), () -> {
                ZhivaCloseness.onLearned(p, Knowledge.Kind.SKILL);
                check(h, ZhivaCloseness.bond(p).points() == second + per, "очки копятся и без импланта");
                check(h, nuggets(p) == 0, "без импланта монет нет");
                check(h, !ZhivaCloseness.giveNow(p), "без импланта подарков нет");
                state(p, ZhivaState.IMPLANTED);
                ZhivaCloseness.onLearned(p, Knowledge.Kind.SKILL);
                check(h, nuggets(p) == 2, "уровень 2 × 1 монета: " + nuggets(p));
                for (int i = 0; i < 20; i++) ZhivaCloseness.onLearned(p, Knowledge.Kind.ENCOUNTER);
                check(h, nuggets(p) == 3, "стадия 1: предел за час — 3, а не " + nuggets(p));
                played(p, 559 * MINUTE);
                ZhivaCloseness.onLearned(p, Knowledge.Kind.SKILL);
                check(h, nuggets(p) == 3, "59 минут игры — ещё тот же час");
                played(p, 560 * MINUTE);
                ZhivaCloseness.onLearned(p, Knowledge.Kind.SKILL);
                check(h, nuggets(p) > 3, "час игры прошёл — снова платит");
            });
            int[] caps = {3, 4, 6, 10, 14};
            for (int stage = 1; stage <= caps.length; stage++) {
                int st = stage;
                TestKnowledge.with(p.server, stage, List.of(), () -> check(h, ZhivaCloseness.coinCap(p.server) == caps[st - 1], "предел стадии " + st));
            }
            h.succeed();
        } finally {
            VivaConfig.BOND_COIN_ITEM.set(oldItem);
        }
    }

    private static int nuggets(ServerPlayer p) {
        return p.getInventory().countItem(Items.GOLD_NUGGET);
    }

    /** Подарок — за дела и время игры: сон, простой и дела без часа не дают ничего; час и 5 дел — один; дальше счёт с нуля. */
    @GameTest(template = "empty", batch = "zhiva_bond")
    public static void bondGiftForDeeds(GameTestHelper h) {
        ServerPlayer p = TestPlayers.player(h);
        state(p, ZhivaState.IMPLANTED);
        played(p, 100 * MINUTE);
        var levels = VivaConfig.bondLevels();
        p.setData(VivaRegistries.ZHIVA_BOND, ZhivaBond.DEFAULT.withPoints(levels.get(levels.size() - 1)));
        check(h, !ZhivaCloseness.gift(p) && ZhivaCloseness.bond(p).giftTime() == 100 * MINUTE, "первая проверка только начинает счёт");
        long time = h.getLevel().getDayTime();
        try {
            for (int i = 0; i < 5; i++) { // проспали пять ночей
                h.getLevel().setDayTime(h.getLevel().getDayTime() + 24000);
                check(h, !ZhivaCloseness.gift(p), "сон подарка не даёт");
            }
        } finally {
            h.getLevel().setDayTime(time);
        }
        played(p, 400 * MINUTE);
        check(h, !ZhivaCloseness.gift(p), "пять часов без дел — подарка нет");
        for (int i = 0; i < 9; i++) ZhivaCloseness.onLearned(p, Knowledge.Kind.ENCOUNTER);
        check(h, ZhivaCloseness.bond(p).deeds() == 0, "встреча — не дело");
        for (int i = 0; i < 3; i++) ZhivaCloseness.onLearned(p, Knowledge.Kind.SKILL);
        ZhivaCloseness.onLearned(p, Knowledge.Kind.FEAT);
        check(h, ZhivaCloseness.bond(p).deeds() == 4 && !ZhivaCloseness.gift(p), "четыре дела — рано");
        for (int i = 0; i < 6; i++) ZhivaCloseness.deed(p);
        check(h, ZhivaCloseness.bond(p).deeds() == 5, "больше пяти не копится");
        p.getInventory().clearContent();
        check(h, ZhivaCloseness.gift(p) && !p.getInventory().isEmpty(), "час и пять дел — подарок в сумке");
        check(h, ZhivaCloseness.bond(p).deeds() == 0 && !ZhivaCloseness.gift(p), "второго подряд нет, дела с нуля");
        for (int i = 0; i < 5; i++) ZhivaCloseness.deed(p);
        played(p, 459 * MINUTE);
        check(h, !ZhivaCloseness.gift(p), "пять дел раньше часа — нет");
        played(p, 460 * MINUTE);
        check(h, ZhivaCloseness.gift(p), "час прошёл — подарок");
        played(p, 0);
        for (int i = 0; i < 5; i++) ZhivaCloseness.deed(p);
        check(h, !ZhivaCloseness.gift(p) && ZhivaCloseness.bond(p).giftTime() == 0, "статистику сбросили — счёт заново, а не навсегда");
        p.setData(VivaRegistries.ZHIVA_BOND, ZhivaBond.DEFAULT.withDeeds(5).withGift(5, 0));
        played(p, 100 * MINUTE);
        check(h, !ZhivaCloseness.gift(p), "ниже уровня подарка — ничего");
        h.succeed();
    }

    /** Запись с живого сервера (до 25.12): очки и облик целы, подарок при входе не выпадает; клиенту уходит прежний вид пакета. */
    @GameTest(template = "empty", batch = "zhiva_bond")
    public static void bondOldSaveIsKept(GameTestHelper h) {
        CompoundTag old = new CompoundTag();
        old.putInt("points", 141);
        old.putLong("gift_day", 37);
        old.putLong("coin_day", 38);
        old.putInt("coins_today", 46);
        old.putBoolean("old_look", true);
        ZhivaBond b = ZhivaBond.CODEC.parse(NbtOps.INSTANCE, old).getOrThrow();
        check(h, b.points() == 141 && b.oldLook() && b.deeds() == 0 && b.coins() == 0, "старая запись прочитана: " + b);
        ServerPlayer p = TestPlayers.player(h);
        state(p, ZhivaState.IMPLANTED);
        played(p, 480 * MINUTE);
        p.setData(VivaRegistries.ZHIVA_BOND, b);
        for (int i = 0; i < 5; i++) ZhivaCloseness.deed(p);
        check(h, !ZhivaCloseness.gift(p), "восемь часов игры до обновления подарка не дают");
        played(p, 539 * MINUTE);
        check(h, !ZhivaCloseness.gift(p), "час считается с обновления");
        played(p, 540 * MINUTE);
        check(h, ZhivaCloseness.gift(p) && ZhivaCloseness.bond(p).points() == 141, "через час — подарок, очки прежние");
        ZhivaBond now = ZhivaCloseness.bond(p);
        check(h, ZhivaBond.CODEC.parse(NbtOps.INSTANCE, ZhivaBond.CODEC.encodeStart(NbtOps.INSTANCE, now).getOrThrow()).getOrThrow().equals(now), "запись и чтение");
        ByteBuf buf = Unpooled.buffer();
        ZhivaBond.STREAM_CODEC.encode(buf, now);
        int points = ByteBufCodecs.VAR_INT.decode(buf);
        ByteBufCodecs.VAR_LONG.decode(buf);
        ByteBufCodecs.VAR_LONG.decode(buf);
        ByteBufCodecs.VAR_INT.decode(buf);
        check(h, points == 141 && ByteBufCodecs.BOOL.decode(buf) && !buf.isReadable(), "пакет клиенту — прежние пять полей");
        h.succeed();
    }

    /** Таблицы подарков: один предмет, не еда и не слиток, знаниями не заперт — ни на какой стадии. */
    @GameTest(template = "empty", batch = "zhiva_bond")
    public static void bondGiftsAreKeepsakes(GameTestHelper h) {
        ServerPlayer p = TestPlayers.player(h);
        for (int level = VivaConfig.bondGiftLevel(); level <= VivaConfig.bondLevels().size(); level++) {
            for (int i = 0; i < 60; i++) {
                var loot = ZhivaCloseness.roll(p, level);
                check(h, loot.size() == 1, "уровень " + level + ": один предмет, а не " + loot);
                ItemStack s = loot.getFirst();
                check(h, !s.has(DataComponents.FOOD) && !s.is(net.neoforged.neoforge.common.Tags.Items.INGOTS) && !s.is(net.neoforged.neoforge.common.Tags.Items.GEMS_DIAMOND),
                        "уровень " + level + ": еда или металл — " + s);
                check(h, dev.rezus.vivacore.knowledge.KnowledgeAccess.allowed(p, s), "уровень " + level + ": игрок этого ещё не изучил — " + s);
            }
        }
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
