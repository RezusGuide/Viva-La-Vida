package dev.rezus.vivacore.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.rezus.vivacore.events.Snowfall;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Осадки в колонке: пока идёт или тает снег ивента, вместо ванили и Snow Real Magic — свой {@link Snowfall}. Оборачиваем вызов, а не метод:
 * SRM оборачивает сам метод, и так мы раньше него при любом порядке модов. SnowfallGameTests.
 */
@Mixin(ServerLevel.class)
public abstract class ServerLevelSnowMixin {
    @WrapOperation(method = "tickChunk", at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ServerLevel;tickPrecipitation(Lnet/minecraft/core/BlockPos;)V"))
    private void vivacore$eventSnow(ServerLevel level, BlockPos pos, Operation<Void> original) {
        if (!Snowfall.precipitation(level, pos)) original.call(level, pos);
    }
}
