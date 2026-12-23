package dev.rezus.vivacore.client.compat;

import dev.rezus.vivacore.VivaConfig;
import dev.rezus.vivacore.VivaCore;
import dev.rezus.vivacore.client.KnowledgeClient;
import java.util.ArrayList;
import java.util.List;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.constants.VanillaTypes;
import mezz.jei.api.recipe.IFocus;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.runtime.IJeiRuntime;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

/**
 * JEI (в сборке он, не EMI). knowledge.recipeViewer = QUESTION_MARKS — предмет виден, подпись «???» (через общую
 * подсказку); HIDDEN — неизвестных предметов в списке нет, пока не изучены. При любом значении в выживании нет предметов, чьи имена выдают
 * будущее (KnowledgeClient.secret).
 */
@JeiPlugin
public final class JeiKnowledgePlugin implements IModPlugin {
    private static IJeiRuntime runtime;
    private static List<ItemStack> removed = new ArrayList<>();

    @Override
    public ResourceLocation getPluginUid() {
        return ResourceLocation.fromNamespaceAndPath(VivaCore.MOD_ID, "knowledge");
    }

    @Override
    public void onRuntimeAvailable(IJeiRuntime r) {
        runtime = r;
        removed = new ArrayList<>();
        KnowledgeClient.setViewerRefresh(JeiKnowledgePlugin::refresh);
        KnowledgeClient.setRecipeViewer(JeiKnowledgePlugin::showRecipes);
        refresh();
    }

    @Override
    public void onRuntimeUnavailable() {
        KnowledgeClient.setRecipeViewer(null);
        runtime = null;
        removed = new ArrayList<>();
    }

    /** Кнопка «Рецепты» планшета: как сделать эти предметы. «Назад» в JEI возвращает в планшет. */
    private static void showRecipes(List<ItemStack> stacks) {
        if (runtime == null) return;
        var focuses = runtime.getJeiHelpers().getFocusFactory();
        List<IFocus<?>> list = new ArrayList<>();
        for (ItemStack s : stacks) list.add(focuses.createFocus(RecipeIngredientRole.OUTPUT, VanillaTypes.ITEM_STACK, s));
        runtime.getRecipesGui().show(list);
    }

    private static void refresh() {
        if (runtime == null) return;
        boolean hide = VivaConfig.knowledgeRecipeViewer() == VivaConfig.RecipeViewer.HIDDEN;
        var manager = runtime.getIngredientManager();
        List<ItemStack> back = new ArrayList<>(), still = new ArrayList<>();
        for (ItemStack s : removed) (gone(s, hide) ? still : back).add(s);
        if (!back.isEmpty()) manager.addIngredientsAtRuntime(VanillaTypes.ITEM_STACK, back);
        List<ItemStack> toHide = new ArrayList<>();
        for (ItemStack s : manager.getAllItemStacks()) if (gone(s, hide)) toHide.add(s);
        if (!toHide.isEmpty()) manager.removeIngredientsAtRuntime(VanillaTypes.ITEM_STACK, toHide);
        still.addAll(toHide);
        removed = still;
    }

    private static boolean gone(ItemStack s, boolean hide) {
        return KnowledgeClient.secret(s) || hide && KnowledgeClient.hidden(s);
    }
}
