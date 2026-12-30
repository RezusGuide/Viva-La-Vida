package dev.rezus.vivacore.orders;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.rezus.vivacore.VivaCore;
import java.util.Map;
import java.util.TreeMap;
import javax.annotation.Nullable;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.tags.TagKey;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.item.ItemStack;

/**
 * Заводской заказ деревни: файл {@code data/<мод>/village/factory/<id>.json}. Слова — lang {@code vivacore.orders.factory.<id>} и {@code .text}.
 *
 * @param stage с какой стадии сервера его просят
 * @param item  предмет или #тег
 * @param days  сколько игровых дней ждут партию; идут, только пока на сервере кто-то есть
 * @param coins шпор за всю партию — делятся по вкладу, за недосданную партию платят столько же за штуку
 * @param bonus премия сверх, только за целую партию, — тоже по вкладу
 * @param rest  сколько дней после него доска отдыхает
 */
public record FactoryOrder(int stage, String item, int count, int days, int coins, int bonus, int rest) {
    static final Codec<FactoryOrder> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.intRange(1, 5).fieldOf("stage").forGetter(FactoryOrder::stage),
            Codec.STRING.fieldOf("item").forGetter(FactoryOrder::item),
            Codec.intRange(1, 10_000_000).fieldOf("count").forGetter(FactoryOrder::count),
            Codec.intRange(1, 1000).fieldOf("days").forGetter(FactoryOrder::days),
            Codec.intRange(0, 1_000_000).fieldOf("coins").forGetter(FactoryOrder::coins),
            Codec.intRange(0, 1_000_000).optionalFieldOf("bonus", 0).forGetter(FactoryOrder::bonus),
            Codec.intRange(0, 1000).optionalFieldOf("rest", 1).forGetter(FactoryOrder::rest)).apply(i, FactoryOrder::new));

    private static volatile Map<String, FactoryOrder> files = Map.of();

    static Map<String, FactoryOrder> all() {
        return files;
    }

    /** Для тестов: свои заказы вместо файлов. Возвращает прежние. */
    static Map<String, FactoryOrder> test(Map<String, FactoryOrder> own) {
        Map<String, FactoryOrder> was = files;
        files = own;
        return was;
    }

    /** Тот ли предмет. Повреждённое, именное, зачарованное и с содержимым не берём: в партию такое кладут по ошибке. */
    boolean wants(ItemStack s) {
        if (s.isEmpty() || s.isDamaged() || !s.getComponentsPatch().isEmpty()) return false;
        ResourceLocation id = ResourceLocation.tryParse(item.startsWith("#") ? item.substring(1) : item);
        if (id == null) return false;
        return item.startsWith("#") ? s.is(TagKey.create(Registries.ITEM, id)) : BuiltInRegistries.ITEM.getKey(s.getItem()).equals(id);
    }

    /** Предмет есть в игре: мод убрали — такого не просим. */
    boolean possible() {
        return BuiltInRegistries.ITEM.stream().anyMatch(i -> wants(new ItemStack(i)));
    }

    static final class Loader extends SimpleJsonResourceReloadListener {
        Loader() {
            super(new Gson(), "village/factory");
        }

        @Override
        protected void apply(Map<ResourceLocation, JsonElement> json, ResourceManager manager, ProfilerFiller profiler) {
            Map<String, FactoryOrder> out = new TreeMap<>();
            json.forEach((id, j) -> {
                FactoryOrder o = parse(id, j);
                if (o != null) out.put(id.getPath(), o);
            });
            files = Map.copyOf(out);
        }

        @Nullable
        private static FactoryOrder parse(ResourceLocation id, JsonElement j) {
            return CODEC.parse(JsonOps.INSTANCE, j).resultOrPartial(e -> VivaCore.LOGGER.warn("Viva Core: заводской заказ {} — {}", id, e)).orElse(null);
        }
    }
}
