package dev.rezus.vivacore.mixin;

import dev.rezus.vivacore.village.Magic;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Drawn Magic, клиент: {@code ClientSetup.openTome()} открывает книгу знаков клавишей — без самой книги. HEAD, cancellable:
 * без знания не открывается, чтобы знаки не подсмотрели раньше старосты.
 */
@Pseudo
@Mixin(targets = "com.glyphcast.client.ClientSetup", remap = false)
public abstract class GlyphTomeMixin {
    @Inject(method = "openTome", at = @At("HEAD"), cancellable = true, require = 0)
    private static void vivacore$knowledge(CallbackInfo ci) {
        var player = Minecraft.getInstance().player;
        if (player == null || Magic.allowed(player)) return;
        Magic.refuse(player);
        ci.cancel();
    }
}
