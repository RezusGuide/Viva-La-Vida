package dev.rezus.vivacore.mixin;

import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Drawn Magic: {@code TomeGift.onLogin(ServerPlayer)} дарит книгу знаков каждому при первом входе. HEAD, cancellable: книгу
 * даёт староста деревни вместе со знанием (задача 24), поэтому подарок мода выключен всегда.
 */
@Pseudo
@Mixin(targets = "com.glyphcast.item.TomeGift", remap = false)
public abstract class GlyphTomeGiftMixin {
    @Inject(method = "onLogin", at = @At("HEAD"), cancellable = true, require = 0)
    private static void vivacore$elderGives(ServerPlayer player, CallbackInfo ci) {
        ci.cancel();
    }
}
