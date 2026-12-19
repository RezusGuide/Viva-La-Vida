package dev.rezus.vivacore.mixin;

import dev.rezus.vivacore.protection.SiteProtection;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Drawn Magic: {@code McServer.teleport(ServerPlayer, double, double, double)} — прыжок «Blink»: события телепорта мод не
 * шлёт. HEAD, cancellable: внутрь лаборатории — нельзя, как жемчугом и хорусом (protection.noTeleportInto); внутри — можно.
 */
@Pseudo
@Mixin(targets = "com.glyphcast.compat.McServer", remap = false)
public abstract class GlyphTeleportMixin {
    @Inject(method = "teleport(Lnet/minecraft/server/level/ServerPlayer;DDD)V", at = @At("HEAD"), cancellable = true, require = 0)
    private static void vivacore$lab(ServerPlayer player, double x, double y, double z, CallbackInfo ci) {
        if (SiteProtection.teleportBlocked(player.level(), new Vec3(x, y, z)) && !SiteProtection.teleportBlocked(player.level(), player.position())) {
            ci.cancel();
        }
    }
}
