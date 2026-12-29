package dev.rezus.vivacore.mixin;

import dev.rezus.vivacore.events.Snowfall;
import dev.rezus.vivacore.events.WeatherEvent;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.biome.Biome;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * «Вечный снег» (задача 22): пока идёт событие, во всех биомах «холодно для снега» — снег вместо дождя на экране и для
 * мобов. Генератор мира об этом не знает ({@link Snowfall#asks}): новая земля рождается обычной. Сам снег кладёт {@link Snowfall}. Замерзание воды (warmEnoughToRain) не трогаем: реки и моря не
 * замерзают за 10 дней. Номера в «09 Тесты» нет — EventGameTests22.weatherSnow.
 */
@Mixin(Biome.class)
public abstract class BiomeSnowMixin {
    @Inject(method = "coldEnoughToSnow", at = @At("HEAD"), cancellable = true)
    private void vivacore$eternalSnow(BlockPos pos, CallbackInfoReturnable<Boolean> cir) {
        if (WeatherEvent.snowEverywhere && Snowfall.asks()) cir.setReturnValue(true);
    }
}
