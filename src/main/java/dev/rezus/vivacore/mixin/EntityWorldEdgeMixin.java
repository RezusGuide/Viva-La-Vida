package dev.rezus.vivacore.mixin;

import dev.rezus.vivacore.VivaCore;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Перенос за край мира (30 млн блоков) не делаем: чанк там не создаётся, и сервер ждёт его вечно (30.12, высадка с корабля Sable).
 * Существо остаётся где было, в журнале — кто и куда. У игроков свой перенос, сюда он не попадает.
 */
@Mixin(Entity.class)
public abstract class EntityWorldEdgeMixin {
    @Inject(method = "teleportTo(DDD)V", at = @At("HEAD"), cancellable = true)
    private void vivacore$insideWorld(double x, double y, double z, CallbackInfo ci) {
        if (Math.abs(x) < Level.MAX_LEVEL_SIZE && Math.abs(z) < Level.MAX_LEVEL_SIZE && Double.isFinite(y)) return; // NaN сюда не проходит
        Entity self = (Entity) (Object) this;
        VivaCore.LOGGER.warn("Viva Core: {} из {} не перенесён за край мира: {} {} {}", self.getType(), self.position(), x, y, z);
        ci.cancel();
    }
}
