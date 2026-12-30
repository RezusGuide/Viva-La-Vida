package dev.rezus.vivacore.compat;

import dev.rezus.vivacore.VivaCore;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.lang.reflect.Method;
import java.util.List;
import java.util.function.BooleanSupplier;

/**
 * Hostile Skies 0.3.0 убирает улетевший корабль набега ({@code RaidManager.despawn}), а Sable 2.0.6 удаляет его сиденья вместе
 * с сидящими. 30.12 сервер на этом завис: сидевшего высаживали в точку за краем мира (−18,5 и 42,5 млн), такой чанк не
 * создаётся, и сервер ждёт его вечно.
 * <p>
 * Повторено 30.12 на старой версии. При каждой загрузке корабля Sable у сидящих портится место: ещё один перевод из участка в мир.
 * После второй загрузки оно за краем мира. Мод ищет свой экипаж среди загруженных и такого не видит. Какой код портит место,
 * не найдено; на кораблях игроков зверь на сиденье портится так же, там эта защита не работает.
 * <p>
 * Здесь — пока идёт эта уборка и только тогда: экипаж убираем вместе с кораблём, остальных (игрок, зверь, житель) высаживаем
 * у корабля. Корабли игроков, свои переносы и всё прочее не меняются.
 */
public final class RaidDeparture {
    private RaidDeparture() {}

    /** Метка экипажа Hostile Skies: «hostile_skies_raid_» + id корабля. */
    static final String CREW = "hostile_skies_raid_";

    private static BooleanSupplier running = () -> false;
    private static Vec3 shipAt;
    private static Method pose, position;

    /** Начало уборки. Если мод упадёт посреди неё, на следующем тике она уже не считается идущей. */
    public static void begin(Object ship) {
        begin(place(ship));
    }

    public static void begin(Vec3 at) {
        var server = net.neoforged.neoforge.server.ServerLifecycleHooks.getCurrentServer();
        if (server == null) return;
        int tick = server.getTickCount();
        shipAt = at;
        running = () -> server.isSameThread() && server.getTickCount() == tick;
    }

    public static void end() {
        running = () -> false;
        shipAt = null;
    }

    public static boolean running() {
        return running.getAsBoolean();
    }

    public static boolean crew(Entity e) {
        return !(e instanceof ServerPlayer) && e.getTags().stream().anyMatch(t -> t.startsWith(CREW));
    }

    /** Сиденье сейчас удалят: пока оно цело, место высадки считается от него. */
    public static void emptySeat(Entity seat) {
        for (Entity rider : List.copyOf(seat.getPassengers())) {
            boolean crew = crew(rider);
            rider.stopRiding();
            if (crew) rider.discard();
            else VivaCore.LOGGER.info("Viva Core: корабль набега убран, {} высажен у {}", rider.getType(), rider.position());
        }
    }

    /** Перенос за край мира во время уборки: экипаж убираем, остальных ставим у корабля. true — сам перенос не делать. */
    public static boolean beyondWorld(Entity e, double x, double y, double z) {
        if (Math.abs(x) < Level.MAX_LEVEL_SIZE && Math.abs(z) < Level.MAX_LEVEL_SIZE && Double.isFinite(y)) return false; // NaN сюда не проходит
        if (!running()) return false;
        VivaCore.LOGGER.warn("Viva Core: корабль набега убран, {} из {} не перенесён за край мира: {} {} {}", e.getType(), e.position(), x, y, z);
        if (crew(e)) {
            e.discard();
        } else if (shipAt != null && inside(shipAt)) {
            e.teleportTo(shipAt.x, shipAt.y, shipAt.z);
        }
        return true;
    }

    private static boolean inside(Vec3 p) {
        return Math.abs(p.x) < Level.MAX_LEVEL_SIZE && Math.abs(p.z) < Level.MAX_LEVEL_SIZE && Double.isFinite(p.y);
    }

    private static Vec3 place(Object ship) {
        try {
            if (position == null) {
                ClassLoader cl = RaidDeparture.class.getClassLoader();
                pose = Class.forName("dev.ryanhcode.sable.companion.SubLevelAccess", true, cl).getMethod("logicalPose");
                position = Class.forName("dev.ryanhcode.sable.companion.math.Pose3dc", true, cl).getMethod("position");
            }
            org.joml.Vector3dc at = (org.joml.Vector3dc) position.invoke(pose.invoke(ship));
            return new Vec3(at.x(), at.y(), at.z());
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            return null;
        }
    }
}
