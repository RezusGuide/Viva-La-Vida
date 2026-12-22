package dev.rezus.vivacore.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.rezus.vivacore.protection.SporeGuard;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;

/**
 * Смерть моба Spore ставит блоки не в его тике, а внутри hurt того, кто его убил (Proto.spreadBlocksAroundDeath и другие).
 * Пока идёт hurt моба Spore, работает та же защита, что в его тике ({@link SporeGuard}). Н2, номера в «09 Тесты» нет.
 */
@Mixin(LivingEntity.class)
public abstract class LivingEntityHurtMixin {
    @WrapMethod(method = "hurt")
    private boolean vivacore$sporeHurt(DamageSource source, float amount, Operation<Boolean> original) {
        LivingEntity self = (LivingEntity) (Object) this;
        if (self.level().isClientSide() || !SporeGuard.isSporeType(self.getType())) return original.call(source, amount);
        boolean[] out = new boolean[1];
        SporeGuard.runAsSpore(() -> out[0] = original.call(source, amount));
        return out[0];
    }
}
