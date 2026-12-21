package dev.rezus.vivacore.village;

import dev.rezus.vivacore.VivaConfig;
import dev.rezus.vivacore.knowledge.Knowledge;
import dev.rezus.vivacore.knowledge.KnowledgeAccess;
import dev.rezus.vivacore.knowledge.KnowledgeManager;
import dev.rezus.vivacore.knowledge.Learning;
import dev.rezus.vivacore.orders.Orders;
import dev.rezus.vivacore.protection.SiteProtection;
import dev.rezus.vivacore.stage.ServerStage;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * Магия (задача 24, п. 4): мод Drawn Magic (id {@code glyphcast}) и знание «Дружба — это магия». Колдуют там клавишей,
 * без предмета, поэтому закрыт вход: сервер — {@code SpellCaster.handleCast} (GlyphCastMixin), клиент —
 * {@code DrawingController.enter} (GlyphDrawMixin). Предметы закрывает само знание, как у любого мода. Знание выдаёт только
 * староста: способ изучения {@code elder} не берут ни страницы, ни кристаллы.
 */
public final class Magic {
    private Magic() {}

    public static final String KNOWLEDGE = "druzhba_eto_magiya";
    public static final ResourceLocation TOME = ResourceLocation.fromNamespaceAndPath("glyphcast", "spell_tome");

    /** Сейчас мод колдует: блоки в защищённых местах менять нельзя (LevelSetBlockMixin). Сбрасывается каждый тик. */
    private static boolean casting;

    public static boolean active() {
        return casting;
    }

    public static void casting(boolean now) {
        casting = now;
    }

    public static boolean denies(Level level, BlockPos pos) {
        return SiteProtection.isProtected(level, pos);
    }

    /** Может ли игрок колдовать. Нет мода — нет и знания, закрывать нечего. Одинаково на сервере и клиенте. */
    public static boolean allowed(Player p) {
        if (KnowledgeAccess.exempt(p)) return true;
        Knowledge k = KnowledgeAccess.index(p).get(KNOWLEDGE);
        // упал до «Изгоя» — знаки молчат, пока репутация не поднимется (reputation.magicRestore)
        return k == null || KnowledgeAccess.knows(p, k) && Reputation.magicAllowed(p);
    }

    /** Отказ над хотбаром в тоне лора. */
    public static void refuse(Player p) {
        p.displayClientMessage(Component.translatable("vivacore.magic.silent"), true);
    }

    // ---------------------------------------------------------------- староста

    enum Answer { KNOWN, EARLY, ORDERS, READY }

    /** Что скажет староста о магии; null — мода с магией нет, говорить не о чем. */
    @Nullable
    static Answer answer(ServerPlayer p) {
        Knowledge k = KnowledgeManager.index(p.server).get(KNOWLEDGE);
        if (k == null) return null;
        if (KnowledgeManager.knows(p.getUUID(), k)) return Answer.KNOWN;
        if (ServerStage.get(p.server) < Math.max(k.stage(), VivaConfig.villageMagicStage())) return Answer.EARLY;
        return Orders.total(p) < VivaConfig.villageMagicOrders() ? Answer.ORDERS : Answer.READY;
    }

    /** Сколько заказов ещё сдать. */
    static int left(ServerPlayer p) {
        return Math.max(0, VivaConfig.villageMagicOrders() - Orders.total(p));
    }

    /** Выдать знание и книгу знаков. Условия уже проверены. */
    static boolean grant(ServerPlayer p) {
        Knowledge k = KnowledgeManager.index(p.server).get(KNOWLEDGE);
        if (k == null || Learning.learn(p, k) != Learning.Result.LEARNED) return false;
        if (VivaConfig.villageMagicTome() && BuiltInRegistries.ITEM.containsKey(TOME)) {
            ItemStack tome = new ItemStack(BuiltInRegistries.ITEM.get(TOME));
            if (!p.getInventory().add(tome)) p.drop(tome, false);
        }
        return true;
    }
}
