package dev.rezus.vivacore.mixin;

import dev.rezus.vivacore.village.Magic;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Drawn Magic, клиент: {@code DrawingController.enter()} — клавиша «отпустить руку», с неё начинается рисование.
 * HEAD, cancellable: без знания рука не поднимается, над хотбаром — отказ. Решает всё равно сервер (GlyphCastMixin).
 */
@Pseudo
@Mixin(targets = "com.glyphcast.client.DrawingController", remap = false)
public abstract class GlyphDrawMixin {
    @Inject(method = "enter", at = @At("HEAD"), cancellable = true, require = 0)
    private static void vivacore$knowledge(CallbackInfo ci) {
        var player = Minecraft.getInstance().player;
        if (player == null || Magic.allowed(player)) return;
        Magic.refuse(player);
        ci.cancel();
    }
}
