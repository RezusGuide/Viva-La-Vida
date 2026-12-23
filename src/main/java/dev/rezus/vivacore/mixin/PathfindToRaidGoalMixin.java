package dev.rezus.vivacore.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.rezus.vivacore.events.RaidEvent;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.ai.goal.PathfindToRaidGoal;
import net.minecraft.world.entity.raid.Raider;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Рейд ивента на базу игрока: «идти к рейду» отпускает разбойника, только когда он в деревне, а у базы деревни нет — цель
 * держалась вечно, и до удара или выстрела очередь не доходила. К дому их ведёт {@link RaidEvent}. Обычные рейды не затронуты.
 * Номера в «09 Тесты» нет — EventGameTests.raidOnBaseWithoutVillage, стенд vivaevent.
 */
@Mixin(PathfindToRaidGoal.class)
public abstract class PathfindToRaidGoalMixin {
    @Shadow
    @Final
    private Raider mob;

    @WrapOperation(method = {"canUse", "canContinueToUse"}, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/server/level/ServerLevel;isVillage(Lnet/minecraft/core/BlockPos;)Z"))
    private boolean vivacore$baseIsVillage(ServerLevel level, BlockPos pos, Operation<Boolean> original) {
        return original.call(level, pos) || mob.getCurrentRaid() != null && RaidEvent.countsAsVillage(mob.getCurrentRaid(), pos);
    }
}
