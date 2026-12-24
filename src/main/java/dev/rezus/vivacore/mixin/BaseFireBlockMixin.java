package dev.rezus.vivacore.mixin;

import dev.rezus.vivacore.protection.SiteProtection;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Защита построек (тест 34, задача 9): огонь в коробке не держится. BaseFireBlock.onPlace вызывается на любую
 * установку огня (огниво игрока и раздатчика, огненный заряд, молния, распространение огня, лава) — HEAD, cancellable:
 * в коробке огонь сразу убирается (так же ванильный onPlace убирает огонь, который «не может стоять»).
 * Огонь, который ставит сама постройка (огонь душ в шаблоне Нексуса), не трогается — {@link SiteProtection#fireBlocked}.
 * <p>В деревне игроки строят, поэтому портал в Незер там зажигается (25.12): есть целая пустая рамка — ваниль идёт дальше и ставит
 * портал вместо огня. Портал не встал (его отменил другой мод) — огонь убираем на выходе. В постройках рамка не зажигается, как раньше.
 */
@Mixin(BaseFireBlock.class)
public abstract class BaseFireBlockMixin {
    @Inject(method = "onPlace", at = @At("HEAD"), cancellable = true)
    private void vivacore$protectSites(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston,
                                       CallbackInfo ci) {
        if (SiteProtection.fireBlocked(level, pos) && !SiteProtection.portalFrame(level, pos)) {
            level.removeBlock(pos, false);
            ci.cancel();
        }
    }

    @Inject(method = "onPlace", at = @At("RETURN"))
    private void vivacore$noFireLeft(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston, CallbackInfo ci) {
        if (SiteProtection.fireBlocked(level, pos) && level.getBlockState(pos).getBlock() instanceof BaseFireBlock) level.removeBlock(pos, false);
    }
}
