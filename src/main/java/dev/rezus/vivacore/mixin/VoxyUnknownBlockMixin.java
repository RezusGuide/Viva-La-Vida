package dev.rezus.vivacore.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.datafixers.DSL;
import com.mojang.datafixers.DataFixer;
import com.mojang.serialization.Dynamic;
import dev.rezus.vivacore.VivaCore;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Voxy ронял клиент при входе на сервер, если в его кеше дальней прорисовки записан блок удалённого мода (30.12, после
 * удаления Sable Player Ragdoll): неизвестное состояние он отдаёт DataFixer с типом BLOCK_STATE, а в 1.21.1 такого типа
 * в схеме нет — IllegalArgumentException «Unknown type: block_state». Теперь состояние возвращается как было, и Voxy сам
 * заменяет его воздухом. Что дальше происходит с номером — {@link VoxyMapperMixin}. Мода может не быть — {@code @Pseudo}
 * и {@code require = 0}.
 */
@Pseudo
@Mixin(targets = "me.cortex.voxy.common.world.other.Mapper$StateEntry", remap = false)
public abstract class VoxyUnknownBlockMixin {
    @WrapOperation(method = "deserialize", at = @At(value = "INVOKE",
            target = "Lcom/mojang/datafixers/DataFixer;update(Lcom/mojang/datafixers/DSL$TypeReference;Lcom/mojang/serialization/Dynamic;II)Lcom/mojang/serialization/Dynamic;"),
            require = 0)
    private static Dynamic<?> vivacore$keepUnknown(DataFixer fixer, DSL.TypeReference type, Dynamic<?> state, int from, int to,
                                                   Operation<Dynamic<?>> original) {
        try {
            return original.call(fixer, type, state, from, to);
        } catch (IllegalArgumentException e) {
            return state;
        }
    }

    /** Ошибки Voxy пишет игроку на экран, а запись в кеше остаётся — строка всплывала бы при каждом входе. Хватит журнала. */
    @Redirect(method = "deserialize", at = @At(value = "INVOKE", target = "Lme/cortex/voxy/common/Logger;error([Ljava/lang/Object;)V"), require = 0)
    private static void vivacore$logOnly(Object[] text) {
        for (Object line : text) VivaCore.LOGGER.info("Viva Core: Voxy — {}", line);
    }
}
