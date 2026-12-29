package dev.rezus.vivacore.compat;

import dev.rezus.vivacore.VivaCore;
import java.lang.reflect.Method;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;

/**
 * Sable (корабли) — необязательная зависимость, только рефлексией (тест 25, задача 9). Viva Core не компилируется
 * против Sable.
 * <p>
 * Блоки кораблей живут в «участках» (plot) далеко от места корабля, и {@code level.clip}, который подменяет Sable,
 * возвращает точку попадания в координатах участка. В мир её переводит API, которым пользуется сам Sable (его миксин
 * взрывов {@code ServerLevelMixin#sable$preExplode} делает то же):
 * {@code dev.ryanhcode.sable.companion.SableCompanion.INSTANCE.projectOutOfSubLevel(Level, Vec3)} — библиотека
 * sable-companion, вложена в jar Sable. Для точки вне корабля возвращает её же.
 * <p>
 * Хрупкие места при обновлении Sable: имя интерфейса, поле INSTANCE, метод projectOutOfSubLevel(Level, Vec3).
 * Не нашлось → точка не переводится, одна строка в логе.
 */
public final class SableCompat {
    private SableCompat() {}

    static final String COMPANION_CLASS = "dev.ryanhcode.sable.companion.SableCompanion";

    private static volatile boolean resolved;
    private static Object companion;
    private static Method project;

    /** Быстрый путь без блокировки — вызывается на каждый выстрел. */
    private static boolean ready() {
        return resolved ? project != null : resolve();
    }

    private static synchronized boolean resolve() {
        if (resolved) return project != null;
        try {
            if (!ModList.get().isLoaded("sable")) return false;
            Class<?> c = Class.forName(COMPANION_CLASS, true, SableCompat.class.getClassLoader());
            Object instance = c.getField("INSTANCE").get(null);
            Method m = c.getMethod("projectOutOfSubLevel", Level.class, Vec3.class);
            companion = instance;
            project = m;
            return true;
        } catch (ReflectiveOperationException | LinkageError e) {
            VivaCore.LOGGER.warn("Viva Core: Sable загружен, но API перевода координат не найдено ({}) — точки попаданий в корабли не переводятся", e.toString());
            return false;
        } finally {
            resolved = true; // после записи полей (volatile — видно другим потокам вместе с ними)
        }
    }

    /** Точка в мировых координатах: если она в участке корабля Sable — переводит в мир, иначе возвращает как есть. */
    public static Vec3 toWorld(Level level, Vec3 pos) {
        if (!ready()) return pos;
        try {
            Object r = project.invoke(companion, level, pos);
            return r instanceof Vec3 v ? v : pos;
        } catch (ReflectiveOperationException | RuntimeException e) {
            return pos;
        }
    }

    /** Для тестов: скорость корабля в точке (блоков/с), или null без Sable. */
    public static Vec3 velocity(Level level, Vec3 pos) {
        if (!ready()) return null;
        try {
            Object r = companion.getClass().getMethod("getVelocity", Level.class, Vec3.class).invoke(companion, level, pos);
            return r instanceof Vec3 v ? v : null;
        } catch (ReflectiveOperationException | RuntimeException e) {
            return null;
        }
    }

    private static Method plotMethod, intersecting;
    private static java.lang.reflect.Constructor<?> boxOf;

    /** Чанк — участок корабля Sable, а не земля. */
    public static boolean inPlot(Level level, net.minecraft.world.level.ChunkPos pos) {
        if (!ready()) return false;
        try {
            if (plotMethod == null) plotMethod = Class.forName(COMPANION_CLASS, true, SableCompat.class.getClassLoader()).getMethod("isInPlotGrid", Level.class, int.class, int.class);
            return (boolean) plotMethod.invoke(companion, level, pos.x, pos.z);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            return false;
        }
    }

    /** Стоит ли в этой коробке мира корабль Sable. */
    public static boolean shipIn(Level level, net.minecraft.world.phys.AABB box) {
        if (!ready()) return false;
        try {
            if (intersecting == null) {
                ClassLoader cl = SableCompat.class.getClassLoader();
                boxOf = Class.forName("dev.ryanhcode.sable.companion.math.BoundingBox3d", true, cl).getConstructor(net.minecraft.world.phys.AABB.class);
                intersecting = Class.forName(COMPANION_CLASS, true, cl).getMethod("getAllIntersecting", Level.class,
                        Class.forName("dev.ryanhcode.sable.companion.math.BoundingBox3dc", true, cl));
            }
            return ((Iterable<?>) intersecting.invoke(companion, level, boxOf.newInstance(box))).iterator().hasNext();
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            return false;
        }
    }

    /** Точка входа была на одном корабле, а нашёлся другой ({@code SableLoginPointMixin}). */
    public static boolean otherShip(Object point, Object taken) {
        try {
            Object was = point.getClass().getMethod("subLevelID").invoke(point), now = taken.getClass().getMethod("subLevelId").invoke(taken);
            if (was == null || now == null || was.equals(now)) return false;
            VivaCore.LOGGER.warn("Viva Core: корабль Sable {} пропал, на его месте {} — игрок встанет на обычное место", was, now);
            return true;
        } catch (ReflectiveOperationException | RuntimeException e) {
            return false;
        }
    }

    private static java.lang.reflect.Field splitOwner;
    private static Method ownerRemoved;

    /** Корабль, который делит этот SubLevelHeatMapManager, уже удалён ({@code SableSplitMixin}). */
    public static boolean splitOwnerRemoved(Object manager) {
        try {
            if (ownerRemoved == null) {
                splitOwner = manager.getClass().getDeclaredField("subLevel");
                splitOwner.setAccessible(true);
                ownerRemoved = splitOwner.getType().getMethod("isRemoved");
            }
            return (boolean) ownerRemoved.invoke(splitOwner.get(manager));
        } catch (ReflectiveOperationException | RuntimeException e) {
            return false;
        }
    }

    private static Method tracking, boxMethod, mojangMethod;

    /**
     * Корабль Sable (дирижабль, самолёт из блоков), на котором стоит или едет entity: его габариты в мире, иначе null.
     * API: SableCompanion#getTrackingOrVehicleSubLevel(Entity) → SubLevelAccess#boundingBox() → BoundingBox3dc#toMojang().
     * Номера в «09 Тесты» нет — GunshipGameTests (без Sable — всегда null).
     */
    @javax.annotation.Nullable
    public static net.minecraft.world.phys.AABB shipBox(net.minecraft.world.entity.Entity entity) {
        if (!ready()) return null;
        try {
            if (tracking == null) {
                ClassLoader cl = SableCompat.class.getClassLoader();
                // методы — у интерфейсов: классы реализаций Sable могут быть непубличными
                tracking = Class.forName(COMPANION_CLASS, true, cl).getMethod("getTrackingOrVehicleSubLevel", net.minecraft.world.entity.Entity.class);
                boxMethod = Class.forName("dev.ryanhcode.sable.companion.SubLevelAccess", true, cl).getMethod("boundingBox");
                mojangMethod = Class.forName("dev.ryanhcode.sable.companion.math.BoundingBox3dc", true, cl).getMethod("toMojang");
            }
            Object sub = tracking.invoke(companion, entity);
            if (sub == null) return null;
            Object box = boxMethod.invoke(sub);
            Object aabb = mojangMethod.invoke(box);
            return aabb instanceof net.minecraft.world.phys.AABB a ? a : null;
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            return null;
        }
    }

    /** Корабль Sable: постоянный id, место в мире и габариты. */
    public record Ship(java.util.UUID id, Vec3 pos, net.minecraft.world.phys.AABB box) {}

    private static Method idMethod, poseMethod, positionMethod;

    /** Корабль, на котором стоит или едет entity, иначе null. Подвиги части Б. */
    @javax.annotation.Nullable
    public static Ship ship(net.minecraft.world.entity.Entity entity) {
        net.minecraft.world.phys.AABB box = shipBox(entity); // заодно находит методы
        if (box == null) return null;
        try {
            if (positionMethod == null) {
                ClassLoader cl = SableCompat.class.getClassLoader();
                Class<?> sub = Class.forName("dev.ryanhcode.sable.companion.SubLevelAccess", true, cl);
                idMethod = sub.getMethod("getUniqueId");
                poseMethod = sub.getMethod("logicalPose");
                positionMethod = Class.forName("dev.ryanhcode.sable.companion.math.Pose3dc", true, cl).getMethod("position");
            }
            Object ship = tracking.invoke(companion, entity);
            if (ship == null) return null;
            org.joml.Vector3dc at = (org.joml.Vector3dc) positionMethod.invoke(poseMethod.invoke(ship));
            return new Ship((java.util.UUID) idMethod.invoke(ship), new Vec3(at.x(), at.y(), at.z()), box);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            return null;
        }
    }

    /** Для тестов: API Sable найдено. */
    public static boolean available() {
        return ready();
    }
}
