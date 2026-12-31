package dev.rezus.vivacore.planets;

import com.simibubi.create.content.contraptions.AbstractContraptionEntity;
import dev.rezus.vivacore.VivaCore;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import javax.annotation.Nullable;
import net.createmod.catnip.platform.CatnipServices;
import net.minecraft.core.BlockPos;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;

/**
 * Пилот после перехода в другое измерение снова за пультом (решение Мыслителя 30.12). Northstar это задумывал, но место пульта
 * нигде не запоминает и клиенту шлёт номер старой ракеты. Клиента сажаем за пульт его же пакетом, а сервер признаёт пилота
 * с первым нажатием: пока клавиш нет, ракета держит безопасную скорость ({@link RocketCheck#unpiloted}) и не разгонится, даже
 * если пакет потерялся. Номер ракеты (UUID) при переходе прежний.
 */
public final class RocketPilot {
    private RocketPilot() {}

    /** Сколько раз посадить клиента за пульт, раз в секунду: сначала он ещё грузит новое измерение. */
    private static final int TRIES = 10;

    static final class Seat {
        final UUID player;
        final BlockPos controls;
        /** Ракета прилетела, ждём первого нажатия. */
        boolean waiting;
        int tries;

        Seat(UUID player, BlockPos controls) {
            this.player = player;
            this.controls = controls;
        }
    }

    static final Map<UUID, Seat> SEATS = new HashMap<>();

    /**
     * Из миксина: клиент за пультом прислал клавиши held. После прилёта и входа в игру пилотом делает только пробел: первое
     * сообщение приходит пустым, едва клиент загрузится, и ракета срывалась с безопасной скорости (геймдизайнер, 31.12).
     */
    public static void control(Entity rocket, BlockPos controls, java.util.Collection<Integer> held, Player player) {
        if (rocket.level().isClientSide || !(rocket instanceof AbstractContraptionEntity craft)) return;
        Seat seat = SEATS.get(rocket.getUUID());
        if (seat != null && seat.waiting && (!seat.player.equals(player.getUUID()) || !seat.controls.equals(controls) || !RocketCheck.brakes(held))) return;
        if (seat != null && seat.waiting && craft.getControllingPlayer().isEmpty()) craft.setControllingPlayer(player.getUUID());
        if (seat == null || seat.waiting || !seat.player.equals(player.getUUID()) || !seat.controls.equals(controls)) {
            SEATS.put(rocket.getUUID(), new Seat(player.getUUID(), controls.immutable()));
        }
    }

    /** Из миксина: пульт отпустили. */
    public static void stop(Entity rocket) {
        if (!rocket.level().isClientSide) SEATS.remove(rocket.getUUID());
    }

    /** До перехода: кто за пультом. */
    @Nullable
    public static Object leaving(Entity rocket) {
        Seat seat = SEATS.get(rocket.getUUID());
        return seat != null && rocket instanceof AbstractContraptionEntity craft
                && (seat.waiting || craft.getControllingPlayer().filter(seat.player::equals).isPresent()) ? seat : null;
    }

    /** После перехода: тот же игрок и тот же пульт на новой ракете. */
    public static void arrived(@Nullable Entity rocket, @Nullable Object left) {
        if (!(rocket instanceof AbstractContraptionEntity craft) || !(left instanceof Seat old)) return;
        craft.setControllingPlayer(null);
        Seat seat = new Seat(old.player, old.controls);
        seat.waiting = true;
        SEATS.put(rocket.getUUID(), seat);
    }

    /** Пульт, за которым этот игрок; null — не пилот. */
    @Nullable
    static BlockPos controls(Entity rocket, Player player) {
        Seat seat = SEATS.get(rocket.getUUID());
        return seat != null && seat.player.equals(player.getUUID()) ? seat.controls : null;
    }

    /** В полёте пульт числится за тем, кого в ракете нет (вышел из игры, погиб): освободить, иначе она разгонится с пассажирами. */
    static void release(Entity rocket) {
        if (!(rocket instanceof AbstractContraptionEntity craft) || craft.getControllingPlayer().isEmpty()) return;
        UUID pilot = craft.getControllingPlayer().get();
        for (Entity e : rocket.getIndirectPassengers()) if (e.getUUID().equals(pilot) && !e.isRemoved()) return;
        craft.setControllingPlayer(null);
        Seat seat = SEATS.get(rocket.getUUID());
        if (seat != null && seat.player.equals(pilot)) SEATS.remove(rocket.getUUID());
    }

    /** Игрока вернули за пульт, но он ещё ничего не нажал. */
    static boolean waiting(Entity rocket) {
        Seat seat = SEATS.get(rocket.getUUID());
        return seat != null && seat.waiting;
    }

    /** Каждый тик ракеты на сервере. */
    public static void tick(Entity rocket) {
        if (SEATS.isEmpty() || rocket.level().isClientSide || rocket.level().getGameTime() % 20 != 0 || !(rocket instanceof AbstractContraptionEntity craft)) return;
        Seat seat = SEATS.get(rocket.getUUID());
        if (seat == null || !seat.waiting || seat.tries >= TRIES) return;
        if (craft.getControllingPlayer().isPresent()) { // взялся сам или за пультом уже другой
            seat.waiting = false;
            return;
        }
        if (!(rocket.level().getPlayerByUUID(seat.player) instanceof ServerPlayer p) || p.getRootVehicle() != rocket) return;
        seat.tries++;
        try {
            Object packet = Class.forName("com.lightning.northstar.network.packet.ForceContraptionControlPacket", true, rocket.getClass().getClassLoader())
                    .getConstructor(int.class, BlockPos.class).newInstance(rocket.getId(), seat.controls);
            CatnipServices.NETWORK.sendToClient(p, (CustomPacketPayload) packet);
        } catch (ReflectiveOperationException | RuntimeException e) {
            seat.tries = TRIES;
            VivaCore.LOGGER.warn("Viva Core: вернуть пилота за пульт не вышло", e);
        }
    }
}
