package dev.rezus.vivacore.mixin;

import dev.rezus.vivacore.compat.AetherGate;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Рамка портала в рай не зажигается, пока вход закрыт ({@link AetherGate}): этим методом её ищут и вода в рамке (ведро, раздатчик,
 * ручей), и предметы-зажигалки. Рамка нашлась бы — тому, кто рядом, говорим почему.
 */
@Pseudo
@Mixin(targets = "com.aetherteam.aether.block.portal.AetherPortalShape", remap = false)
public abstract class AetherPortalShapeMixin {
    @Inject(method = "findEmptyAetherPortalShape", at = @At("RETURN"), cancellable = true, require = 0)
    private static void vivacore$closed(LevelAccessor level, BlockPos pos, Direction.Axis axis, CallbackInfoReturnable<Optional<?>> cir) {
        if (cir.getReturnValue().isEmpty() || !(level instanceof Level l) || !AetherGate.closedFrom(l)) return;
        AetherGate.tell(l.getNearestPlayer(pos.getX(), pos.getY(), pos.getZ(), 8, false));
        cir.setReturnValue(Optional.empty());
    }
}
