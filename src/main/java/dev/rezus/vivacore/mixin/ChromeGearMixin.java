package dev.rezus.vivacore.mixin;

import dev.rezus.vivacore.VivaConfig;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

/**
 * Chromeware сверх своих настроек прибавляет к шансу каждого из уровней T3–T5 до 10 % от сложности места: с нулями в
 * {@code mobChrome.settings} сильные импланты у мобов всё равно попадались бы. Мода может не быть — {@code require = 0}.
 */
@Pseudo
@Mixin(targets = "com.chromeware.mob.Gear", remap = false)
public abstract class ChromeGearMixin {
    @ModifyConstant(method = "tier", constant = @Constant(doubleValue = 10.0), require = 0)
    private static double vivacore$noRegionalTiers(double bonus) {
        return VivaConfig.mobChromeEnabled() ? 0 : bonus;
    }
}
