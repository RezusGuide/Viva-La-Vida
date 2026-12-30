package dev.rezus.vivacore.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.rezus.vivacore.compat.SeatRiders;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Сидящий на корабле Sable при загрузке мира встаёт к своему сиденью ({@link SeatRiders}). */
@Mixin(EntityType.class)
public abstract class EntityLoadRiderMixin {
    @WrapOperation(method = "lambda$loadEntityRecursive$7",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Entity;startRiding(Lnet/minecraft/world/entity/Entity;Z)Z"))
    private static boolean vivacore$besideSeat(Entity rider, Entity vehicle, boolean force, Operation<Boolean> ride) {
        SeatRiders.place(rider, vehicle);
        return ride.call(rider, vehicle, force);
    }
}
