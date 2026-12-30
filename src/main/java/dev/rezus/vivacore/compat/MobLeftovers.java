package dev.rezus.vivacore.compat;

import java.util.List;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;

/**
 * Improved Mobs убрали из сборки (30.12, решение Батыра), а его прибавки к здоровью, урону, скорости и росту игра хранит в самом мобе:
 * в мире игроков их нашлось у 2 637, треть из них сама не исчезает. Без мода их уже никто не снимет, поэтому снимаем при загрузке моба.
 * Стоит мод — ничего не трогаем, игроков тоже. Вещи, которые он выдал, остаются.
 */
public final class MobLeftovers {
    private MobLeftovers() {}

    static final ResourceLocation MODIFIER = ResourceLocation.fromNamespaceAndPath("improvedmobs", "attribute_modifiers");
    private static final List<Holder<Attribute>> TOUCHED =
            List.of(Attributes.MAX_HEALTH, Attributes.ATTACK_DAMAGE, Attributes.MOVEMENT_SPEED, Attributes.SCALE);

    public static void init(IEventBus bus) {
        if (ModList.get().isLoaded("improvedmobs")) return;
        bus.addListener(EventPriority.HIGHEST, (EntityJoinLevelEvent e) -> {
            if (!e.getLevel().isClientSide() && e.loadedFromDisk() && e.getEntity() instanceof Mob m) strip(m);
        });
    }

    /** Снять прибавки; здоровье не выше нового предела. */
    static boolean strip(LivingEntity m) {
        boolean any = false;
        for (Holder<Attribute> a : TOUCHED) {
            var at = m.getAttribute(a);
            if (at != null && at.removeModifier(MODIFIER)) any = true;
        }
        if (any && m.getHealth() > m.getMaxHealth()) m.setHealth(m.getMaxHealth());
        return any;
    }
}
