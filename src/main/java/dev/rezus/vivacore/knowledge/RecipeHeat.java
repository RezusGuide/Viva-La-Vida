package dev.rezus.vivacore.knowledge;

import java.lang.reflect.Method;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Recipe;

/**
 * Нагрев в рецептах чаши Create (смешивание, уплотнение): «heated» и «superheated» нужны горелка ифрита, а она —
 * стадия 4 (латунь и горелка). Стадия по рецепту и аудит видят только ингредиенты, поэтому горелка добавляется
 * неявным ингредиентом. Найдено в задаче 18: шоколад и чай строителя оказались на стадии 3, хотя сделать их без
 * горелки нельзя. Create — через рефлексию (метод getRequiredHeat у BasinRecipe), без ссылок на его классы.
 * Тест: KnowledgeEngineGameTests#heatedRecipe.
 */
public final class RecipeHeat {
    private RecipeHeat() {}

    private static final ResourceLocation BURNER = ResourceLocation.fromNamespaceAndPath("create", "blaze_burner");
    private static final Method NONE = noneMethod();
    private static final Map<Class<?>, Method> METHODS = new ConcurrentHashMap<>();

    /** Горелка ифрита, если рецепту нужен нагрев; иначе null (и если Create нет). */
    public static Item heater(Recipe<?> recipe) {
        Method m = METHODS.computeIfAbsent(recipe.getClass(), RecipeHeat::find);
        if (m == NONE) return null;
        try {
            Object heat = m.invoke(recipe);
            if (!(heat instanceof Enum<?> e) || e.name().equals("NONE")) return null;
        } catch (ReflectiveOperationException | RuntimeException e) {
            return null;
        }
        Item burner = BuiltInRegistries.ITEM.get(BURNER);
        return burner == Items.AIR ? null : burner;
    }

    private static Method find(Class<?> c) {
        try {
            Method m = c.getMethod("getRequiredHeat");
            return m.getParameterCount() == 0 ? m : NONE;
        } catch (NoSuchMethodException e) {
            return NONE;
        }
    }

    private static Method noneMethod() {
        try {
            return Object.class.getMethod("hashCode");
        } catch (NoSuchMethodException e) {
            throw new IllegalStateException(e);
        }
    }
}
