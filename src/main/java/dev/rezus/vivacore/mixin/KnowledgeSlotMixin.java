package dev.rezus.vivacore.mixin;

import dev.rezus.vivacore.knowledge.KnowledgeEvents;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.Slot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Второй рубеж для меню модов, которые обрабатывают щелчки сами, но спрашивают слот, можно ли забрать. Тест 12. */
@Mixin(Slot.class)
public abstract class KnowledgeSlotMixin {
    @Inject(method = "mayPickup", at = @At("HEAD"), cancellable = true)
    private void vivacore$unknownResult(Player player, CallbackInfoReturnable<Boolean> cir) {
        if (KnowledgeEvents.blocksResult((Slot) (Object) this, player)) cir.setReturnValue(false);
    }
}
