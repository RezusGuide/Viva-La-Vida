package dev.rezus.vivacore.knowledge;

import dev.rezus.vivacore.VivaCore;
import dev.rezus.vivacore.compat.AStagesBridge;
import dev.rezus.vivacore.knowledge.net.KnowledgeNetwork;
import java.util.UUID;
import net.minecraft.server.MinecraftServer;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import net.neoforged.neoforge.event.OnDatapackSyncEvent;
import net.neoforged.neoforge.event.TagsUpdatedEvent;

/** Знания на сервере: загрузка, индекс, рассылка клиентам. Знание у игрока — личная стадия AStages. */
public final class KnowledgeManager {
    private KnowledgeManager() {}

    private static KnowledgeLoader loader = new KnowledgeLoader();
    private static volatile boolean dirty = true;
    private static KnowledgeIndex index = KnowledgeIndex.EMPTY;
    private static KnowledgeRecipes recipes = KnowledgeRecipes.EMPTY;

    static void markDirty() {
        dirty = true;
        natural = null;
    }

    /** Предметы из таблиц добычи — один раз на загрузку данных (задача 18). */
    private static volatile java.util.Set<net.minecraft.world.item.Item> natural;

    public static java.util.Set<net.minecraft.world.item.Item> natural(MinecraftServer server) {
        var n = natural;
        if (n == null) natural = n = LootItems.collect(server);
        return n;
    }

    public static void onAddReloadListener(AddReloadListenerEvent event) {
        loader = new KnowledgeLoader();
        event.addListener(loader);
    }

    public static void onTagsUpdated(TagsUpdatedEvent event) {
        if (event.getUpdateCause() == TagsUpdatedEvent.UpdateCause.SERVER_DATA_LOAD) markDirty();
    }

    public static void onDatapackSync(OnDatapackSyncEvent event) {
        if (event.getPlayer() == null) markDirty(); // /reload: рецепты и теги уже новые
        MinecraftServer server = event.getPlayerList().getServer();
        KnowledgeIndex i = index(server);
        event.getRelevantPlayers().forEach(p -> KnowledgeNetwork.sendIndex(p, i));
    }

    /** Индекс знаний; после загрузки данных собирается при первом обращении. Только поток сервера. */
    public static KnowledgeIndex index(MinecraftServer server) {
        if (dirty) {
            dirty = false;
            install(loader.resolve(), server);
            VivaCore.LOGGER.info("Viva Core: загружено знаний — {}", index.all().size());
        }
        return index;
    }

    static KnowledgeRecipes recipes(MinecraftServer server) {
        index(server);
        return recipes;
    }

    /** Подменить знания (загрузка и тесты). */
    static void install(KnowledgeIndex newIndex, MinecraftServer server) {
        index = newIndex;
        recipes = KnowledgeRecipes.build(newIndex, server.getRecipeManager(), server.registryAccess());
        RecipeStages.rebuild(newIndex, server.getRecipeManager(), server.registryAccess(), natural(server));
    }

    static void resetForTests() {
        dirty = true; // таблицы добычи тесты не меняют — их не пересчитываем
    }

    /** Знает ли игрок (в том числе офлайн). */
    public static boolean knows(UUID player, Knowledge k) {
        return AStagesBridge.hasPlayerStage(player, k.stageKey());
    }
}
