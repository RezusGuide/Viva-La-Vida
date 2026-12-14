package dev.rezus.vivacore.compat;

import com.alessandro.astages.api.foldersystem.AFolderPaths;
import com.alessandro.astages.api.holder.AHolder;
import com.alessandro.astages.api.util.AStagesUtils;
import com.alessandro.astages.engine.server.MiscStorage;
import com.alessandro.astages.infrastructure.capability.OfflinePlayerStage;
import com.alessandro.astages.infrastructure.capability.ServerStage;
import dev.rezus.vivacore.VivaCore;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Stream;
import net.minecraft.world.entity.player.Player;

/**
 * Единственное место серверного кода, которое знает про AStages (2.5.3, задача 12). Из AStages берём хранение и
 * синхронизацию стадий: личные (знания, {@code vk_<id>}) и серверные (стадии сервера). Запреты на предметы — свои,
 * почему — docs/astages-recon.md. AStages хранит стадии в папке мира, по файлу на игрока, поэтому офлайн-игроки видны.
 */
public final class AStagesBridge {
    private AStagesBridge() {}

    public static boolean hasPlayerStage(UUID player, String stage) {
        return OfflinePlayerStage.getPlayerStagesFromCache(player).contains(stage);
    }

    /** Снимок личных стадий игрока (в том числе офлайн). */
    public static Set<String> playerStages(UUID player) {
        return Set.copyOf(OfflinePlayerStage.getPlayerStagesFromCache(player));
    }

    /** Тихая выдача: без заголовка, чата и строки над хотбаром. */
    public static void addPlayerStages(UUID player, Set<String> stages) {
        if (stages.isEmpty()) return;
        known(stages);
        AStagesUtils.addStages(AHolder.player(player), stages, false, false, false);
    }

    public static void removePlayerStages(UUID player, Set<String> stages) {
        if (stages.isEmpty()) return;
        known(stages);
        AStagesUtils.removeStages(AHolder.player(player), stages, false, false, false);
    }

    public static boolean hasServerStage(String stage) {
        return ServerStage.getServerStages().contains(stage);
    }

    public static void addServerStages(Set<String> stages) {
        if (stages.isEmpty()) return;
        known(stages);
        AStagesUtils.addStages(AHolder.server(), stages, false, false, false);
    }

    public static void removeServerStages(Set<String> stages) {
        if (stages.isEmpty()) return;
        known(stages);
        AStagesUtils.removeStages(AHolder.server(), stages, false, false, false);
    }

    /**
     * Стадия без ограничения AStages для него «неизвестная», и он пишет об этом игроку в чат (Enable Missing Stage
     * Warning). Наши стадии ограничений AStages не имеют — вносим их в список известных.
     */
    private static void known(Set<String> stages) {
        MiscStorage.ALL_STAGES.addAll(stages);
    }

    /** Все игроки, у которых в этом мире есть файл личных стадий. */
    public static List<UUID> knownPlayers() {
        Path dir = AFolderPaths.getPlayerPermanentFolder();
        List<UUID> out = new ArrayList<>();
        if (dir == null || !Files.isDirectory(dir)) return out;
        try (Stream<Path> files = Files.list(dir)) {
            files.forEach(f -> {
                String name = f.getFileName().toString();
                if (!name.endsWith(".json")) return;
                try {
                    out.add(UUID.fromString(name.substring(0, name.length() - 5)));
                } catch (IllegalArgumentException ignored) {
                    // не файл игрока
                }
            });
        } catch (IOException e) {
            VivaCore.LOGGER.warn("Viva Core: не прочитана папка стадий AStages {}: {}", dir, e.toString());
        }
        return out;
    }

    /**
     * AStages держит стадии игрока в статическом кэше и не чистит его: в одиночной игре стадии одного мира были бы
     * видны в другом до перезапуска клиента. Файл пишется при каждом изменении, поэтому кэш можно сбросить.
     */
    public static void forget(Player player) {
        OfflinePlayerStage.clearCache(player);
    }

    /** То же для всех (остановка сервера). Поле приватное; не вышло — не страшно, останется поведение AStages. */
    public static void forgetAll() {
        try {
            var f = OfflinePlayerStage.class.getDeclaredField("CACHE");
            f.setAccessible(true);
            ((Map<?, ?>) f.get(null)).clear();
        } catch (ReflectiveOperationException | RuntimeException e) {
            VivaCore.LOGGER.debug("Viva Core: кэш стадий AStages не сброшен: {}", e.toString());
        }
    }
}
