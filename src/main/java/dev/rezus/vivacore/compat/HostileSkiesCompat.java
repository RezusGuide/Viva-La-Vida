package dev.rezus.vivacore.compat;

import dev.rezus.vivacore.VivaCore;
import java.lang.reflect.Field;
import java.util.List;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;

/**
 * Hostile Skies 0.3.0 (MIT): корабли мародёров для события «Мародёры» (задача 22, продолжение, п. B).
 * {@code SpawnRaidCommand.spawnShipAt} — то же, что делает команда мода: ставит корабль в стороне, дальше его ведёт сам
 * мод (подлёт, круги, команда, уход). Запрет рейдов до стадии 3 ({@code protection/AirRaidGate}) закрывает только
 * автоматический выбор мода, сюда он не относится. Отражением: мода в dev нет. Номера в «09 Тесты» нет —
 * {@code MarauderGameTests}.
 */
public final class HostileSkiesCompat {
    private HostileSkiesCompat() {}

    private static final String BASE = "dev.thebluetaco.hostileskies.";

    public static boolean loaded() {
        return ModList.get().isLoaded("hostile_skies");
    }

    /**
     * Поставить корабль.
     *
     * @param center вокруг чего он будет кружить
     * @param from   горизонтальное направление от center к месту появления
     * @return номер корабля (подуровня Sable) или null — мода нет, корабля с таким id нет, не получилось
     */
    @Nullable
    public static UUID spawn(ServerLevel level, Vec3 center, Vec3 from, String shipId) {
        ResourceLocation id = ResourceLocation.tryParse(shipId);
        if (!loaded() || id == null) return null;
        try {
            Class<?> template = Class.forName(BASE + "ship.ShipTemplate");
            Object ship = Class.forName(BASE + "ship.ShipRegistry").getMethod("get", ResourceLocation.class).invoke(null, id);
            if (ship == null) {
                VivaCore.LOGGER.warn("Viva Core: в Hostile Skies нет корабля {}", shipId);
                return null;
            }
            Object ok = Class.forName(BASE + "command.SpawnRaidCommand")
                    .getMethod("spawnShipAt", ServerLevel.class, Vec3.class, Vec3.class, template, int.class).invoke(null, level, center, from, ship, 0);
            List<?> raids = raids();
            return Boolean.TRUE.equals(ok) && !raids.isEmpty() ? id(raids.get(raids.size() - 1)) : null;
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            VivaCore.LOGGER.warn("Viva Core: Hostile Skies — корабль {} не прилетел", shipId, e);
            return null;
        }
    }

    /**
     * Прочитать шаблоны кораблей заранее в фоновом потоке: иначе первый корабль каждого вида разбирает файл (до 14,5 МБ) в тике появления.
     * Хранилище шаблонов рассчитано на несколько потоков — из него же читает генерация мира. Уже прочитанные не перечитываются.
     */
    public static void preload(net.minecraft.server.MinecraftServer server, java.util.Collection<String> shipIds) {
        if (!LoadFixes.Fix.PRELOAD.on() || !loaded() || shipIds.isEmpty()) return;
        java.util.List<ResourceLocation> files = new java.util.ArrayList<>();
        try {
            java.lang.reflect.Method get = Class.forName(BASE + "ship.ShipRegistry").getMethod("get", ResourceLocation.class);
            java.lang.reflect.Method file = Class.forName(BASE + "ship.ShipTemplate").getMethod("getStructureId");
            for (String s : new java.util.LinkedHashSet<>(shipIds)) {
                ResourceLocation id = ResourceLocation.tryParse(s);
                Object ship = id == null ? null : get.invoke(null, id);
                if (ship != null) files.add((ResourceLocation) file.invoke(ship));
            }
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            VivaCore.LOGGER.warn("Viva Core: Hostile Skies — шаблоны заранее не прочитаны: {}", e.toString());
            return;
        }
        net.minecraft.Util.backgroundExecutor().execute(() -> {
            long t = System.nanoTime();
            for (ResourceLocation f : files) server.getStructureManager().get(f);
            VivaCore.LOGGER.info("Viva Core: шаблоны кораблей прочитаны заранее: {}, {} мс", files.size(), (System.nanoTime() - t) / 1_000_000);
        });
    }

    /** Все корабли мода — при запуске сервера: случайные рейды мода приходят без предупреждения. */
    public static void preloadAll(net.minecraft.server.MinecraftServer server) {
        if (!loaded()) return;
        try {
            java.util.List<String> ids = new java.util.ArrayList<>();
            for (Object id : (java.util.Collection<?>) Class.forName(BASE + "ship.ShipRegistry").getMethod("getAllIds").invoke(null)) ids.add(id.toString());
            preload(server, ids);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            VivaCore.LOGGER.warn("Viva Core: Hostile Skies — список кораблей не прочитан: {}", e.toString());
        }
    }

    @net.neoforged.fml.common.EventBusSubscriber(modid = VivaCore.MOD_ID)
    static final class Start {
        private Start() {}

        @net.neoforged.bus.api.SubscribeEvent
        static void onStarted(net.neoforged.neoforge.event.server.ServerStartedEvent e) {
            preloadAll(e.getServer());
        }
    }

    /** Корабль ещё ведёт Hostile Skies (летит, кружит, уходит). */
    public static boolean flying(UUID ship) {
        try {
            for (Object raid : raids()) if (ship.equals(id(raid))) return true;
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            return false;
        }
        return false;
    }

    /** Убрать корабль: мод снимет его сам на своём следующем тике. @return false — такого уже нет */
    public static boolean remove(UUID ship) {
        try {
            for (Object raid : raids()) {
                if (!ship.equals(id(raid))) continue;
                field(raid, "pendingRemoval").setBoolean(raid, true);
                return true;
            }
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            VivaCore.LOGGER.warn("Viva Core: Hostile Skies — корабль не убран: {}", e.toString());
        }
        return false;
    }

    /**
     * Отпустить корабль: время облёта вышло, дальше мод уводит его сам. Пока на борту игрок, он этого не делает,
     * поэтому никто не падает. @return false — такого корабля мод уже не ведёт (сбит, захвачен, улетел)
     */
    public static boolean depart(UUID ship) {
        try {
            for (Object raid : raids()) {
                if (!ship.equals(id(raid))) continue;
                field(raid, "patrolTicksRemaining").setInt(raid, 0);
                return true;
            }
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            VivaCore.LOGGER.warn("Viva Core: Hostile Skies — корабль не отпущен: {}", e.toString());
        }
        return false;
    }

    /** Угол постройки корабля в участке Sable (для GameTest: поставить на корабль свои блоки). null — корабля нет. */
    @Nullable
    public static net.minecraft.core.BlockPos plot(UUID ship) {
        try {
            for (Object raid : raids()) {
                if (ship.equals(id(raid))) return new net.minecraft.core.BlockPos((net.minecraft.core.Vec3i) field(raid, "plotOffset").get(raid));
            }
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            return null;
        }
        return null;
    }

    private static List<?> raids() throws ReflectiveOperationException {
        if (!loaded()) return List.of();
        Field f = Class.forName(BASE + "raid.RaidManager").getDeclaredField("activeRaids");
        f.setAccessible(true);
        return (List<?>) f.get(null);
    }

    private static UUID id(Object raid) throws ReflectiveOperationException {
        return (UUID) field(raid, "subLevelId").get(raid);
    }

    private static Field field(Object raid, String name) throws ReflectiveOperationException {
        Field f = raid.getClass().getDeclaredField(name);
        f.setAccessible(true);
        return f;
    }
}
