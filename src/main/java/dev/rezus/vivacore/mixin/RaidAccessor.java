package dev.rezus.vivacore.mixin;

import net.minecraft.world.entity.raid.Raid;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Число волн рейда ивента — по уровню из команды, а не по сложности мира (задача 14). */
@Mixin(Raid.class)
public interface RaidAccessor {
    @Mutable
    @Final
    @Accessor("numGroups")
    void vivacore$setNumGroups(int waves);

    @Accessor("numGroups")
    int vivacore$numGroups();
}
