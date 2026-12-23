package dev.rezus.vivacore.mixin;

import dev.rezus.vivacore.compat.LoadFixes;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/**
 * Hostile Skies 0.3.0 (MIT): корабль ставится шаблоном дважды подряд за один тик, и 88–96 % записей больших шаблонов — воздух
 * (sky_reaver: 401 104 записи, блоков 14 554). Воздух в пустой участок не ставим; на втором проходе — только там, где и так воздух.
 * Корабль выходит тот же. Мода может не быть — {@code @Pseudo} и {@code require = 0}.
 */
@Pseudo
@Mixin(targets = "dev.thebluetaco.hostileskies.command.SpawnRaidCommand", remap = false)
public abstract class HostileSkiesPlaceMixin {
    private static final String PLACE = "Lnet/minecraft/world/level/levelgen/structure/templatesystem/StructureTemplate;placeInWorld("
            + "Lnet/minecraft/world/level/ServerLevelAccessor;Lnet/minecraft/core/BlockPos;Lnet/minecraft/core/BlockPos;"
            + "Lnet/minecraft/world/level/levelgen/structure/templatesystem/StructurePlaceSettings;Lnet/minecraft/util/RandomSource;I)Z";

    @ModifyArg(method = "placeStructureInPlot", at = @At(value = "INVOKE", target = PLACE, ordinal = 0), index = 3, require = 0)
    private static StructurePlaceSettings vivacore$firstPass(StructurePlaceSettings settings) {
        return LoadFixes.skipAir(settings, true);
    }

    @ModifyArg(method = "placeStructureInPlot", at = @At(value = "INVOKE", target = PLACE, ordinal = 1), index = 3, require = 0)
    private static StructurePlaceSettings vivacore$secondPass(StructurePlaceSettings settings) {
        return LoadFixes.skipAir(settings, false);
    }
}
