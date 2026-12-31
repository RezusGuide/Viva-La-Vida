package dev.rezus.vivacore.planets;

import com.simibubi.create.content.contraptions.AbstractContraptionEntity;
import dev.rezus.vivacore.VivaCore;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import javax.annotation.Nullable;
import net.createmod.catnip.platform.CatnipServices;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * Вышел из игры в летящей ракете Northstar (сам, вылет, обрыв связи, перезапуск сервера) — вернулся в неё же. Без этого ракета
 * улетала одна, а игрок при входе висел в небе и разбивался (геймдизайнер, 31.12).
 * <p>
 * Место каждого летящего раз в секунду пишется и ему ({@link #TAG}), и ракете ({@link #RIDERS}): выхода при падении сервера не
 * бывает. Пока игроков в ракете нет, а кто-то из летевших вышел из игры, она стоит. Остались другие — летит, и мы помним, где она
 * ({@link PlanetData#rockets}). Ракеты больше нет — игрок встаёт на землю под тем местом, падать ему не с чего.
 */
public final class RocketRiders {
    private RocketRiders() {}

    /** Ракета Northstar: вешается миксином {@code RocketStatusMixin}. */
    public interface Craft {
        /** Места стоящих пассажиров, как их помнит Northstar: от начала ракеты. */
        Map<UUID, Vec3> vivacore$seats();

        /** Отсчёт, подъём или спуск. */
        boolean vivacore$flying();
    }

    /** В данных игрока: ракета, измерение, где она была, место в ней, пульт. При смерти пропадает само. */
    static final String TAG = "vivacore_rocket";
    /** В данных ракеты: кто в ней летит. */
    static final String RIDERS = "vivacore_riders";
    /** Сколько тиков ждать, пока после входа загрузится ракета. */
    private static final int WAIT = 200;
    /** Кого возвращаем и сколько тиков уже ждём. */
    static final Map<UUID, Integer> RETURNING = new HashMap<>();

    static void register(IEventBus bus) {
        bus.addListener((PlayerEvent.PlayerLoggedOutEvent e) -> {
            if (e.getEntity() instanceof ServerPlayer p) left(p);
        });
        bus.addListener((PlayerEvent.PlayerLoggedInEvent e) -> {
            if (e.getEntity() instanceof ServerPlayer p && p.getPersistentData().contains(TAG)) RETURNING.put(p.getUUID(), 0);
        });
        bus.addListener((ServerStoppedEvent e) -> RETURNING.clear());
        bus.addListener((ServerTickEvent.Post e) -> tick(e.getServer()));
    }

    private static void tick(MinecraftServer server) {
        if (!RETURNING.isEmpty()) for (UUID id : java.util.List.copyOf(RETURNING.keySet())) {
            ServerPlayer p = online(server, id);
            if (p == null || p.isDeadOrDying() || back(p, RETURNING.merge(id, 1, Integer::sum) - 1)) RETURNING.remove(id);
        }
        // сошёл сам или прилетел: возвращать некуда
        if (server.getTickCount() % 20 == 0) for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (p.getPersistentData().contains(TAG) && !RETURNING.containsKey(p.getUUID()) && craft(p) == null) p.getPersistentData().remove(TAG);
        }
    }

    @Nullable
    private static ServerPlayer online(MinecraftServer server, UUID id) {
        for (ServerPlayer p : server.getPlayerList().getPlayers()) if (p.getUUID().equals(id)) return p;
        return null;
    }

    /** Летящая ракета, в которой сидит или стоит игрок. */
    @Nullable
    private static AbstractContraptionEntity craft(ServerPlayer p) {
        return p.getRootVehicle() instanceof AbstractContraptionEntity e && e instanceof Craft c && c.vivacore$flying() ? e : null;
    }

    /** Из миксина, каждый тик ракеты на сервере. true — стоять: все игроки вышли из игры, ждём их. */
    public static boolean hold(Entity rocket) {
        if (!(rocket.level() instanceof ServerLevel level) || !(rocket instanceof AbstractContraptionEntity craft) || !(rocket instanceof Craft c)) return false;
        boolean second = level.getGameTime() % 20 == 0, flying = c.vivacore$flying(), aboard = false;
        for (Entity e : rocket.getPassengers()) {
            for (Entity x : e.getSelfAndPassengers().toList()) if (x instanceof ServerPlayer p && online(level.getServer(), p.getUUID()) == p) { // вышедший может остаться в пассажирах
                aboard = true;
                if (flying && second) remember(craft, p);
            }
        }
        CompoundTag riders = rocket.getPersistentData().getCompound(RIDERS);
        if (riders.isEmpty()) return false;
        boolean away = false;
        for (String key : java.util.List.copyOf(riders.getAllKeys())) {
            UUID id = UUID.fromString(key);
            ServerPlayer p = online(level.getServer(), id);
            if (p == null || RETURNING.containsKey(id)) away = true;
            else if (p.getRootVehicle() != rocket) riders.remove(key); // сошёл сам
        }
        // без хозяев в сети ракета улетает с другими: где она — знает только сервер
        if (away && (second || !flying)) trace(level, rocket, riders, !flying);
        if (!flying) rocket.getPersistentData().remove(RIDERS);
        return flying && away && !aboard;
    }

    private static void trace(ServerLevel level, Entity rocket, CompoundTag riders, boolean landed) {
        PlanetData d = PlanetData.get(level.getServer());
        CompoundTag t = where(level, rocket.position());
        t.putBoolean("landed", landed);
        t.put("riders", riders.copy());
        if (!t.equals(d.rockets.put(rocket.getUUID(), t))) d.setDirty();
    }

    private static CompoundTag where(Level level, Vec3 at) {
        CompoundTag t = new CompoundTag();
        t.putString("dim", level.dimension().location().toString());
        put(t, "at", at);
        return t;
    }

    private static void put(CompoundTag t, String key, Vec3 v) {
        t.putDouble(key + "x", v.x);
        t.putDouble(key + "y", v.y);
        t.putDouble(key + "z", v.z);
    }

    private static Vec3 get(CompoundTag t, String key) {
        return new Vec3(t.getDouble(key + "x"), t.getDouble(key + "y"), t.getDouble(key + "z"));
    }

    /** Записать место игрока ему и ракете. */
    static void remember(AbstractContraptionEntity rocket, ServerPlayer p) {
        CompoundTag t = where(rocket.level(), rocket.position());
        t.putUUID("rocket", rocket.getUUID());
        Vec3 seat = ((Craft) rocket).vivacore$seats().get(p.getUUID());
        put(t, "seat", seat != null ? seat : p.position().subtract(rocket.position()));
        Integer chair = rocket.getContraption() == null ? null : rocket.getContraption().getSeatMapping().get(p.getUUID());
        if (chair != null) t.putInt("chair", chair);
        BlockPos controls = RocketPilot.controls(rocket, p);
        if (controls != null) t.putLong("controls", controls.asLong());
        p.getPersistentData().put(TAG, t);
        CompoundTag riders = rocket.getPersistentData().getCompound(RIDERS);
        riders.putBoolean(p.getStringUUID(), true);
        rocket.getPersistentData().put(RIDERS, riders);
    }

    /** Выход из игры, данные игрока ещё не сохранены. */
    static void left(ServerPlayer p) {
        if (RETURNING.remove(p.getUUID()) != null) return; // вышел, не дождавшись ракеты: запись прежняя
        AbstractContraptionEntity rocket = craft(p);
        if (rocket == null) return;
        remember(rocket, p);
        // пульт сам себя не отпустит, а без пилота ракета с остальными должна снижаться безопасно
        if (rocket.getControllingPlayer().filter(p.getUUID()::equals).isPresent()) rocket.setControllingPlayer(null);
        if (RocketPilot.controls(rocket, p) != null) RocketPilot.stop(rocket);
    }

    /** Один тик возвращения. true — закончили. */
    static boolean back(ServerPlayer p, int waited) {
        CompoundTag t = p.getPersistentData().getCompound(TAG);
        if (!t.hasUUID("rocket")) return true;
        UUID id = t.getUUID("rocket");
        PlanetData d = PlanetData.get(p.server);
        CompoundTag at = d.rockets.getOrDefault(id, t);
        Vec3 seat = get(t, "seat");
        p.resetFallDistance();
        for (ServerLevel level : p.server.getAllLevels()) {
            if (!(level.getEntity(id) instanceof AbstractContraptionEntity rocket) || !(rocket instanceof Craft c) || !rocket.isAlive()) continue;
            Vec3 place = rocket.position().add(seat);
            if (p.level() != level || p.position().distanceToSqr(place) > 1) p.teleportTo(level, place.x, place.y, place.z, p.getYRot(), p.getXRot());
            if (c.vivacore$flying()) sit(rocket, c, p, t, seat);
            done(p, d, id);
            return true;
        }
        ServerLevel level = p.server.getLevel(ResourceKey.create(Registries.DIMENSION, ResourceLocation.parse(at.getString("dim"))));
        if (level != null && waited < WAIT) {
            // ракета ещё грузится: держим игрока на её месте
            Vec3 place = get(at, "at").add(seat);
            if (waited % 10 == 0) p.teleportTo(level, place.x, place.y, place.z, p.getYRot(), p.getXRot());
            return false;
        }
        if (level != null) ground(p, level, BlockPos.containing(get(at, "at")), at.getBoolean("landed") ? 8 : 0);
        VivaCore.LOGGER.info("Viva Core: ракеты {} больше нет, {} — на земле, {}", id, p.getGameProfile().getName(), p.blockPosition().toShortString());
        done(p, d, id);
        return true;
    }

    private static void done(ServerPlayer p, PlanetData d, UUID rocket) {
        p.getPersistentData().remove(TAG);
        CompoundTag t = d.rockets.get(rocket);
        if (t == null) return;
        t.getCompound("riders").remove(p.getStringUUID());
        if (t.getCompound("riders").isEmpty()) d.rockets.remove(rocket);
        d.setDirty();
    }

    private static void sit(AbstractContraptionEntity rocket, Craft c, ServerPlayer p, CompoundTag t, Vec3 seat) {
        var contraption = rocket.getContraption();
        int chair = t.contains("chair") && contraption != null ? t.getInt("chair") : -1;
        if (chair >= 0 && chair < contraption.getSeats().size() && !contraption.getSeatMapping().containsValue(chair)) rocket.addSittingPassenger(p, chair);
        else if (p.startRiding(rocket, true)) {
            c.vivacore$seats().put(p.getUUID(), seat);
            seats(rocket, c);
        }
        if (t.contains("controls") && rocket.getControllingPlayer().isEmpty() && !RocketPilot.waiting(rocket)) {
            RocketPilot.arrived(rocket, new RocketPilot.Seat(p.getUUID(), BlockPos.of(t.getLong("controls"))));
        }
    }

    /** Сказать клиентам, кто где стоит: тем же пакетом, что шлёт Northstar. */
    private static void seats(Entity rocket, Craft c) {
        try {
            Object packet = Class.forName("com.lightning.northstar.contraption.rocket.packet.RocketSeatsPacket", true, rocket.getClass().getClassLoader())
                    .getConstructor(int.class, Map.class).newInstance(rocket.getId(), Map.copyOf(c.vivacore$seats()));
            CatnipServices.NETWORK.sendToClientsTrackingEntity(rocket, (CustomPacketPayload) packet);
        } catch (ReflectiveOperationException | RuntimeException e) {
            VivaCore.LOGGER.warn("Viva Core: место в ракете клиентам не отправить", e);
        }
    }

    /** Твёрдая земля у места at, не ближе from блоков: без воды и лавы. Нет её — точка появления мира. */
    static void ground(ServerPlayer p, ServerLevel level, BlockPos at, int from) {
        for (int r = from; r <= from + 24; r += 4) for (int x = -r; x <= r; x += 4) for (int z = -r; z <= r; z += 4) {
            if (Math.max(Math.abs(x), Math.abs(z)) != r) continue;
            BlockPos q = at.offset(x, 0, z);
            level.getChunk(q.getX() >> 4, q.getZ() >> 4);
            int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, q.getX(), q.getZ());
            BlockPos feet = q.atY(y);
            if (y <= level.getMinBuildHeight() || !level.getFluidState(feet.below()).isEmpty() || !level.getBlockState(feet.below()).blocksMotion()) continue;
            p.teleportTo(level, feet.getX() + 0.5, y, feet.getZ() + 0.5, p.getYRot(), p.getXRot());
            p.resetFallDistance();
            return;
        }
        ServerLevel home = p.server.overworld();
        BlockPos spawn = home.getSharedSpawnPos();
        int y = home.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, spawn.getX(), spawn.getZ());
        p.teleportTo(home, spawn.getX() + 0.5, y, spawn.getZ() + 0.5, p.getYRot(), p.getXRot());
        p.resetFallDistance();
    }
}
