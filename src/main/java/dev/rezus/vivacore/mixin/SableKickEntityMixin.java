package dev.rezus.vivacore.mixin;

import dev.rezus.vivacore.compat.RaidDeparture;
import dev.rezus.vivacore.compat.SableCompat;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Уборка корабля набега: кто уже в мире, того Sable второй раз из участка не переводит ({@link RaidDeparture}). Sable может не быть. */
@Pseudo
@Mixin(targets = "dev.ryanhcode.sable.api.entity.EntitySubLevelUtil", remap = false)
public abstract class SableKickEntityMixin {
    @Inject(method = "kickEntity", at = @At("HEAD"), cancellable = true, require = 0)
    private static void vivacore$onlyFromPlot(@Coerce Object ship, Entity entity, CallbackInfo ci) {
        if (RaidDeparture.running() && SableCompat.available() && !SableCompat.inPlot(entity.level(), entity.chunkPosition())) ci.cancel();
    }
}
