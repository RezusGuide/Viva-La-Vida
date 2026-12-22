package dev.rezus.vivacore.knowledge;

import dev.rezus.vivacore.VivaConfig;
import dev.rezus.vivacore.protection.SporeGuard;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.level.block.Block;

/**
 * Проверка на тупик (задача 18, п. 6): можно ли изучить каждое знание, если сервер на стадии S. Модель мира грубая, но
 * осторожная: «природный» предмет (нет рецепта, который его делает, или он есть в таблице добычи) есть в мире с его стадии из конфига; крафт в ванильной
 * сетке требует, чтобы результат и ингредиенты были доступны игроку (знание или стадия — как в игре), машины модов — только
 * ингредиенты. Знание изучаемо, если сработает один из его способов: ингредиенты одного рецепта добываемы; предмет знания
 * добываем (pickup); блок природный или моб есть (look; мобы Spore — со стадии protection.sporeOpenStage). Взгляд на игрока
 * не считается: кто-то должен знать первым. Страница и кристалл — тоже нет: это награды, а не путь.
 * Номера теста в «09 Тесты» нет (задача 18).
 */
public final class KnowledgeAudit {
    private KnowledgeAudit() {}

    /** Знание, которое нельзя изучить, и почему: лучший рецепт и чего в нём не хватает. */
    public record DeadEnd(Knowledge knowledge, String reason) {}

    /** Предмет знания стадии S, который на этой стадии нельзя ни сделать, ни найти. */
    public record Orphan(Knowledge knowledge, Item item) {}

    public record Result(int stage, List<Knowledge> checked, List<DeadEnd> deadEnds, List<Orphan> orphans, Set<Item> obtainable) {}

    private record Plan(ResourceLocation id, Item result, List<Item[]> needs, int typeStage, boolean grid) {}

    public static Result run(KnowledgeIndex index, RecipeManager manager, HolderLookup.Provider registries, Set<Item> natural, int stage) {
        Map<Item, List<Plan>> byResult = new IdentityHashMap<>();
        for (RecipeHolder<?> holder : manager.getRecipes()) {
            ItemStack result;
            List<Ingredient> ingredients;
            try {
                result = holder.value().getResultItem(registries);
                ingredients = holder.value().getIngredients();
            } catch (RuntimeException e) {
                continue;
            }
            if (result == null || result.isEmpty()) continue;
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
            String ns = type == null ? "minecraft" : type.getNamespace();
            byResult.computeIfAbsent(result.getItem(), x -> new ArrayList<>())
                    .add(new Plan(holder.id(), result.getItem(), needs, ItemStages.lineStage(ns), ns.equals("minecraft")));
        }
        for (WorldTransforms.Transform t : WorldTransforms.all()) {
            byResult.computeIfAbsent(t.result(), x -> new ArrayList<>()).add(new Plan(t.id(), t.result(), t.needs(), 1, false));
        }

        Set<Item> obtainable = java.util.Collections.newSetFromMap(new IdentityHashMap<>());
        Set<Knowledge> learnable = java.util.Collections.newSetFromMap(new IdentityHashMap<>());
        for (Item item : BuiltInRegistries.ITEM) {
            if (item == Items.AIR) continue;
            // природный предмет — с его стадии из конфига (руда под маскировкой — со стадии строки)
            if ((!byResult.containsKey(item) || natural.contains(item)) && ItemStages.configStage(BuiltInRegistries.ITEM.getKey(item)) <= stage) {
                obtainable.add(item);
            }
        }

        boolean changed = true;
        while (changed) {
            changed = false;
            for (Knowledge k : index.all()) {
                if (k.stage() > stage || learnable.contains(k)) continue;
                if (requiresMet(k, index, learnable) && canLearn(k, byResult, obtainable, stage)) {
                    learnable.add(k);
                    changed = true;
                }
            }
            for (var e : byResult.entrySet()) {
                if (obtainable.contains(e.getKey())) continue;
                for (Plan p : e.getValue()) {
                    if (craftable(p, index, learnable, obtainable, stage)) {
                        obtainable.add(e.getKey());
                        changed = true;
                        break;
                    }
                }
            }
        }

        List<Knowledge> checked = new ArrayList<>();
        List<DeadEnd> dead = new ArrayList<>();
        List<Orphan> orphans = new ArrayList<>();
        for (Knowledge k : index.all()) {
            if (k.stage() != stage || k.kind() == Knowledge.Kind.FEAT) continue; // подвиг ничего не держит
            checked.add(k);
            if (!learnable.contains(k)) dead.add(new DeadEnd(k, reason(k, byResult, obtainable)));
            for (Item i : k.items()) if (!obtainable.contains(i)) orphans.add(new Orphan(k, i));
        }
        return new Result(stage, checked, dead, orphans, obtainable);
    }

    /** Цепочка: всё из requires уже изучаемо (знания, которых нет в сборке, не ждём — как в игре). */
    private static boolean requiresMet(Knowledge k, KnowledgeIndex index, Set<Knowledge> learnable) {
        for (String id : k.requires()) {
            Knowledge r = index.get(id);
            if (r != null && !learnable.contains(r)) return false;
        }
        return true;
    }

    private static boolean usable(Item item, KnowledgeIndex index, Set<Knowledge> learnable, int stage) {
        List<Knowledge> ks = index.of(item);
        if (ks.isEmpty()) return ItemStages.stageOf(item) <= stage;
        for (Knowledge k : ks) if (learnable.contains(k)) return true;
        return false;
    }

    private static boolean craftable(Plan p, KnowledgeIndex index, Set<Knowledge> learnable, Set<Item> obtainable, int stage) {
        if (p.typeStage() > stage) return false;
        if (p.grid() && !usable(p.result(), index, learnable, stage)) return false;
        for (Item[] options : p.needs()) {
            boolean any = false;
            for (Item o : options) {
                if (obtainable.contains(o) && (!p.grid() || usable(o, index, learnable, stage))) {
                    any = true;
                    break;
                }
            }
            if (!any) return false;
        }
        return true;
    }

    private static boolean canLearn(Knowledge k, Map<Item, List<Plan>> byResult, Set<Item> obtainable, int stage) {
        for (LearnRule r : k.learn()) {
            switch (r.type()) {
                case INGREDIENTS -> {
                    for (Item i : k.items()) {
                        for (Plan p : byResult.getOrDefault(i, List.of())) {
                            if (!r.accepts(p.id()) || p.typeStage() > stage || selfOnly(k, p)) continue;
                            if (allObtainable(p, obtainable)) return true;
                        }
                    }
                }
                case PICKUP -> {
                    for (Item i : k.items()) if (r.accepts(BuiltInRegistries.ITEM.getKey(i)) && obtainable.contains(i)) return true;
                    for (Block b : k.blocks()) {
                        if (r.accepts(BuiltInRegistries.BLOCK.getKey(b)) && natural(b, byResult, obtainable)) return true;
                    }
                }
                case LOOK -> {
                    for (Block b : k.blocks()) {
                        if (r.accepts(BuiltInRegistries.BLOCK.getKey(b)) && natural(b, byResult, obtainable)) return true;
                    }
                    for (EntityType<?> t : k.entities()) {
                        if (!r.accepts(BuiltInRegistries.ENTITY_TYPE.getKey(t))) continue;
                        if (!SporeGuard.isSporeType(t) || stage >= VivaConfig.sporeOpenStage()) return true;
                    }
                }
                case LOOK_PLAYER -> { }
                case ELDER -> {
                    if (stage >= VivaConfig.villageMagicStage()) return true;
                }
            }
        }
        return false;
    }

    /** Блок стоит в мире сам: у него нет предмета или предмет не крафтится и уже есть на этой стадии. */
    private static boolean natural(Block b, Map<Item, List<Plan>> byResult, Set<Item> obtainable) {
        Item item = b.asItem();
        return item == Items.AIR || obtainable.contains(item);
    }

    /** Как в KnowledgeRecipes: рецепт, где ингредиент целиком из предметов этого же знания, способом не считается. */
    private static boolean selfOnly(Knowledge k, Plan p) {
        for (Item[] options : p.needs()) {
            boolean all = true;
            for (Item o : options) all &= k.items().contains(o);
            if (all) return true;
        }
        return false;
    }

    private static boolean allObtainable(Plan p, Set<Item> obtainable) {
        for (Item[] options : p.needs()) {
            boolean any = false;
            for (Item o : options) any |= obtainable.contains(o);
            if (!any) return false;
        }
        return true;
    }

    /** Лучший рецепт (меньше всего недостающих ингредиентов) и чего в нём нет. */
    private static String reason(Knowledge k, Map<Item, List<Plan>> byResult, Set<Item> obtainable) {
        String best = null;
        int bestMissing = Integer.MAX_VALUE;
        for (Item i : k.items()) {
            for (Plan p : byResult.getOrDefault(i, List.of())) {
                Set<String> missing = new LinkedHashSet<>();
                for (Item[] options : p.needs()) {
                    boolean any = false;
                    for (Item o : options) any |= obtainable.contains(o);
                    if (!any) missing.add(BuiltInRegistries.ITEM.getKey(options[0]) + (options.length > 1 ? " (+" + (options.length - 1) + ")" : ""));
                }
                if (missing.size() < bestMissing) {
                    bestMissing = missing.size();
                    best = p.id() + " → нет: " + String.join(", ", missing)
                            + (missing.isEmpty() ? " (ингредиенты есть, но нет способа ingredients или рецепт из своих же предметов)" : "");
                }
            }
        }
        return best != null ? best : "нет рецепта; природного предмета, блока или моба тоже нет";
    }

    /** Текстовый отчёт (на английском и русском не переводится: это служебный файл для Батыра и Claude). */
    public static String report(Result r) {
        StringBuilder sb = new StringBuilder();
        sb.append("Аудит знаний, стадия ").append(r.stage()).append(": знаний ").append(r.checked().size())
                .append(", тупиков ").append(r.deadEnds().size()).append(", предметов, которых на стадии не достать: ")
                .append(r.orphans().size()).append('\n');
        for (DeadEnd d : r.deadEnds()) sb.append("ТУПИК ").append(d.knowledge().id()).append(": ").append(d.reason()).append('\n');
        Map<String, List<String>> orphans = new TreeMap<>();
        for (Orphan o : r.orphans()) {
            orphans.computeIfAbsent(o.knowledge().id(), x -> new ArrayList<>()).add(BuiltInRegistries.ITEM.getKey(o.item()).toString());
        }
        orphans.forEach((k, items) -> sb.append("НЕ ДОСТАТЬ ").append(k).append(": ").append(String.join(", ", items)).append('\n'));
        return sb.toString();
    }
}
