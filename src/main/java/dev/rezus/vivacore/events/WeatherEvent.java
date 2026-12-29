package dev.rezus.vivacore.events;

import dev.rezus.vivacore.VivaConfig;
import dev.rezus.vivacore.compat.SnowRealMagicCompat;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;

/**
 * «Вечный дождь» или «Вечный снег» (задача 22, п. 10) в верхнем мире на events.weather.days игровых дней.
 * Снег: «холодно» во всех биомах с осадками ({@link dev.rezus.vivacore.mixin.BiomeSnowMixin}), слои кладёт и потом убирает
 * {@link Snowfall} — чужих блоков он не заменяет. В режиме storm идёт гроза.
 * Номера в «09 Тесты» нет — EventGameTests22.weather*, SnowfallGameTests.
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
        if (snow && !Snowfall.on) SnowRealMagicCompat.quiet(); // до первой снежинки: упавший у SRM слой подменяет чужие плиты и толкает соседей
        snowEverywhere = Snowfall.on = snow;
        ServerLevel level = server.overworld();
        if (server.getTickCount() % 20 == 0 || !level.isRaining()) level.setWeatherParameters(0, 1200, true, snow && storm());
    }

    @Override
    void onEnd(MinecraftServer server, ActiveEvent e, End reason) {
        snowEverywhere = Snowfall.on = false;
        server.overworld().setWeatherParameters(12000, 0, false, false);
        if (!e.data().getBoolean(SNOW)) return;
        EventData.get(server).snowEnd = server.overworld().getGameTime();
        EventData.get(server).setDirty();
    }

    /** Раз в тик (EventManager). Пока наш снег лежит или тает, SRM его не роняет и не растит сам; флаги — в памяти, потому и после перезапуска. */
    static void tickSnow(MinecraftServer server) {
        Snowfall.serverThread(server.getRunningThread());
        if (server.getTickCount() % 20 == 0) hush(server);
    }

    /** Ещё и при запуске сервера, до первого тика: иначе целую секунду слои, лежащие на деревьях, падают и толкают соседей. */
    static void hush(MinecraftServer server) {
        long end = EventData.get(server).snowEnd;
        boolean snows = EventData.get(server).events().stream().anyMatch(e -> e.kind() == EventKind.WEATHER && e.data().getBoolean(SNOW));
        if (snows || Snowfall.on || end > 0 && server.overworld().getGameTime() - end < 3L * EventText.DAY) SnowRealMagicCompat.quiet();
        else SnowRealMagicCompat.restore();
    }

    static void onServerStopped() {
        snowEverywhere = Snowfall.on = false;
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
