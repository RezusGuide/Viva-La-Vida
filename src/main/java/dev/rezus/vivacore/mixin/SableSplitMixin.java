package dev.rezus.vivacore.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.rezus.vivacore.compat.SableCompat;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Вылет живого сервера 29.12 (Sable 2.0.6): «Sub-level assembly attempted inside plot of already removed sub-level». Корабль,
 * который развалился на куски и в том же тике помечен удалённым, {@code ServerSubLevel.tick} всё равно отдаёт на деление, и
 * первый же кусок роняет сервер. Удалённому кораблю делиться незачем: после тика кораблей Sable сам убирает его участок. Если
 * корабль удалён посреди деления, уже отделённые куски остаются кораблями, остальные не трогаем. Sable может не быть —
 * {@code @Pseudo} и {@code require = 0}. Номера в «09 Тесты» нет.
 */
@Pseudo
@Mixin(targets = "dev.ryanhcode.sable.sublevel.plot.heat.SubLevelHeatMapManager", remap = false)
public abstract class SableSplitMixin {
    @Inject(method = "tick", at = @At("HEAD"), cancellable = true, require = 0)
    private void vivacore$noSplitOfRemoved(CallbackInfo ci) {
        if (SableCompat.splitOwnerRemoved(this)) ci.cancel();
    }

    /** Третий цикл split() — по кускам. */
    @ModifyExpressionValue(method = "split", at = @At(value = "INVOKE", target = "Ljava/util/Iterator;hasNext()Z", ordinal = 2), require = 0)
    private boolean vivacore$stopWhenRemoved(boolean next) {
        return next && !SableCompat.splitOwnerRemoved(this);
    }
}
