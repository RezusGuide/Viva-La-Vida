package dev.rezus.vivacore.events;

import dev.rezus.vivacore.VivaConfig;
import dev.rezus.vivacore.shield.Shields;
import dev.rezus.vivacore.stage.ServerStage;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Mob;

/**
 * «Заражение рядом» (задача 22, п. 5): раз в intervalSeconds у каждого игрока появляется группа заражённых — мобы Spore,
 * если Spore уже открыта стадией сервера (sporeOpenStage), иначе заражённые машины ОРИОНа. Не под щитом.
 * Номера в «09 Тесты» нет — EventGameTests22.outbreak*.
 */
public final class OutbreakEvent extends EventLogic {
    static boolean sporeOpen(MinecraftServer server) {
        return ServerStage.get(server) >= VivaConfig.sporeOpenStage() && !dev.rezus.vivacore.structures.Structures.nexusDestroyed(server);
    }

    @Override
    void tick(MinecraftServer server, ActiveEvent e) {
        int every = VivaConfig.outbreakInterval() * 20;
        if ((e.total() - e.remaining()) % every != every / 2) return; // первая группа — через полинтервала
        for (ServerPlayer p : EventWorld.survivors(server)) wave(p);
    }

    /** Группа у одного игрока. @return сколько появилось */
    static int wave(ServerPlayer p) {
        ServerLevel level = p.serverLevel();
        boolean spore = sporeOpen(level.getServer());
        List<? extends String> pool = spore ? VivaConfig.outbreakSporeMobs() : VivaConfig.outbreakMachines();
        if (pool.isEmpty()) return 0;
        BlockPos at = EventWorld.surfaceNear(level, p.blockPosition(), VivaConfig.outbreakMinDistance(), VivaConfig.outbreakMaxDistance(), level.random);
        if (at == null || Shields.covers(level, at)) return 0;
        int n = 0;
        for (int i = 0; i < VivaConfig.outbreakCount(); i++) {
            String id = pool.get(level.random.nextInt(pool.size()));
            BlockPos pos = at.offset(level.random.nextInt(5) - 2, 0, level.random.nextInt(5) - 2);
            pos = level.getHeightmapPos(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, pos);
            Mob m = spore ? EventSpawner.entity(level, id, pos, p) : EventSpawner.machine(level, id, pos, p);
            if (m != null) n++;
        }
        return n;
    }

    @Override
    public Component title(ActiveEvent e) {
        return Component.translatable("vivacore.event.outbreak");
    }

    @Override
    Component startMessage(ActiveEvent e) {
        return Component.translatable("vivacore.event.outbreak.start", EventText.daysText(EventText.days(e.total())));
    }

    @Override
    Component endMessage(ActiveEvent e, End reason) {
        return Component.translatable("vivacore.event.outbreak.end");
    }
}
