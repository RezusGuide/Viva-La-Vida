package dev.rezus.vivacore.gametest;

import com.mojang.brigadier.CommandDispatcher;
import dev.rezus.vivacore.VivaCore;
import dev.rezus.vivacore.army.Factions;
import dev.rezus.vivacore.journal.Journal;
import dev.rezus.vivacore.orion.Early;
import dev.rezus.vivacore.orion.Orion;
import dev.rezus.vivacore.protection.SporeGuard;
import dev.rezus.vivacore.stage.ServerStage;
import dev.rezus.vivacore.structures.SiteType;
import dev.rezus.vivacore.structures.Structures;
import dev.rezus.vivacore.zones.Front;
import dev.rezus.vivacore.zones.Nexus;
import java.util.Map;
import java.util.TreeMap;
import javax.annotation.Nullable;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * Проверка заражения и победы (Н2, Н5) на копии полной сборки: команда {@code vivafront} ставит Нексус в точке команды и ведёт
 * бота-игрока: стадия 3 → стадия 4, фронт, очаг, орда → замер функций Inquisition → код принят, Прото-разум убит → вымирание.
 * Итоги — строки «ФРОНТ» в логе. Только с флагом {@code -Dvivacore.fullPackTests=true}.
 */
public final class FrontBench {
    private FrontBench() {}

    @Nullable
    private static ServerPlayer bot;
    private static ServerLevel level;
    private static BlockPos core, nest;
    @Nullable
    private static Mob hearth;
    private static int ticks;
    private static long began, worst;
    private static boolean registered;

    static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        if (!registered) {
            NeoForge.EVENT_BUS.addListener((ServerTickEvent.Pre e) -> began = System.nanoTime());
            NeoForge.EVENT_BUS.addListener(FrontBench::tick);
        }
        registered = true;
        dispatcher.register(Commands.literal("vivafront").requires(s -> s.hasPermission(4)).executes(ctx -> {
            MinecraftServer server = ctx.getSource().getServer();
            level = server.overworld();
            BlockPos at = BlockPos.containing(ctx.getSource().getPosition());
            Structures.forget(server, SiteType.NEXUS);
            Structures.setNexusDestroyed(server, false);
            Orion.reset(server);
            Front.set(server, 0);
            ServerStage.set(server, 3);
            if (Structures.placeAt(level, SiteType.NEXUS, at, Structures.rotationFor(level.getSeed(), SiteType.NEXUS)) == null) return 0;
            core = Structures.position(server, SiteType.NEXUS);
            bot = TestPlayers.detached(level, ground(core.offset(45, 0, 0)).getBottomCenter(), "bench_front");
            level.addNewPlayer(bot);
            listed(server, true);
            ticks = 0;
            nest = core;
            log("Нексус " + core.toShortString() + ", биом " + level.getBiome(core).getRegisteredName() + ", стадия 3");
            return 1;
        }));
    }

    /** Бот в списке игроков сервера: фронт и финал смотрят на тех, кто в сети. */
    @SuppressWarnings("unchecked")
    private static void listed(MinecraftServer server, boolean in) {
        try {
            var f = net.minecraft.server.players.PlayerList.class.getDeclaredField("players");
            f.setAccessible(true);
            var list = (java.util.List<ServerPlayer>) f.get(server.getPlayerList());
            if (in) list.add(bot);
            else list.remove(bot);
        } catch (ReflectiveOperationException e) {
            VivaCore.LOGGER.warn("ФРОНТ бот не в списке игроков", e);
        }
    }

    private static BlockPos ground(BlockPos p) {
        level.getChunk(p);
        return level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, p);
    }

    private static void tick(ServerTickEvent.Post event) {
        if (bot == null) return;
        long took = System.nanoTime() - began;
        worst = Math.max(worst, took);
        ticks++;
        if (took > 150_000_000 && ticks > 40) VivaCore.LOGGER.info("ФРОНТ долгий тик {}: {} мс", ticks, took / 1_000_000);
        bot.setHealth(1024);
        bot.getFoodData().setFoodLevel(20);
        bot.resetFallDistance();
        bot.doTick();
        level.getChunkSource().move(bot);
        MinecraftServer server = event.getServer();
        LivingEntity proto = proto();
        switch (ticks) {
            case 200 -> {
                boolean hurt = proto != null && proto.hurt(level.damageSources().playerAttack(bot), 50);
                log("10 с, стадия 3; Прото-разум " + (proto == null ? "НЕТ" : "стоит, ранен: " + hurt));
            }
            case 1400 -> log("70 с, стадия 3: ничего не выросло?");
            case 1410 -> {
                ServerStage.set(server, 4);
                Front.set(server, 1500);
                nest = ground(core.offset(75, 0, 0));
                hearth = Front.hearth(level, nest);
                log("стадия 4, очаг у " + nest.toShortString() + ": " + (hearth == null ? "НЕ ВСТАЛ" : "стоит")
                        + "; второй вне фронта: " + (Front.hearth(level, core.offset(1600, 0, 0)) == null ? "не встал" : "ВСТАЛ"));
            }
            case 2400, 3400 -> log("очагу " + (ticks - 1410) / 20 + " с");
            case 3410 -> {
                if (hearth != null) hearth.hurt(level.damageSources().playerAttack(bot), 1000);
                log("очаг убит: " + (hearth != null && !hearth.isAlive()));
                log("орда: " + Front.horde(bot));
            }
            case 6300 -> log("прошло 5 минут: Прото-разум разносил заражение");
            case 6310 -> function("наш Прото-разум с меткой");
            case 6500 -> log("10 с после");
            case 6510 -> {
                Entity wild = BuiltInRegistries.ENTITY_TYPE.get(Early.PROTO).create(level);
                wild.setPos(core.offset(-20, 1, 0).getCenter());
                SporeGuard.bench = true;
                level.addFreshEntity(wild);
                SporeGuard.bench = false;
                function("Прото-разум без метки, как в самой Inquisition");
                hearth = (Mob) wild;
            }
            case 6700 -> {
                log("10 с после");
                hearth.discard();
                command("function inqui:chunkloader");
            }
            case 6900 -> {
                Orion.cancel(server, "bench");
                log("код принят");
            }
            case 8300 -> log("финал Земли: Нексус уничтожен " + Structures.nexusDestroyed(server) + ", запись " + Journal.opened(bot).contains("finale_1"));
            case 9100 -> {
                log("ещё 40 с");
                listed(server, false);
                level.removePlayerImmediately(bot, Entity.RemovalReason.DISCARDED);
                bot = null;
                Orion.reset(server);
                VivaCore.LOGGER.info("ФРОНТ окончен");
            }
            default -> {
                if (ticks > 6900 && ticks < 8300 && ticks % 10 == 0 && proto != null) {
                    proto.setHealth(1); // предел урона меряет vivaboss, тут — сама победа
                    proto.hurt(level.damageSources().playerAttack(bot), 50);
                    if (!proto.isAlive()) log("Прото-разум убит за " + (ticks - 6900) / 20 + " с");
                }
            }
        }
    }

    @Nullable
    private static LivingEntity proto() {
        for (Entity e : level.getAllEntities()) if (Nexus.isOurs(e) && e instanceof LivingEntity l && l.isAlive()) return l;
        return null;
    }

    private static void command(String line) {
        level.getServer().getCommands().performPrefixedCommand(level.getServer().createCommandSourceStack().withSuppressedOutput(), line);
    }

    private static void function(String what) {
        int before = level.getForcedChunks().size();
        long t = System.nanoTime();
        command("function inqui:chunkloader");
        log("inqui:chunkloader, " + what + ": " + (System.nanoTime() - t) / 1_000_000 + " мс, принудительно загруженных чанков было " + before
                + ", стало " + level.getForcedChunks().size());
    }

    private static void log(String what) {
        Map<String, Integer> n = new TreeMap<>();
        for (Entity e : level.getAllEntities()) if (e instanceof Mob && Factions.isSporeMob(e)) n.merge(e.getType().toShortString(), 1, Integer::sum);
        int sick = 0;
        for (BlockPos p : BlockPos.betweenClosed(nest.offset(-40, -15, -40), nest.offset(40, 15, 40))) if (SporeGuard.isSporeBlock(level.getBlockState(p))) sick++;
        VivaCore.LOGGER.info("ФРОНТ {} | мобы Spore {} | заражённых блоков рядом {} | радиус {} | {} мс на тик, худший {} | чанков {}", what, n, sick,
                (int) Front.radius(level.getServer()), String.format("%.1f", level.getServer().getAverageTickTimeNanos() / 1e6), worst / 1_000_000,
                level.getChunkSource().getLoadedChunksCount());
        worst = 0;
    }
}
