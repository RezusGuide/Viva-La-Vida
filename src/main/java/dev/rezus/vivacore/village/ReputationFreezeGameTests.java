package dev.rezus.vivacore.village;

import dev.rezus.vivacore.VivaConfig;
import dev.rezus.vivacore.VivaCore;
import java.util.UUID;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Заморозка репутации после кражи из банка (агент деревни, Д1): игрока не было всю заморозку — ежедневный плюс только за дни после неё.
 * Время мира не трогает: сдвигает назад записи о днях у выдуманного игрока.
 */
@GameTestHolder(VivaCore.MOD_ID)
@PrefixGameTestTemplate(false)
public final class ReputationFreezeGameTests {
    private ReputationFreezeGameTests() {}

    @GameTest(template = "empty", batch = "reputation_freeze")
    public static void frozenDaysGiveNoDailyPlus(GameTestHelper h) {
        MinecraftServer server = h.getLevel().getServer();
        ReputationData d = ReputationData.get(server);
        long today = Reputation.today(server);
        int daily = VivaConfig.REPUTATION_DAILY.get(), cap = VivaConfig.REPUTATION_DAILY_CAP.get();
        UUID away = UUID.randomUUID(), plain = UUID.randomUUID();
        try {
            d.value.put(away, 0);
            d.day.put(away, today - 12); // заходил 12 дней назад, заморозка кончилась 2 дня назад
            d.frozen.put(away, today - 2);
            int got = Reputation.get(server, away);
            h.assertTrue(got == Math.min(cap, 2 * daily), "плюс за дни заморозки: " + got + ", в день " + daily);
            d.value.put(plain, 0);
            d.day.put(plain, today - 3); // без заморозки — за все 3 дня
            got = Reputation.get(server, plain);
            h.assertTrue(got == Math.min(cap, 3 * daily), "без заморозки: " + got + ", в день " + daily);
        } finally {
            for (UUID id : new UUID[]{away, plain}) {
                d.value.remove(id);
                d.day.remove(id);
                d.frozen.remove(id);
            }
        }
        h.succeed();
    }
}
