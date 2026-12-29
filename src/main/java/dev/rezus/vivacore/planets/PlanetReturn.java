package dev.rezus.vivacore.planets;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import dev.rezus.vivacore.VivaConfig;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.portal.DimensionTransition;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * {@code /viva return} — выход для застрявшего на планете без топлива (кровать на Луне работает, поэтому и смерть не всегда
 * выводит). Любому игроку: постоять на месте, и он у спавна мира, вещи при нём, ракета остаётся там. Раз в игровой день.
 */
final class PlanetReturn {
    private PlanetReturn() {}

    private static final String USED = "vivacore_planet_return";

    private static final class Wait {
        final Vec3 at;
        int left = VivaConfig.planetsReturnSeconds();

        Wait(Vec3 at) {
            this.at = at;
        }
    }

    private static final Map<UUID, Wait> WAITING = new HashMap<>();

    static void register(IEventBus bus) {
        bus.addListener((ServerTickEvent.Post e) -> {
            if (!WAITING.isEmpty() && e.getServer().getTickCount() % 20 == 13) second(e.getServer());
        });
        bus.addListener((LivingDamageEvent.Post e) -> {
            if (e.getNewDamage() > 0 && e.getEntity() instanceof ServerPlayer p) stop(p);
        });
    }

    static void forget(ServerPlayer p) {
        WAITING.remove(p.getUUID());
    }

    private static void stop(ServerPlayer p) {
        if (WAITING.remove(p.getUUID()) != null) p.displayClientMessage(Component.translatable("vivacore.planets.return.stopped"), true);
    }

    static LiteralArgumentBuilder<CommandSourceStack> command() {
        return Commands.literal("return").executes(ctx -> ask(ctx.getSource().getPlayerOrException()) ? 1 : 0);
    }

    static boolean ask(ServerPlayer p) {
        String no = null;
        long left = day(p.server) == 0 ? 0 : p.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG).getLong(USED) + 24000 - day(p.server);
        if (!VivaConfig.planetsReturnFrom().contains(p.level().dimension().location().getNamespace())) no = "vivacore.planets.return.earth";
        else if (p.isPassenger()) no = "vivacore.planets.return.seat";
        else if (p.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG).contains(USED) && left > 0) no = "vivacore.planets.return.later";
        if (no != null) {
            p.sendSystemMessage(Component.translatable(no, Math.max(1, left / 1200)));
            return false;
        }
        WAITING.put(p.getUUID(), new Wait(p.position()));
        p.sendSystemMessage(Component.translatable("vivacore.planets.return.wait", VivaConfig.planetsReturnSeconds()));
        return true;
    }

    /** Время мира по тикам сервера: сон и /time его не двигают. */
    private static long day(MinecraftServer server) {
        return server.overworld().getGameTime();
    }

    static void second(MinecraftServer server) {
        for (UUID u : java.util.List.copyOf(WAITING.keySet())) {
            Wait w = WAITING.get(u);
            ServerPlayer p = server.getPlayerList().getPlayer(u);
            if (p == null || !p.isAlive() || p.level().dimension() == Level.OVERWORLD) {
                WAITING.remove(u);
                continue;
            }
            if (p.isPassenger() || p.position().distanceToSqr(w.at) > 1) {
                stop(p);
                continue;
            }
            if (--w.left > 0) {
                p.displayClientMessage(Component.translatable("vivacore.planets.return.left", w.left), true);
                continue;
            }
            WAITING.remove(u);
            home(p);
        }
    }

    private static void home(ServerPlayer p) {
        ServerLevel earth = p.server.overworld();
        CompoundTag kept = p.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);
        kept.putLong(USED, day(p.server));
        p.getPersistentData().put(Player.PERSISTED_NBT_TAG, kept);
        BlockPos at = p.adjustSpawnLocation(earth, earth.getSharedSpawnPos());
        p.changeDimension(new DimensionTransition(earth, at.getBottomCenter(), Vec3.ZERO, earth.getSharedSpawnAngle(), 0, DimensionTransition.DO_NOTHING));
        p.sendSystemMessage(Component.translatable("vivacore.planets.return.home"));
    }
}
