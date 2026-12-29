package dev.rezus.vivacore.mixin;

import dev.rezus.vivacore.compat.SableCompat;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Map;
import java.util.UUID;

/**
 * Игрок вышел, стоя на корабле Sable, а корабль с тех пор пропал (вылет 29.12). Нет корабля — Sable сам оставляет игрока на
 * обычном месте. Но если его участок или ячейку в файле успел занять другой корабль, Sable берёт этот другой, и точка со
 * старого участка уносит игрока за миллионы блоков. Чужой корабль — тоже «корабля нет». Sable может не быть.
 */
@Pseudo
@Mixin(targets = "dev.ryanhcode.sable.sublevel.tracking_points.SubLevelTrackingPointSavedData", remap = false)
public abstract class SableLoginPointMixin {
    @Shadow
    private Map<UUID, ?> trackingPoints;

    @Unique
    private Object vivacore$asked;

    @Inject(method = "take", at = @At("HEAD"), require = 0)
    private void vivacore$remember(UUID id, boolean remove, CallbackInfoReturnable<Object> cir) {
        vivacore$asked = trackingPoints.get(id);
    }

    @Inject(method = "take", at = @At("RETURN"), cancellable = true, require = 0)
    private void vivacore$sameShip(UUID id, boolean remove, CallbackInfoReturnable<Object> cir) {
        Object asked = vivacore$asked;
        vivacore$asked = null;
        if (asked != null && cir.getReturnValue() != null && SableCompat.otherShip(asked, cir.getReturnValue())) cir.setReturnValue(null);
    }
}
