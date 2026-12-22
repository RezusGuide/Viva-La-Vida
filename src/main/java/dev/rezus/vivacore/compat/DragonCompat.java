package dev.rezus.vivacore.compat;

import dev.rezus.vivacore.VivaCore;
import java.lang.reflect.Method;
import net.minecraft.world.entity.LivingEntity;

/**
 * Возраст дракона Ice and Fire CE 2.2.3 — рефлексией: {@code DragonBaseEntity#getDragonStage()} (1…5, взрослый — с 4).
 * Метод ищется у самой сущности, поэтому без мода класс не нужен.
 */
public final class DragonCompat {
    private DragonCompat() {}

    private static volatile boolean broken;

    /** Стадия роста; −1 — не дракон или другая версия мода. */
    public static int stage(LivingEntity e) {
        if (broken) return -1;
        try {
            Method m = e.getClass().getMethod("getDragonStage");
            return (Integer) m.invoke(e);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError ex) {
            broken = true;
            VivaCore.LOGGER.warn("Viva Core: возраст дракона не прочитан ({}) — подвиг о взрослом драконе не засчитывается", ex.toString());
            return -1;
        }
    }
}
