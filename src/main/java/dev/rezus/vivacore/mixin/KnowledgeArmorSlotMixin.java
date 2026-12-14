package dev.rezus.vivacore.mixin;

import dev.rezus.vivacore.knowledge.KnowledgeAccess;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Неизвестную броню слот не принимает (мышь, Shift, цифры). Отменяемого события надевания в NeoForge нет. Тест 12. */
@Mixin(targets = "net.minecraft.world.inventory.ArmorSlot")
public abstract class KnowledgeArmorSlotMixin {
    @Shadow
    @Final
    private LivingEntity owner;

    @Inject(method = "mayPlace", at = @At("HEAD"), cancellable = true)
    private void vivacore$unknownArmor(ItemStack stack, CallbackInfoReturnable<Boolean> cir) {
        if (owner instanceof Player p && !KnowledgeAccess.allowed(p, stack)) cir.setReturnValue(false);
    }
}
