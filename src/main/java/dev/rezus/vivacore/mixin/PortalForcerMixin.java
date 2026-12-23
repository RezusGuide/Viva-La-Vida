package dev.rezus.vivacore.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.rezus.vivacore.protection.SiteProtection;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.ai.village.poi.PoiManager;
import net.minecraft.world.entity.ai.village.poi.PoiRecord;
import net.minecraft.world.entity.ai.village.poi.PoiTypes;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.border.WorldBorder;
import net.minecraft.world.level.portal.PortalForcer;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

import java.util.Comparator;
import java.util.Optional;

/**
 * Портал из Незера не выводит внутрь лаборатории и Третьего трюма (23.12): события NeoForge для этого нет. Новый встаёт снаружи,
 * старый, оказавшийся внутри, при поиске выхода пропускается. Другой мод переписал эти методы — {@code require = 0}: ванильный путь.
 */
@Mixin(value = PortalForcer.class, priority = 1500) // после Lithium: он меняет метод целиком
abstract class PortalForcerMixin {
    @Shadow
    @Final
    protected ServerLevel level;

    @ModifyVariable(method = "createPortal", at = @At("HEAD"), argsOnly = true, require = 0)
    private BlockPos vivacore$outsideSites(BlockPos pos) {
        return SiteProtection.portalExit(level, pos);
    }

    /**
     * По готовому ответу, а не внутри поиска: Lithium заменяет весь метод, и вставка в середину роняла полную сборку при старте.
     * Нашёлся портал внутри постройки — ищем сами, как ваниль, но без таких.
     */
    @ModifyReturnValue(method = "findClosestPortalPosition", at = @At("RETURN"), require = 0)
    private Optional<BlockPos> vivacore$skipInside(Optional<BlockPos> found, BlockPos from, boolean nether, WorldBorder border) {
        if (found.isEmpty() || !SiteProtection.portalInside(level, found.get())) return found;
        return level.getPoiManager().getInSquare(t -> t.is(PoiTypes.NETHER_PORTAL), from, nether ? 16 : 128, PoiManager.Occupancy.ANY)
                .map(PoiRecord::getPos).filter(border::isWithinBounds)
                .filter(p -> level.getBlockState(p).hasProperty(BlockStateProperties.HORIZONTAL_AXIS) && !SiteProtection.portalInside(level, p))
                .min(Comparator.<BlockPos>comparingDouble(p -> p.distSqr(from)).thenComparingInt(BlockPos::getY));
    }
}
