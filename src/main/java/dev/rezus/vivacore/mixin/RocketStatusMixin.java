package dev.rezus.vivacore.mixin;

import dev.rezus.vivacore.planets.RocketCheck;
import dev.rezus.vivacore.planets.RocketPilot;
import java.util.Collection;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.portal.DimensionTransition;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Northstar: ракета начала отсчёт — предупредить о топливе и скафандрах, к закрытой планете не пустить; на спуске — подсказать про пульт и тормоз ({@link RocketCheck}). Мода может не быть. */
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
        RocketPilot.tick((Entity) (Object) this);
        velocity = RocketCheck.unpiloted((Entity) (Object) this, velocity);
    }

    @Inject(method = "control", at = @At("HEAD"), require = 0)
    private void vivacore$pilot(BlockPos controls, Collection<Integer> held, Player player, CallbackInfoReturnable<Boolean> cir) {
        RocketPilot.control((Entity) (Object) this, controls, player);
    }

    @Shadow
    private boolean hadSpaceDown;

    /** Northstar уже решил стартовать, но ещё никого не посадил. Пробел отмечаем нажатым, иначе причина повторялась бы, пока его держат. */
    @Inject(method = "control", at = @At(value = "INVOKE",
            target = "Lcom/lightning/northstar/contraption/rocket/RocketContraptionEntity;mountPassengers()V"), cancellable = true, require = 0)
    private void vivacore$closed(BlockPos controls, Collection<Integer> held, Player player, CallbackInfoReturnable<Boolean> cir) {
        if (!RocketCheck.closed((Entity) (Object) this, player)) return;
        hadSpaceDown = true;
        cir.setReturnValue(true);
    }

    @Inject(method = "stopControlling", at = @At("HEAD"), require = 0)
    private void vivacore$noPilot(BlockPos controls, CallbackInfo ci) {
        RocketPilot.stop((Entity) (Object) this);
    }

    @Unique
    private Object vivacore$left;

    @Inject(method = "changeDimension", at = @At("HEAD"), require = 0)
    private void vivacore$leave(DimensionTransition to, CallbackInfoReturnable<Entity> cir) {
        vivacore$left = RocketPilot.leaving((Entity) (Object) this);
    }

    @Inject(method = "changeDimension", at = @At("RETURN"), require = 0)
    private void vivacore$arrive(DimensionTransition to, CallbackInfoReturnable<Entity> cir) {
        RocketPilot.arrived(cir.getReturnValue(), vivacore$left);
    }

    @Inject(method = "tickContraption", at = @At("TAIL"), require = 0)
    private void vivacore$descent(CallbackInfo ci) {
        RocketCheck.descending((Entity) (Object) this, velocity, manualBreaking, landingHeight);
    }
}
