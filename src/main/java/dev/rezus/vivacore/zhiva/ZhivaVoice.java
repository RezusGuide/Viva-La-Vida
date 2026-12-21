package dev.rezus.vivacore.zhiva;

import dev.rezus.vivacore.VivaConfig;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/**
 * Канал сообщений Живы игроку. Сейчас — чат с префиксом-заглушкой; позже заменим на HUD
 * (меняется только {@link #deliver}). Антиспам: одна и та же фраза не чаще, чем раз в
 * zhiva.phraseCooldownSeconds (конфиг). Говорит только в REVEALED: в IMPLANTED эти фразы не звучат,
 * в REMOVED Жива молчит совсем.
 */
public final class ZhivaVoice {
    private ZhivaVoice() {}

    /** Когда (игровой тик) игрок последний раз слышал фразу. Только серверный поток; чистится при выходе. */
    private static final Map<UUID, Map<String, Long>> LAST_SPOKEN = new HashMap<>();

    /** Может ли Жива говорить с игроком прямо. */
    public static boolean canSpeak(ServerPlayer player) {
        return Zhiva.state(player) == ZhivaState.REVEALED;
    }

    /** Сказать фразу (lang-ключ). @return true, если фраза прозвучала */
    public static boolean say(ServerPlayer player, String key, Object... args) {
        return say(player, player.serverLevel().getGameTime(), key, args);
    }

    /** То же с явным временем — для тестов антиспама. Повод портрета — «забота», для низкого здоровья — «страх» ({@link #sayOccasion}). */
    public static boolean say(ServerPlayer player, long gameTime, String key, Object... args) {
        if (!canSpeak(player)) {
            return false;
        }
        return speak(player, gameTime, sayOccasion(key), key, args);
    }

    /**
     * Повод лица для фразы помощи: «Пульс срывается. Назад!» — страх, остальное — забота (inbox писателя 22.12).
     * Тест — ZhivaStoryGameTests.zhivaFacesMatchWords (номера в «09 Тесты» нет).
     */
    static String sayOccasion(String key) {
        return ZhivaHelp.LOW_HEALTH.equals(key) ? "fear" : "care";
    }

    /**
     * Реплика близости (задача 19, п. 11–12): Жива говорит и до правды, и после — молчит только без импланта (REMOVED).
     * Тот же антиспам по ключу. @return true, если прозвучала
     */
    public static boolean dialog(ServerPlayer player, String occasion, String key, Object... args) {
        if (Zhiva.state(player) == ZhivaState.REMOVED) {
            return false;
        }
        return speak(player, player.serverLevel().getGameTime(), occasion, voice(Zhiva.state(player), key), args);
    }

    /** После правды (REVEALED) голос другой: если в lang есть ключ с {@code .after} — он (docs/lore/new-texts.md, Б). */
    static String voice(ZhivaState state, String key) {
        String after = key + ".after";
        return state == ZhivaState.REVEALED && net.minecraft.locale.Language.getInstance().has(after) ? after : key;
    }

    private static boolean speak(ServerPlayer player, long gameTime, String occasion, String key, Object... args) {
        long cooldownTicks = VivaConfig.zhivaPhraseCooldownSeconds() * 20L;
        Map<String, Long> spoken = LAST_SPOKEN.computeIfAbsent(player.getUUID(), id -> new HashMap<>());
        Long last = spoken.get(key);
        if (last != null && gameTime - last < cooldownTicks) {
            return false;
        }
        spoken.put(key, gameTime);
        dev.rezus.vivacore.zhiva.net.ZhivaNetwork.dialog(player, occasion, Component.translatable(key, args));
        return true;
    }

    public static void forget(UUID player) {
        LAST_SPOKEN.remove(player);
    }
}
