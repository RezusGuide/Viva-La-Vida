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
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.player.BonemealEvent;
import net.neoforged.neoforge.event.level.BlockEvent;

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

    /** То же с учётом нового блока: погасить свой огонёк ({@code light}) заклинание может везде, иначе свет остался бы навсегда. */
    public static boolean denies(Level level, BlockPos pos, BlockState to) {
        return denies(level, pos) && !((to.isAir() || to.is(Blocks.WATER)) && level.getBlockState(pos).is(Blocks.LIGHT));
    }

    static void register(IEventBus bus) {
        bus.addListener(EventPriority.HIGHEST, Magic::onBreak);
        bus.addListener(EventPriority.HIGHEST, Magic::onGrow);
    }

    /**
     * Туннель спрашивает разрешения событием, потом зовёт {@code destroyBlock} с выпадением. Отказ — здесь, раньше всех: блок
     * целый, предмет не падает (дюп, 25.12), и репутация за «сломанное» не снимается.
     */
    static void onBreak(BlockEvent.BreakEvent e) {
        if (!casting || !(e.getLevel() instanceof Level level) || !denies(level, e.getPos())) return;
        e.setCanceled(true);
        e.getPlayer().displayClientMessage(Component.translatable("vivacore.magic.village"), true);
    }

    /** Рост: саженец у границы остался бы на месте, а дерево выросло бы снаружи — брёвна из ничего. */
    static void onGrow(BonemealEvent e) {
        if (casting && denies(e.getLevel(), e.getPos())) e.setCanceled(true);
    }

    /** Перезарядка (Батыр, 25.12): одна на все знаки. Второй знак раньше срока гаснет молча — так решил Батыр, без отсчёта. */
    public static boolean cooling(ServerPlayer p, @Nullable Long last) {
        long now = p.serverLevel().getGameTime();
        return last != null && now >= last && now - last < Math.round(VivaConfig.magicCooldownSeconds() * 20);
    }

    /** Стена: пять столбов в трёх шагах перед игроком. В деревне она не встаёт — сказать об этом. */
    public static void wall(ServerPlayer p) {
        Direction to = p.getDirection();
        BlockPos center = p.blockPosition().relative(to, 3);
        for (int i = -2; i <= 2; i++) {
            if (!denies(p.level(), center.relative(to.getClockWise(), i))) continue;
            p.displayClientMessage(Component.translatable("vivacore.magic.village"), true);
            return;
        }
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
