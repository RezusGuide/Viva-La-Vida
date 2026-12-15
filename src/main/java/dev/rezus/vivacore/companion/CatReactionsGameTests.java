package dev.rezus.vivacore.companion;

import dev.rezus.vivacore.compat.BoryaBridge;
import dev.rezus.vivacore.gametest.TestPlayers;
import dev.rezus.vivacore.zhiva.ZhivaState;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Реакции своего кота на сюжет Viva Core (задача 15). Номера теста в «09 Тесты» нет. Сам кот (форк в run/mods) не
 * обязателен: без него проверяются логика и тексты, с ним — ещё и вызов BoryaApi.
 */
@GameTestHolder("vivacore")
@PrefixGameTestTemplate(false)
public final class CatReactionsGameTests {
    private CatReactionsGameTests() {}

    private static CatReactions.Snapshot snap(ZhivaState z, boolean foreign, boolean orion, boolean infMachine, boolean spore, boolean infected) {
        return new CatReactions.Snapshot(z, foreign, orion, infMachine, spore, infected);
    }

    @GameTest(template = "empty")
    public static void catReactionChanges(GameTestHelper h) {
        var calm = snap(ZhivaState.IMPLANTED, false, false, false, false, false);
        h.assertTrue(CatReactions.changes(calm, calm).isEmpty(), "без перемен кот молчит");
        h.assertValueEqual(CatReactions.changes(calm, snap(ZhivaState.IMPLANTED, true, false, false, false, false)), List.of("zhiva.couch"), "кушетка");
        h.assertValueEqual(CatReactions.changes(calm, snap(ZhivaState.REMOVED, false, false, false, false, false)), List.of("zhiva.removed"), "имплант вынут");
        h.assertValueEqual(CatReactions.changes(snap(ZhivaState.REMOVED, true, false, false, false, false),
                snap(ZhivaState.REVEALED, true, false, false, false, false)), List.of("zhiva.revealed"), "правда о Живе");
        h.assertValueEqual(CatReactions.changes(calm, snap(ZhivaState.IMPLANTED, false, true, true, false, false)),
                List.of("infected_machine"), "заражённая машина важнее обычной");
        h.assertValueEqual(CatReactions.changes(calm, snap(ZhivaState.IMPLANTED, false, true, false, true, true)),
                List.of("infected", "orion", "spore"), "заражение, ОРИОН и Spore");
        var near = snap(ZhivaState.IMPLANTED, false, true, false, true, false);
        h.assertTrue(CatReactions.changes(near, near).isEmpty(), "машины всё ещё рядом — повтора нет");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void catReactionLines(GameTestHelper h) {
        for (String lang : List.of("ru_ru", "en_us")) {
            Map<?, ?> map;
            try (var in = CatReactionsGameTests.class.getResourceAsStream("/assets/vivacore/lang/" + lang + ".json")) {
                map = new com.google.gson.Gson().fromJson(new InputStreamReader(in, StandardCharsets.UTF_8), Map.class);
            } catch (Exception e) {
                throw new AssertionError("lang " + lang + ": " + e);
            }
            CatReactions.LINES.forEach((key, n) -> {
                for (int i = 1; i <= n; i++) {
                    h.assertTrue(map.containsKey("vivacore.companion.react." + key + "." + i), lang + ": нет " + key + "." + i);
                }
                h.assertFalse(map.containsKey("vivacore.companion.react." + key + "." + (n + 1)), lang + ": лишняя " + key + "." + (n + 1));
            });
            for (var kind : dev.rezus.vivacore.events.EventKind.values()) {
                h.assertTrue(CatReactions.LINES.containsKey("event." + kind.id), "нет реплик кота на ивент " + kind.id);
            }
        }
        h.succeed();
    }

    /** У игрока без кота реплика не уходит и ничего не падает (с форком в run/mods — через настоящий BoryaApi). */
    @GameTest(template = "empty")
    public static void catReactionWithoutCat(GameTestHelper h) {
        var p = TestPlayers.player(h);
        h.assertFalse(BoryaBridge.hasCat(p), "у тестового игрока кота нет");
        h.assertFalse(BoryaBridge.say(p, Component.literal("test")), "без кота реплика не уходит");
        h.assertFalse(CatReactions.react(p, "orion", true), "react без кота — false");
        h.succeed();
    }
}
