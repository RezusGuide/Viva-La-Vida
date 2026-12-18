package dev.rezus.vivacore.events;

import dev.rezus.vivacore.VivaConfig;
import dev.rezus.vivacore.VivaCore;
import dev.rezus.vivacore.stage.ServerStage;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;

/**
 * Случайный запуск событий (задача 22): по умолчанию ВЫКЛЮЧЕН (events.random.enabled), решает Батыр. Раз в checkMinutes
 * при игроках на сервере и стадии ≥ minStage с шансом chance — одно событие из kinds, которое сейчас не идёт.
 * Босс — только тот, чья стадия (events.boss_stages) не выше стадии сервера. Номера в «09 Тесты» нет —
 * EventGameTests22.randomPicks.
 */
public final class RandomEvents {
    private RandomEvents() {}

    static void tick(MinecraftServer server) {
        if (!VivaConfig.eventsRandom() || server.getTickCount() % (VivaConfig.eventsRandomMinutes() * 1200) != 0) return;
        if (server.getPlayerCount() == 0 || ServerStage.get(server) < VivaConfig.eventsRandomMinStage()) return;
        if (server.overworld().random.nextDouble() >= VivaConfig.eventsRandomChance()) return;
        EventManager.Started s = roll(server, server.overworld().random);
        if (s != null && s.event() != null) VivaCore.LOGGER.info("Viva Core: случайное событие — {}", s.event().kind().id);
    }

    /** Выбрать и запустить. null — подходящего нет. */
    @Nullable
    static EventManager.Started roll(MinecraftServer server, RandomSource random) {
        List<EventKind> pool = new ArrayList<>();
        for (String id : VivaConfig.eventsRandomKinds()) {
            EventKind k = EventKind.byId(id.trim());
            if (k != null && !EventManager.isActive(server, k) && EventManager.conflict(server, k, new net.minecraft.nbt.CompoundTag()) == null) pool.add(k);
        }
        while (!pool.isEmpty()) {
            EventKind k = pool.remove(random.nextInt(pool.size()));
            EventManager.Started s = start(server, k, random);
            if (s != null && s.event() != null) return s;
        }
        return null;
    }

    @Nullable
    private static EventManager.Started start(MinecraftServer server, EventKind k, RandomSource random) {
        return switch (k) {
            case ZOMBIE -> EventManager.start(server, k, VivaConfig.zombieDays() * EventText.DAY, new net.minecraft.nbt.CompoundTag());
            case BLOODMOON -> BloodMoonEvent.start(server, 1);
            case FULLMOON -> EventManager.start(server, k, VivaConfig.fullMoonNights() * EventText.DAY, new net.minecraft.nbt.CompoundTag());
            case METEOR -> EventManager.start(server, k, VivaConfig.meteorDays() * EventText.DAY, new net.minecraft.nbt.CompoundTag());
            case OUTBREAK -> EventManager.start(server, k, VivaConfig.outbreakDays() * EventText.DAY, new net.minecraft.nbt.CompoundTag());
            case WEATHER -> WeatherEvent.start(server, random.nextBoolean(), VivaConfig.weatherDays());
            case NOTICED -> {
                List<ServerPlayer> ps = EventWorld.survivors(server);
                yield ps.isEmpty() || NoticedEvent.refuse(server) != null ? null
                        : NoticedEvent.start(server, ps.get(random.nextInt(ps.size())), VivaConfig.noticedMinutes());
            }
            case BOSS -> {
                List<BossType> types = bossesForStage(ServerStage.get(server));
                yield types.isEmpty() ? null : BossHuntEvent.start(server, types.get(random.nextInt(types.size())), VivaConfig.bossDays() * EventText.DAY, null);
            }
            case MARAUDERS -> {
                List<ServerPlayer> ps = EventWorld.survivors(server);
                if (ps.isEmpty()) yield null;
                ServerPlayer p = ps.get(random.nextInt(ps.size()));
                yield MarauderEvent.start(server, p.getScoreboardName(), RaidEvent.target(server, p.getGameProfile(), p), VivaConfig.marauderLevel(),
                        VivaConfig.marauderDays() * EventText.DAY);
            }
            default -> null;
        };
    }

    /** Боссы, чья стадия (events.boss_stages, без строки — 1) не выше stage. */
    static List<BossType> bossesForStage(int stage) {
        List<BossType> out = new ArrayList<>();
        for (BossType t : BossType.all().values()) if (bossStage(t.id()) <= stage) out.add(t);
        return out;
    }

    static int bossStage(String id) {
        for (String line : VivaConfig.bossStages()) {
            int eq = line.indexOf('=');
            if (eq > 0 && line.substring(0, eq).trim().equals(id)) {
                try {
                    return Integer.parseInt(line.substring(eq + 1).trim());
                } catch (NumberFormatException e) {
                    return 1;
                }
            }
        }
        return 1;
    }
}
