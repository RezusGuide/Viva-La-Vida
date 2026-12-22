package dev.rezus.vivacore.events;

import dev.rezus.vivacore.VivaConfig;
import dev.rezus.vivacore.VivaCore;
import dev.rezus.vivacore.knowledge.StageTrial;
import dev.rezus.vivacore.orion.Orion;
import dev.rezus.vivacore.stage.ServerStage;
import dev.rezus.vivacore.zhiva.ZhivaCloseness;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.RandomSource;

/**
 * События по порогам знаний (задача 23, п. 1; заметка 20, п. 4). Порог — процент знаний стадии, тот же, что у испытания.
 * Достигнут — событие один раз запускается «по сюжету»: отложенный старт и предупреждение Живы; потом оно в пуле
 * случайных. Условия считаются только когда изучено знание или сменилась стадия и раз в игровой день на рассвете.
 * Раз в секунду сравниваются номер дня и время отложенного старта — больше ничего. Номеров в «09 Тесты» нет —
 * {@code StoryGameTests}.
 */
public final class StoryEvents {
    private StoryEvents() {}

    /** Особый вид в таблице: включить армию ОРИОНа. */
    static final String ARMY = "army";

    /** Событие таблицы: вид и уточнение («boss:yeti», «weather:snow»); вес — для пула. */
    record Spec(String kind, String arg, double weight) {
        @Nullable
        static Spec parse(String s) {
            String t = s.trim();
            double w = 1;
            int star = t.indexOf('*');
            if (star >= 0) {
                try {
                    w = Math.max(0, Double.parseDouble(t.substring(star + 1).trim()));
                } catch (NumberFormatException e) {
                    return null;
                }
                t = t.substring(0, star).trim();
            }
            int colon = t.indexOf(':');
            String kind = colon < 0 ? t : t.substring(0, colon), arg = colon < 0 ? "" : t.substring(colon + 1);
            return kind.equals(ARMY) || EventKind.byId(kind) != null ? new Spec(kind, arg, w) : null;
        }

        String id() {
            return arg.isEmpty() ? kind : kind + ":" + arg;
        }
    }

    /** Строка таблицы «стадия|процент|первый раз|пул через запятую». */
    record Row(int stage, int percent, Spec first, List<Spec> pool) {
        /** Без процента: правка порога в конфиге не повторит «первый раз». */
        String key() {
            return stage + "/" + first.id();
        }

        @Nullable
        static Row parse(String line) {
            String[] p = line.split("\\|", -1);
            if (p.length < 3) return null;
            try {
                Spec first = Spec.parse(p[2]);
                if (first == null) return null;
                List<Spec> pool = new ArrayList<>();
                if (p.length > 3) for (String s : p[3].split(",")) if (!s.isBlank() && Spec.parse(s) instanceof Spec x) pool.add(x);
                return new Row(Integer.parseInt(p[0].trim()), Integer.parseInt(p[1].trim()), first, pool);
            } catch (NumberFormatException e) {
                return null;
            }
        }
    }

    static List<Row> table() {
        List<Row> out = new ArrayList<>();
        for (String line : VivaConfig.storyTable()) {
            Row r = Row.parse(line);
            if (r != null) out.add(r);
            else VivaCore.LOGGER.warn("Viva Core: строка events.story.table не разобрана: {}", line);
        }
        return out;
    }

    /** Порог строки достигнут. 0 % — сразу, как открыта стадия. */
    static boolean reached(MinecraftServer server, Row r) {
        return ServerStage.get(server) >= r.stage() && (r.percent() <= 0 || StageTrial.percentReached(server, r.stage(), r.percent()));
    }

    /** На сервере тестов игроки прошлых прогонов знают почти всё — там только по флагу. */
    static boolean inTests;

    private static boolean off(MinecraftServer server) {
        return !VivaConfig.storyEnabled() || server instanceof net.minecraft.gametest.framework.GameTestServer && !inTests;
    }

    /** Изучено знание или сменилась стадия: не пройден ли новый порог. */
    public static void onKnowledge(MinecraftServer server) {
        if (!off(server)) check(server);
    }

    /** Раз в секунду: не рассвело ли и не пора ли запускать отложенное. */
    static void tick(MinecraftServer server) {
        if (server.getTickCount() % 20 != 0 || off(server)) return;
        StoryData d = StoryData.get(server);
        long day = ZhivaCloseness.day(server);
        if (day != d.lastDay) {
            boolean dawn = d.lastDay >= 0 && day > d.lastDay;
            d.lastDay = day;
            d.setDirty();
            if (dawn) onDawn(server, server.overworld().random);
        }
        if (d.pending != null && !d.paused && server.overworld().getGameTime() >= d.pendingAt && dev.rezus.vivacore.builder.Builder.players(server) > 0) launch(server);
    }

    static void onDawn(MinecraftServer server, RandomSource random) {
        check(server);
        roll(server, random, dev.rezus.vivacore.builder.Builder.players(server));
    }

    /** Новые пороги: армия — сразу, событие — одно, остальные ждут следующего рассвета. */
    static void check(MinecraftServer server) {
        StoryData d = StoryData.get(server);
        if (d.paused) return;
        boolean busy = d.pending != null || busy(server) || d.lastEventDay == ZhivaCloseness.day(server);
        for (Row r : table()) {
            boolean army = r.first().kind().equals(ARMY);
            if (d.done.contains(r.key()) || busy && !army || !reached(server, r)) continue;
            if (army) {
                d.done.add(r.key());
                d.setDirty();
                wakeArmy(server);
            } else if (possible(server, r.first())) {
                schedule(server, r.first(), r.key());
                busy = true;
            }
        }
    }

    /** Бросок раз в день: пул — события, чей «первый раз» уже был. */
    static boolean roll(MinecraftServer server, RandomSource random, int players) {
        StoryData d = StoryData.get(server);
        if (d.paused || d.pending != null || players < VivaConfig.storyMinPlayers() || busy(server)) return false;
        if (d.lastEventDay >= 0 && Math.abs(ZhivaCloseness.day(server) - d.lastEventDay) < VivaConfig.storyGapDays()) return false;
        if (random.nextDouble() >= VivaConfig.storyChance()) return false;
        Spec s = pick(server, random);
        if (s == null) return false;
        schedule(server, s, "");
        return true;
    }

    /** Случайное событие пула по весам; null — подходящих нет. */
    @Nullable
    static Spec pick(MinecraftServer server, RandomSource random) {
        StoryData d = StoryData.get(server);
        List<Spec> pool = new ArrayList<>();
        double sum = 0;
        for (Row r : table()) {
            if (!d.done.contains(r.key())) continue;
            for (Spec s : r.pool()) {
                if (s.weight() <= 0 || s.kind().equals(ARMY) || !possible(server, s) || EventManager.isActive(server, EventKind.byId(s.kind()))) continue;
                pool.add(s);
                sum += s.weight();
            }
        }
        double at = random.nextDouble() * sum;
        for (Spec s : pool) if ((at -= s.weight()) < 0) return s;
        return pool.isEmpty() ? null : pool.getLast();
    }

    /** Идёт большое событие (всё, кроме events.story.small). */
    static boolean busy(MinecraftServer server) {
        for (ActiveEvent e : EventData.get(server).events()) if (!VivaConfig.storySmall().contains(e.kind().id)) return true;
        return false;
    }

    /** Есть ли смысл предупреждать: после отмены программы ОРИОН не шлёт ни машин, ни ракет. */
    private static boolean possible(MinecraftServer server, Spec s) {
        return switch (s.kind()) {
            case "noticed" -> !Orion.isProgramCancelled(server);
            case "nuke" -> !VivaConfig.nukeOrionCancels() || !Orion.isProgramCancelled(server);
            case "boss" -> s.arg().isEmpty() || BossType.byId(s.arg()) != null;
            default -> true;
        };
    }

    private static void schedule(MinecraftServer server, Spec s, String key) {
        StoryData d = StoryData.get(server);
        int minutes = VivaConfig.storyWarnMinutes();
        d.pending = s.id();
        d.pendingKey = key;
        d.pendingAt = server.overworld().getGameTime() + minutes * 1200L;
        d.setDirty();
        int warned = ZhivaCloseness.warn(server, s.kind(), minutes);
        VivaCore.LOGGER.info("Viva Core: событие {} ({}) начнётся через {} мин; Жива предупредила: {}", s.id(), key.isEmpty() ? "случайное" : "по сюжету",
                minutes, warned);
    }

    /** Время отложенного события пришло. Идёт другое большое (запустили вручную) — подождёт. */
    static void launch(MinecraftServer server) {
        StoryData d = StoryData.get(server);
        Spec s = d.pending == null ? null : Spec.parse(d.pending);
        if (s != null && busy(server)) return;
        String key = d.pendingKey;
        d.pending = null;
        d.pendingKey = "";
        d.setDirty();
        if (s == null) return;
        EventManager.Started started = RandomEvents.start(server, s, server.overworld().random);
        if (started == null || started.event() == null) {
            // «первый раз» не засчитан — попробуем на следующем рассвете
            VivaCore.LOGGER.info("Viva Core: событие {} не началось: {}", s.id(), started == null || started.error() == null ? "некому" : started.error().getString());
            return;
        }
        d.lastEventDay = ZhivaCloseness.day(server);
        if (!key.isEmpty()) d.done.add(key);
        d.setDirty();
    }

    /** Порог армии: включить и сказать всем. Выключит её потом оператор — сама второй раз не включится. */
    private static void wakeArmy(MinecraftServer server) {
        if (VivaConfig.armyEnabled() || Orion.isProgramCancelled(server)) return;
        VivaConfig.ARMY_ENABLED.set(true);
        if (!inTests) VivaConfig.ARMY_ENABLED.save();
        EventManager.broadcast(server, Component.translatable("vivacore.event.army.awake").withStyle(ChatFormatting.DARK_RED));
        ZhivaCloseness.eventStarted(server, ARMY);
        VivaCore.LOGGER.info("Viva Core: порог знаний — армия ОРИОНа включена");
    }

    /** /viva admin event pause|resume. Отложенное на паузе ждёт; после неё предупреждение — заново. */
    static boolean pause(MinecraftServer server, boolean on) {
        StoryData d = StoryData.get(server);
        if (d.paused == on) return false;
        d.paused = on;
        d.setDirty();
        if (!on) {
            Spec s = d.pending == null ? null : Spec.parse(d.pending);
            if (s != null) schedule(server, s, d.pendingKey);
            else if (!off(server)) check(server);
        }
        return true;
    }
}
