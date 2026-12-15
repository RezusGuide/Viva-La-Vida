package dev.rezus.vivacore.mixin;

import java.util.Map;
import net.minecraft.world.entity.raid.Raid;
import net.minecraft.world.entity.raid.Raids;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

/** Завести рейд без игрока с дурным знамением: createOrExtendRaid требует игрока на месте (задача 14). */
@Mixin(Raids.class)
public interface RaidsAccessor {
    @Accessor("raidMap")
    Map<Integer, Raid> vivacore$raidMap();

    @Invoker("getUniqueId")
    int vivacore$uniqueId();
}
