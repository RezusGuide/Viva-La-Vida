package dev.rezus.vivacore.compat;

import dev.rezus.vivacore.VivaCore;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Snow Real Magic и снег ивентов ({@link dev.rezus.vivacore.events.Snowfall}). Снег кладём и убираем сами, а SRM на это время не должен
 * ронять наши слои с обрыва (упавший снег подменяет чужие плиты и заборы) и сам разрастаться в бурю или таять — эти флаги его конфига изменены в
 * памяти и возвращаются в {@link #restore()}. Без мода — ничего не делает. Проверка — SnowfallGameTests (с SRM в run/mods).
 */
public final class SnowRealMagicCompat {
    private SnowRealMagicCompat() {}

    private static final String CONFIG = "snownee.snow.SnowCommonConfig", TILE = "snownee.snow.block.entity.SnowBlockEntity";
    private static final String[] OFF = {"snowGravity", "snowAccumulationDuringSnowfall", "snowAccumulationDuringSnowstorm"};
    /** Включаем: иначе в тёплых биомах SRM сам подтаивает наши слои и каждый раз обновляет соседей (наблюдатели, трава без опоры, листва). */
    private static final String KEEP = "snowNeverMelt";
    private static final Boolean[] saved = new Boolean[OFF.length];
    @Nullable
    private static Boolean savedKeep;

    public static boolean available() {
        return field(OFF[0]) != null;
    }

    /** На время нашего снега: не падать, не расти и не таять самому. */
    public static void quiet() {
        for (int i = 0; i < OFF.length; i++) saved[i] = set(OFF[i], false, saved[i]);
        savedKeep = set(KEEP, true, savedKeep);
    }

    /** Вернуть значения конфига SRM, какими они были. */
    public static void restore() {
        for (int i = 0; i < OFF.length; i++) {
            if (saved[i] != null) write(OFF[i], saved[i]);
            saved[i] = null;
        }
        if (savedKeep != null) write(KEEP, savedKeep);
        savedKeep = null;
    }

    @Nullable
    private static Method contained;

    /** Какой блок лежит под снегом SRM (воздух — голый снег); null — это не снег SRM. */
    @Nullable
    public static BlockState under(BlockGetter level, BlockPos pos, BlockState state) {
        if (!BuiltInRegistries.BLOCK.getKey(state.getBlock()).getNamespace().equals("snowrealmagic")) return null;
        try {
            BlockEntity be = level.getBlockEntity(pos);
            if (be == null) return state.getBlock() instanceof SnowLayerBlock ? Blocks.AIR.defaultBlockState() : null;
            if (contained == null) contained = Class.forName(TILE).getMethod("getContainedState");
            return contained.getDeclaringClass().isInstance(be) ? (BlockState) contained.invoke(be) : null;
        } catch (ReflectiveOperationException | LinkageError | RuntimeException e) {
            return null;
        }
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
