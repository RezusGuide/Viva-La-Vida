package dev.rezus.vivacore.mixin;

import dev.rezus.vivacore.protection.SporeGuard;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Холод и жара планет Northstar не трогают ни одного моба Spore (просьба Батыра 30.12). Теги can_survive_cold и
 * can_survive_heat — списки, новый вид в них не попал бы. Лава, огонь и холодное оружие действуют как обычно. Northstar может
 * не быть — {@code require = 0}.
 */
@Pseudo
@Mixin(targets = "com.lightning.northstar.world.temperature.NorthstarTemperature", remap = false)
public abstract class NorthstarClimateMixin {
    @Inject(method = "tickEntity", at = @At("HEAD"), cancellable = true, require = 0)
    private static void vivacore$sporeStands(LivingEntity entity, CallbackInfo ci) {
        if (SporeGuard.isSporeType(entity.getType())) ci.cancel();
    }
}
