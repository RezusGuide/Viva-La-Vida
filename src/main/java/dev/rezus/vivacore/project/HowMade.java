package dev.rezus.vivacore.project;

import com.simibubi.create.content.processing.sequenced.SequencedAssemblyRecipe;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;

/**
 * Чем делают предметы из списка «Пускового комплекса». Берётся из рецептов самой сборки, а не из текста: датапак поменял
 * рецепт — поменялась и подсказка. Машины Create — по виду рецепта, у сборочной цепочки — по её шагам.
 */
public final class HowMade {
    private HowMade() {}

    private static final Map<String, String> MACHINES = Map.ofEntries(
            Map.entry("create:mixing", "create:mechanical_mixer"), Map.entry("create:pressing", "create:mechanical_press"),
            Map.entry("create:compacting", "create:mechanical_press"), Map.entry("create:crushing", "create:crushing_wheel"),
            Map.entry("create:milling", "create:millstone"), Map.entry("create:cutting", "create:mechanical_saw"),
            Map.entry("create:mechanical_crafting", "create:mechanical_crafter"), Map.entry("create:splashing", "create:encased_fan"),
            Map.entry("create:haunting", "create:encased_fan"), Map.entry("create:deploying", "create:deployer"),
            Map.entry("create:item_application", "create:deployer"), Map.entry("create:filling", "create:spout"),
            Map.entry("create:emptying", "create:item_drain"), Map.entry("minecraft:smelting", "minecraft:furnace"),
            Map.entry("minecraft:blasting", "minecraft:blast_furnace"), Map.entry("minecraft:smithing", "minecraft:smithing_table"),
            Map.entry("minecraft:stonecutting", "minecraft:stonecutter"), Map.entry("minecraft:crafting", "minecraft:crafting_table"));

    private static final TagKey<Item> NUGGETS = tag("c:nuggets"), BLOCKS = tag("c:storage_blocks");

    private static TagKey<Item> tag(String id) {
        return TagKey.create(Registries.ITEM, ResourceLocation.parse(id));
    }

    /**
     * Машины для каждой строки проекта (предмет или #тег), за один проход по рецептам. Верстак — последним: рядом с
     * машиной он обычно запасной путь. Пусто — рецепта нет.
     */
    public static Map<String, List<Item>> of(RecipeManager manager, HolderLookup.Provider registries, List<String> targets) {
        Map<String, Set<Item>> found = new HashMap<>();
        List<Project.Need> needs = targets.stream().map(t -> new Project.Need("", t, 1)).toList();
        for (RecipeHolder<?> holder : manager.getRecipes()) {
            ItemStack out;
            try {
                out = holder.value().getResultItem(registries);
            } catch (RuntimeException e) {
                continue; // рецепт чужого мода без готового ответа
            }
            if (out == null || out.isEmpty()) continue;
            for (Project.Need n : needs) {
                if (n.wants(out) && !unpacking(holder.value())) machines(holder.value(), found.computeIfAbsent(n.item(), k -> new LinkedHashSet<>()));
            }
        }
        Map<String, List<Item>> out = new HashMap<>();
        found.forEach((k, v) -> {
            List<Item> list = new ArrayList<>(v);
            if (list.remove(Items.CRAFTING_TABLE)) list.add(Items.CRAFTING_TABLE);
            out.put(k, list);
        });
        return out;
    }

    private static void machines(Recipe<?> r, Set<Item> out) {
        if (r instanceof SequencedAssemblyRecipe chain) {
            chain.getSequence().forEach(step -> machines(step.getRecipe(), out));
            return;
        }
        ResourceLocation type = BuiltInRegistries.RECIPE_TYPE.getKey(r.getType());
        String known = type == null ? null : MACHINES.get(type.toString());
        // чужая машина: её блок мод обычно ставит на значок рецепта; верстак там — просто «не указано»
        Item machine = known != null ? BuiltInRegistries.ITEM.get(ResourceLocation.parse(known)) : r.getToastSymbol().getItem();
        if (machine != Items.AIR && (known != null || machine != Items.CRAFTING_TABLE)) out.add(machine);
    }

    /** Слиток из блока или самородков — не способ его сделать. */
    private static boolean unpacking(Recipe<?> r) {
        boolean any = false;
        for (Ingredient i : r.getIngredients()) {
            if (i.isEmpty()) continue;
            any = true;
            for (ItemStack s : i.getItems()) if (!s.is(NUGGETS) && !s.is(BLOCKS)) return false;
        }
        return any;
    }
}
