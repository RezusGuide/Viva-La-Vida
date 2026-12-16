package dev.rezus.vivacore.knowledge;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.serialization.JsonOps;
import dev.rezus.vivacore.VivaCore;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Set;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import net.minecraft.world.level.levelgen.feature.ConfiguredFeature;
import net.minecraft.world.level.storage.loot.LootTable;

/**
 * Предметы, которые выпадают хоть из одной таблицы добычи (блоки, мобы, сундуки, рыбалка, бартер). Такой предмет
 * «природный»: его стадия — из конфига, рецепт её не поднимает. Задача 18: в dev аметист делается ещё и дроблением Create
 * (стадия 3), и без этого Кристалл памяти из аметиста ушёл на стадию 3. Таблицы читаются в JSON (кодек таблицы) —
 * так видны записи любых модов без доступа к их полям.
 * Блок, который выпадает сам из себя, природный, только если он есть в генерации мира (фичи: руды, деревья, диски,
 * грибы; поверхность измерений: камень, грязь мангровых болот, камень Края): гранит, багровый стебель, грязь — природные,
 * а железная решётка (только в постройках) — нет, её стадия идёт от рецепта из железа. Сначала правило было «нет
 * ванильного рецепта», но Chipped Express добавляет камнерезу рецепты «обратно из вариантов» почти для всех блоков —
 * на полной сборке гранит, грязь и ободранные брёвна ушли на стадию 2–3 (задача 18, /viva admin knowledge dump).
 * Тест 12 (KnowledgeEngineGameTests#recipeStage, #worldTransforms).
 */
public final class LootItems {
    private LootItems() {}

    public static Set<Item> collect(MinecraftServer server) {
        long t0 = System.nanoTime();
        Set<Item> out = Collections.newSetFromMap(new IdentityHashMap<>());
        Set<Item> selfDrops = Collections.newSetFromMap(new IdentityHashMap<>());
        var registry = server.reloadableRegistries().get().registryOrThrow(Registries.LOOT_TABLE);
        var ops = server.registryAccess().createSerializationContext(JsonOps.INSTANCE);
        int tables = 0;
        for (var entry : registry.entrySet()) {
            tables++;
            ResourceLocation key = entry.getKey().location();
            // блок, выпадающий сам из себя, — не «природный» (иначе любой поставленный блок был бы природным)
            Item self = selfItem(key);
            try {
                LootTable.DIRECT_CODEC.encodeStart(ops, entry.getValue()).result().ifPresent(json -> walk(json, out, self, selfDrops));
            } catch (RuntimeException e) {
                // таблица мода, которую кодек не пишет обратно, — пропускаем
            }
        }
        // предметы из конфига: код моба (звезда иссушителя), рамка в постройке (элитры), модификатор добычи (солома)
        for (String id : dev.rezus.vivacore.VivaConfig.knowledgeNaturalItems()) {
            ResourceLocation rl = ResourceLocation.tryParse(id);
            if (rl != null && BuiltInRegistries.ITEM.containsKey(rl)) out.add(BuiltInRegistries.ITEM.get(rl));
        }
        Set<Item> worldgen = worldgenItems(server, ops);
        int self = 0;
        for (Item item : selfDrops) {
            if (worldgen.contains(item) && out.add(item)) self++;
        }
        VivaCore.LOGGER.info("Viva Core: предметов в таблицах добычи — {} (из них блоков из генерации мира, выпадающих из себя, — {}; таблиц {}), {} мс",
                out.size(), self, tables, (System.nanoTime() - t0) / 1_000_000);
        return out;
    }

    /** Блоки из генерации мира: все BlockState («Name») в настроенных фичах и в настройках шума измерений. */
    private static Set<Item> worldgenItems(MinecraftServer server, com.mojang.serialization.DynamicOps<JsonElement> ops) {
        Set<Item> items = Collections.newSetFromMap(new IdentityHashMap<>());
        var access = server.registryAccess();
        for (var f : access.registryOrThrow(Registries.CONFIGURED_FEATURE)) {
            try {
                ConfiguredFeature.DIRECT_CODEC.encodeStart(ops, f).result().ifPresent(json -> names(json, items));
            } catch (RuntimeException e) {
                // фича мода, которую кодек не пишет обратно, — пропускаем
            }
        }
        for (var n : access.registryOrThrow(Registries.NOISE_SETTINGS)) {
            try {
                NoiseGeneratorSettings.DIRECT_CODEC.encodeStart(ops, n).result().ifPresent(json -> names(json, items));
            } catch (RuntimeException e) {
                // то же
            }
        }
        items.remove(net.minecraft.world.item.Items.AIR);
        return items;
    }

    private static void names(JsonElement e, Set<Item> items) {
        if (e.isJsonArray()) {
            for (JsonElement c : e.getAsJsonArray()) names(c, items);
        } else if (e.isJsonObject()) {
            JsonObject o = e.getAsJsonObject();
            if (o.has("Name") && o.get("Name").isJsonPrimitive()) {
                ResourceLocation id = ResourceLocation.tryParse(o.get("Name").getAsString());
                if (id != null && BuiltInRegistries.BLOCK.containsKey(id)) items.add(BuiltInRegistries.BLOCK.get(id).asItem());
            }
            for (var entry : o.entrySet()) names(entry.getValue(), items);
        }
    }

    /** Таблица blocks/<id> — предмет самого блока; для других таблиц — null. */
    private static Item selfItem(ResourceLocation table) {
        if (!table.getPath().startsWith("blocks/")) return null;
        ResourceLocation block = ResourceLocation.fromNamespaceAndPath(table.getNamespace(), table.getPath().substring(7));
        return BuiltInRegistries.BLOCK.containsKey(block) ? BuiltInRegistries.BLOCK.get(block).asItem() : null;
    }

    /** Запись «minecraft:item» с полем name — предмет таблицы. */
    private static void walk(JsonElement e, Set<Item> out, Item self, Set<Item> selfDrops) {
        if (e.isJsonArray()) {
            for (JsonElement c : e.getAsJsonArray()) walk(c, out, self, selfDrops);
        } else if (e.isJsonObject()) {
            JsonObject o = e.getAsJsonObject();
            if (o.has("type") && o.get("type").isJsonPrimitive() && o.get("type").getAsString().equals("minecraft:item")
                    && o.has("name") && o.get("name").isJsonPrimitive()) {
                ResourceLocation id = ResourceLocation.tryParse(o.get("name").getAsString());
                if (id != null && BuiltInRegistries.ITEM.containsKey(id)) {
                    Item item = BuiltInRegistries.ITEM.get(id);
                    (item == self ? selfDrops : out).add(item);
                }
            }
            for (var entry : o.entrySet()) walk(entry.getValue(), out, self, selfDrops);
        }
    }
}
