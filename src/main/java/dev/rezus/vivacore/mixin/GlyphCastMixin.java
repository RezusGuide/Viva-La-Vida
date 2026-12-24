package dev.rezus.vivacore.mixin;

import dev.rezus.vivacore.village.Magic;
import java.util.Map;
import java.util.UUID;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Drawn Magic 1.1.0 (id glyphcast, MIT): {@code SpellCaster.handleCast(ServerPlayer, int, Vec3, Vec3)} — единственный вход
 * колдовства на сервере, его зовёт обработчик пакета CastSpellMessage. HEAD, cancellable: без знания «Дружба — это магия»
 * заклинание не идёт (и пауза между заклинаниями не тратится). На время заклинания {@link Magic#active} — блоки в
 * защищённых местах не меняются. Мода может не быть — {@code @Pseudo} и {@code require = 0}.
 */
@Pseudo
@Mixin(targets = "com.glyphcast.spell.SpellCaster", remap = false)
public abstract class GlyphCastMixin {
    /** Когда игрок колдовал в последний раз, время мира. */
    @Shadow
    @Final
    private static Map<UUID, Long> LAST_CAST;

    @Inject(method = "handleCast", at = @At("HEAD"), cancellable = true, require = 0)
    private static void vivacore$knowledge(ServerPlayer player, int spell, Vec3 look, Vec3 hand, CallbackInfo ci) {
        if (!Magic.allowed(player)) {
            Magic.refuse(player);
            ci.cancel();
        } else if (Magic.cooling(player, LAST_CAST.get(player.getUUID()))) {
            ci.cancel();
        } else {
            Magic.casting(true);
        }
    }

    @Inject(method = "handleCast", at = @At("RETURN"), require = 0)
    private static void vivacore$done(ServerPlayer player, int spell, Vec3 look, Vec3 hand, CallbackInfo ci) {
        Magic.casting(false);
    }
}
