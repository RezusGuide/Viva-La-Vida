package dev.rezus.vivacore.zones;

import dev.rezus.vivacore.VivaConfig;
import dev.rezus.vivacore.army.ArmyEntities;
import dev.rezus.vivacore.army.MachineType;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.MobSpawnType;
import net.neoforged.fml.ModList;

/**
 * Сторона заражения в зоне влияния (тест 32, Н2): моб Spore вместо пропущенного обычного. Состав — по расстоянию до Нексуса
 * (zones.front.mobs). Spore в сборке нет — заглушка: заражённые машины zones.infectionStubTypes. Где и как часто —
 * {@link InfluenceZones} и {@link Front}.
 */
public final class InfectionZone {
    private InfectionZone() {}

    /** @return поставлен ли моб заражения */
    static boolean spawn(ServerLevel level, BlockPos pos, double distance, RandomSource random) {
        if (ModList.get().isLoaded("spore")) {
            String id = LabZone.pick(VivaConfig.frontMobs(), distance, random);
            return id != null && Front.room(level.getServer()) && Front.spawn(level, id, pos, MobSpawnType.NATURAL) != null;
        }
        List<? extends String> stub = VivaConfig.zonesInfectionStubTypes();
        if (stub.isEmpty() || InfluenceZones.machineCount() >= VivaConfig.armyMaxMachines()) return false;
        MachineType t = MachineType.byId(stub.get(random.nextInt(stub.size())).trim());
        if (t == null) return false;
        if (!LabZone.place(level, ArmyEntities.type(t), pos, random)) return false;
        InfluenceZones.countSpawned();
        return true;
    }
}
