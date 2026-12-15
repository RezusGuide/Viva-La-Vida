package dev.rezus.vivacore.world;

import dev.rezus.vivacore.VivaCore;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.GameRules;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Правила сервера (задача 19, п. 1). Номера в «09 Тесты» нет. */
@GameTestHolder(VivaCore.MOD_ID)
@PrefixGameTestTemplate(false)
public final class WorldGameTests {
    private WorldGameTests() {}

    @GameTest(template = "empty", batch = "world_rules")
    public static void keepInventoryOnStart(GameTestHelper h) {
        MinecraftServer server = h.getLevel().getServer();
        GameRules.BooleanValue rule = server.getGameRules().getRule(GameRules.RULE_KEEPINVENTORY);
        boolean before = rule.get();
        try {
            rule.set(false, server);
            ServerDefaults.apply(server);
            h.assertTrue(rule.get(), "keepInventory не включился при запуске");
        } finally {
            rule.set(before, server);
        }
        h.succeed();
    }
}
