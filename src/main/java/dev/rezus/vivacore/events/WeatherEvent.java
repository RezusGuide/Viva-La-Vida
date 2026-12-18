package dev.rezus.vivacore.events;

import dev.rezus.vivacore.VivaConfig;
import dev.rezus.vivacore.compat.SnowRealMagicCompat;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;

/**
 * «Вечный дождь» или «Вечный снег» (задача 22, п. 10) в верхнем мире на events.weather.days игровых дней.
 * Снег: «холодно» во всех биомах с осадками ({@link dev.rezus.vivacore.mixin.BiomeSnowMixin} — Biome.coldEnoughToSnow,
 * его же читают SRM и отрисовка осадков), снег копит Snow Real Magic: в режиме snowfall на время события в нём
 * включается накопление при снегопаде, в режиме storm идёт гроза. После снега — thawDays дней таяния и в тёплых биомах.
 * Номера в «09 Тесты» нет — EventGameTests22.weather*.
 */
public final class WeatherEvent extends EventLogic {
    static final String SNOW = "snow";

    /** «Холодно везде»: на сервере — пока идёт снег, у клиента — пока есть плашка снега. Читает миксин биома. */
    public static volatile boolean snowEverywhere;

    static EventManager.Started start(MinecraftServer server, boolean snow, int days) {
        CompoundTag data = new CompoundTag();
        data.putBoolean(SNOW, snow);
        return EventManager.start(server, EventKind.WEATHER, days * EventText.DAY, data);
    }

    static boolean storm() {
        return "storm".equals(VivaConfig.weatherSnowMode());
    }

    @Override
    void tick(MinecraftServer server, ActiveEvent e) {
        boolean snow = e.data().getBoolean(SNOW);
        snowEverywhere = snow;
        if (snow && EventData.get(server).thawUntil() >= 0) { // новый снегопад отменяет прошлую оттепель
            EventData.get(server).setThawUntil(-1);
            SnowRealMagicCompat.restore();
        }
        if (snow && !storm()) SnowRealMagicCompat.accumulateDuringSnowfall(true);
        ServerLevel level = server.overworld();
        if (server.getTickCount() % 20 == 0 || !level.isRaining()) level.setWeatherParameters(0, 1200, true, snow && storm());
    }

    @Override
    void onEnd(MinecraftServer server, ActiveEvent e, End reason) {
        snowEverywhere = false;
        server.overworld().setWeatherParameters(12000, 0, false, false);
        if (!e.data().getBoolean(SNOW)) return;
        SnowRealMagicCompat.restore();
        if (VivaConfig.weatherThawDays() > 0) {
            EventData.get(server).setThawUntil(server.overworld().getGameTime() + (long) VivaConfig.weatherThawDays() * EventText.DAY);
            tickThaw(server);
        }
    }

    /**
     * Раз в тик (EventManager): идёт оттепель — снег тает и в тёплых биомах, кончилась — вернуть конфиг SRM. Срок — в
     * {@link EventData}, флаг SRM — в памяти: после перезапуска сервера он ставится здесь же на первом тике.
     */
    static void tickThaw(MinecraftServer server) {
        EventData data = EventData.get(server);
        if (data.thawUntil() < 0) return;
        if (server.overworld().getGameTime() < data.thawUntil()) {
            SnowRealMagicCompat.meltInWarmBiomes(true);
        } else {
            data.setThawUntil(-1);
            SnowRealMagicCompat.restore();
        }
    }

    static void onServerStopped() {
        snowEverywhere = false;
        SnowRealMagicCompat.restore();
    }

    @Override
    String icon(ActiveEvent e) {
        return e.data().getBoolean(SNOW) ? "snow" : "rain";
    }

    @Override
    public Component title(ActiveEvent e) {
        return Component.translatable(e.data().getBoolean(SNOW) ? "vivacore.event.weather.snow" : "vivacore.event.weather.rain");
    }

    @Override
    Component startMessage(ActiveEvent e) {
        return Component.translatable(e.data().getBoolean(SNOW) ? "vivacore.event.weather.snow.start" : "vivacore.event.weather.rain.start",
                EventText.daysText(EventText.days(e.total())));
    }

    @Override
    Component endMessage(ActiveEvent e, End reason) {
        return Component.translatable(e.data().getBoolean(SNOW) ? "vivacore.event.weather.snow.end" : "vivacore.event.weather.rain.end");
    }
}
