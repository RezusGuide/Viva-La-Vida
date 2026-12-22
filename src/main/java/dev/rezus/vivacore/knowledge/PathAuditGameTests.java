package dev.rezus.vivacore.knowledge;

import dev.rezus.vivacore.VivaConfig;
import dev.rezus.vivacore.VivaCore;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Н7: пути без тупиков. Номера в «09 Тесты» нет. Настоящая проверка — на копии полной сборки, где есть все моды. */
@GameTestHolder(VivaCore.MOD_ID)
@PrefixGameTestTemplate(false)
public final class PathAuditGameTests {
    private PathAuditGameTests() {}

    /** Всё, что у игрока просят, на своей стадии можно добыть. */
    @GameTest(template = "empty", batch = "paths")
    public static void pathsHaveNoDeadEnds(GameTestHelper h) {
        PathAudit.Result r = PathAudit.run(h.getLevel().getServer());
        VivaCore.LOGGER.info("{}", r.report());
        // в среде разработки нет большинства модов — знания о них там не изучить; их судит полная сборка
        boolean full = Boolean.getBoolean("vivacore.fullPackTests");
        h.assertTrue(r.stuck().stream().noneMatch(s -> full || !s.source().equals("знание")), r.report());
        h.succeed();
    }

    /** Проверка замечает тупик: незерит на 1-й стадии и машина до 4-й. */
    @GameTest(template = "empty", batch = "paths")
    public static void pathAuditSeesDeadEnd(GameTestHelper h) {
        List<? extends String> before = VivaConfig.ordersPool();
        List<String> lines = new ArrayList<>(before);
        lines.add("t_dead_item|bring|1|vivacore:tablet_that_is_not|1|1");
        lines.add("t_dead_star|bring|1|vivacore:unexploded_warhead|1|1");
        lines.add("t_dead_kill|kill|1|vivacore:tank|1|1");
        VivaConfig.ORDERS_POOL.set(lines);
        try {
            List<String> found = PathAudit.run(h.getLevel().getServer()).stuck().stream().map(PathAudit.Stuck::source).toList();
            h.assertTrue(found.contains("доска, t_dead_star") && found.contains("доска, t_dead_kill"), "тупики замечены: " + found);
            h.assertTrue(!found.contains("доска, t_dead_item"), "предмета нет в сборке — строка не выпадает, это не тупик");
        } finally {
            VivaConfig.ORDERS_POOL.set(before);
        }
        h.succeed();
    }
}
