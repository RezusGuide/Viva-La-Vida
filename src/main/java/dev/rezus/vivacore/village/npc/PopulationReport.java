package dev.rezus.vivacore.village.npc;

import java.util.Locale;
import java.util.stream.Collectors;
import net.minecraft.server.level.ServerLevel;

/** Для dev-сцены: кто что делает и сколько это стоит. */
public final class PopulationReport {
    private PopulationReport() {}

    public static String line(ServerLevel level) {
        return Residents.ids().stream().sorted().map(who -> {
            Resident r = Population.find(level, who);
            return who + "=" + (r == null ? "нет" : r.life().doing() + (r.isSleeping() ? "(спит)" : "") + "@" + r.getBlockX() + "," + r.getBlockZ());
        }).collect(Collectors.joining(" ")) + String.format(Locale.ROOT, " | %.3f мс", Population.load());
    }
}
