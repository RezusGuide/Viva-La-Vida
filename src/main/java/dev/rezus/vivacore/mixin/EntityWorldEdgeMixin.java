package dev.rezus.vivacore.mixin;

import dev.rezus.vivacore.compat.RaidDeparture;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Уборка корабля набега: за край мира никого не переносим ({@link RaidDeparture}). Во всё остальное время перенос прежний. */
@Mixin(Entity.class)
public abstract class EntityWorldEdgeMixin {
    @Inject(method = "teleportTo(DDD)V", at = @At("HEAD"), cancellable = true)
    private void vivacore$insideWorld(double x, double y, double z, CallbackInfo ci) {
        if (RaidDeparture.beyondWorld((Entity) (Object) this, x, y, z)) ci.cancel();
    }
}
