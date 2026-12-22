package dev.rezus.vivacore.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Прото-разум Spore в полной сборке не создавался совсем (найдено 23.12, Н6): в конструкторе он спрашивает getOnPos(), Sable
 * передаёт вопрос Gadgets &amp; Gizmos, а тот — isAlive() у сущности, у которой данные ещё не заведены, — NPE. В этот
 * момент позиция сущности всегда 0 0 0, поэтому ответ известен заранее. Мода может не быть — {@code @Pseudo} и
 * {@code require = 0}. Номера в «09 Тесты» нет — OrionGameTests.protoSleepsEarly (полная сборка).
 */
@Pseudo
@Mixin(targets = "com.Harbinger.Spore.Sentities.Organoids.Proto", remap = false)
public abstract class SporeProtoMixin {
    @Redirect(method = "defineSynchedData", at = @At(value = "INVOKE",
            target = "Lcom/Harbinger/Spore/Sentities/Organoids/Proto;getOnPos()Lnet/minecraft/core/BlockPos;"), require = 0)
    private BlockPos vivacore$onPosBeforeData(@Coerce Entity self) {
        return new BlockPos(0, -1, 0);
    }
}
