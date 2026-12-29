package dev.rezus.vivacore.mixin;

import dev.rezus.vivacore.planets.RocketCheck;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Northstar: ракета начала отсчёт — предупредить о топливе и скафандрах ({@link RocketCheck}). Мода может не быть. */
@Pseudo
@Mixin(targets = "com.lightning.northstar.contraption.rocket.RocketContraptionEntity", remap = false)
public abstract class RocketStatusMixin {
    @Inject(method = "setStatus", at = @At("HEAD"), require = 0)
    private void vivacore$check(@Coerce Object status, CallbackInfo ci) {
        RocketCheck.status((Entity) (Object) this, status);
    }
}
