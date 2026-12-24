package dev.rezus.vivacore.mixin;

import dev.rezus.vivacore.compat.Ragdolls;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3d;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Sable Player Ragdoll 0.7.5: {@code RagdollAPI.launch} — сюда сходятся все падения игрока: удары и рывки Ragdoll Reactions, толчок
 * Ragdoll Push Mod, клавиша и команда самого мода, нокдаун Revival. {@code null} — штатный ответ «не упал». Второе место —
 * {@code finishLaunch}: поза от клиента приходит позже, игрок мог успеть выключить. Мода может не быть — {@code @Pseudo}.
 */
@Pseudo
@Mixin(targets = "dev.leo.sableplayerragdoll.api.RagdollAPI", remap = false)
public abstract class RagdollApiMixin {
    @Inject(method = "launch(Lnet/minecraft/server/level/ServerPlayer;Lnet/minecraft/world/phys/Vec3;Ldev/leo/sableplayerragdoll/api/RagdollLaunchOptions;Ldev/leo/sableplayerragdoll/api/RagdollPoseSnapshot;)Ldev/leo/sableplayerragdoll/api/RagdollSession;",
            at = @At("HEAD"), cancellable = true, require = 0)
    private static void vivacore$off(ServerPlayer player, Vec3 velocity, @Coerce Object options, @Coerce Object pose, CallbackInfoReturnable<Object> cir) {
        if (Ragdolls.refuses(player)) cir.setReturnValue(null);
    }

    @Inject(method = "finishLaunch", at = @At("HEAD"), cancellable = true, require = 0)
    private static void vivacore$offLate(ServerPlayer player, @Coerce Object options, Vector3d linear, Vector3d angular, @Coerce Object pose, CallbackInfoReturnable<Object> cir) {
        if (Ragdolls.refuses(player)) cir.setReturnValue(null);
    }
}
