package dev.rezus.vivacore.events;

import dev.rezus.vivacore.VivaCore;
import dev.rezus.vivacore.VivaConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Предел урона боссов. Номера в «09 Тесты» нет. */
@GameTestHolder(VivaCore.MOD_ID)
@PrefixGameTestTemplate(false)
public final class BossPaceGameTests {
    private BossPaceGameTests() {}

    /** Ванильный разоритель — босс только в событии; сколько ни бей за тик, уходит не больше запаса, потом он копится. */
    @GameTest(template = "empty")
    public static void bossLosesHealthSlowly(GameTestHelper h) {
        var plain = h.spawn(EntityType.RAVAGER, new BlockPos(3, 1, 3));
        h.assertTrue(BossPace.minutes(plain) == null, "разоритель рейда — обычный");
        plain.discard();
        var boss = h.spawn(EntityType.RAVAGER, new BlockPos(3, 1, 3));
        boss.getPersistentData().putInt(BossHuntEvent.TAG, 1); // как ставит само событие
        double[] t = BossPace.minutes(boss);
        h.assertTrue(t != null, "разоритель события — в таблице");
        double rate = BossPace.rate(boss.getMaxHealth(), t[0], t[1], 0), pool = rate * VivaConfig.bossBurstSeconds();
        float full = boss.getHealth();
        for (int i = 0; i < 20; i++) {
            boss.invulnerableTime = 0;
            boss.hurt(h.getLevel().damageSources().magic(), 50);
        }
        double lost = full - boss.getHealth();
        h.assertTrue(boss.isAlive() && lost > 0 && lost <= pool + 0.5, "за тик ушло не больше запаса: " + lost + " из " + pool);
        h.assertTrue(BossPace.take(boss, 1000, rate, h.getLevel().getGameTime() + 40) <= rate * 2 + 0.01, "за две секунды накопилось на две");
        boss.hurt(h.getLevel().damageSources().genericKill(), Float.MAX_VALUE);
        h.assertTrue(!boss.isAlive(), "команда убивает сразу");
        h.succeed();
    }

    /** Впятером быстрее, чем вдвоём, в одиночку медленнее; сроки — как в таблице. */
    @GameTest(template = "empty")
    public static void bossPaceFollowsPlayers(GameTestHelper h) {
        double two = 1000 / BossPace.rate(1000, 7, 5.3, 2) / 60, five = 1000 / BossPace.rate(1000, 7, 5.3, 5) / 60;
        h.assertTrue(Math.abs(two - 7) < 0.01 && Math.abs(five - 5.3) < 0.01, "минуты " + two + ", " + five);
        h.assertTrue(BossPace.rate(1000, 7, 5.3, 1) < BossPace.rate(1000, 7, 5.3, 2) && BossPace.rate(1000, 7, 5.3, 1) > 0, "один — медленнее");
        h.succeed();
    }
}
