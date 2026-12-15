package dev.rezus.vivacore.mixin;

import dev.rezus.vivacore.knowledge.KnowledgeEvents;
import net.minecraft.core.NonNullList;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.Slot;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Крафт без знания: щелчок по слоту результата ничего не делает. События «отменить крафт» в NeoForge нет. Тест 12.
 * Задача 18: и если в сетке лежит неизвестный ингредиент.
 */
@Mixin(AbstractContainerMenu.class)
public abstract class KnowledgeMenuMixin {
    @Shadow
    @Final
    public NonNullList<Slot> slots;

    @Inject(method = "clicked", at = @At("HEAD"), cancellable = true)
    private void vivacore$unknownResult(int slotId, int button, ClickType type, Player player, CallbackInfo ci) {
        if (slotId < 0 || slotId >= slots.size()
                || !KnowledgeEvents.blocksResult((AbstractContainerMenu) (Object) this, slots.get(slotId), player)) return;
        KnowledgeEvents.deny(player);
        ci.cancel();
    }
}
