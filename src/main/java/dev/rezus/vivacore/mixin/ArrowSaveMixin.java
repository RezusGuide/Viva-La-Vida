package dev.rezus.vivacore.mixin;

import dev.rezus.vivacore.compat.LoadFixes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.AbstractArrow;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Стрела без предмета внутри (так стреляют мобы с луком Improved Mobs и заражённый игрок Spore) не сохраняется: ваниль бросает «Cannot encode
 * empty ItemStack» и пишет в лог трассировку — в серверном потоке, около 40 мс на стрелу (замер 23.12). Итог тот же, стрелы в файле нет,
 * но без ошибки.
 */
@Mixin(Entity.class)
public abstract class ArrowSaveMixin {
    @Inject(method = "shouldBeSaved", at = @At("HEAD"), cancellable = true)
    private void vivacore$arrowWithoutItem(CallbackInfoReturnable<Boolean> cir) {
        if ((Object) this instanceof AbstractArrow arrow && LoadFixes.dropFromSave(arrow)) cir.setReturnValue(false);
    }
}
