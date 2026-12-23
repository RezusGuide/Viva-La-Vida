package dev.rezus.vivacore.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.rezus.vivacore.events.RaidEvent;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.raid.Raid;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Рейд ивента на базу игрока (задача 14). Raid.tick снимает рейд, если его центр не в деревне, а updateRaiders выгоняет
 * из рейда разбойников, долго стоящих вне её. База — не деревня, поэтому для рейдов ивента «деревня» — круг вокруг
 * центра. Обычные рейды не затронуты: сначала спрашивается ваниль, потом список ивентов. Без игрока у дома рейд ивента стоит
 * ({@link RaidEvent#waits}).
 */
@Mixin(Raid.class)
public abstract class RaidMixin {
    @Shadow
    @Final
    private ServerBossEvent raidEvent;

    @Inject(method = "tick", at = @At("HEAD"), cancellable = true)
    private void vivacore$waitForPlayer(CallbackInfo ci) {
        if (!RaidEvent.waits((Raid) (Object) this)) return;
        if (!raidEvent.getPlayers().isEmpty()) raidEvent.removeAllPlayers(); // ушедшему полоса рейда не нужна
        ci.cancel();
    }

    @WrapOperation(method = {"tick", "updateRaiders"}, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/server/level/ServerLevel;isVillage(Lnet/minecraft/core/BlockPos;)Z"))
    private boolean vivacore$baseIsVillage(ServerLevel level, BlockPos pos, Operation<Boolean> original) {
        return original.call(level, pos) || RaidEvent.countsAsVillage((Raid) (Object) this, pos);
    }
}
