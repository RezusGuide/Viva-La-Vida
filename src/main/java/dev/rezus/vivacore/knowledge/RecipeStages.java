package dev.rezus.vivacore.knowledge;

import dev.rezus.vivacore.VivaConfig;
import dev.rezus.vivacore.VivaCore;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;

/**
 * Стадия по рецепту (задача 18, п. 5): предмет без знания получает самую позднюю стадию среди ингредиентов самого
 * раннего рецепта (кратчайший путь: у крафтового предмета стадия сначала «никогда» и опускается), которым его можно сделать, — рекурсивно. Так сотни модовых предметов из железа или латуни сами встают
 * на нужную стадию, а строка мода в {@code knowledge.itemStages} задаёт только нижнюю границу. Рецепт машины мода
 * (тип рецепта {@code create:crushing}) не раньше стадии этого мода. Точная строка «id=стадия» и знание сильнее рецепта.
 * Считается один раз на загрузку рецептов: на сервере — вместе с индексом знаний, на клиенте — когда пришли рецепты.
 * Номера теста в «09 Тесты» нет (задача 18).
 */
public final class RecipeStages {
    private RecipeStages() {}

    /** Откуда стадия предмета — для /viva admin knowledge dump. */
    public record Entry(int stage, String source) {}

    private static volatile Map<Item, Entry> derived = Map.of();
    /** «Сделать нельзя»: только по кругу рецептов. Такой предмет остаётся на стадии из конфига. */
    private static final int NEVER = 99;

    /** Стадия из рецептов или null (нет рецепта или не позже стадии из конфига). */
    public static Entry of(Item item) {
        return derived.get(item);
    }

    public static Map<Item, Entry> all() {
        return derived;
    }

    public static void clear() {
        derived = Map.of();
    }

    /** Для клиента: только стадии (откуда — не нужно). */
    public static Map<Item, Integer> forSync() {
        Map<Item, Integer> out = new IdentityHashMap<>();
        derived.forEach((item, e) -> out.put(item, e.stage()));
        return out;
    }

    /** Клиент: стадии считает сервер (у клиента нет таблиц добычи) — тогда у обоих одно и то же. */
    public static void setFromServer(Map<Item, Integer> stages) {
        Map<Item, Entry> out = new IdentityHashMap<>();
        stages.forEach((item, s) -> out.put(item, new Entry(s, "server")));
        derived = out;
    }

    /** Один рецепт: что делает, из чего (варианты каждого ингредиента) и стадия типа рецепта. */
    private record Plan(ResourceLocation id, Item result, List<Item[]> needs, int typeStage) {}

    /** Пересчитать. index — знания (их предметы стоят на стадии знания и рецептом не сдвигаются). */
    public static void rebuild(KnowledgeIndex index, RecipeManager manager, HolderLookup.Provider registries, java.util.Set<Item> natural) {
        if (!VivaConfig.knowledgeRecipeStages()) {
            derived = Map.of();
            return;
        }
        long t0 = System.nanoTime();
        Map<Item, List<Plan>> byResult = new IdentityHashMap<>();
        for (RecipeHolder<?> holder : manager.getRecipes()) {
            ItemStack result;
            List<Ingredient> ingredients;
            try {
                result = holder.value().getResultItem(registries);
                ingredients = holder.value().getIngredients();
            } catch (RuntimeException e) {
                continue; // особые рецепты модов, которым нужен контекст
            }
            if (result == null || result.isEmpty() || ingredients.isEmpty()) continue;
            List<Item[]> needs = new ArrayList<>();
            for (Ingredient ing : ingredients) {
                if (ing.isEmpty()) continue;
                ItemStack[] stacks = ing.getItems();
                if (stacks.length == 0) continue;
                Item[] options = new Item[stacks.length];
                for (int i = 0; i < stacks.length; i++) options[i] = stacks[i].getItem();
                needs.add(options);
            }
            Item heater = RecipeHeat.heater(holder.value());
            if (heater != null) needs.add(new Item[] {heater});
            if (needs.isEmpty()) continue;
            ResourceLocation type = BuiltInRegistries.RECIPE_TYPE.getKey(holder.value().getType());
            int typeStage = type == null ? 1 : ItemStages.lineStage(type.getNamespace());
            byResult.computeIfAbsent(result.getItem(), x -> new ArrayList<>()).add(new Plan(holder.id(), result.getItem(), needs, typeStage));
        }
        // превращения в мире (топор, лопата, вода, воск) — тоже «рецепты», со стадии 1
        for (WorldTransforms.Transform t : WorldTransforms.all()) {
            byResult.computeIfAbsent(t.result(), x -> new ArrayList<>()).add(new Plan(t.id(), t.result(), t.needs(), 1));
        }

        // начальные значения: знание (самая ранняя из стадий его знаний), точная строка, строка мода или defaultStage
        Map<Item, Integer> stage = new IdentityHashMap<>();
        Map<Item, Boolean> fixed = new IdentityHashMap<>();
        for (Item item : BuiltInRegistries.ITEM) {
            List<Knowledge> ks = index.of(item);
            if (!ks.isEmpty()) {
                int s = Integer.MAX_VALUE;
                for (Knowledge k : ks) s = Math.min(s, k.stage());
                stage.put(item, s);
                fixed.put(item, true);
            } else {
                ResourceLocation id = BuiltInRegistries.ITEM.getKey(item);
                boolean exact = ItemStages.hasExact(id);
                fixed.put(item, exact);
                // у крафтового предмета стадия сначала «никогда» и опускается по рецептам (кратчайший путь);
                // предмет без рецепта или из таблицы добычи (LootItems) — природный: стадия из конфига
                stage.put(item, !exact && byResult.containsKey(item) && !natural.contains(item) ? NEVER : ItemStages.configStage(id));
            }
        }

        Map<Item, Plan> why = new IdentityHashMap<>();
        int limit = VivaConfig.knowledgeRecipeStageIterations();
        boolean changed = true;
        int rounds = 0;
        while (changed && rounds++ < limit) {
            changed = false;
            for (var e : byResult.entrySet()) {
                Item item = e.getKey();
                if (fixed.getOrDefault(item, true)) continue;
                int best = Integer.MAX_VALUE;
                Plan bestPlan = null;
                for (Plan p : e.getValue()) {
                    int s = p.typeStage();
                    for (Item[] options : p.needs()) {
                        int min = Integer.MAX_VALUE;
                        for (Item o : options) min = Math.min(min, stage.getOrDefault(o, NEVER));
                        s = Math.max(s, min);
                    }
                    if (s < best) {
                        best = s;
                        bestPlan = p;
                    }
                }
                int base = ItemStages.configStage(BuiltInRegistries.ITEM.getKey(item));
                int now = best >= NEVER ? NEVER : Math.max(base, best);
                if (now < stage.get(item)) {
                    stage.put(item, now);
                    if (now > base) why.put(item, bestPlan);
                    else why.remove(item);
                    changed = true;
                }
            }
        }
        Map<Item, Entry> out = new IdentityHashMap<>();
        why.forEach((item, plan) -> {
            if (stage.get(item) < NEVER) out.put(item, new Entry(stage.get(item), plan.id().toString()));
        });
        derived = out;
        VivaCore.LOGGER.info("Viva Core: стадия по рецепту — {} предметов позже стадии из конфига, {} проходов, {} мс",
                out.size(), rounds, (System.nanoTime() - t0) / 1_000_000);
        if (changed) VivaCore.LOGGER.warn("Viva Core, знания: стадия по рецепту не сошлась за {} проходов", limit);
    }
}
