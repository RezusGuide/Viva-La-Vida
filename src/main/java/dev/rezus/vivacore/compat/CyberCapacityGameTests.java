package dev.rezus.vivacore.compat;

import dev.rezus.vivacore.VivaConfig;
import dev.rezus.vivacore.VivaCore;
import dev.rezus.vivacore.gametest.TestPlayers;
import dev.rezus.vivacore.stage.ServerStage;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Вместимость Chromeware от знаний и стадии (задача 19, п. 13; номера в «09 Тесты» нет). */
@GameTestHolder(VivaCore.MOD_ID)
@PrefixGameTestTemplate(false)
public final class CyberCapacityGameTests {
    private CyberCapacityGameTests() {}

    private static void check(GameTestHelper h, boolean ok, String what) {
        if (!ok) h.fail(what);
    }

    /** Формула: старт, доля за умение, встречу и подвиг вниз до целого, бонус стадии, доля бонуса Create. */
    @GameTest(template = "empty", batch = "cyber_capacity")
    public static void cyberCapacityFormula(GameTestHelper h) {
        int start = VivaConfig.cyberStart(), tenths = VivaConfig.cyberKnowledgeTenths();
        var stages = VivaConfig.cyberStageBonus();
        check(h, CyberCapacity.base(0, 1) == start + stages.get(0), "старт на стадии 1");
        check(h, CyberCapacity.base(CyberCapacity.tenths(10, 0, 0), 1) == start + 10 * tenths / 10 + stages.get(0), "10 умений");
        check(h, CyberCapacity.base(CyberCapacity.tenths(2, 0, 0), 1) == start + 2 * tenths / 10 + stages.get(0), "дробная часть отбрасывается");
        check(h, VivaConfig.CYBER_ENCOUNTER_TENTHS.getDefault() == 1 && VivaConfig.CYBER_FEAT_TENTHS.getDefault() == 10, "встреча +0,1, подвиг +1");
        check(h, CyberCapacity.tenths(3, 5, 2) == 3 * tenths + 5 * VivaConfig.cyberEncounterTenths() + 2 * VivaConfig.cyberFeatTenths(), "виды весят по-разному");
        check(h, CyberCapacity.base(0, 5) == start + stages.get(stages.size() - 1), "стадия 5");
        check(h, CyberCapacity.base(0, 99) == start + stages.get(stages.size() - 1), "стадия выше списка — последний бонус");
        check(h, CyberCapacity.createBonus(68) == 68 * CyberCapacity.CHROMEWARE_PER_TASK * VivaConfig.cyberCreatePercent() / 100,
                "доля бонуса Create");
        check(h, CyberCapacity.createBonus(-1) == 0, "без Chromeware бонуса нет");
        h.succeed();
    }

    /**
     * С настоящим Chromeware (jar в run/mods): после синхронизации итог Chromeware = наша база + наш бонус
     * (у тестового игрока нет конечностей и компрессора). Без мода — ничего не меняется.
     */
    @GameTest(template = "empty", batch = "cyber_capacity")
    public static void cyberCapacityApplied(GameTestHelper h) {
        ServerPlayer p = TestPlayers.player(h);
        if (!ChromewareCompat.isLoaded()) {
            check(h, !CyberCapacity.sync(p), "без Chromeware sync ничего не делает");
            check(h, ChromewareCompat.capacityLimit(p) == -1, "без Chromeware вместимости нет");
            h.succeed();
            return;
        }
        int tasks = ChromewareCompat.createCapacityTasks(p);
        check(h, tasks >= 0, "Chromeware: задачи Create читаются (мост не сломан)");
        CyberCapacity.sync(p);
        int expected = CyberCapacity.base(CyberCapacity.tenths(p), ServerStage.get(p.server)) + CyberCapacity.createBonus(tasks);
        int limit = ChromewareCompat.capacityLimit(p);
        check(h, limit == expected, "вместимость Chromeware " + limit + ", ждали " + expected);
        check(h, !CyberCapacity.sync(p), "второй пересчёт ничего не меняет");
        h.succeed();
    }
}
