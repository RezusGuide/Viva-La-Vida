package dev.rezus.vivacore.mixin;

import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Deep Aether 1.1.5.1: каждый тик любой сущности с вложением игрока приводится к {@code Player} без проверки. На сервере друзей
 * вложение оказалось у скелета — ClassCastException, падение сервера через секунды после входа (25.12). Не игрока пропускаем,
 * у игрока всё как было. Мода может не быть — {@code @Pseudo} и {@code require = 0}. Номера в «09 Тесты» нет, тест —
 * {@code DeepAetherGameTests} на полной сборке.
 */
@Pseudo
@Mixin(targets = "io.github.razordevs.deep_aether.event.DAGeneralEvents", remap = false)
public abstract class DeepAetherPlayerTickMixin {
    @Inject(method = "onPlayerUpdate", at = @At("HEAD"), cancellable = true, require = 0)
    private static void vivacore$onlyPlayers(EntityTickEvent.Post event, CallbackInfo ci) {
        if (!(event.getEntity() instanceof Player)) ci.cancel();
    }
}
