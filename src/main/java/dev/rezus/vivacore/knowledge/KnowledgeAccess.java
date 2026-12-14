package dev.rezus.vivacore.knowledge;

import dev.rezus.vivacore.VivaConfig;
import dev.rezus.vivacore.stage.ServerStage;
import java.util.List;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.common.util.FakePlayer;

/**
 * Можно ли игроку пользоваться предметом/блоком. Одна и та же проверка на сервере и на клиенте (клиент — чтобы не было
 * ложного размаха и призрачных блоков). Правило: есть знание → решает знание; знания нет → решает стадия сервера.
 * Предмет в нескольких знаниях открывает любое из них. Тест 12.
 */
public final class KnowledgeAccess {
    private KnowledgeAccess() {}

    /** Кого знания не касаются: машины (FakePlayer — деплойер Create), творческий режим, наблюдатель. */
    public static boolean exempt(Player player) {
        return !VivaConfig.knowledgeEnabled() || player instanceof FakePlayer || player.isSpectator()
                || (player.isCreative() && VivaConfig.knowledgeCreativeBypass());
    }

    public static KnowledgeIndex index(Player player) {
        return player instanceof ServerPlayer sp ? KnowledgeManager.index(sp.server) : ClientKnowledge.index();
    }

    public static boolean knows(Player player, Knowledge k) {
        return player instanceof ServerPlayer ? KnowledgeManager.knows(player.getUUID(), k) : ClientKnowledge.knows(k);
    }

    public static int serverStage(Player player) {
        return player instanceof ServerPlayer sp ? ServerStage.get(sp.server) : ClientKnowledge.serverStage();
    }

    public static boolean allowed(Player player, ItemStack stack) {
        if (stack.isEmpty() || exempt(player)) return true;
        List<Knowledge> list = index(player).of(stack.getItem());
        return list.isEmpty() ? stageOpen(player, BuiltInRegistries.ITEM.getKey(stack.getItem())) : knowsAny(player, list);
    }

    public static boolean allowed(Player player, Block block) {
        if (exempt(player)) return true;
        List<Knowledge> list = index(player).of(block);
        return list.isEmpty() ? stageOpen(player, BuiltInRegistries.BLOCK.getKey(block)) : knowsAny(player, list);
    }

    /** Сущности закрывает только знание; что мод сущности принадлежит будущей стадии — не наше дело (мобов закроет AStages). */
    public static boolean allowed(Player player, EntityType<?> type) {
        if (exempt(player)) return true;
        List<Knowledge> list = index(player).of(type);
        return list.isEmpty() || knowsAny(player, list);
    }

    private static boolean knowsAny(Player player, List<Knowledge> list) {
        for (Knowledge k : list) if (knows(player, k)) return true;
        return false;
    }

    private static boolean stageOpen(Player player, ResourceLocation id) {
        int stage = ItemStages.stageOf(id);
        return stage <= ServerStage.MIN || stage <= serverStage(player);
    }
}
