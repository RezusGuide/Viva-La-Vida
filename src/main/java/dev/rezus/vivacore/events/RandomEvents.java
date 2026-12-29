package dev.rezus.vivacore.events;

import dev.rezus.vivacore.VivaConfig;
import dev.rezus.vivacore.VivaCore;
import dev.rezus.vivacore.stage.ServerStage;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.GlobalPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;

/**
 * Запуск события без оператора (задачи 22 и 23): цель — случайный игрок, боссы — по стадии. Когда запускать, решает
 * {@link StoryEvents}. Номера в «09 Тесты» нет — EventGameTests22.commandsAndRandom, StoryGameTests.
 */
public final class RandomEvents {
    private RandomEvents() {}

    /** null — некому или нечего. */
    @Nullable
    static EventManager.Started start(MinecraftServer server, StoryEvents.Spec s, RandomSource random) {
        EventKind k = EventKind.byId(s.kind());
        if (k == null) return null;
        CompoundTag none = new CompoundTag();
        return switch (k) {
            case ZOMBIE -> EventManager.start(server, k, VivaConfig.zombieDays() * EventText.DAY, none);
            case SPRING -> EventManager.start(server, k, VivaConfig.springDays() * EventText.DAY, none);
            case BLOODMOON -> BloodMoonEvent.start(server, 1);
            case FULLMOON -> EventManager.start(server, k, VivaConfig.fullMoonNights() * EventText.DAY, none);
            case METEOR -> EventManager.start(server, k, VivaConfig.meteorDays() * EventText.DAY, none);
            case OUTBREAK -> dev.rezus.vivacore.structures.Structures.nexusDestroyed(server) ? null : EventManager.start(server, k, VivaConfig.outbreakDays() * EventText.DAY, none);
            case WEATHER -> WeatherEvent.start(server, s.arg().isEmpty() ? random.nextBoolean() : s.arg().equals("snow"), VivaConfig.weatherDays());
            case NOTICED -> {
                ServerPlayer p = someone(server, random);
                yield p == null ? null : NoticedEvent.start(server, p, VivaConfig.noticedMinutes(), true);
            }
            case BOSS -> {
                BossType t = BossType.byId(s.arg());
                List<BossType> types = t != null ? List.of(t) : bossesForStage(ServerStage.get(server));
                yield types.isEmpty() ? null : BossHuntEvent.start(server, types.get(random.nextInt(types.size())), VivaConfig.bossDays() * EventText.DAY, null);
            }
            case MARAUDERS -> {
                Victim v = victim(server, random, k);
                yield v == null ? null : MarauderEvent.start(server, v.name(), v.at(),
                        VivaConfig.marauderLevel(), VivaConfig.marauderDays() * EventText.DAY);
            }
            case RAID -> {
                Victim v = victim(server, random, k);
                yield v == null ? null : RaidEvent.start(server, v.name(), v.at(),
                        VivaConfig.raidLevel(), VivaConfig.raidDays() * EventText.DAY);
            }
            case NUKE -> {
                Victim v = victim(server, random, k);
                yield v == null ? null : NukeEvent.start(server, v.name(), v.at().pos(), VivaConfig.nukeCountdownDays());
            }
            case NEWYEAR, DEFENCE -> null; // праздник — по датам, оборона — после кода ОРИОНа
        };
    }

    /** По кому бьют и куда. */
    record Victim(String name, GlobalPos at) {}

    /** Случайный игрок, у которого есть цель вне деревни (и в обычном мире). Нет цели — пропускаем его, берём другого. */
    @Nullable
    static Victim victim(MinecraftServer server, RandomSource random, EventKind kind) {
        List<ServerPlayer> ps = new ArrayList<>(EventWorld.survivors(server));
        while (!ps.isEmpty()) {
            ServerPlayer p = ps.remove(random.nextInt(ps.size()));
            GlobalPos at = RaidEvent.target(server, p.getGameProfile(), p);
            if (at != null && at.dimension() == Level.OVERWORLD) return new Victim(p.getScoreboardName(), at);
            VivaCore.LOGGER.info("Viva Core: событие {} — игрок {} пропущен: базы вне деревни нет", kind.id, p.getScoreboardName());
        }
        return null;
    }

    /** Случайный игрок верхнего мира в выживании. */
    @Nullable
    private static ServerPlayer someone(MinecraftServer server, RandomSource random) {
        List<ServerPlayer> ps = EventWorld.survivors(server);
        return ps.isEmpty() ? null : ps.get(random.nextInt(ps.size()));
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
