package dev.rezus.vivacore.mixin;

import dev.rezus.vivacore.protection.AirRaidGate;
import net.minecraft.server.MinecraftServer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Hostile Skies 0.3.0 (MIT): {@code HostileSkies.onServerTick} зовёт {@code RaidManager.tick} (идущие рейды) и
 * {@code RaidSpawnSystem.tick(MinecraftServer)} — единственный путь автоматического рейда (проверка
 * enableRaidSpawns, интервал, шанс, {@code attemptSpawn} → {@code SpawnRaidCommand.spawnShipAt}). HEAD, cancellable:
 * до стадии рейдов выбор не идёт. Тест 28. Мода может не быть — {@code @Pseudo} и {@code require = 0}.
 */
@Pseudo
@Mixin(targets = "dev.thebluetaco.hostileskies.raid.RaidSpawnSystem", remap = false)
public abstract class HostileSkiesRaidSpawnMixin {
    @Inject(method = "tick", at = @At("HEAD"), cancellable = true, require = 0)
    private static void vivacore$raidStage(MinecraftServer server, CallbackInfo ci) {
        if (AirRaidGate.locked(server)) ci.cancel();
    }
}
