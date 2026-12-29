package dev.rezus.vivacore.mixin;

import dev.rezus.vivacore.planets.RocketCheck;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Northstar: ракета начала отсчёт — предупредить о топливе и скафандрах; на спуске — подсказать про пульт и тормоз ({@link RocketCheck}). Мода может не быть. */
@Pseudo
@Mixin(targets = "com.lightning.northstar.contraption.rocket.RocketContraptionEntity", remap = false)
public abstract class RocketStatusMixin {
    @Inject(method = "setStatus", at = @At("HEAD"), require = 0)
    private void vivacore$check(@Coerce Object status, CallbackInfo ci) {
        RocketCheck.status((Entity) (Object) this, status);
    }

    @Shadow
    private float velocity;
    @Shadow
    private boolean manualBreaking;
    @Shadow
    private float landingHeight;

    @Inject(method = "tickContraption", at = @At("HEAD"), require = 0)
    private void vivacore$slowWithoutPilot(CallbackInfo ci) {
        velocity = RocketCheck.unpiloted((Entity) (Object) this, velocity);
    }

    @Inject(method = "tickContraption", at = @At("TAIL"), require = 0)
    private void vivacore$descent(CallbackInfo ci) {
        RocketCheck.descending((Entity) (Object) this, velocity, manualBreaking, landingHeight);
    }
}
