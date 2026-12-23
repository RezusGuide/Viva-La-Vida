package dev.rezus.vivacore.mixin;

import dev.rezus.vivacore.protection.SiteProtection;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.portal.PortalForcer;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Новый портал из Незера не встаёт внутрь лаборатории и Третьего трюма (23.12): события NeoForge для этого нет. */
@Mixin(PortalForcer.class)
abstract class PortalForcerMixin {
    @Shadow
    @Final
    protected ServerLevel level;

    @ModifyVariable(method = "createPortal", at = @At("HEAD"), argsOnly = true)
    private BlockPos vivacore$outsideSites(BlockPos pos) {
        return SiteProtection.portalExit(level, pos);
    }
}
