package dev.rezus.vivacore.client;

import dev.rezus.vivacore.army.ArmyEntities;
import dev.rezus.vivacore.army.MachineType;
import net.minecraft.client.Minecraft;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;

/**
 * Только для разработки: мех-титан на поляне — идёт к разбойнику, заряжает луч, стреляет, потом рассыпается.
 * Сцена для {@link DevScreenshots}: -PvivaDevAction=titan (номера в «09 Тесты» нет).
 */
final class TitanDevScene {
    private TitanDevScene() {}

    private static java.util.UUID titan;

    static void tick(Minecraft mc, MinecraftServer server, int t) {
        var id = mc.player.getUUID();
        if (t == 40) {
            server.execute(() -> {
                var p = server.getPlayerList().getPlayer(id);
                if (p == null) return;
                var level = p.serverLevel();
                var base = p.blockPosition().atY(150);
                // титан — босс и не исчезает: убрать оставшихся с прошлых запусков сцены
                for (var old : level.getEntitiesOfClass(dev.rezus.vivacore.army.MechTitan.class, p.getBoundingBox().inflate(256))) old.discard();
                for (var old : level.getEntitiesOfClass(net.minecraft.world.entity.monster.Vindicator.class, p.getBoundingBox().inflate(256))) old.discard();
                for (int x = -40; x <= 40; x++) {
                    for (int z = -10; z <= 90; z++) level.setBlockAndUpdate(base.offset(x, -1, z), Blocks.GRASS_BLOCK.defaultBlockState());
                }
                p.setGameMode(GameType.CREATIVE);
                p.teleportTo(level, base.getX() + 0.5, base.getY(), base.getZ() + 0.5, 0, -22);
                level.setDayTime(13000);
                var v = EntityType.VINDICATOR.create(level);
                v.setPos(base.getX() + 14.5, base.getY(), base.getZ() + 18.5);
                v.setPersistenceRequired();
                v.setNoAi(true);
                v.setInvulnerable(true);
                level.addFreshEntity(v);
                var m = ArmyEntities.type(MachineType.MECH_TITAN).spawn(level, base.offset(-6, 0, 62), MobSpawnType.SPAWN_EGG);
                if (m != null) titan = m.getUUID();
            });
        }
        if (t == 400 && titan != null) {
            server.execute(() -> {
                var p = server.getPlayerList().getPlayer(id);
                if (p == null) return;
                var e = p.serverLevel().getEntity(titan);
                if (e instanceof net.minecraft.world.entity.LivingEntity l) l.kill();
            });
        }
    }
}
