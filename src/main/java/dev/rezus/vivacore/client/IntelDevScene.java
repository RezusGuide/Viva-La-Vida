package dev.rezus.vivacore.client;

import dev.rezus.vivacore.VivaCore;
import dev.rezus.vivacore.army.ArmyEntities;
import dev.rezus.vivacore.army.ArmyTestCommands;
import dev.rezus.vivacore.army.MachineType;
import dev.rezus.vivacore.army.OrionMachine;
import dev.rezus.vivacore.army.SpotterDrone;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;

/**
 * Только для разработки: вертолёт-босс в кадре, дрон-наводчик над игроком и отряд /viva test army — рендер и метки.
 * Сцена для {@link DevScreenshots}: -PvivaDevAction=intel; состояние пишется в лог (номера в «09 Тесты» нет).
 */
final class IntelDevScene {
    private IntelDevScene() {}

    private static final List<UUID> SQUAD = new ArrayList<>();
    private static UUID spotter;

    static void tick(Minecraft mc, MinecraftServer server, int t) {
        var id = mc.player.getUUID();
        if (t == 40) {
            server.execute(() -> {
                var p = server.getPlayerList().getPlayer(id);
                if (p == null) return;
                var level = p.serverLevel();
                var base = p.blockPosition().atY(150);
                for (var old : level.getEntitiesOfClass(OrionMachine.class, p.getBoundingBox().inflate(256))) old.discard();
                for (int x = -48; x <= 48; x++) {
                    for (int z = -48; z <= 48; z++) level.setBlockAndUpdate(base.offset(x, -1, z), Blocks.GRASS_BLOCK.defaultBlockState());
                }
                p.setGameMode(GameType.SURVIVAL);
                p.getAbilities().invulnerable = true;
                p.onUpdateAbilities();
                p.teleportTo(level, base.getX() + 0.5, base.getY(), base.getZ() + 0.5, 0, -28);
                level.setDayTime(6000);
                OrionMachine g = ArmyEntities.type(MachineType.GUNSHIP).spawn(level, base.offset(0, 12, 22), MobSpawnType.SPAWN_EGG);
                if (g != null) {
                    g.setNoAi(true);
                    g.setYRot(180);
                    g.setYBodyRot(180);
                }
                SpotterDrone d = ArmyTestCommands.spawnSpotter(p);
                if (d != null) spotter = d.getUUID();
                SQUAD.clear();
                for (OrionMachine m : ArmyTestCommands.spawnSquad(p, 4, null)) SQUAD.add(m.getUUID());
            });
        }
        if (t == 140 || t == 260) {
            server.execute(() -> {
                var p = server.getPlayerList().getPlayer(id);
                if (p == null) return;
                var level = p.serverLevel();
                StringBuilder sb = new StringBuilder();
                if (spotter != null && level.getEntity(spotter) instanceof SpotterDrone d) {
                    sb.append(String.format(" spotter[над игроком %.1f, следит=%s]", d.getY() - p.getY(), d.watched() == p));
                }
                for (UUID u : SQUAD) {
                    if (!(level.getEntity(u) instanceof OrionMachine m)) continue;
                    sb.append(String.format(" %s[%.1fм цель=%s метка=%s]", m.machine().id, m.distanceTo(p), m.getTarget() == p, m.isMarked(p)));
                }
                VivaCore.LOGGER.info("INTEL t={}{}", t, sb);
            });
        }
        if (t == 200) {
            server.execute(() -> {
                var p = server.getPlayerList().getPlayer(id);
                if (p != null) p.teleportTo(p.serverLevel(), p.getX(), p.getY(), p.getZ(), 0, -85); // взгляд вверх — на дрона
            });
        }
        if (t == 270) {
            server.execute(() -> {
                var p = server.getPlayerList().getPlayer(id);
                if (p != null) p.setGameMode(GameType.CREATIVE);
            });
        }
    }
}
