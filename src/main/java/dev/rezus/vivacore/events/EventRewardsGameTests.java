package dev.rezus.vivacore.events;

import dev.rezus.vivacore.VivaCore;
import dev.rezus.vivacore.gametest.TestPlayers;
import dev.rezus.vivacore.village.Reputation;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.EntityType;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Награда за пережитое событие. Номеров в «09 Тесты» нет. */
@GameTestHolder(VivaCore.MOD_ID)
@PrefixGameTestTemplate(false)
public final class EventRewardsGameTests {
    private EventRewardsGameTests() {}

    /** 40 зомби события — награда у старосты с утра, один раз; обычные мобы и остановка оператором — нет. */
    @GameTest(template = "empty", batch = "event_rewards")
    public static void eventRewardWaitsAtElder(GameTestHelper h) {
        MinecraftServer server = h.getLevel().getServer();
        EventManager.stop(server, null);
        long time = h.getLevel().getDayTime();
        var p = TestPlayers.player(h);
        int was = Reputation.get(p);
        try {
            h.getLevel().setDayTime(24000L * 5 + 18000);
            for (EventLogic.End end : new EventLogic.End[] {EventLogic.End.STOPPED, EventLogic.End.TIME}) {
                ActiveEvent e = EventManager.start(server, EventKind.ZOMBIE, 100, new CompoundTag()).event();
                h.assertTrue(e != null, "событие началось");
                EventRewards.Row row = EventRewards.row("zombie");
                for (int i = 0; i < row.kills() + 1; i++) {
                    var z = h.spawn(EntityType.ZOMBIE, new BlockPos(3, 1, 3));
                    if (i > 0) z.getPersistentData().putBoolean(ZombieEvent.TAG, true); // первый — обычный
                    else z.getPersistentData().remove(ZombieEvent.TAG);
                    if (i == row.kills()) h.assertTrue(EventRewards.Data.get(server).kills.get(e.id()).get(p.getUUID()) == row.kills() - 1, "обычный не засчитан");
                    z.hurt(h.getLevel().damageSources().playerAttack(p), 1);
                    z.kill(); // добил не игрок — засчитан тому, кто ранил
                    z.discard();
                }
                EventManager.end(server, e, end);
                h.assertTrue(EventRewards.claim(p) == null, "до утра староста не отдаёт");
                h.getLevel().setDayTime(24000L * 6 + 100);
                var line = EventRewards.claim(p);
                h.assertTrue((line != null) == (end == EventLogic.End.TIME), "награда только за своё окончание");
                h.assertTrue(EventRewards.claim(p) == null, "один раз");
                h.getLevel().setDayTime(24000L * 5 + 18000);
            }
            h.assertTrue(Reputation.get(p) == was + EventRewards.row("zombie").reputation(), "репутация пришла");
        } finally {
            h.getLevel().setDayTime(time);
            EventManager.stop(server, null);
        }
        h.succeed();
    }
}
