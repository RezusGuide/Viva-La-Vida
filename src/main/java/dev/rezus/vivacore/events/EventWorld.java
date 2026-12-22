package dev.rezus.vivacore.events;

import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;

/** Общее для событий задачи 22: игроки верхнего мира и точка на поверхности рядом. Номера в «09 Тесты» нет. */
final class EventWorld {
    private EventWorld() {}

    /** Игроки верхнего мира в выживании (не творческий, не наблюдатель, не кот-строитель), живые. */
    static List<ServerPlayer> survivors(MinecraftServer server) {
        List<ServerPlayer> out = new ArrayList<>();
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (p.level().dimension() == Level.OVERWORLD && p.isAlive() && !dev.rezus.vivacore.builder.Builder.untouchable(p)) out.add(p);
        }
        return out;
    }

    /** Точка на поверхности (над землёй, не в воде) на расстоянии min…max от center. null — за 8 попыток не нашлась. */
    @Nullable
    static BlockPos surfaceNear(ServerLevel level, BlockPos center, int min, int max, RandomSource random) {
        for (int i = 0; i < 8; i++) {
            double a = random.nextDouble() * Mth.TWO_PI;
            double r = min + random.nextDouble() * Math.max(0, max - min);
            int x = center.getX() + (int) Math.round(Math.cos(a) * r);
            int z = center.getZ() + (int) Math.round(Math.sin(a) * r);
            if (!level.hasChunk(x >> 4, z >> 4)) continue;
            int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
            BlockPos pos = new BlockPos(x, y, z);
            if (!level.getFluidState(pos.below()).isEmpty()) continue;
            return pos;
        }
        return null;
    }
}
