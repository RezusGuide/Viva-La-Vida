package dev.rezus.vivacore.gametest;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import dev.rezus.vivacore.VivaCore;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestBatchFactory;
import net.minecraft.gametest.framework.GameTestInfo;
import net.minecraft.gametest.framework.GameTestListener;
import net.minecraft.gametest.framework.GameTestRegistry;
import net.minecraft.gametest.framework.GameTestRunner;
import net.minecraft.gametest.framework.StructureGridSpawner;
import net.minecraft.gametest.framework.TestFunction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

/**
 * Все свои GameTest подряд на полной сборке: {@code /vivatests all} или {@code /vivatests <часть имени, regex>}. Ванильная {@code /test runall}
 * пишет итог только игрокам, а их на стенде нет. Тесты стоят на ровной площадке в точке команды (в dev земля тоже ровная). Итог — в журнале, строки «ТЕСТЫ».
 * Номера в «09 Тесты» нет: это сам прогон тестов.
 */
final class AllTestsBench {
    private AllTestsBench() {}

    private static final int PAD = 160, PER_ROW = 8;

    static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("vivatests").requires(s -> s.hasPermission(4))
                .then(Commands.argument("filter", StringArgumentType.greedyString()).executes(c ->
                        run(c.getSource().getLevel(), BlockPos.containing(c.getSource().getPosition()), StringArgumentType.getString(c, "filter")))));
    }

    private static int run(ServerLevel level, BlockPos at, String filter) {
        Pattern p = Pattern.compile(filter.equals("all") ? "" : filter);
        List<TestFunction> tests = GameTestRegistry.getAllTestFunctions().stream().filter(t -> p.matcher(t.testName()).find()).toList();
        for (BlockPos b : BlockPos.betweenClosed(at.offset(-8, -4, -8), at.offset(PAD, 24, PAD)))
            level.setBlock(b, (b.getY() < at.getY() - 1 ? Blocks.DIRT : b.getY() == at.getY() - 1 ? Blocks.GRASS_BLOCK : Blocks.AIR).defaultBlockState(), Block.UPDATE_CLIENTS);
        GameTestRunner runner = GameTestRunner.Builder.fromBatches(GameTestBatchFactory.fromTestFunction(tests, level), level)
                .newStructureSpawner(new StructureGridSpawner(at, PER_ROW, true)).build();
        List<String> failed = new ArrayList<>();
        int total = runner.getTestInfos().size();
        int[] done = {0};
        long start = System.currentTimeMillis();
        for (GameTestInfo info : runner.getTestInfos()) info.addListener(new GameTestListener() {
            @Override public void testStructureLoaded(GameTestInfo i) {}
            @Override public void testAddedForRerun(GameTestInfo a, GameTestInfo b, GameTestRunner r) {}
            @Override public void testPassed(GameTestInfo i, GameTestRunner r) { end(i, null); }
            @Override public void testFailed(GameTestInfo i, GameTestRunner r) { end(i, String.valueOf(i.getError())); }

            private void end(GameTestInfo i, String error) {
                done[0]++;
                if (error != null) {
                    failed.add(i.getTestName());
                    VivaCore.LOGGER.warn("ТЕСТЫ упал {}: {}", i.getTestName(), error);
                }
                if (done[0] % 50 == 0 && done[0] < total) VivaCore.LOGGER.info("ТЕСТЫ {} из {}, упало {}", done[0], total, failed.size());
                if (done[0] == total) VivaCore.LOGGER.info("ТЕСТЫ окончены: {} из {} прошли за {} с; упали: {}", total - failed.size(), total,
                        (System.currentTimeMillis() - start) / 1000, failed);
            }
        });
        VivaCore.LOGGER.info("ТЕСТЫ начаты: {}", total);
        runner.start();
        return total;
    }
}
