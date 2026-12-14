package dev.rezus.vivacore.client;

import dev.rezus.vivacore.army.ArmyEntities;
import dev.rezus.vivacore.army.MachineType;
import net.minecraft.client.Minecraft;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;

/** Только для разработки: вертолёт в бою с разбойниками — сцена для {@link DevScreenshots} (тест 24). */
final class ArmyDevScene {
    private ArmyDevScene() {}

    static void tick(Minecraft mc, MinecraftServer server, int t) {
        if (t != 40) return;
        var id = mc.player.getUUID();
        server.execute(() -> {
            var p = server.getPlayerList().getPlayer(id);
            if (p == null) return;
            var level = p.serverLevel();
            var base = p.blockPosition().atY(150);
            for (int x = -24; x <= 24; x++) {
                for (int z = -3; z <= 60; z++) level.setBlockAndUpdate(base.offset(x, -1, z), Blocks.GRASS_BLOCK.defaultBlockState());
            }
            p.setGameMode(GameType.CREATIVE);
            p.teleportTo(level, base.getX() + 0.5, base.getY(), base.getZ() + 0.5, 0, -18);
            level.setDayTime(6000);
            for (int i = 0; i < 4; i++) {
                var v = EntityType.VINDICATOR.create(level);
                v.setPos(base.getX() - 4.5 + i * 3, base.getY(), base.getZ() + 34.5);
                v.setPersistenceRequired();
                v.setNoAi(true);
                level.addFreshEntity(v);
            }
            ArmyEntities.type(MachineType.HELICOPTER).spawn(level, base.offset(0, 0, 25), MobSpawnType.SPAWN_EGG);
        });
    }
}
