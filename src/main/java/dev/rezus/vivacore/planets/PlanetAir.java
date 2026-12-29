package dev.rezus.vivacore.planets;

import dev.rezus.vivacore.VivaCore;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.world.level.Level;
import net.neoforged.fml.ModList;

/** Есть ли чем дышать: спрашиваем Northstar ({@code NorthstarOxygen.hasOxygen}). Без него воздух есть везде. */
final class PlanetAir {
    private PlanetAir() {}

    @Nullable
    private static final MethodHandle HAS = find();

    @Nullable
    private static MethodHandle find() {
        if (!ModList.get().isLoaded("northstar")) return null;
        try {
            return MethodHandles.publicLookup().findStatic(Class.forName("com.lightning.northstar.world.oxygen.NorthstarOxygen"), "hasOxygen",
                    MethodType.methodType(boolean.class, Level.class, Vec3i.class));
        } catch (ReflectiveOperationException e) {
            VivaCore.LOGGER.error("Viva Core: у Northstar не нашлось hasOxygen — станции воздух не вернут", e);
            return null;
        }
    }

    static boolean has(Level level, BlockPos pos) {
        if (HAS == null) return !ModList.get().isLoaded("northstar");
        try {
            return (boolean) HAS.invokeExact(level, (Vec3i) pos);
        } catch (Throwable e) {
            throw new IllegalStateException("hasOxygen", e);
        }
    }

    /** Воздух в самой точке и ещё не меньше чем в blocks пустых блоках вокруг: шкафа над очагом мало. */
    static boolean room(Level level, BlockPos center, int blocks) {
        if (!has(level, center)) return false;
        int n = 0;
        for (BlockPos p : BlockPos.withinManhattan(center, 6, 3, 6)) {
            if (level.getBlockState(p).getCollisionShape(level, p).isEmpty() && has(level, p) && ++n > blocks) return true;
        }
        return false;
    }
}
