package dev.rezus.vivacore.knowledge;

import dev.rezus.vivacore.VivaRegistries;
import dev.rezus.vivacore.army.ArmyEntities;
import dev.rezus.vivacore.army.MachineType;
import dev.rezus.vivacore.missile.MissileRegistry;
import dev.rezus.vivacore.orion.OrionItems;
import dev.rezus.vivacore.orion.block.OrionBlocks;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.world.item.Item;

/**
 * Предметы Viva Core, чьи имена в JEI выдают будущее (Батыр, 23.12). Знаниями они не закрыты, поэтому «???» на них нет: в выживании их просто
 * нет в списке (client/compat/JeiKnowledgePlugin). Номера в «09 Тесты» нет — KnowledgePagesGameTests.viewerSecrets.
 */
public final class ViewerSecrets {
    private static Set<Item> never, early;

    private ViewerSecrets() {}

    /** Не показывать этот предмет игроку в выживании, пока сервер на стадии stage; openStage — knowledge.orionViewerStage. */
    public static boolean secret(Item item, int stage, int openStage) {
        if (never == null) collect();
        return never.contains(item) || stage < openStage && early.contains(item);
    }

    private static void collect() {
        Set<Item> n = new HashSet<>(), e = new HashSet<>();
        for (MachineType t : MachineType.values()) n.add(ArmyEntities.egg(t).get());
        OrionBlocks.items().forEach(i -> n.add(i.get()));
        n.add(MissileRegistry.WARHEAD_ITEM.get());
        if (!dev.rezus.vivacore.VivaConfig.breakerEnabled()) n.add(dev.rezus.vivacore.planets.PlanetBreaker.ITEM.get());
        OrionItems.all().forEach(i -> e.add(i.get()));
        e.add(OrionBlocks.SEISMIC_SENSOR_ITEM.get());
        e.add(VivaRegistries.IMPLANT_DEVICE_ITEM.get());
        early = e;
        never = n;
    }
}
