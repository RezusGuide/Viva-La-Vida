package dev.rezus.vivacore.knowledge;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;
import net.minecraft.core.HolderLookup;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;

/**
 * Рецепты знаний для способа «собрал всё для крафта»: какие ингредиенты нужны и каких игрок ещё не видел.
 * Один рецепт — список ингредиентов, ингредиент — набор подходящих предметов; одинаковые ингредиенты считаем один раз.
 */
final class KnowledgeRecipes {
    static final KnowledgeRecipes EMPTY = new KnowledgeRecipes();

    record Progress(int found, int total) {
        static final Progress NONE = new Progress(0, 0);

        boolean complete() {
            return total > 0 && found >= total;
        }
    }

    private final Map<Knowledge, List<List<Set<Item>>>> recipes = new IdentityHashMap<>();
    private final Map<Item, Set<Knowledge>> byIngredient = new IdentityHashMap<>();

    private KnowledgeRecipes() {}

    static KnowledgeRecipes build(KnowledgeIndex index, RecipeManager manager, HolderLookup.Provider registries) {
        KnowledgeRecipes out = new KnowledgeRecipes();
        Set<LearnRule> foundTargets = new LinkedHashSet<>();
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
            for (Knowledge k : index.of(result.getItem())) {
                LearnRule rule = rule(k, holder.id());
                if (rule == null) continue;
                List<Set<Item>> needs = needs(k, ingredients);
                if (needs == null) continue;
                foundTargets.add(rule);
                out.recipes.computeIfAbsent(k, x -> new ArrayList<>()).add(needs);
                for (Set<Item> options : needs) {
                    for (Item i : options) out.byIngredient.computeIfAbsent(i, x -> new LinkedHashSet<>()).add(k);
                }
            }
        }
        for (Knowledge k : index.all()) {
            for (LearnRule r : k.learn()) {
                if (r.type() == LearnRule.Type.INGREDIENTS && r.target() != null && !foundTargets.contains(r)) {
                    KnowledgeLoader.warn(k.id(), "рецепт " + r.target() + " не найден или не делает предмет этого знания");
                }
            }
        }
        return out;
    }

    private static LearnRule rule(Knowledge k, ResourceLocation recipe) {
        for (LearnRule r : k.learn()) if (r.type() == LearnRule.Type.INGREDIENTS && r.accepts(recipe)) return r;
        return null;
    }

    /** null — рецепт не годится: невыполним или требует предмет этого же знания (перекраска, починка). */
    private static List<Set<Item>> needs(Knowledge k, List<Ingredient> ingredients) {
        Set<Set<Item>> out = new LinkedHashSet<>();
        for (Ingredient ing : ingredients) {
            if (ing.isEmpty()) continue;
            Set<Item> options = new LinkedHashSet<>();
            for (ItemStack s : ing.getItems()) if (!s.isEmpty()) options.add(s.getItem());
            if (options.isEmpty() || k.items().containsAll(options)) return null;
            out.add(options);
        }
        return out.isEmpty() ? null : List.copyOf(out);
    }

    Set<Knowledge> byIngredient(Item item) {
        return byIngredient.getOrDefault(item, Set.of());
    }

    /** Лучший из рецептов знания: «найдено 2 из 3». */
    Progress progress(Knowledge k, Predicate<Item> seen) {
        Progress best = Progress.NONE;
        for (List<Set<Item>> recipe : recipes.getOrDefault(k, List.of())) {
            int found = 0;
            for (Set<Item> options : recipe) {
                for (Item i : options) {
                    if (seen.test(i)) {
                        found++;
                        break;
                    }
                }
            }
            Progress p = new Progress(found, recipe.size());
            if (p.complete()) return p;
            // сравнение долей: ближе к концу — лучше
            if (best.total() == 0 || (long) p.found() * best.total() > (long) best.found() * p.total()) best = p;
        }
        return best;
    }
}
