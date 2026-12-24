package dev.rezus.vivacore.mixin;

import dev.rezus.vivacore.village.Magic;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Drawn Magic: {@code UtilitySpells.wall} — стена в деревне не встаёт ({@link Magic#denies}), игроку об этом говорим. Без отмены. */
@Pseudo
@Mixin(targets = "com.glyphcast.spell.UtilitySpells", remap = false)
public abstract class GlyphWallMixin {
    @Inject(method = "wall", at = @At("HEAD"), require = 0)
    private static void vivacore$tell(ServerPlayer player, ServerLevel level, CallbackInfo ci) {
        Magic.wall(player);
    }
}
