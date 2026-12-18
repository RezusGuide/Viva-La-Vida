package dev.rezus.vivacore.events;

import dev.rezus.vivacore.army.ArmyEntities;
import dev.rezus.vivacore.army.MachineType;
import dev.rezus.vivacore.army.OrionMachine;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;

/** Поставить моба события: машину ОРИОНа по id типа или любую сущность по id. Цель — игрок. Номера в «09 Тесты» нет. */
final class EventSpawner {
    private EventSpawner() {}

    @Nullable
    static Mob machine(ServerLevel level, String typeId, BlockPos pos, @Nullable LivingEntity target) {
        MachineType t = MachineType.byId(typeId.trim());
        if (t == null) return null;
        OrionMachine m = ArmyEntities.type(t).spawn(level, pos, MobSpawnType.EVENT);
        if (m != null && target != null) m.mark(target, 600);
        return m;
    }

    @Nullable
    static Mob entity(ServerLevel level, String id, BlockPos pos, @Nullable LivingEntity target) {
        ResourceLocation rl = ResourceLocation.tryParse(id.trim());
        EntityType<?> type = rl == null ? null : EntityType.byString(rl.toString()).orElse(null);
        if (type == null || !(type.create(level) instanceof Mob mob)) return null;
        mob.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, level.random.nextFloat() * 360, 0);
        mob.finalizeSpawn(level, level.getCurrentDifficultyAt(pos), MobSpawnType.EVENT, null);
        if (!level.addFreshEntity(mob)) return null;
        if (target != null) mob.setTarget(target);
        return mob;
    }
}
