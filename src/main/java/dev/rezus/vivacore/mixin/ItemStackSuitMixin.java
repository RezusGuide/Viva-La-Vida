package dev.rezus.vivacore.mixin;

import dev.rezus.vivacore.planets.SuitWear;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Скафандры Northstar изнашиваются медленнее ({@link SuitWear}), кто бы ни бил по броне. */
@Mixin(ItemStack.class)
public abstract class ItemStackSuitMixin {
    @ModifyVariable(method = "hurtAndBreak(ILnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/LivingEntity;Ljava/util/function/Consumer;)V", at = @At("HEAD"), argsOnly = true)
    private int vivacore$suit(int amount) {
        return SuitWear.wear((ItemStack) (Object) this, amount);
    }
}
