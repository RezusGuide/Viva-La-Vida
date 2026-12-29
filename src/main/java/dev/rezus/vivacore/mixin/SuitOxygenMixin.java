package dev.rezus.vivacore.mixin;

import dev.rezus.vivacore.planets.Planets;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Northstar тратит кислород скафандра раз в секунду. Планета очищена наполовину — вдвое реже ({@link Planets#easyAir}). */
@Pseudo
@Mixin(targets = "com.lightning.northstar.world.oxygen.NorthstarOxygen", remap = false)
public abstract class SuitOxygenMixin {
    @ModifyVariable(method = "depleteOxygen", at = @At("HEAD"), argsOnly = true, require = 0)
    private static boolean vivacore$easy(boolean deplete, Level level) {
        return deplete && !Planets.easyAir(level);
    }
}
