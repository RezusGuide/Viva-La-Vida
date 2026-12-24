package dev.rezus.vivacore.mixin;

import dev.rezus.vivacore.compat.AetherGate;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.portal.DimensionTransition;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Горящий портал в рай никуда не ведёт, пока вход закрыт ({@link AetherGate}); портал в самом раю работает. */
@Pseudo
@Mixin(targets = "com.aetherteam.aether.block.portal.AetherPortalBlock", remap = false)
public abstract class AetherPortalBlockMixin {
    @Inject(method = "getPortalDestination", at = @At("HEAD"), cancellable = true, require = 0)
    private void vivacore$closed(ServerLevel level, Entity entity, BlockPos pos, CallbackInfoReturnable<DimensionTransition> cir) {
        if (!AetherGate.closedFrom(level)) return;
        AetherGate.tell(entity);
        cir.setReturnValue(null);
    }
}
