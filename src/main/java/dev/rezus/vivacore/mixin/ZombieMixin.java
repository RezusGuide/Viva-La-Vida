package dev.rezus.vivacore.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.rezus.vivacore.events.ZombieEvent;
import net.minecraft.world.entity.monster.Zombie;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Зомби-апокалипсис (задача 14): помеченные зомби не боятся солнца, пока идёт ивент. События на это у NeoForge нет. */
@Mixin(Zombie.class)
public abstract class ZombieMixin {
    @ModifyReturnValue(method = "isSunSensitive", at = @At("RETURN"))
    private boolean vivacore$eventZombie(boolean sensitive) {
        return sensitive && !ZombieEvent.sunProof((Zombie) (Object) this);
    }
}
