package dev.rezus.vivacore.compat;

import dev.rezus.vivacore.VivaCore;
import java.lang.reflect.Field;
import javax.annotation.Nullable;

/**
 * Snow Real Magic: два флага его конфига на время события «Вечный снег» (задача 22, п. 1.10). Снег SRM копит сам, если
 * идёт дождь и {@code snowAccumulationDuringSnowfall} (или гроза и {@code …DuringSnowstorm}) — см. SRM CommonProxy
 * .snowAccumulationNow; в тёплых биомах снег тает только при {@code snowAndIceMeltInWarmBiomes}. Своё накопление не
 * пишем. Без мода — ничего не делает. Исходные значения возвращаются в {@link #restore()}.
 * Номера в «09 Тесты» нет — EventGameTests22.weatherSnow.
 */
public final class SnowRealMagicCompat {
    private SnowRealMagicCompat() {}

    private static final String CONFIG = "snownee.snow.SnowCommonConfig";
    @Nullable
    private static Boolean savedSnowfall, savedMelt;

    public static boolean available() {
        return field("snowAccumulationDuringSnowfall") != null;
    }

    /** Копить снег и при обычном снегопаде (не только в бурю). */
    public static void accumulateDuringSnowfall(boolean on) {
        savedSnowfall = set("snowAccumulationDuringSnowfall", on, savedSnowfall);
    }

    /** Таять и в тёплых биомах (после события, чтобы снег на равнинах не лежал вечно). */
    public static void meltInWarmBiomes(boolean on) {
        savedMelt = set("snowAndIceMeltInWarmBiomes", on, savedMelt);
    }

    /** Вернуть значения конфига SRM, какими они были до события. */
    public static void restore() {
        if (savedSnowfall != null) write("snowAccumulationDuringSnowfall", savedSnowfall);
        if (savedMelt != null) write("snowAndIceMeltInWarmBiomes", savedMelt);
        savedSnowfall = savedMelt = null;
    }

    /** @return сохранённое исходное значение (первое за событие) */
    @Nullable
    private static Boolean set(String name, boolean on, @Nullable Boolean saved) {
        Field f = field(name);
        if (f == null) return saved;
        try {
            Boolean before = saved != null ? saved : f.getBoolean(null);
            f.setBoolean(null, on);
            return before;
        } catch (ReflectiveOperationException | RuntimeException e) {
            VivaCore.LOGGER.warn("Viva Core: Snow Real Magic — не удалось поменять {}: {}", name, e.toString());
            return saved;
        }
    }

    private static void write(String name, boolean value) {
        Field f = field(name);
        if (f == null) return;
        try {
            f.setBoolean(null, value);
        } catch (ReflectiveOperationException | RuntimeException ignored) {
        }
    }

    @Nullable
    public static Boolean read(String name) {
        Field f = field(name);
        try {
            return f == null ? null : f.getBoolean(null);
        } catch (ReflectiveOperationException | RuntimeException e) {
            return null;
        }
    }

    @Nullable
    private static Field field(String name) {
        try {
            return Class.forName(CONFIG).getField(name);
        } catch (ReflectiveOperationException | LinkageError e) {
            return null;
        }
    }
}
