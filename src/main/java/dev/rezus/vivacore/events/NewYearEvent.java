package dev.rezus.vivacore.events;

import dev.rezus.vivacore.VivaConfig;
import dev.rezus.vivacore.VivaCore;
import dev.rezus.vivacore.village.NewYear;
import java.time.LocalDate;
import java.time.MonthDay;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import javax.annotation.Nullable;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;

/**
 * «Новый снег» (Мыслитель, 23.12; тексты — писатель): снег готовым {@link WeatherEvent}, ёлка на площади деревни, подарок старосты один раз
 * каждому, салют в полночь 1 января. Сам начинается по датам реального времени (newyear.from/to, пояс newyear.zone), один раз за сезон;
 * идёт до конца последнего дня, таймер — по часам, а не по тикам. После — ёлку убирает, снег тает ({@link WeatherEvent#onEnd}).
 * Деревенская часть — {@link NewYear}.
 */
public final class NewYearEvent extends EventLogic {
    /** Часы: в тестах подменяются. */
    public static java.util.function.LongSupplier clock = System::currentTimeMillis;

    static final String END = "end", MIDNIGHT = "midnight", SEASON = "season", SOON = "soon", DONE = "done", SNOW = "snowId";

    /** На тестовом сервере сам не начинается (тесты в праздники не должны засыпать снегом), кроме своего теста. */
    static boolean autoInTests;

    /** Сам, по датам: сезон этого года ещё не начинался — начать. */
    static void auto(MinecraftServer server) {
        if (!VivaConfig.newYearAuto() || EventManager.isActive(server, EventKind.NEWYEAR)) return;
        if (server instanceof net.minecraft.gametest.framework.GameTestServer && !autoInTests) return;
        Window w = window(clock.getAsLong());
        if (w == null || EventData.get(server).newYearSeason == w.season) return;
        start(server, w.end, w.midnight, w.season);
    }

    /** Командой оператора: на days игровых дней (по 20 минут). Полночь — настоящая, если попадает в эти дни. */
    static EventManager.Started manual(MinecraftServer server, int days) {
        long now = clock.getAsLong(), end = now + days * 20L * 60_000L;
        ZonedDateTime z = ZonedDateTime.ofInstant(java.time.Instant.ofEpochMilli(now), zone());
        int season = z.getMonthValue() >= 7 ? z.getYear() : z.getYear() - 1;
        return start(server, end, midnight(season), season);
    }

    /** Начать до end (мс). Снега ещё нет — свой снегопад, его потом и остановим. */
    public static EventManager.Started start(MinecraftServer server, long end, long midnight, int season) {
        long ms = end - clock.getAsLong();
        if (ms <= 0) return EventManager.Started.fail(Component.translatable("vivacore.event.error.running", Component.translatable("vivacore.event.newyear")));
        CompoundTag data = new CompoundTag();
        data.putLong(END, end);
        data.putLong(MIDNIGHT, midnight);
        data.putInt(SEASON, season);
        EventManager.Started s = EventManager.start(server, EventKind.NEWYEAR, (int) Math.min(Integer.MAX_VALUE, ms / 50), data);
        if (s.event() == null) return s;
        EventData d = EventData.get(server);
        d.newYearSeason = season;
        snow(server, s.event(), ms);
        NewYear.begin(server, s.event().data());
        d.setDirty();
        return s;
    }

    /** Свой снегопад до конца праздника. Идёт чужая погода — не мешаем, начнём после неё. */
    private static void snow(MinecraftServer server, ActiveEvent e, long ms) {
        if (EventManager.isActive(server, EventKind.WEATHER)) return;
        EventManager.quiet = true;
        try {
            EventManager.Started snow = WeatherEvent.start(server, true, (int) Math.max(1, (ms + EventText.DAY * 50L - 1) / (EventText.DAY * 50L)));
            if (snow.event() != null) e.data().putInt(SNOW, snow.event().id());
        } finally {
            EventManager.quiet = false;
        }
    }

    @Override
    boolean ownTimer() {
        return true;
    }

    @Override
    void tick(MinecraftServer server, ActiveEvent e) {
        if (server.getTickCount() % 20 != 0) return;
        CompoundTag data = e.data();
        long now = clock.getAsLong(), midnight = data.getLong(MIDNIGHT);
        e.setRemaining((int) Math.clamp((data.getLong(END) - now) / 50, 0, Integer.MAX_VALUE));
        EventData.get(server).setDirty();
        int soon = VivaConfig.newYearSoon();
        if (soon > 0 && !data.getBoolean(SOON) && now < midnight && now >= midnight - soon * 60_000L) {
            data.putBoolean(SOON, true);
            EventManager.broadcast(server, Component.translatable("vivacore.event.newyear.soon", (midnight - now + 59_999) / 60_000));
        }
        // полночь один раз; проспали её (сервер был выключен дольше 10 минут) — без салюта, но и без второго
        if (!data.getBoolean(DONE) && now >= midnight) {
            data.putBoolean(DONE, true);
            if (now < midnight + 10 * 60_000L) {
                EventManager.broadcast(server, Component.translatable("vivacore.event.newyear.midnight").copy().withStyle(net.minecraft.ChatFormatting.GOLD));
                NewYear.midnight(server, data);
            }
        }
        NewYear.tick(server, data);
        ActiveEvent snow = data.contains(SNOW) ? EventData.get(server).byId(data.getInt(SNOW)) : null;
        if (snow != null) snow.setRemaining(e.remaining() + 1200); // проспанные ночи не должны кончить снег раньше праздника
        else if (!data.contains(SNOW) && server.getTickCount() % 1200 == 0) snow(server, e, data.getLong(END) - now);
        if (e.remaining() <= 0) EventManager.end(server, e, End.TIME);
    }

    @Override
    void onEnd(MinecraftServer server, ActiveEvent e, End reason) {
        NewYear.finish(server, e.data());
        if (!e.data().contains(SNOW)) return;
        int id = e.data().getInt(SNOW);
        for (ActiveEvent w : EventData.get(server).events()) {
            if (w.id() != id || w.kind() != EventKind.WEATHER) continue;
            EventManager.quiet = true;
            try {
                EventManager.end(server, w, End.STOPPED); // снег тает
            } finally {
                EventManager.quiet = false;
            }
        }
    }

    @Override
    String icon(ActiveEvent e) {
        return "snow";
    }

    @Override
    public Component title(ActiveEvent e) {
        return Component.translatable("vivacore.event.newyear");
    }

    @Override
    Component startMessage(ActiveEvent e) {
        return Component.translatable("vivacore.event.newyear.start");
    }

    @Override
    Component endMessage(ActiveEvent e, End reason) {
        return Component.translatable("vivacore.event.newyear.end");
    }

    // ---------------------------------------------------------------- даты

    record Window(int season, long end, long midnight) {}

    /** Окно дат, в которое попадает now; null — не праздник. Сезон — год начала окна. */
    @Nullable
    static Window window(long now) {
        try {
            ZoneOffset zone = zone();
            LocalDate today = ZonedDateTime.ofInstant(java.time.Instant.ofEpochMilli(now), zone).toLocalDate();
            MonthDay from = MonthDay.parse("--" + VivaConfig.newYearFrom()), to = MonthDay.parse("--" + VivaConfig.newYearTo());
            for (int season : new int[]{today.getYear(), today.getYear() - 1}) {
                LocalDate a = from.atYear(season), b = to.atYear(to.isBefore(from) ? season + 1 : season);
                if (!today.isBefore(a) && !today.isAfter(b)) return new Window(season, b.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli(), midnight(season));
            }
        } catch (RuntimeException ex) {
            VivaCore.LOGGER.warn("Viva Core: newyear — даты не разобраны: {} … {} {}", VivaConfig.newYearFrom(), VivaConfig.newYearTo(), VivaConfig.newYearZone());
        }
        return null;
    }

    /** Полночь 1 января после сезона. */
    static long midnight(int season) {
        return LocalDate.of(season + 1, 1, 1).atStartOfDay(zone()).toInstant().toEpochMilli();
    }

    static ZoneOffset zone() {
        try {
            return ZoneOffset.of(VivaConfig.newYearZone());
        } catch (RuntimeException ex) {
            return ZoneOffset.ofHours(6);
        }
    }

    /** Идёт ли праздник. */
    public static boolean active(MinecraftServer server) {
        return EventManager.isActive(server, EventKind.NEWYEAR);
    }

    /** Данные идущего праздника (кому подарено и т. п.); null — не идёт. */
    @Nullable
    public static CompoundTag data(MinecraftServer server) {
        ActiveEvent e = EventData.get(server).first(EventKind.NEWYEAR);
        return e == null ? null : e.data();
    }

    public static void dirty(MinecraftServer server) {
        EventData.get(server).setDirty();
    }
}
