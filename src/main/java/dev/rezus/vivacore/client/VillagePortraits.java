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
 * Портреты жителей деревни: один на жителя, на все эмоции — рисунки Батыра к жителям (21.12), в git:
 * {@code textures/gui/resident/<житель>.png} и {@code small/<житель>.png}, готовит art/village/residents/make_portraits.ps1.
 * Чей заказ — пока по номеру заказа; автора заказа даст часть 3.4.
 */
final class VillagePortraits {
    /** Все, кроме старосты: просьбы на доске — их. */
    private static final String[] RESIDENTS = {"counter", "fisher", "gardener", "grumbler", "painter", "reader", "trader"};
    private static final ResourceLocation SPARE = id("elder/neutral");

    private VillagePortraits() {}

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(VivaCore.MOD_ID, "textures/gui/" + path + ".png");
    }

    private static boolean has(ResourceLocation id) {
        return Minecraft.getInstance().getResourceManager().getResource(id).isPresent();
    }

    static ResourceLocation elder() {
        ResourceLocation id = id("resident/elder");
        return has(id) ? id : SPARE;
    }

    /** Портрет жителя для окна разговора; нет картинки — запасной. */
    static ResourceLocation resident(String who) {
        ResourceLocation id = id("resident/" + who);
        return has(id) ? id : SPARE;
    }

    /** Кто просит: заказы дня — по разным жителям, пока хватает семерых. Пусто — картинок в сборке нет. */
    static Map<String, ResourceLocation> residents(List<String> orders) {
        Map<String, ResourceLocation> faces = new HashMap<>();
        Set<Integer> taken = new HashSet<>();
        for (String order : orders) {
            int who = Math.floorMod(order.hashCode(), RESIDENTS.length);
            if (taken.size() == RESIDENTS.length) taken.clear();
            while (!taken.add(who)) who = (who + 1) % RESIDENTS.length;
            ResourceLocation id = id("resident/small/" + RESIDENTS[who]);
            if (has(id)) faces.put(order, id);
        }
        return faces;
    }
}
