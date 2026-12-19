package dev.rezus.vivacore.mixin;

import dev.rezus.vivacore.village.Magic;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Drawn Magic: {@code ServerScheduler.tick()} — отложенная часть заклинаний (стена встаёт, туннель идёт слой за слоем).
 * Как и само колдовство, в защищённых местах блоки не меняет. HEAD и RETURN, без отмены.
 */
@Pseudo
@Mixin(targets = "com.glyphcast.spell.ServerScheduler", remap = false)
public abstract class GlyphSchedulerMixin {
    @Inject(method = "tick", at = @At("HEAD"), require = 0)
    private static void vivacore$begin(CallbackInfo ci) {
        Magic.casting(true);
    }

    @Inject(method = "tick", at = @At("RETURN"), require = 0)
    private static void vivacore$end(CallbackInfo ci) {
        Magic.casting(false);
    }
}
