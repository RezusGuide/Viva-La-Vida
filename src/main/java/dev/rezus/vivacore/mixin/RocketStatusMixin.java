package dev.rezus.vivacore.mixin;

import dev.rezus.vivacore.planets.RocketCheck;
import dev.rezus.vivacore.planets.RocketPilot;
import dev.rezus.vivacore.planets.RocketRiders;
import java.util.Collection;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.portal.DimensionTransition;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Northstar: ракета начала отсчёт — предупредить о топливе и скафандрах, к закрытой планете не пустить; на спуске — подсказать про пульт и тормоз ({@link RocketCheck}); кто вышел из игры в полёте, вернётся в неё ({@link RocketRiders}). Мода может не быть. */
@Pseudo
@Mixin(targets = "com.lightning.northstar.contraption.rocket.RocketContraptionEntity", remap = false)
public abstract class RocketStatusMixin implements RocketRiders.Craft {
    @Shadow
    @Final
    private Map<UUID, Vec3> virtualSeats;

    @Override
    public Map<UUID, Vec3> vivacore$seats() {
        return virtualSeats;
    }

    @Override
    public boolean vivacore$flying() {
        return RocketCheck.flying((Entity) (Object) this);
    }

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

    @Inject(method = "tickContraption", at = @At("HEAD"), cancellable = true, require = 0)
    private void vivacore$slowWithoutPilot(CallbackInfo ci) {
        if (RocketRiders.hold((Entity) (Object) this)) { // все вышли из игры посреди полёта: ждём на месте
            ci.cancel();
            return;
        }
        RocketPilot.tick((Entity) (Object) this);
        // читается только на спуске; своё торможение отпускаем сами: Northstar помнит его до следующей клавиши, и ракета ползла бы до земли
        boolean held = ((Entity) (Object) this).level().getGameTime() < vivacore$brake, must = RocketCheck.mustBrake((Entity) (Object) this, velocity, landingHeight);
        if (held || must) manualBreaking = true;
        else if (vivacore$auto) manualBreaking = false;
        vivacore$auto = held || must;
        velocity = RocketCheck.unpiloted((Entity) (Object) this, velocity);
    }

    @Inject(method = "control", at = @At("HEAD"), require = 0)
    private void vivacore$pilot(BlockPos controls, Collection<Integer> held, Player player, CallbackInfoReturnable<Boolean> cir) {
        RocketPilot.control((Entity) (Object) this, controls, held, player);
        vivacore$brake = RocketCheck.brake(held, player.level().getGameTime(), vivacore$brake);
    }

    @Shadow
    private boolean hadSpaceDown;

    /** Куда лететь, Northstar уже знает и сейчас проверит топливо и двигатели. Своё говорим раньше, чтобы ракету не достраивали зря. Пробел отмечаем нажатым, иначе причина повторялась бы, пока его держат. */
    @Inject(method = "control", at = @At(value = "INVOKE",
            target = "Lcom/lightning/northstar/contraption/rocket/RocketContraption;isClearForLaunch(Lnet/minecraft/world/level/Level;Lnet/minecraft/world/level/Level;)Z"), cancellable = true, require = 0)
    private void vivacore$closed(BlockPos controls, Collection<Integer> held, Player player, CallbackInfoReturnable<Boolean> cir) {
        if (!RocketCheck.closed((Entity) (Object) this, player) && !RocketCheck.lost((Entity) (Object) this, player)) return;
        hadSpaceDown = true;
        cir.setReturnValue(true);
    }

    @Inject(method = "stopControlling", at = @At("HEAD"), require = 0)
    private void vivacore$noPilot(BlockPos controls, CallbackInfo ci) {
        RocketPilot.stop((Entity) (Object) this);
    }

    @Unique
    private long vivacore$brake;

    @Unique
    private boolean vivacore$auto;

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
