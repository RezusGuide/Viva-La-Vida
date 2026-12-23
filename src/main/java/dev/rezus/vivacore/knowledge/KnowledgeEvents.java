package dev.rezus.vivacore.knowledge;

import dev.rezus.vivacore.compat.AStagesBridge;
import dev.rezus.vivacore.VivaConfig;
import dev.rezus.vivacore.compat.CuriosCompat;
import dev.rezus.vivacore.stage.ServerStage;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.FurnaceResultSlot;
import net.minecraft.world.inventory.ResultContainer;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.util.TriState;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.player.ItemEntityPickupEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.entity.player.UseItemOnBlockEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * Запреты без знания и события изучения. Запреты работают на обеих сторонах: сервер решает, клиент не показывает
 * ложного действия. Можно всегда: подобрать, носить в инвентаре, класть в сундук, ломать такие блоки. Нельзя:
 * использовать, ставить, надевать, бить, есть, крафтить. Крафт и броня — в миксинах KnowledgeMenuMixin,
 * KnowledgeSlotMixin, KnowledgeArmorSlotMixin: событий для них в NeoForge нет. Тест 12.
 */
public final class KnowledgeEvents {
    private KnowledgeEvents() {}

    public static void register(IEventBus bus) {
        bus.addListener(KnowledgeManager::onAddReloadListener);
        bus.addListener(KnowledgeManager::onTagsUpdated);
        bus.addListener(KnowledgeManager::onDatapackSync);
        bus.addListener(KnowledgeEvents::onServerStarted);
        bus.addListener(KnowledgeEvents::onServerStopped);
        bus.addListener(EventPriority.LOWEST, KnowledgeEvents::onLogin);
        bus.addListener(EventPriority.LOWEST, KnowledgeEvents::onLogout);
        bus.addListener(KnowledgeEvents::onPlayerTick);
        bus.addListener((ServerTickEvent.Post e) -> Learning.tickServer(e.getServer()));

        bus.addListener(KnowledgeEvents::onUseItem);
        bus.addListener(KnowledgeEvents::onUseOnBlock);
        bus.addListener(KnowledgeEvents::onUseItemOnBlock);
        bus.addListener(KnowledgeEvents::onInteractEntity);
        bus.addListener(KnowledgeEvents::onInteractEntityAt);
        bus.addListener(KnowledgeEvents::onStartUsing);
        bus.addListener(KnowledgeEvents::onAttack);
        bus.addListener(KnowledgeEvents::onPlace);
        bus.addListener(EventPriority.LOW, KnowledgeEvents::onBreakSpeed);
        bus.addListener(EventPriority.LOW, KnowledgeEvents::onHarvestCheck);

        bus.addListener(KnowledgeEvents::onTravel);
        bus.addListener(KnowledgeEvents::onPickup);
        bus.addListener(EventPriority.LOWEST, KnowledgeEvents::onMined);
        Feats.register(bus);
        CuriosCompat.init();
    }

    /** Строка над хотбаром. Только сервер: клиент шлёт свой пакет в любом случае, иначе было бы два сообщения. */
    public static void deny(Player p) {
        if (p instanceof ServerPlayer sp) sp.displayClientMessage(Component.translatable("vivacore.knowledge.denied"), true);
    }

    // --- запреты ---

    private static void onUseItem(PlayerInteractEvent.RightClickItem e) {
        if (KnowledgeAccess.allowed(e.getEntity(), e.getItemStack())) return;
        e.setCanceled(true);
        e.setCancellationResult(InteractionResult.FAIL);
        deny(e.getEntity());
    }

    /**
     * Сундук с неизвестным предметом в руке открыть можно: запрещаем только сам предмет. Если блок на клик не
     * ответил, клиент сразу пробует «использовать предмет» — там и будет сообщение.
     */
    private static void onUseOnBlock(PlayerInteractEvent.RightClickBlock e) {
        Player p = e.getEntity();
        if (!KnowledgeAccess.allowed(p, e.getItemStack())) e.setUseItem(TriState.FALSE);
        if (!KnowledgeAccess.allowed(p, e.getLevel().getBlockState(e.getPos()).getBlock())) {
            e.setUseBlock(TriState.FALSE);
            // блок из руки рядом с неизвестным поставить можно — тогда и ругаться не на что
            boolean placing = p.getMainHandItem().getItem() instanceof BlockItem || p.getOffhandItem().getItem() instanceof BlockItem;
            if (!placing) deny(p);
        }
    }

    /** Блок, который сам принимает предмет из руки (депо Create, котёл, компостница): неизвестный предмет не отдаём. */
    private static void onUseItemOnBlock(UseItemOnBlockEvent e) {
        if (e.getUsePhase() != UseItemOnBlockEvent.UsePhase.BLOCK || e.getPlayer() == null) return;
        if (!KnowledgeAccess.allowed(e.getPlayer(), e.getItemStack())) {
            e.cancelWithResult(ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION);
        }
    }

    /**
     * С жителем и со своим котом говорят, что бы ни было в руке: новичок появляется с закрытой книгой в первой ячейке,
     * и староста ему не отвечал (чистый мир на полной сборке, 23.12).
     */
    private static boolean talks(net.minecraft.world.entity.Entity target) {
        return target instanceof dev.rezus.vivacore.village.npc.Resident || dev.rezus.vivacore.village.Elder.isElder(target)
                || net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(target.getType()).getNamespace().equals("borya_local");
    }

    private static void onInteractEntity(PlayerInteractEvent.EntityInteract e) {
        if (talks(e.getTarget()) || KnowledgeAccess.allowed(e.getEntity(), e.getItemStack())) return;
        e.setCanceled(true);
        e.setCancellationResult(InteractionResult.FAIL);
        deny(e.getEntity());
    }

    private static void onInteractEntityAt(PlayerInteractEvent.EntityInteractSpecific e) {
        if (talks(e.getTarget()) || KnowledgeAccess.allowed(e.getEntity(), e.getItemStack())) return;
        e.setCanceled(true);
        e.setCancellationResult(InteractionResult.FAIL);
        deny(e.getEntity());
    }

    /** Еда, лук, щит — в обход ПКМ (моды, вторая рука). */
    private static void onStartUsing(LivingEntityUseItemEvent.Start e) {
        if (e.getEntity() instanceof Player p && !KnowledgeAccess.allowed(p, e.getItem())) {
            e.setCanceled(true);
            deny(p);
        }
    }

    private static void onAttack(AttackEntityEvent e) {
        if (KnowledgeAccess.allowed(e.getEntity(), e.getEntity().getMainHandItem())) return;
        e.setCanceled(true);
        deny(e.getEntity());
    }

    /** Блок ставит не предмет-блок, а известный инструмент (строительные жезлы модов). Машины сюда не попадают. */
    private static void onPlace(BlockEvent.EntityPlaceEvent e) {
        if (e.getEntity() instanceof Player p && !KnowledgeAccess.allowed(p, e.getPlacedBlock().getBlock())) {
            e.setCanceled(true);
            deny(p);
        }
    }

    /** Неизвестной киркой копаешь как голой рукой — ломать можно, выгоды от инструмента нет. */
    private static void onBreakSpeed(PlayerEvent.BreakSpeed e) {
        if (e.getNewSpeed() > 1f && !KnowledgeAccess.allowed(e.getEntity(), e.getEntity().getMainHandItem())) e.setNewSpeed(1f);
    }

    private static void onHarvestCheck(PlayerEvent.HarvestCheck e) {
        if (e.canHarvest() && e.getTargetBlock().requiresCorrectToolForDrops()
                && !KnowledgeAccess.allowed(e.getEntity(), e.getEntity().getMainHandItem())) {
            e.setCanHarvest(false);
        }
    }

    /** Слот готового продукта (верстак, 2×2, кузнечный стол, камнерез, наковальня, печи, котелки модов): неизвестное не забрать. */
    public static boolean blocksResult(Slot slot, Player p) {
        return isResultSlot(slot) && slot.hasItem() && !KnowledgeAccess.allowed(p, slot.getItem());
    }

    /**
     * То же плюс ингредиенты (задача 18, п. 3): у сетки на ResultContainer результат не отдаётся, если во входных слотах меню
     * лежит предмет, которым игрок пользоваться не может. Иначе железо на стадии 1 уходит в рецепты предметов без знания.
     * Печи сюда не входят: их вход к моменту выхода уже сгорел, а топливо не ингредиент.
     */
    public static boolean blocksResult(AbstractContainerMenu menu, Slot slot, Player p) {
        if (blocksResult(slot, p)) return true;
        if (!VivaConfig.knowledgeIngredientCheck() || !(slot.container instanceof ResultContainer) || !slot.hasItem()
                || KnowledgeAccess.exempt(p)) {
            return false;
        }
        return unknownIngredient(menu, slot, p) != null;
    }

    /** Первый входной предмет сетки, которым игрок пользоваться не может, или null. */
    @javax.annotation.Nullable
    public static ItemStack unknownIngredient(AbstractContainerMenu menu, Slot result, Player p) {
        for (Slot s : menu.slots) {
            if (s == result || s.container == result.container || s.container instanceof net.minecraft.world.entity.player.Inventory) continue;
            if (s.hasItem() && !KnowledgeAccess.allowed(p, s.getItem())) return s.getItem();
        }
        return null;
    }

    private static boolean isResultSlot(Slot slot) {
        if (slot.container instanceof ResultContainer || slot instanceof FurnaceResultSlot) return true;
        // свои слоты модов (knowledge.resultSlots); ванильный Slot — почти всегда, на нём не задерживаемся
        return slot.getClass() != Slot.class && VivaConfig.knowledgeResultSlots().contains(slot.getClass().getName());
    }

    private static final EquipmentSlot[] ARMOR = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};

    /** Броня, попавшая на игрока мимо слота (раздатчик, мод): возвращаем в инвентарь, а не выбрасываем. */
    static void returnUnknownArmor(ServerPlayer p) {
        for (EquipmentSlot slot : ARMOR) {
            ItemStack s = p.getItemBySlot(slot);
            if (s.isEmpty() || KnowledgeAccess.allowed(p, s)) continue;
            p.setItemSlot(slot, ItemStack.EMPTY);
            p.getInventory().placeItemBackInInventory(s);
            deny(p);
        }
    }

    /** Измерение раньше своей стадии (knowledge.dimensionStages): игрок через портал не проходит. Задача 18. */
    private static void onTravel(net.neoforged.neoforge.event.entity.EntityTravelToDimensionEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || p.isCreative() || p.isSpectator()) return;
        int need = dimensionStage(e.getDimension().location());
        if (need <= ServerStage.get(p.server)) return;
        e.setCanceled(true);
        p.displayClientMessage(Component.translatable("vivacore.knowledge.dimension_closed", dev.rezus.vivacore.stage.Stages.title(need)), true);
    }

    /** Стадия измерения из конфига; нет строки — 1. */
    public static int dimensionStage(net.minecraft.resources.ResourceLocation dim) {
        for (String line : VivaConfig.knowledgeDimensionStages()) {
            int eq = line.lastIndexOf('=');
            if (eq > 0 && line.substring(0, eq).trim().equals(dim.toString())) {
                int s = dev.rezus.vivacore.stage.Stages.parse(line.substring(eq + 1).trim());
                return s == 0 ? 1 : s;
            }
        }
        return 1;
    }

    // --- изучение и служебное ---

    private static void onPickup(ItemEntityPickupEvent.Post e) {
        if (e.getPlayer() instanceof ServerPlayer p) Learning.onItemSeen(p, e.getOriginalStack().getItem());
    }

    private static void onMined(BlockEvent.BreakEvent e) {
        if (e.getPlayer() instanceof ServerPlayer p) Learning.onBlockMined(p, e.getState().getBlock());
    }

    private static void onPlayerTick(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        Learning.tick(p);
        if (p.tickCount % 10 == 0) returnUnknownArmor(p);
    }

    private static void onServerStarted(ServerStartedEvent e) {
        Learning.reset();
        ServerStage.onServerStarted(e.getServer());
        dev.rezus.vivacore.compat.BoryaLoot.install(); // задача 22: добыча кота по стадии
        KnowledgeManager.index(e.getServer());
        // порог мог быть пройден до обновления мода (или знания выданы, пока сервер был старым)
        StageTrial.advanceIfReady(e.getServer());
        OreMasks.apply();
    }

    private static void onServerStopped(ServerStoppedEvent e) {
        Learning.reset();
        RecipeStages.clear();
        AStagesBridge.forgetAll();
    }

    private static void onLogin(PlayerEvent.PlayerLoggedInEvent e) {
        if (e.getEntity() instanceof ServerPlayer p) Learning.recheck(p);
    }

    private static void onLogout(PlayerEvent.PlayerLoggedOutEvent e) {
        Learning.forget(e.getEntity().getUUID());
        if (e.getEntity() instanceof ServerPlayer p) AStagesBridge.forget(p);
    }
}
