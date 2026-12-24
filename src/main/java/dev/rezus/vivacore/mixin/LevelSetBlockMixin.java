package dev.rezus.vivacore.mixin;

import dev.rezus.vivacore.protection.SporeGuard;
import dev.rezus.vivacore.village.Magic;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Защита построек от Spore (тест 34, задача 17): ванильный {@code Level.setBlock(pos, state, flags, recursionLeft)} —
 * через него идут все установки и разрушения блоков в мире (setBlock с тремя аргументами, destroyBlock, removeBlock).
 * HEAD, cancellable: пока тикает сущность Spore ({@link SporeGuard}) и позиция в коробке постройки — false, блок не
 * меняется. В остальное время — одно сравнение счётчика.
 */
@Mixin(Level.class)
public abstract class LevelSetBlockMixin {
    @Inject(method = "setBlock(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;II)Z",
            at = @At("HEAD"), cancellable = true)
    private void vivacore$sporeGuard(BlockPos pos, BlockState state, int flags, int recursionLeft, CallbackInfoReturnable<Boolean> cir) {
        if (SporeGuard.active() && SporeGuard.denies((Level) (Object) this, pos, state)) cir.setReturnValue(false);
        // магия ставит и замораживает блоки без события (задача 24)
        if (Magic.active() && Magic.denies((Level) (Object) this, pos, state)) cir.setReturnValue(false);
    }

    /**
     * Разрушение с выпадением: ванильный {@code destroyBlock} сначала роняет предметы и только потом зовёт setBlock. Отказ в одном
     * setBlock оставлял блок на месте, а предмет уже лежал — дюп (25.12). Поэтому отказываем до выпадения.
     */
    @Inject(method = "destroyBlock(Lnet/minecraft/core/BlockPos;ZLnet/minecraft/world/entity/Entity;I)Z", at = @At("HEAD"), cancellable = true)
    private void vivacore$noFreeDrops(BlockPos pos, boolean drop, Entity breaker, int recursionLeft, CallbackInfoReturnable<Boolean> cir) {
        Level self = (Level) (Object) this;
        if (SporeGuard.active() && SporeGuard.denies(self, pos) || Magic.active() && Magic.denies(self, pos)) cir.setReturnValue(false);
    }
}
