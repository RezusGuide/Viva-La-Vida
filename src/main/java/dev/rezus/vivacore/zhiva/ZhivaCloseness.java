package dev.rezus.vivacore.zhiva;

import dev.rezus.vivacore.VivaConfig;
import dev.rezus.vivacore.VivaCore;
import dev.rezus.vivacore.VivaRegistries;
import dev.rezus.vivacore.stage.ServerStage;
import java.util.List;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * Близость с Живой (задача 19, п. 11; номера в «09 Тесты» нет — {@code ZhivaBondGameTests}). Очки — за каждое новое
 * знание; уровень — по порогам {@code zhivaBond.levels}. С уровнем Жива предупреждает о ивентах, дарит подарок за
 * дела игрока и даёт монеты Numismatics за знания (предел за час игры). Числа — {@code docs/knowledge/balance-zhiva.md}. Пока имплант вынут (REMOVED) — ни слова, ни
 * подарков, ни монет, но очки копятся молча.
 */
public final class ZhivaCloseness {
    private ZhivaCloseness() {}

    public static ZhivaBond bond(ServerPlayer p) {
        return p.getData(VivaRegistries.ZHIVA_BOND);
    }

    /** Уровень по очкам: сколько порогов пройдено. */
    public static int level(int points) {
        int lvl = 0;
        for (int need : VivaConfig.bondLevels()) {
            if (points >= need) lvl++;
            else break;
        }
        return lvl;
    }

    /** Очков до следующего уровня (−1 — уровень последний). */
    public static int nextThreshold(int points) {
        for (int need : VivaConfig.bondLevels()) if (points < need) return need;
        return -1;
    }

    public static int level(ServerPlayer p) {
        return level(bond(p).points());
    }

    /** Жива с игроком на связи: имплант не вынут. */
    public static boolean present(ServerPlayer p) {
        return Zhiva.state(p) != ZhivaState.REMOVED;
    }

    /** Новое знание: очки (всегда), новый уровень и монеты (если Жива на связи). Зовёт {@code Learning.learn}. */
    public static void onLearned(ServerPlayer p, dev.rezus.vivacore.knowledge.Knowledge.Kind kind) {
        add(p, switch (kind) {
            case SKILL -> VivaConfig.bondPointsPerKnowledge();
            case ENCOUNTER -> VivaConfig.bondPointsPerEncounter();
            case FEAT -> VivaConfig.bondPointsPerFeat();
        });
        if (kind != dev.rezus.vivacore.knowledge.Knowledge.Kind.ENCOUNTER) deed(p); // встреча случается сама, это не дело
        if (present(p)) coins(p, level(p));
    }

    /** Дело: сданный заказ ({@code Orders.finish}), новое умение, подвиг. Впрок не копится. */
    public static void deed(ServerPlayer p) {
        ZhivaBond b = bond(p);
        if (b.deeds() < VivaConfig.bondGiftDeeds()) p.setData(VivaRegistries.ZHIVA_BOND, b.withDeeds(b.deeds() + 1));
    }

    /** Наигранное игроком время, тики. */
    static long played(ServerPlayer p) {
        return p.getStats().getValue(Stats.CUSTOM.get(Stats.PLAY_TIME));
    }

    private static final long HOUR = 72000;

    /** Монет за текущий час игры; час вышел (или статистику сбросили) — 0. */
    static int coinsThisHour(ServerPlayer p) {
        ZhivaBond b = bond(p);
        long now = played(p);
        return b.coinTime() < 0 || now < b.coinTime() || now - b.coinTime() >= HOUR ? 0 : b.coins();
    }

    /** Предел монет за час игры на нынешней стадии сервера. */
    static int coinCap(MinecraftServer server) {
        List<? extends Integer> caps = VivaConfig.bondCoinHourCap();
        return caps.isEmpty() ? 0 : caps.get(Math.clamp(ServerStage.get(server) - 1, 0, caps.size() - 1));
    }

    /** Очки близости (знание, вклад в проект): новый уровень и воспоминания — если Жива на связи. */
    public static void add(ServerPlayer p, int points) {
        ZhivaBond b = bond(p);
        int before = level(b.points());
        p.setData(VivaRegistries.ZHIVA_BOND, b.withPoints(b.points() + points));
        if (!present(p)) return;
        int after = level(p);
        if (after > before) levelUp(p, after);
        dev.rezus.vivacore.journal.Journal.checkBond(p);
    }

    /** Новый уровень: число — над хотбаром, у каждого уровня свои слова (нет в lang — только число). */
    private static void levelUp(ServerPlayer p, int level) {
        p.displayClientMessage(Component.translatable("vivacore.zhiva.bond.level", level), true);
        String words = levelWords(Zhiva.state(p), level);
        if (words != null) ZhivaVoice.dialog(p, levelOccasion(level), words);
    }

    /**
     * Лицо Живы на новом уровне. Уровень 5 — намёк «узнаешь обо мне что-то плохое», лицо грустное (inbox писателя 22.12);
     * последний уровень — тёплое, остальные — радость. Тест — ZhivaStoryGameTests.zhivaFacesMatchWords (номера в «09 Тесты» нет).
     */
    static String levelOccasion(int level) {
        if (level == 5) return "worried";
        return level >= VivaConfig.bondLevels().size() - 1 ? "warm" : "happy";
    }

    /** Слова уровня; после правды — свои ({@code .after}), если есть. Нет в lang — null. */
    @javax.annotation.Nullable
    static String levelWords(ZhivaState state, int level) {
        String key = "vivacore.zhiva.bond.level_up." + level;
        return net.minecraft.locale.Language.getInstance().has(key) ? ZhivaVoice.voice(state, key) : null;
    }

    /** Монеты за знание с учётом предела за час. @return сколько выдано */
    static int coins(ServerPlayer p, int level) {
        if (level < VivaConfig.bondCoinLevel() || !present(p)) return 0;
        Item coin = coinItem();
        if (coin == null) return 0;
        ZhivaBond b = bond(p);
        int already = coinsThisHour(p);
        int give = Math.min(VivaConfig.bondCoinsForKnowledge() * level, coinCap(p.server) - already);
        if (give <= 0) return 0;
        p.setData(VivaRegistries.ZHIVA_BOND, b.withCoins(already == 0 ? played(p) : b.coinTime(), already + give));
        ItemStack stack = new ItemStack(coin, give);
        if (!p.getInventory().add(stack)) p.drop(stack, false);
        p.sendSystemMessage(Component.translatable("vivacore.zhiva.bond.coins", give, new ItemStack(coin).getHoverName()));
        return give;
    }

    static Item coinItem() {
        ResourceLocation id = ResourceLocation.tryParse(VivaConfig.bondCoinItem());
        if (id == null || !BuiltInRegistries.ITEM.containsKey(id)) return null;
        return BuiltInRegistries.ITEM.get(id);
    }

    public static long day(MinecraftServer server) {
        return server.overworld().getDayTime() / 24000L;
    }

    /** Как часто смотреть, не пора ли дарить: 30 секунд. На щедрость не влияет, поэтому не в конфиге. */
    private static final int GIFT_CHECK = 600;

    public static void onServerTick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        if (server.getTickCount() % GIFT_CHECK != 0) return;
        for (ServerPlayer p : server.getPlayerList().getPlayers()) gift(p);
    }

    /**
     * Подарок: {@code giftDeeds} дел и не меньше {@code giftPlayMinutes} минут игры с прошлого. Счёт времени начинается с первой
     * проверки, поэтому и новичок, и тот, кто играл до обновления, ждут первый подарок полный час. @return выдано ли
     */
    public static boolean gift(ServerPlayer p) {
        ZhivaBond b = bond(p);
        long now = played(p);
        if (b.giftTime() < 0 || now < b.giftTime()) { // счёта ещё нет или статистику игрока сбросили
            p.setData(VivaRegistries.ZHIVA_BOND, b.withGift(b.deeds(), now));
            return false;
        }
        if (b.deeds() < VivaConfig.bondGiftDeeds() || now - b.giftTime() < VivaConfig.bondGiftPlayMinutes() * 1200L) return false;
        return giveNow(p);
    }

    /** Подарок без счёта дел и времени (команда оператора): уровень дорос и Жива на связи. */
    static boolean giveNow(ServerPlayer p) {
        int level = level(p);
        if (level < VivaConfig.bondGiftLevel() || !present(p) || !p.isAlive()) return false;
        List<ItemStack> loot = roll(p, level);
        p.setData(VivaRegistries.ZHIVA_BOND, bond(p).withGift(0, played(p)));
        if (loot.isEmpty()) return false;
        for (ItemStack s : loot) if (!p.getInventory().add(s)) p.drop(s, false);
        // первый подарок после правды — признание, откуда они брались
        if (Zhiva.state(p) != ZhivaState.REVEALED || !ZhivaStory.once(p, "neutral", "gift.confession")) ZhivaVoice.dialog(p, "gift", "vivacore.zhiva.bond.gift");
        return true;
    }

    /** Таблица подарка уровня; нет такой — ближайшая ниже. */
    static List<ItemStack> roll(ServerPlayer p, int level) {
        for (int l = level; l >= 1; l--) {
            ResourceKey<LootTable> key = ResourceKey.create(Registries.LOOT_TABLE,
                    ResourceLocation.fromNamespaceAndPath(VivaCore.MOD_ID, "zhiva/gift_" + l));
            LootTable table = p.server.reloadableRegistries().getLootTable(key);
            if (table == LootTable.EMPTY) continue;
            LootParams params = new LootParams.Builder(p.serverLevel())
                    .withParameter(LootContextParams.ORIGIN, p.position())
                    .withParameter(LootContextParams.THIS_ENTITY, p)
                    .create(LootContextParamSets.GIFT);
            // незнакомое (факел, пока его не изучили) она не дарит: предмет был бы «???». Незнакомо всё — таблица ниже
            for (int i = 0; i < 32; i++) {
                List<ItemStack> loot = table.getRandomItems(params);
                if (loot.stream().allMatch(s -> dev.rezus.vivacore.knowledge.KnowledgeAccess.allowed(p, s))) return loot;
            }
        }
        return List.of();
    }

    /** Ивент запущен с задержкой: Жива предупреждает тех, кто ей близок. @return скольких предупредила */
    public static int warn(MinecraftServer server, String kind, int minutes) {
        int n = 0;
        for (ServerPlayer p : server.getPlayerList().getPlayers()) if (warn(p, kind, minutes)) n++;
        return n;
    }

    /** События задачи 22, о которых Жива говорит при начале; о ракете — в финале обороны ({@code events.Defence}) (lang vivacore.zhiva.event.&lt;вид&gt;). */
    private static final java.util.Set<String> EVENT_LINES = java.util.Set.of("outbreak", "noticed", "meteor", "fullmoon", "weather", "marauders", "army");

    /** Событие началось: близким Живе игрокам — её слово (тот же уровень, что для предупреждений). @return скольким */
    public static int eventStarted(MinecraftServer server, String kind) {
        if (!EVENT_LINES.contains(kind)) return 0;
        int n = 0;
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (present(p) && level(p) >= VivaConfig.bondWarnLevel()
                    && ZhivaVoice.dialog(p, eventFace(kind), "vivacore.zhiva.event." + kind)) n++;
        }
        return n;
    }

    /** Лицо Живы, когда событие началось: на машины ОРИОНа она злится, внезапной беды пугается, непогода её тревожит. */
    static String eventFace(String kind) {
        return switch (kind) {
            case "noticed", "army" -> "anger";
            case "nuke", "outbreak", "meteor", "marauders" -> "fear";
            default -> "worried";
        };
    }

    /** Предупредить одного игрока, если уровень дорос и Жива на связи. */
    public static boolean warn(ServerPlayer p, String kind, int minutes) {
        if (!present(p) || level(p) < VivaConfig.bondWarnLevel()) return false;
        return ZhivaVoice.dialog(p, "worried", "vivacore.zhiva.bond.warn." + kind, minutes);
    }

    /** Набор портретов окна реплик: после правды и без выбора старого облика — «after», иначе «before». */
    public static String look(ZhivaState state, boolean oldLook) {
        return state == ZhivaState.REVEALED && !oldLook ? "after" : "before";
    }

    /** Облик Живы в диалогах: старый (до правды) или новый. */
    public static void setOldLook(ServerPlayer p, boolean old) {
        p.setData(VivaRegistries.ZHIVA_BOND, bond(p).withOldLook(old));
    }
}
