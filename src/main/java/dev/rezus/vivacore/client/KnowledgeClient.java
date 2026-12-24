package dev.rezus.vivacore.client;

import com.alessandro.astages.api.event.sync.ClientSynchronizeServerStagesEvent;
import com.alessandro.astages.api.event.sync.ClientSynchronizeStagesEvent;
import com.mojang.datafixers.util.Either;
import dev.rezus.vivacore.knowledge.ClientKnowledge;
import dev.rezus.vivacore.knowledge.Knowledge;
import dev.rezus.vivacore.knowledge.KnowledgeAccess;
import dev.rezus.vivacore.knowledge.KnowledgeIndex;
import dev.rezus.vivacore.knowledge.RecipeStages;
import java.util.List;
import java.util.function.Consumer;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.RenderTooltipEvent;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

/**
 * Клиент: «???» вместо названия и описания неизвестного предмета. Иконка обычная (решено в заметке 07).
 * Название над хотбаром — KnowledgeGuiMixin, Jade и JEI — client/compat.
 */
public final class KnowledgeClient {
    private KnowledgeClient() {}

    /** JEI подключает сюда своё обновление; без JEI — ничего. */
    private static Runnable viewerRefresh = () -> {};
    /** Показать рецепты этих предметов; null — просмотрщика рецептов нет. */
    @Nullable
    private static Consumer<List<ItemStack>> recipes;

    public static void init(IEventBus bus) {
        bus.addListener(EventPriority.LOWEST, KnowledgeClient::onTooltip);
        bus.addListener(EventPriority.LOWEST, KnowledgeClient::onGatherTooltip);
        // AStages присылает стадии в сетевом потоке — обновление переносим в поток клиента
        bus.addListener((ClientSynchronizeStagesEvent e) -> refreshLater());
        bus.addListener((ClientSynchronizeServerStagesEvent e) -> refreshLater());
        // событие приходит до смены режима — обновить после неё
        bus.addListener((net.neoforged.neoforge.client.event.ClientPlayerChangeGameTypeEvent e) -> Minecraft.getInstance().tell(() -> viewerRefresh.run()));
        bus.addListener((ClientPlayerNetworkEvent.LoggingOut e) -> {
            ClientKnowledge.setIndex(KnowledgeIndex.EMPTY);
            if (!Minecraft.getInstance().hasSingleplayerServer()) RecipeStages.clear();
        });
    }

    public static void onIndex(KnowledgeIndex index, java.util.Map<net.minecraft.world.item.Item, Integer> recipeStages) {
        ClientKnowledge.setIndex(index);
        // задача 18: стадии по рецепту присылает сервер; в одиночной игре они уже общие со встроенным сервером
        if (!Minecraft.getInstance().hasSingleplayerServer()) RecipeStages.setFromServer(recipeStages);
        viewerRefresh.run();
    }

    public static void setViewerRefresh(Runnable r) {
        viewerRefresh = r;
    }

    public static void setRecipeViewer(@Nullable Consumer<List<ItemStack>> viewer) {
        recipes = viewer;
    }

    public static boolean canShowRecipes() {
        return recipes != null;
    }

    public static void showRecipes(List<ItemStack> stacks) {
        if (recipes != null && !stacks.isEmpty()) recipes.accept(stacks);
    }

    private static void refreshLater() {
        Minecraft.getInstance().execute(() -> viewerRefresh.run());
    }

    public static boolean hidden(ItemStack stack) {
        var p = Minecraft.getInstance().player;
        return p != null && !stack.isEmpty() && !KnowledgeAccess.allowed(p, stack);
    }

    /** Имя предмета выдаёт будущее — в JEI его нет ({@link dev.rezus.vivacore.knowledge.ViewerSecrets}). В творческом видно всё. */
    public static boolean secret(ItemStack stack) {
        var p = Minecraft.getInstance().player;
        return p != null && !p.isCreative() && !stack.isEmpty() && (dev.rezus.vivacore.compat.AetherGate.secret(stack.getItem())
                || dev.rezus.vivacore.knowledge.ViewerSecrets.secret(stack.getItem(), ClientKnowledge.serverStage(),
                dev.rezus.vivacore.VivaConfig.knowledgeOrionViewerStage()));
    }

    public static Component name(ItemStack stack, Component original) {
        return hidden(stack) ? Knowledge.HIDDEN : original;
    }

    private static void onTooltip(ItemTooltipEvent e) {
        if (e.getEntity() == null || !hidden(e.getItemStack())) return;
        e.getToolTip().clear();
        e.getToolTip().add(Knowledge.HIDDEN);
    }

    /** Моды добавляют в подсказку картинки и строки позже — оставляем только «???». */
    private static void onGatherTooltip(RenderTooltipEvent.GatherComponents e) {
        if (!hidden(e.getItemStack())) return;
        e.getTooltipElements().clear();
        e.getTooltipElements().add(Either.left(Knowledge.HIDDEN));
    }
}
