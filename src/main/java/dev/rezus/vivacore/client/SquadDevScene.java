package dev.rezus.vivacore.client;

import dev.rezus.vivacore.VivaCore;
import dev.rezus.vivacore.army.ArmyEntities;
import dev.rezus.vivacore.army.MachineType;
import dev.rezus.vivacore.army.OrionMachine;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;

/**
 * Только для разработки: отряд ОРИОНа (4 пехотинца и снайпер) против мишени — расходятся ли по флангам.
 * Сцена для {@link DevScreenshots}: -PvivaDevAction=squad; углы мест пишутся в лог (номера в «09 Тесты» нет).
 */
final class SquadDevScene {
    private SquadDevScene() {}

    private static final List<UUID> SQUAD = new ArrayList<>();
    private static UUID dummy;

    static void tick(Minecraft mc, MinecraftServer server, int t) {
        var id = mc.player.getUUID();
        if (t == 40) {
            server.execute(() -> {
                var p = server.getPlayerList().getPlayer(id);
                if (p == null) return;
                var level = p.serverLevel();
                var base = p.blockPosition().atY(150);
                for (var old : level.getEntitiesOfClass(OrionMachine.class, p.getBoundingBox().inflate(256))) old.discard();
                for (var old : level.getEntitiesOfClass(net.minecraft.world.entity.monster.Vindicator.class, p.getBoundingBox().inflate(256))) old.discard();
                for (int x = -40; x <= 40; x++) {
                    for (int z = -40; z <= 40; z++) level.setBlockAndUpdate(base.offset(x, -1, z), Blocks.GRASS_BLOCK.defaultBlockState());
                }
                p.setGameMode(GameType.SPECTATOR);
                p.teleportTo(level, base.getX() + 0.5, base.getY() + 34, base.getZ() - 14.5, 0, 62);
                level.setDayTime(6000);
                var v = EntityType.VINDICATOR.create(level);
                v.setPos(base.getX() + 0.5, base.getY(), base.getZ() + 8.5);
                v.setPersistenceRequired();
                v.setNoAi(true);
                v.setInvulnerable(true);
                level.addFreshEntity(v);
                dummy = v.getUUID();
                SQUAD.clear();
                MachineType[] types = {MachineType.INFANTRY_LIGHT, MachineType.INFANTRY_LIGHT, MachineType.INFANTRY_LIGHT,
                        MachineType.INFANTRY_LIGHT, MachineType.SNIPER};
                for (int i = 0; i < types.length; i++) {
                    OrionMachine m = ArmyEntities.type(types[i]).spawn(level, base.offset(-3 + i * 2, 0, 34), MobSpawnType.SPAWN_EGG);
                    if (m != null) SQUAD.add(m.getUUID());
                }
            });
        }
        if (t == 140 || t == 260) {
            server.execute(() -> {
                var p = server.getPlayerList().getPlayer(id);
                if (p == null || dummy == null) return;
                var level = p.serverLevel();
                var v = level.getEntity(dummy);
                if (v == null) return;
                StringBuilder sb = new StringBuilder();
                for (UUID u : SQUAD) {
                    var e = level.getEntity(u);
                    if (!(e instanceof OrionMachine m)) continue;
                    double ang = Math.toDegrees(Math.atan2(m.getZ() - v.getZ(), m.getX() - v.getX()));
                    sb.append(String.format(" %s[%.0f° %.1fм цель=%s враг=%s видит=%s]", m.machine().id, ang, m.distanceTo(v), m.getTarget() == v, dev.rezus.vivacore.army.Factions.isTarget(m, v), m.hasLineOfSight(v)));
                }
                VivaCore.LOGGER.info("SQUAD t={}{}", t, sb);
            });
        }
    }
}
