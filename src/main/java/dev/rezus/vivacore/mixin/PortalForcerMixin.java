package dev.rezus.vivacore.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.rezus.vivacore.protection.SiteProtection;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.ai.village.poi.PoiManager;
import net.minecraft.world.entity.ai.village.poi.PoiRecord;
import net.minecraft.world.level.portal.PortalForcer;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

import java.util.function.Predicate;
import java.util.stream.Stream;

/**
 * Портал из Незера не выводит внутрь лаборатории и Третьего трюма (23.12): события NeoForge для этого нет. Новый встаёт снаружи,
 * старый, оказавшийся внутри, при поиске выхода пропускается. Другой мод переписал эти методы — {@code require = 0}: ванильный путь.
 */
@Mixin(PortalForcer.class)
abstract class PortalForcerMixin {
    @Shadow
    @Final
    protected ServerLevel level;

    @ModifyVariable(method = "createPortal", at = @At("HEAD"), argsOnly = true, require = 0)
    private BlockPos vivacore$outsideSites(BlockPos pos) {
        return SiteProtection.portalExit(level, pos);
    }

    @WrapOperation(method = "findClosestPortalPosition", require = 0, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/ai/village/poi/PoiManager;getInSquare(Ljava/util/function/Predicate;Lnet/minecraft/core/BlockPos;ILnet/minecraft/world/entity/ai/village/poi/PoiManager$Occupancy;)Ljava/util/stream/Stream;"))
    private Stream<PoiRecord> vivacore$skipInside(PoiManager poi, Predicate<?> type, BlockPos pos, int radius, PoiManager.Occupancy space,
                                                  Operation<Stream<PoiRecord>> original) {
        return original.call(poi, type, pos, radius, space).filter(r -> !SiteProtection.portalInside(level, r.getPos()));
    }
}
