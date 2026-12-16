package dev.rezus.vivacore.client;

import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.event.EventHooks;

/**
 * Только для разработки: сцена задачи 14 для {@link DevScreenshots} ({@code -PvivaDevAction=events},
 * кадры {@code -PvivaDevShots=150,230,300,380}): 1 — зомби-апокалипсис днём, 2 — босс с сообщением, 3 — список ивентов
 * в чате, 4 — Кровавая луна. Ивенты запускаются настоящими командами.
 */
final class EventDevScene {
    private EventDevScene() {}

    private static void server(Minecraft mc, MinecraftServer server, Consumer<ServerPlayer> body) {
        var id = mc.player.getUUID();
        server.execute(() -> {
            ServerPlayer p = server.getPlayerList().getPlayer(id);
            if (p != null) body.accept(p);
        });
    }

    private static void command(ServerPlayer p, String command) {
        p.server.getCommands().performPrefixedCommand(p.createCommandSourceStack().withPermission(4), command);
    }

    /** Враждебный моб «появляется сам» (как естественный спавн) — ивент заменяет или усиливает его. */
    private static void natural(ServerPlayer p, EntityType<? extends Mob> type, double dx, double dz) {
        var level = p.serverLevel();
        Mob mob = type.create(level);
        mob.moveTo(p.getX() + dx, p.getY(), p.getZ() + dz, 180, 0);
        EventHooks.finalizeMobSpawn(mob, level, level.getCurrentDifficultyAt(mob.blockPosition()), MobSpawnType.NATURAL, null);
        if (!mob.isSpawnCancelled()) level.addFreshEntity(mob);
        // для кадра: пусть стоят, а не идут на игрока
        level.getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(16), m -> m.getType() != EntityType.PLAYER).forEach(m -> m.setNoAi(true));
    }

    static void tick(Minecraft mc, MinecraftServer server, int t) {
        switch (t) {
            case 40 -> server(mc, server, p -> {
                var level = p.serverLevel();
                var base = p.blockPosition().atY(150);
                for (int x = -16; x <= 16; x++) {
                    for (int z = -4; z <= 30; z++) {
                        level.setBlockAndUpdate(base.offset(x, -1, z), Blocks.GRASS_BLOCK.defaultBlockState());
                        for (int y = 0; y <= 6; y++) level.setBlockAndUpdate(base.offset(x, y, z), Blocks.AIR.defaultBlockState());
                    }
                }
                level.getEntitiesOfClass(Mob.class, new net.minecraft.world.phys.AABB(base).inflate(40)).forEach(net.minecraft.world.entity.Entity::discard);
                p.setGameMode(GameType.CREATIVE);
                p.teleportTo(level, base.getX() + 0.5, base.getY(), base.getZ() + 0.5, 0, 12);
                command(p, "viva admin event stop all");
                command(p, "time set noon");
                command(p, "weather clear");
                command(p, "gamerule doDaylightCycle false");
                command(p, "difficulty normal");
            });
            case 90 -> server(mc, server, p -> {
                command(p, "viva admin event start zombie");
                natural(p, EntityType.SKELETON, -3, 7);
                natural(p, EntityType.CREEPER, 0, 9);
                natural(p, EntityType.SPIDER, 3, 7);
                natural(p, EntityType.WITCH, 1.5, 12);
            });
            case 170 -> server(mc, server, p -> {
                var level = p.serverLevel();
                level.getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(20)).forEach(net.minecraft.world.entity.Entity::discard);
                p.teleportTo(level, p.getX(), p.getY(), p.getZ(), 0, 8);
                command(p, "execute positioned ~ ~ ~14 run viva admin event start boss core_guardian 5 here");
            });
            case 250 -> mc.setScreen(new ChatScreen(""));
            case 255 -> server(mc, server, p -> command(p, "viva admin event list"));
            case 320 -> {
                mc.setScreen(null);
                server(mc, server, p -> {
                    command(p, "viva admin event stop all");
                    command(p, "time set 13500");
                    command(p, "viva admin event start bloodmoon");
                });
            }
            case 340 -> server(mc, server, p -> {
                natural(p, EntityType.ZOMBIE, -2, 7);
                natural(p, EntityType.SKELETON, 2, 7);
                command(p, "effect give @s minecraft:night_vision infinite 0 true");
            });
            case 420 -> server(mc, server, p -> {
                command(p, "viva admin event stop all");
                command(p, "gamerule doDaylightCycle true");
            });
            default -> { }
        }
    }
}
