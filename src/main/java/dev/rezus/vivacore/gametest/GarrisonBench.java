package dev.rezus.vivacore.gametest;

import com.mojang.brigadier.CommandDispatcher;
import dev.rezus.vivacore.VivaCore;
import dev.rezus.vivacore.army.OrionMachine;
import dev.rezus.vivacore.structures.Garrison;
import dev.rezus.vivacore.structures.SiteType;
import dev.rezus.vivacore.structures.Structures;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import javax.annotation.Nullable;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * Проверка гарнизона (Н3) на копии полной сборки: команда {@code vivagarrison} ставит фабрику в точке команды и ведёт к ней
 * бота-игрока: подход → бой → убил троих → отступил на 420 блоков → вернулся → новый день. Итоги — строки «ГАРНИЗОН» в логе.
 * Только с флагом {@code -Dvivacore.fullPackTests=true}.
 */
public final class GarrisonBench {
    private GarrisonBench() {}

    @Nullable
    private static ServerPlayer bot;
    private static ServerLevel level;
    private static BoundingBox box;
    private static int ticks, hurt;
    private static float last;

    private static boolean registered;

    static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        if (!registered) NeoForge.EVENT_BUS.addListener(GarrisonBench::tick);
        registered = true;
        dispatcher.register(Commands.literal("vivagarrison").requires(s -> s.hasPermission(4)).executes(ctx -> {
            level = ctx.getSource().getServer().overworld();
            BlockPos at = BlockPos.containing(ctx.getSource().getPosition());
            if (!Structures.isPlaced(level.getServer(), SiteType.LAB)) {
                Structures.placeAt(level, SiteType.LAB, at, Structures.rotationFor(level.getSeed(), SiteType.LAB));
            }
            box = Structures.box(level.getServer(), SiteType.LAB);
            if (box == null) return 0;
            Garrison.restoreAll(level.getServer());
            dev.rezus.vivacore.stage.ServerStage.set(level.getServer(), 2); // ранний поход: армии ещё нет
            bot = TestPlayers.detached(level, spot(40), "bench_garrison");
            level.addNewPlayer(bot);
            ticks = hurt = 0;
            log("фабрика " + box + ", игрок в 40 блоках от стен");
            return 1;
        }));
    }

    private static Vec3 spot(int gap) {
        int x = box.minX() - gap, z = box.getCenter().getZ();
        level.getChunk(x >> 4, z >> 4);
        return new Vec3(x + 0.5, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z), z + 0.5);
    }

    private static void tick(ServerTickEvent.Post event) {
        if (bot == null) return;
        ticks++;
        if (bot.getHealth() < last) hurt++;
        bot.setHealth(1024);
        last = bot.getHealth();
        bot.getFoodData().setFoodLevel(20);
        bot.resetFallDistance();
        bot.doTick();
        level.getChunkSource().move(bot);
        switch (ticks) {
            case 300, 900, 1200 -> log("бой, " + ticks / 20 + " с");
            case 1210 -> {
                List<OrionMachine> all = List.copyOf(Garrison.live().values());
                for (int i = 0; i < 3 && i < all.size(); i++) all.get(all.size() - 1 - i).hurt(level.damageSources().playerAttack(bot), 100000);
            }
            case 1240 -> {
                log("убил троих");
                bot.setPos(spot(420));
            }
            case 1300 -> log("отступил, 3 с");
            case 2300 -> {
                log("отступил, 53 с");
                bot.setPos(spot(40));
            }
            case 2700 -> log("вернулся в тот же день, 20 с");
            case 2710 -> bot.setPos(spot(420));
            case 3700 -> {
                level.setDayTime(level.getDayTime() + 24000);
                log("прошёл игровой день");
                bot.setPos(spot(40));
            }
            case 4100 -> {
                log("вернулся на следующий день");
                level.removePlayerImmediately(bot, Entity.RemovalReason.DISCARDED);
                bot = null;
                VivaCore.LOGGER.info("ГАРНИЗОН окончен");
            }
            default -> {}
        }
    }

    private static void log(String what) {
        Map<String, Integer> n = new TreeMap<>();
        double far = 0;
        int fight = 0;
        for (OrionMachine m : Garrison.live().values()) {
            n.merge(m.machine().id, 1, Integer::sum);
            if (bot != null) far = Math.max(far, m.distanceTo(bot));
            if (m.getTarget() == bot) fight++;
        }
        VivaCore.LOGGER.info("ГАРНИЗОН {}: {} — {} | видят игрока {}, самый дальний {} | ранен раз {} | {} мс на тик | {}", what, Garrison.live().size(), n, fight, Math.round(far), hurt,
                String.format("%.1f", level.getServer().getAverageTickTimeNanos() / 1e6), Garrison.status(level.getServer()).getString());
        hurt = 0;
    }
}
