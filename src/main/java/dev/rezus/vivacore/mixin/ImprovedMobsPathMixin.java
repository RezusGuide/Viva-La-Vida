package dev.rezus.vivacore.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Improved Mobs ронял сервер целиком (полная сборка, 23.12): утопленник, пятясь в воде, спрашивает тип клетки вне поиска пути, моба в этот
 * момент нет, а мод зовёт у него getTarget(). Нет моба — нет и его ответа, решает ваниль. Проверка — PackRecipeGameTests.swimCellWithoutMob.
 */
@Pseudo
@Mixin(targets = "io.github.flemmli97.improvedmobs.common.utils.PathFindingUtils", remap = false)
public abstract class ImprovedMobsPathMixin {
    @Inject(method = "pathType", at = @At("HEAD"), cancellable = true, require = 0)
    private static void vivacore$noMob(BlockGetter level, BlockState state, BlockPos pos, Mob mob, ResourceLocation[] only, CallbackInfoReturnable<ResourceLocation> cir) {
        if (mob == null) cir.setReturnValue(null);
    }
}
