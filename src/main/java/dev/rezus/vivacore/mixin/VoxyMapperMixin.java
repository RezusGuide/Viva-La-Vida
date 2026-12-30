package dev.rezus.vivacore.mixin;

import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Вторая половина {@link VoxyUnknownBlockMixin}. Запись, ставшую воздухом, Voxy выбрасывает, а её номер отдаёт случайному
 * блоку игры и сразу переписывает кеш: вдали вырос бы мусор, а при совпадении случайного блока с уже известным терялась бы
 * чужая запись и вход снова падал. Поэтому запись остаётся воздухом под своим номером: вдали на этом месте пусто, кеш не
 * переписывается, и если мод вернут, вернутся и его блоки. Настоящий воздух (номер 0) в хранилище не лежит.
 */
@Pseudo
@Mixin(targets = "me.cortex.voxy.common.world.other.Mapper", remap = false)
public abstract class VoxyMapperMixin {
    @Redirect(method = "loadFromStorage", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/block/state/BlockState;isAir()Z"), require = 0)
    private boolean vivacore$keepNumber(BlockState state) {
        return false;
    }
}
