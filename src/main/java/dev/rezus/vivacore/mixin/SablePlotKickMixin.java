package dev.rezus.vivacore.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Зависание сервера 30.12 (Sable 2.0.6): корабль мародёров улетел, Sable убирает его и удаляет сиденье вместе с тем, кто сидит.
 * Удалённое сиденье места высадки уже не даёт, берётся своя точка пассажира, и она оказалась за краем мира: сервер навсегда
 * встал на создании того чанка. Сначала высаживаем, пока сиденье цело: место считается от него. Sable может не быть.
 */
@Pseudo
@Mixin(targets = "dev.ryanhcode.sable.sublevel.plot.ServerLevelPlot", remap = false)
public abstract class SablePlotKickMixin {
    @WrapOperation(method = "kickAllEntities", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/Entity;remove(Lnet/minecraft/world/entity/Entity$RemovalReason;)V"), require = 0)
    private void vivacore$ejectFirst(Entity seat, Entity.RemovalReason why, Operation<Void> original) {
        seat.ejectPassengers();
        original.call(seat, why);
    }
}
