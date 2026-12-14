package dev.rezus.vivacore.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.rezus.vivacore.client.KnowledgeClient;
import net.minecraft.client.gui.Gui;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

/** Название выбранного предмета над хотбаром: «???» для неизвестного. Клиент. */
@Mixin(Gui.class)
public abstract class KnowledgeGuiMixin {
    @Shadow
    private ItemStack lastToolHighlight;

    @ModifyExpressionValue(method = "renderSelectedItemName(Lnet/minecraft/client/gui/GuiGraphics;I)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;getHoverName()Lnet/minecraft/network/chat/Component;"))
    private Component vivacore$hideName(Component original) {
        return KnowledgeClient.name(lastToolHighlight, original);
    }
}
