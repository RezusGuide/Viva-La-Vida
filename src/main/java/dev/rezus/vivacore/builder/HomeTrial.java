package dev.rezus.vivacore.builder;

import dev.rezus.vivacore.VivaConfig;
import dev.rezus.vivacore.VivaCore;
import dev.rezus.vivacore.home.HomeData;
import dev.rezus.vivacore.knowledge.StageTrial;
import dev.rezus.vivacore.stage.ServerStage;
import dev.rezus.vivacore.stage.Stages;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Stream;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * Испытание стадии 2 «Приятный дом» (заметка 29, Р2): у всех активных игроков дом с печатью и набрана доля умений — стадия 3
 * открывается сама. Активный — был в игре за {@code builder.activeDays} дней; строитель не в счёт. Дом на нескольких жильцов
 * засчитан каждому. Одобренный командой {@code /viva admin home approve} — тоже решение Батыра и считается.
 * Номеров в «09 Тесты» нет — {@code PapersGameTests}.
 */
public final class HomeTrial {
    private HomeTrial() {}

    public static final int STAGE = 2;

    /** @param have у скольких активных дом с печатью */
    public record Status(int have, int need) {
        boolean done() {
            return need > 0 && have >= need;
        }
    }

    static void register(IEventBus bus) {
        bus.addListener((ServerStartedEvent e) -> {
            if (!(e.getServer() instanceof net.minecraft.gametest.framework.GameTestServer)) importSeen(e.getServer());
        });
        bus.addListener((PlayerEvent.PlayerLoggedInEvent e) -> saw(e.getEntity() instanceof ServerPlayer p ? p : null));
        bus.addListener((PlayerEvent.PlayerLoggedOutEvent e) -> saw(e.getEntity() instanceof ServerPlayer p ? p : null));
        // раз в минуту: кто-то мог перестать быть активным, и последний дом уже с печатью
        bus.addListener((ServerTickEvent.Post e) -> {
            if (e.getServer().getTickCount() % 1200 != 0 || !open(e.getServer())) return;
            e.getServer().getPlayerList().getPlayers().forEach(HomeTrial::saw);
            StageTrial.advanceIfReady(e.getServer());
        });
    }

    private static void saw(@javax.annotation.Nullable ServerPlayer p) {
        if (p == null || p instanceof FakePlayer) return;
        PapersData d = PapersData.get(p.server);
        d.seen.put(p.getUUID(), System.currentTimeMillis());
        d.setDirty();
    }

    /** Один раз: кто когда был до обновления мода — по времени файлов игроков. */
    static void importSeen(MinecraftServer server) {
        PapersData d = PapersData.get(server);
        if (d.imported) return;
        d.imported = true;
        d.setDirty();
        Path dir = server.getWorldPath(LevelResource.PLAYER_DATA_DIR);
        if (!Files.isDirectory(dir)) return;
        try (Stream<Path> files = Files.list(dir)) {
            for (Path f : files.filter(x -> x.getFileName().toString().endsWith(".dat")).toList()) {
                String n = f.getFileName().toString();
                try {
                    d.seen.putIfAbsent(UUID.fromString(n.substring(0, n.length() - 4)), Files.getLastModifiedTime(f).toMillis());
                } catch (IllegalArgumentException ignored) {
                    // не файл игрока
                }
            }
            VivaCore.LOGGER.info("Viva Core: кто когда был в игре, взято из файлов игроков: {}, активных {}", d.seen.size(), active(server, System.currentTimeMillis()).size());
        } catch (IOException e) {
            VivaCore.LOGGER.warn("Viva Core: не прочитана папка игроков {}: {}", dir, e.toString());
        }
    }

    public static boolean open(MinecraftServer server) {
        return VivaConfig.builderHomeTrial() && ServerStage.get(server) == STAGE;
    }

    static Set<UUID> active(MinecraftServer server, long now) {
        Set<UUID> out = new LinkedHashSet<>();
        long from = now - VivaConfig.builderActiveDays() * 86_400_000L;
        PapersData.get(server).seen.forEach((id, at) -> {
            if (at >= from && !Builder.is(server, id)) out.add(id);
        });
        for (ServerPlayer p : server.getPlayerList().getPlayers()) if (!Builder.is(p)) out.add(p.getUUID());
        return out;
    }

    public static Status status(MinecraftServer server) {
        return status(server, System.currentTimeMillis());
    }

    static Status status(MinecraftServer server, long now) {
        Set<UUID> all = active(server, now);
        HomeData homes = HomeData.get(server);
        return new Status((int) all.stream().filter(id -> homes.homeOf(id).isPresent()).count(), all.size());
    }

    /** Ники активных без дома — под списком заявок строителя. */
    public static List<String> homeless(MinecraftServer server) {
        HomeData homes = HomeData.get(server);
        return active(server, System.currentTimeMillis()).stream().filter(id -> homes.homeOf(id).isEmpty())
                .map(id -> homes.knownNames().getOrDefault(id, id.toString())).toList();
    }

    /** Зовётся после печати, после каждого знания и раз в минуту. */
    public static boolean advanceIfReady(MinecraftServer server) {
        if (!open(server) || !StageTrial.isReady(server, STAGE) || !status(server).done()) return false;
        ServerStage.set(server, STAGE + 1);
        server.getPlayerList().broadcastSystemMessage(Component.translatable("vivacore.builder.stage_opened", Stages.title(STAGE + 1)), false);
        VivaCore.LOGGER.info("Viva Core: у всех активных игроков дом с печатью, открыта стадия {}", STAGE + 1);
        return true;
    }
}
