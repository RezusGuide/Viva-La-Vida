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
 * Чей заказ — по автору из файлов жителей (Р3, с сервера); пока не пришло — по номеру заказа.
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

    /** Авторы заказов (Р3) с сервера: id заказа → житель. */
    private static Map<String, String> authors = Map.of();

    static void authors(Map<String, String> from) {
        authors = Map.copyOf(from);
    }

    /** Кто просит: автор заказа (Р3); автора нет — по разным жителям по номеру заказа, пока хватает семерых. Пусто — картинок в сборке нет. */
    static Map<String, ResourceLocation> residents(List<String> orders) {
        Map<String, ResourceLocation> faces = new HashMap<>();
        Set<Integer> taken = new HashSet<>();
        for (String order : orders) {
            String author = authors.get(order);
            if (author != null) {
                ResourceLocation id = id("resident/small/" + author);
                if (has(id)) faces.put(order, id);
                continue;
            }
            int who = Math.floorMod(order.hashCode(), RESIDENTS.length);
            if (taken.size() == RESIDENTS.length) taken.clear();
            while (!taken.add(who)) who = (who + 1) % RESIDENTS.length;
            ResourceLocation id = id("resident/small/" + RESIDENTS[who]);
            if (has(id)) faces.put(order, id);
        }
        return faces;
    }
}
