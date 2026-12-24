package dev.rezus.vivacore.mixin;

import dev.rezus.vivacore.compat.Ragdolls;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Sable Player Ragdoll: {@code triggerManual} — игрок сам нажал клавишу падения. Выключено — подсказать, чем включить. Без отмены. */
@Pseudo
@Mixin(targets = "dev.leo.sableplayerragdoll.physics.RagdollRegistry", remap = false)
public abstract class RagdollTriggerMixin {
    @Inject(method = "triggerManual(Lnet/minecraft/server/level/ServerPlayer;Ldev/leo/sableplayerragdoll/api/RagdollPoseSnapshot;)Z", at = @At("HEAD"), require = 0)
    private static void vivacore$hint(ServerPlayer player, @Coerce Object pose, CallbackInfoReturnable<Boolean> cir) {
        Ragdolls.manual(player);
    }
}
