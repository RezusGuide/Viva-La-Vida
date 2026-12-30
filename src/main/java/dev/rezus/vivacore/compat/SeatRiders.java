package dev.rezus.vivacore.compat;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.phys.Vec3;

/**
 * Зверь, житель или стойка на сиденье корабля Sable после загрузки мира.
 * <p>
 * Sable 2.0.6 сохраняет сидящему место уже в мире ({@code EntityMixin.sable$fixPassengerSaving}), а при загрузке переводит его
 * из участка в мир ещё раз, не проверяя, в участке ли он ({@code EntityTypeMixin.sable$startRidingEntity}). Волк с x = 3007
 * получал −20,5 млн, после второй загрузки — за край мира. Обычно место каждый тик поправляет сиденье, но такой сидящий числится
 * в незагруженном чанке и не тикает. Сломали сиденье — его высаживало там же, а за краем мира сервер ждал чанк вечно.
 * <p>
 * Здесь: при загрузке сидящий ставится туда, где его сиденье. Сохранённое место не важно, поэтому возвращаются и те, кого уже
 * испортило. Без Sable и вне кораблей ничего не меняется.
 */
public final class SeatRiders {
    private SeatRiders() {}

    /** Кого сам Sable держит в участке: их место и должно быть там. */
    private static final TagKey<EntityType<?>> STAYS = TagKey.create(Registries.ENTITY_TYPE, ResourceLocation.fromNamespaceAndPath("sable", "retain_in_sub_level"));

    /** Перед посадкой при загрузке, после перевода Sable. */
    public static void place(Entity rider, Entity vehicle) {
        if (vehicle.level().isClientSide || rider.getType().is(STAYS) || !SableCompat.inPlot(vehicle.level(), vehicle.chunkPosition())) return;
        Vec3 at = SableCompat.toWorld(vehicle.level(), vehicle.position());
        if (at.distanceToSqr(vehicle.position()) < 1) return; // корабля в участке нет: переводить нечем
        rider.setPos(at);
        rider.getIndirectPassengers().forEach(p -> p.setPos(at)); // всадник на сидящем: его место взято с испорченного
    }
}
