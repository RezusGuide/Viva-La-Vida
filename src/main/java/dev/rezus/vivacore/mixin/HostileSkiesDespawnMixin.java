package dev.rezus.vivacore.mixin;

import dev.rezus.vivacore.compat.RaidDeparture;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Границы уборки корабля набега ({@link RaidDeparture}). Hostile Skies 0.3.0 (MIT); мода может не быть. */
@Pseudo
@Mixin(targets = "dev.thebluetaco.hostileskies.raid.RaidManager", remap = false)
public abstract class HostileSkiesDespawnMixin {
    @Inject(method = "despawn", at = @At("HEAD"), require = 0)
    private static void vivacore$begin(@Coerce Object raid, @Coerce Object ship, CallbackInfo ci) {
        RaidDeparture.begin(ship);
    }

    @Inject(method = "despawn", at = @At("RETURN"), require = 0)
    private static void vivacore$end(@Coerce Object raid, @Coerce Object ship, CallbackInfo ci) {
        RaidDeparture.end();
    }
}
