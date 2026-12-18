package dev.rezus.vivacore.mixin;

import dev.rezus.vivacore.events.FullMoonEvent;
import net.minecraft.world.level.dimension.DimensionType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** «Полнолуние» (задача 22): фаза луны 0 (полная) всё событие — на небе и в ванильной сложности. Номера в «09 Тесты» нет. */
@Mixin(DimensionType.class)
public abstract class DimensionTypeMoonMixin {
    @Inject(method = "moonPhase", at = @At("HEAD"), cancellable = true)
    private void vivacore$fullMoon(long dayTime, CallbackInfoReturnable<Integer> cir) {
        if (FullMoonEvent.forced) cir.setReturnValue(0);
    }
}
