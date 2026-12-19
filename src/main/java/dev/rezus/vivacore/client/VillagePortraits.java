package dev.rezus.vivacore.client;

import dev.rezus.vivacore.VivaCore;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;

/**
 * Портреты жителей деревни: один на жителя, на все эмоции. Картинки Батыра — чужие персонажи, в git их нет (репозиторий
 * открытый), в jar их кладёт сборка с диска: art/village/make_portraits.ps1. Без них у старосты — наша картинка, у просьб — ничего.
 */
final class VillagePortraits {
    private static final int RESIDENTS = 7;
    private static final ResourceLocation SPARE = id("elder/neutral");

    private VillagePortraits() {}

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(VivaCore.MOD_ID, "textures/gui/" + path + ".png");
    }

    private static boolean has(ResourceLocation id) {
        return Minecraft.getInstance().getResourceManager().getResource(id).isPresent();
    }

    static ResourceLocation elder() {
        ResourceLocation id = id("village/elder");
        return has(id) ? id : SPARE;
    }

    /** Кто просит: заказы дня — по разным жителям, пока хватает семерых. Пусто — картинок в сборке нет. */
    static Map<String, ResourceLocation> residents(List<String> orders) {
        Map<String, ResourceLocation> faces = new HashMap<>();
        Set<Integer> taken = new HashSet<>();
        for (String order : orders) {
            int who = Math.floorMod(order.hashCode(), RESIDENTS);
            if (taken.size() == RESIDENTS) taken.clear();
            while (!taken.add(who)) who = (who + 1) % RESIDENTS;
            ResourceLocation id = id("village/small/resident_" + (who + 1));
            if (has(id)) faces.put(order, id);
        }
        return faces;
    }
}
