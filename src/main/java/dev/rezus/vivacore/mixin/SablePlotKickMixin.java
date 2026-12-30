package dev.rezus.vivacore.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.rezus.vivacore.compat.RaidDeparture;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

/** Сиденье корабля набега удаляют: сначала высадить сидящих ({@link RaidDeparture}). Sable 2.0.6; его может не быть. */
@Pseudo
@Mixin(targets = "dev.ryanhcode.sable.sublevel.plot.ServerLevelPlot", remap = false)
public abstract class SablePlotKickMixin {
    @WrapOperation(method = "kickAllEntities", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/Entity;remove(Lnet/minecraft/world/entity/Entity$RemovalReason;)V"), require = 0)
    private void vivacore$emptySeat(Entity seat, Entity.RemovalReason why, Operation<Void> original) {
        if (RaidDeparture.running()) RaidDeparture.emptySeat(seat);
        original.call(seat, why);
    }
}
