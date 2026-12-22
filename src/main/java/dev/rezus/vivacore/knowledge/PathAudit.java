package dev.rezus.vivacore.knowledge;

import dev.rezus.vivacore.VivaConfig;
import dev.rezus.vivacore.VivaCore;
import dev.rezus.vivacore.orders.Order;
import dev.rezus.vivacore.orders.Orders;
import dev.rezus.vivacore.project.Project;
import dev.rezus.vivacore.protection.SporeGuard;
import dev.rezus.vivacore.village.Building;
import dev.rezus.vivacore.village.Builds;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;

/**
 * Проверка путей на тупики (Н7): всё, что просят доска заказов, староста (подарки), срочные заказы строек, проект «Врата», знания
 * и рецепты наших предметов, на своей стадии можно добыть. Модель добычи — {@link KnowledgeAudit}. Просьба о предмете мода,
 * которого в сборке нет, тупиком не считается: такая строка игроку не выпадает (кроме рецептов — их игрок видит).
 * Команда {@code /viva admin knowledge paths}, тест — PathAuditGameTests (в среде разработки и на копии полной сборки).
 */
public final class PathAudit {
    private PathAudit() {}

    /** Кто просит, на какой стадии, что и почему нельзя. */
    public record Stuck(String source, int stage, String what, String reason) {
        @Override
        public String toString() {
            return source + ", стадия " + stage + ": " + what + " — " + reason;
        }
    }

    public record Result(int checked, List<Stuck> stuck) {
        public String report() {
            StringBuilder b = new StringBuilder("Пути без тупиков: проверено ").append(checked).append(", тупиков ").append(stuck.size()).append('\n');
            for (Stuck s : stuck) b.append("- ").append(s).append('\n');
            return b.toString();
        }
    }

    public static Result run(MinecraftServer server) {
        KnowledgeIndex index = KnowledgeManager.index(server);
        Set<Item> natural = KnowledgeManager.natural(server);
        Map<Integer, KnowledgeAudit.Result> byStage = new HashMap<>();
        for (int s = 1; s <= 5; s++) byStage.put(s, KnowledgeAudit.run(index, server.getRecipeManager(), server.registryAccess(), natural, s));
        Set<Item> made = new LinkedHashSet<>();
        for (RecipeHolder<?> h : server.getRecipeManager().getRecipes()) {
            try {
                made.add(h.value().getResultItem(server.registryAccess()).getItem());
            } catch (RuntimeException e) {
                // чужой рецепт без итога — не наш случай
            }
        }
        List<Stuck> stuck = new ArrayList<>();
        int checked = 0;

        for (Order o : Orders.pool().values()) {
            checked++;
            order("доска, " + o.id(), o, byStage, natural, made, stuck);
        }
        for (Building b : Builds.buildings()) {
            for (Order o : b.orders()) {
                checked++;
                order("срочный заказ, " + o.id(), o, byStage, natural, made, stuck);
            }
        }
        for (var phase : Project.phases().values()) {
            for (Project.Need n : phase) {
                checked++;
                item("проект, " + n.phase(), Project.STAGE, n.item(), n::wants, byStage, natural, made, stuck);
            }
        }
        for (int s = 1; s <= 5; s++) {
            KnowledgeAudit.Result r = byStage.get(s);
            checked += r.checked().size();
            for (KnowledgeAudit.DeadEnd d : r.deadEnds()) stuck.add(new Stuck("знание", s, d.knowledge().id(), d.reason()));
        }
        // рецепты наших предметов: на стадии, с которой предмет открыт, есть хоть один рецепт из добываемого
        Map<Item, List<RecipeHolder<?>>> own = new HashMap<>();
        for (RecipeHolder<?> h : server.getRecipeManager().getRecipes()) {
            if (h.id().getNamespace().equals(VivaCore.MOD_ID)) {
                own.computeIfAbsent(h.value().getResultItem(server.registryAccess()).getItem(), i -> new ArrayList<>()).add(h);
            }
        }
        for (var e : own.entrySet()) {
            checked++;
            int stage = Math.max(1, ItemStages.openFrom(server, e.getKey()));
            Set<Item> can = byStage.get(stage).obtainable();
            Set<String> missing = new LinkedHashSet<>();
            boolean ok = false;
            for (RecipeHolder<?> h : e.getValue()) {
                Set<String> lack = new LinkedHashSet<>();
                for (Ingredient i : h.value().getIngredients()) {
                    if (i.isEmpty()) continue;
                    boolean any = false;
                    for (ItemStack s : i.getItems()) any |= can.contains(s.getItem()) && sourced(s.getItem(), natural, made);
                    if (!any) lack.add(i.getItems().length == 0 ? "предмет или тег, которого нет" : id(i.getItems()[0].getItem()));
                }
                ok |= lack.isEmpty();
                missing.addAll(lack);
            }
            if (!ok) stuck.add(new Stuck("рецепт", stage, id(e.getKey()), "нет: " + String.join(", ", missing)));
        }
        return new Result(checked, stuck);
    }

    private static void order(String source, Order o, Map<Integer, KnowledgeAudit.Result> byStage, Set<Item> natural, Set<Item> made, List<Stuck> stuck) {
        switch (o.type()) {
            case BRING -> item(source, o.stage(), o.target(), o::wants, byStage, natural, made, stuck);
            case PLACE -> item(source, o.stage(), o.target(), s -> s.getItem() == BuiltInRegistries.BLOCK.get(ResourceLocation.parse(o.target())).asItem(),
                    byStage, natural, made, stuck);
            case KILL -> {
                boolean known = false, open = false;
                for (EntityType<?> t : BuiltInRegistries.ENTITY_TYPE) {
                    if (!o.hunts(t)) continue;
                    known = true;
                    boolean machine = BuiltInRegistries.ENTITY_TYPE.getKey(t).getNamespace().equals(VivaCore.MOD_ID);
                    open |= machine ? o.stage() >= VivaConfig.zonesFullStage() : !SporeGuard.isSporeType(t) || o.stage() >= VivaConfig.sporeOpenStage();
                }
                if (known && !open) stuck.add(new Stuck(source, o.stage(), o.target(), "эти враги появляются позже"));
            }
            case DELIVER -> { }
        }
    }

    private static void item(String source, int stage, String what, Predicate<ItemStack> wants, Map<Integer, KnowledgeAudit.Result> byStage,
                             Set<Item> natural, Set<Item> made, List<Stuck> stuck) {
        Set<Item> can = byStage.get(stage).obtainable();
        boolean known = false;
        for (Item i : BuiltInRegistries.ITEM) {
            if (i == Items.AIR || !wants.test(new ItemStack(i))) continue;
            known = true;
            if (can.contains(i) && sourced(i, natural, made)) return;
        }
        if (known) stuck.add(new Stuck(source, stage, what, "на этой стадии не добыть"));
    }

    /** Наш предмет без рецепта сам в мире не лежит: он должен быть хотя бы в одной таблице добычи. */
    private static boolean sourced(Item i, Set<Item> natural, Set<Item> made) {
        return !BuiltInRegistries.ITEM.getKey(i).getNamespace().equals(VivaCore.MOD_ID) || natural.contains(i) || made.contains(i);
    }

    private static String id(Item i) {
        return BuiltInRegistries.ITEM.getKey(i).toString();
    }
}
