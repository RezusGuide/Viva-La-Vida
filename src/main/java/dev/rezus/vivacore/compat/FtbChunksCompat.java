package dev.rezus.vivacore.compat;

import dev.ftb.mods.ftbchunks.api.ClaimedChunk;
import dev.ftb.mods.ftbchunks.api.FTBChunksAPI;
import dev.ftb.mods.ftbteams.api.FTBTeamsAPI;
import dev.rezus.vivacore.VivaCore;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import java.util.function.Predicate;
import javax.annotation.Nullable;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.neoforged.fml.ModList;

/** FTB Chunks 2101 (необязательный): где база игрока — по чанкам его команды в обычном мире. Номера в «09 Тесты» нет. */
public final class FtbChunksCompat {
    private FtbChunksCompat() {}

    /** Чанк базы: сперва из тех, что держатся загруженными, потом из занятых; ok отсеивает деревню. null — нет такого. */
    @Nullable
    public static ChunkPos base(UUID player, Predicate<ChunkPos> ok) {
        if (!ModList.get().isLoaded("ftbchunks") || !ModList.get().isLoaded("ftbteams")) return null;
        try {
            return Api.base(player, ok);
        } catch (RuntimeException | LinkageError e) {
            VivaCore.LOGGER.warn("Viva Core: чанки FTB не прочитались: {}", e.toString());
            return null;
        }
    }

    /** Занят ли чанк чьей-нибудь командой. */
    public static boolean claimed(Level level, ChunkPos pos) {
        if (!ModList.get().isLoaded("ftbchunks") || !ModList.get().isLoaded("ftbteams")) return false;
        try {
            return Api.claimed(level, pos);
        } catch (RuntimeException | LinkageError e) {
            return false;
        }
    }

    /** Середина базы: чанк, вокруг которого (2 чанка) больше всего своих. Одинокий дальний чанк базой не станет. */
    @Nullable
    public static ChunkPos densest(Collection<ChunkPos> chunks) {
        return chunks.stream().max(Comparator.comparingLong((ChunkPos c) -> chunks.stream().filter(o -> o.getChessboardDistance(c) <= 2).count())
                .thenComparingInt(c -> -c.x).thenComparingInt(c -> -c.z)).orElse(null);
    }

    /** Отдельно: классы FTB грузятся, только когда мод есть. */
    private static final class Api {
        @Nullable
        static ChunkPos base(UUID player, Predicate<ChunkPos> ok) {
            if (!FTBChunksAPI.api().isManagerLoaded()) return null;
            var team = FTBTeamsAPI.api().getManager().getTeamForPlayerID(player).orElse(null);
            if (team == null) return null;
            var data = FTBChunksAPI.api().getManager().getOrCreateData(team);
            ChunkPos loaded = densest(chunks(data.getForceLoadedChunks(), ok));
            return loaded != null ? loaded : densest(chunks(data.getClaimedChunks(), ok));
        }

        static boolean claimed(Level level, ChunkPos pos) {
            return FTBChunksAPI.api().isManagerLoaded() && FTBChunksAPI.api().getManager().getChunk(new dev.ftb.mods.ftblibrary.math.ChunkDimPos(level.dimension(), pos)) != null;
        }

        private static List<ChunkPos> chunks(Collection<? extends ClaimedChunk> from, Predicate<ChunkPos> ok) {
            List<ChunkPos> out = new ArrayList<>();
            for (ClaimedChunk c : from) {
                if (c.getPos().dimension() == Level.OVERWORLD && ok.test(c.getPos().chunkPos())) out.add(c.getPos().chunkPos());
            }
            return out;
        }
    }
}
