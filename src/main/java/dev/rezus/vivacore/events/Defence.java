package dev.rezus.vivacore.events;

import dev.rezus.vivacore.VivaConfig;
import dev.rezus.vivacore.VivaCore;
import dev.rezus.vivacore.builder.Builder;
import dev.rezus.vivacore.journal.Journal;
import dev.rezus.vivacore.orion.Orion;
import dev.rezus.vivacore.structures.Structures;
import dev.rezus.vivacore.zones.Nexus;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

/**
 * Финал обороны Земли (решение Батыра 30.12, тексты — docs/lore/finale-earth.md): код ОРИОНа введён → заражённые машины →
 * титан → через gunshipDays вертолёт → после победы через nukeDays последняя ракета. Каждый шаг ждёт победы в прошлом.
 * Шаг ведёт обычный ивент ({@link EventData}), порядок и сроки — {@link DefenceData}: и то и другое переживает перезапуск.
 * Время идёт только с игроками в сети, день — 20 минут. Код введён до обновы — цепочка начинается так же.
 * Номеров в «09 Тесты» нет — DefenceGameTests.
 */
public final class Defence {
    private Defence() {}

    enum Step { NONE, MECHS, TITAN, GUNSHIP, NUKE, OVER }

    /** Отметка в данных ивента: он — шаг обороны. Босс сам не уходит, ракета ждёт игроков. */
    static final String DEFENCE = "defence";
    private static final String TITAN = "mech_titan", GUNSHIP = "gunship";
    private static final int MINUTE = 1200;

    /** На сервере тестов отмена ОРИОНа — часть других проверок: там цепочка только по флагу. */
    static boolean inTests;

    static boolean mine(CompoundTag data) {
        return data.getBoolean(DEFENCE);
    }

    private static boolean off(MinecraftServer server) {
        return !VivaConfig.defenceEnabled() || server instanceof net.minecraft.gametest.framework.GameTestServer && !inTests;
    }

    /** Оборона позади: ждать больше нечего. Выключена в конфиге — финал как раньше, сразу после кода и Нексуса. */
    public static boolean over(MinecraftServer server) {
        return !VivaConfig.defenceEnabled() || DefenceData.get(server).step == Step.OVER;
    }

    /** Первые машины уже пришли, а конца ещё нет. */
    public static boolean underway(MinecraftServer server) {
        DefenceData d = DefenceData.get(server);
        return VivaConfig.defenceEnabled() && d.step != Step.NONE && d.step != Step.OVER && (d.step != Step.MECHS || d.event != 0);
    }

    /** Титан побеждён, вертолёта ещё нет: дни, чтобы подготовиться. */
    public static boolean beforeGunship(MinecraftServer server) {
        DefenceData d = DefenceData.get(server);
        return VivaConfig.defenceEnabled() && d.step == Step.GUNSHIP && d.event == 0;
    }

    /** Идёт бой обороны: машины, титан или вертолёт уже здесь, ракета пущена. Между шагами, в отсчёт до пуска и после победы — нет. */
    public static boolean fighting(MinecraftServer server) {
        DefenceData d = DefenceData.get(server);
        ActiveEvent e = d.step == Step.OVER || d.event == 0 ? null : EventData.get(server).byId(d.event);
        return e != null && (e.kind() != EventKind.NUKE || NukeEvent.phase(e) != NukeEvent.COUNTDOWN);
    }

    // ---------------------------------------------------------------- ход

    static void tick(MinecraftServer server) {
        if (!off(server)) run(server, Builder.players(server));
    }

    /** Один тик цепочки. @param players сколько игроков в сети; без них время стоит */
    static void run(MinecraftServer server, int players) {
        DefenceData d = DefenceData.get(server);
        boolean cancelled = Orion.isProgramCancelled(server);
        if (!cancelled) {
            if (d.step != Step.NONE) reset(server); // оператор вернул программу
            return;
        }
        if (d.step == Step.OVER || players == 0) return;
        if (d.step == Step.NONE) {
            d.go(Step.MECHS, VivaConfig.defenceStartMinutes() * MINUTE);
            VivaCore.LOGGER.info("Viva Core: финал обороны — код введён, первые машины через {} мин", VivaConfig.defenceStartMinutes());
        }
        if (server.getTickCount() % 100 == 0) for (ServerPlayer p : server.getPlayerList().getPlayers()) journal(server, p);
        if (d.event != 0) {
            if (EventData.get(server).byId(d.event) != null) return;
            d.go(d.step, 0); // ивент пропал без следа (правка сохранения) — шаг сначала
        }
        if (d.left > 0) {
            d.left--;
            d.setDirty();
        } else if (server.getTickCount() % 100 == 0) {
            begin(server, d);
        }
    }

    /**
     * Ивент этого шага уже идёт, а номера его нет: шаг и ивенты лежат в разных файлах, и после сбоя один бывает старше другого.
     * Новый начать нельзя — занят, а босс обороны сам не уходит, и цепочка встала бы навсегда. Берём этот ивент своим.
     */
    private static boolean adopt(MinecraftServer server, DefenceData d) {
        for (ActiveEvent e : EventData.get(server).events()) {
            if (!mine(e.data()) || !fits(d.step, e)) continue;
            d.event = e.id();
            d.setDirty();
            VivaCore.LOGGER.warn("Viva Core: финал обороны — шаг {} уже идёт, ивент №{} снова наш", d.step, e.id());
            return true;
        }
        return false;
    }

    private static boolean fits(Step step, ActiveEvent e) {
        return switch (step) {
            case MECHS -> e.kind() == EventKind.DEFENCE;
            case TITAN -> e.kind() == EventKind.BOSS && TITAN.equals(e.data().getString(BossHuntEvent.TYPE));
            case GUNSHIP -> e.kind() == EventKind.BOSS && GUNSHIP.equals(e.data().getString(BossHuntEvent.TYPE));
            case NUKE -> e.kind() == EventKind.NUKE;
            default -> false;
        };
    }

    /** Начать шаг. Не вышло (мирная сложность, такой ивент уже идёт, цели нет) — ещё раз через 5 секунд. */
    static void begin(MinecraftServer server, DefenceData d) {
        if (adopt(server, d)) return;
        if (d.step == Step.TITAN || d.step == Step.GUNSHIP) {
            BossType type = BossType.byId(d.step == Step.TITAN ? TITAN : GUNSHIP);
            if (type == null) {
                VivaCore.LOGGER.warn("Viva Core: финал обороны — босса шага {} нет в events.boss.types, шаг пропущен", d.step);
                next(server, d);
                return;
            }
        }
        CompoundTag data = new CompoundTag();
        data.putBoolean(DEFENCE, true);
        EventManager.Started s = switch (d.step) {
            case MECHS -> DefenceEvent.start(server, data);
            case TITAN -> BossHuntEvent.start(server, BossType.byId(TITAN), VivaConfig.bossDays() * EventText.DAY, null, data);
            case GUNSHIP -> BossHuntEvent.start(server, BossType.byId(GUNSHIP), VivaConfig.bossDays() * EventText.DAY, null, data);
            case NUKE -> {
                RandomEvents.Victim v = RandomEvents.victim(server, server.overworld().random, EventKind.NUKE);
                yield v == null ? null : NukeEvent.start(server, v.name(), v.at().pos(), VivaConfig.defenceNukeDays(), -1, data);
            }
            default -> null;
        };
        if (s == null || s.event() == null) {
            if (server.getTickCount() % MINUTE == 0) VivaCore.LOGGER.info("Viva Core: финал обороны, шаг {} ждёт: {}", d.step,
                    s == null || s.error() == null ? "целей нет" : s.error().getString());
            return;
        }
        d.event = s.event().id();
        d.setDirty();
        VivaCore.LOGGER.info("Viva Core: финал обороны — шаг {}, ивент №{}", d.step, d.event);
    }

    /** Ивент кончился ({@link EventManager#end}, слова о конце уже сказаны). */
    static void ended(MinecraftServer server, ActiveEvent e, EventLogic.End reason) {
        DefenceData d = DefenceData.get(server);
        if (e.id() != d.event || d.event == 0) return;
        if (reason == EventLogic.End.STOPPED) {
            // оператор остановил ивент, а не цепочку: шаг вернётся. Пропустить его — /viva admin event defence next
            d.go(d.step, EventText.DAY);
            VivaCore.LOGGER.info("Viva Core: финал обороны — шаг {} остановлен оператором, повторится через игровой день", d.step);
            return;
        }
        if (d.step == Step.NUKE) d.downed = reason == EventLogic.End.WON;
        next(server, d);
    }

    /** Последняя ракета взорвалась: оборона позади, дальше только радиация. */
    static void exploded(MinecraftServer server, ActiveEvent e) {
        DefenceData d = DefenceData.get(server);
        if (d.step != Step.NUKE || e.id() != d.event) return;
        d.downed = false;
        next(server, d);
    }

    private static void next(MinecraftServer server, DefenceData d) {
        switch (d.step) {
            case NONE -> d.go(Step.MECHS, 0);
            case MECHS -> d.go(Step.TITAN, VivaConfig.defenceTitanMinutes() * MINUTE);
            case TITAN -> d.go(Step.GUNSHIP, VivaConfig.defenceGunshipDays() * EventText.DAY);
            case GUNSHIP -> d.go(Step.NUKE, 0);
            default -> {
                if (d.step == Step.OVER) return;
                d.go(Step.OVER, 0);
                EventManager.broadcast(server, Component.translatable("vivacore.defence.over").withStyle(ChatFormatting.GREEN));
                if (Nexus.saved(server)) EventManager.broadcast(server, Component.translatable("vivacore.finale.earth.broadcast").withStyle(ChatFormatting.GREEN));
                else EventManager.broadcast(server, Component.translatable("vivacore.defence.over.nexus").withStyle(ChatFormatting.GOLD));
            }
        }
        VivaCore.LOGGER.info("Viva Core: финал обороны — дальше {}, через {} с", d.step, d.left / 20);
    }

    /** Для тестов: оборона позади или ещё не начиналась. */
    public static void setOver(MinecraftServer server, boolean over) {
        DefenceData.get(server).go(over ? Step.OVER : Step.NONE, 0);
    }

    /** Для тестов: титан побеждён, до вертолёта ещё дни. */
    public static void setBeforeGunship(MinecraftServer server) {
        DefenceData.get(server).go(Step.GUNSHIP, EventText.DAY);
    }

    /** Для тестов: первые машины позади, оборона идёт. */
    public static void setUnderway(MinecraftServer server) {
        DefenceData.get(server).go(Step.TITAN, EventText.DAY);
    }

    static void reset(MinecraftServer server) {
        DefenceData d = DefenceData.get(server);
        ActiveEvent e = d.event == 0 ? null : EventData.get(server).byId(d.event);
        d.downed = false;
        d.go(Step.NONE, 0);
        if (e != null) EventManager.end(server, e, EventLogic.End.STOPPED);
    }

    // ---------------------------------------------------------------- слова

    /** Записи «Последняя сводка», «Четыре сотни пуль» и «Досчитаем»: всем, и тем, кто войдёт позже. */
    static void journal(MinecraftServer server, ServerPlayer p) {
        if (Builder.is(p)) return;
        DefenceData d = DefenceData.get(server);
        if (d.step.compareTo(Step.MECHS) > 0 || d.step == Step.MECHS && d.event != 0) read(p, Journal.DEFENCE);
        if (d.step.compareTo(Step.TITAN) > 0) read(p, Journal.GUNSHIP);
        if (d.step.compareTo(Step.NUKE) > 0 || d.step == Step.NUKE && d.event != 0) read(p, Journal.COUNTDOWN);
    }

    private static void read(ServerPlayer p, String source) {
        Journal.Entry e = Journal.next(p, source);
        if (e != null) Journal.open(p, e);
    }

    /**
     * Что Живе сказать об обороне сейчас; null — нечего. Только о том, что идёт: устаревшие слова вошедшему позже не звучат.
     * Каждая реплика — раз на игрока, отметку ставит ZhivaStory.
     */
    @Nullable
    public static String zhivaLine(MinecraftServer server, Set<String> said) {
        for (String k : now(server)) if (!said.contains(k)) return k;
        return null;
    }

    private static List<String> now(MinecraftServer server) {
        if (!VivaConfig.defenceEnabled()) return List.of();
        DefenceData d = DefenceData.get(server);
        boolean soon = d.event != 0 || d.left <= VivaConfig.defenceWarnMinutes() * MINUTE;
        return switch (d.step) {
            case NONE -> List.of();
            case MECHS -> d.event != 0 ? List.of("defence.omen") : List.of();
            case TITAN -> soon ? List.of("defence.titan") : List.of();
            case GUNSHIP -> List.of(soon ? "defence.gunship" : "defence.titan.done");
            case NUKE -> {
                ActiveEvent e = EventData.get(server).byId(d.event);
                if (e == null) yield List.of("defence.gunship.done");
                if (NukeEvent.phase(e) != NukeEvent.COUNTDOWN || e.remaining() <= VivaConfig.defenceSoonMinutes() * MINUTE) yield List.of("defence.hour");
                yield e.remaining() <= EventText.DAY ? List.of("defence.day") : List.of("defence.gunship.done", "event.nuke");
            }
            case OVER -> {
                List<String> out = new ArrayList<>(List.of(d.downed ? "defence.downed" : "defence.survived"));
                if (!Structures.nexusDestroyed(server)) out.add("defence.nexus");
                yield out;
            }
        };
    }

    /** Реплики, которые для впервые вошедшего — уже прошлое. */
    public static List<String> past(MinecraftServer server) {
        return over(server) ? now(server) : List.of();
    }

    /** Лицо Живы. */
    @Nullable
    public static String occasion(String key) {
        return switch (key) {
            case "defence.omen", "defence.gunship", "defence.gunship.done" -> "worried";
            case "defence.titan", "event.nuke", "defence.hour" -> "fear";
            case "defence.titan.done", "defence.day" -> "care";
            case "defence.survived", "defence.nexus" -> "warm";
            case "defence.downed" -> "happy";
            default -> null;
        };
    }

    // ---------------------------------------------------------------- команды

    /** Для оператора: какой шаг и сколько до него. */
    static Component status(MinecraftServer server) {
        DefenceData d = DefenceData.get(server);
        Component step = Component.translatable("vivacore.event.command.defence.step." + d.step.name().toLowerCase(java.util.Locale.ROOT));
        if (!VivaConfig.defenceEnabled()) return Component.translatable("vivacore.event.command.defence.off");
        if (d.step == Step.NONE || d.step == Step.OVER) return Component.translatable("vivacore.event.command.defence", step);
        return Component.translatable(d.event != 0 ? "vivacore.event.command.defence.active" : "vivacore.event.command.defence.waits", step, EventText.span(d.left));
    }

    /** Оператор: ждёт — начать сейчас, идёт — засчитать победу. @return есть ли что двигать */
    static boolean skip(MinecraftServer server) {
        DefenceData d = DefenceData.get(server);
        if (off(server) || d.step == Step.NONE || d.step == Step.OVER) return false;
        if (d.event == 0) {
            d.go(d.step, 0);
            return true;
        }
        ActiveEvent e = EventData.get(server).byId(d.event);
        next(server, d); // сначала шаг: конец ивента уже ничего не сдвинет
        if (e != null) EventManager.end(server, e, EventLogic.End.STOPPED);
        return true;
    }
}
