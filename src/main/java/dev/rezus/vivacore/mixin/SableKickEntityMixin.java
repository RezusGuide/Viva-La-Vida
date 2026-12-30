package dev.rezus.vivacore.mixin;

import dev.rezus.vivacore.compat.SableCompat;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Sable переводит существо с участка корабля в мир. Кто уже в мире (его только что высадили), того второй раз не переводим:
 * второй перевод уносит за миллионы блоков ({@link SablePlotKickMixin}). Sable может не быть.
 */
@Pseudo
@Mixin(targets = "dev.ryanhcode.sable.api.entity.EntitySubLevelUtil", remap = false)
public abstract class SableKickEntityMixin {
    @Inject(method = "kickEntity", at = @At("HEAD"), cancellable = true, require = 0)
    private static void vivacore$onlyFromPlot(@Coerce Object ship, Entity entity, CallbackInfo ci) {
        if (SableCompat.available() && !SableCompat.inPlot(entity.level(), entity.chunkPosition())) ci.cancel();
    }
}
