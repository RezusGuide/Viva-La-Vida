package dev.rezus.vivacore.village.npc;

import dev.rezus.vivacore.VivaCore;
import dev.rezus.vivacore.village.Marks;
import dev.rezus.vivacore.village.Reputation;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.item.ItemTossEvent;
import net.neoforged.neoforge.event.entity.player.PlayerContainerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/**
 * Кража из сундука или бочки деревни. Открыл — запомнили, что лежало в ящике и что у игрока; закрыл — взятым считается меньшее из
 * «убыло в ящике» и «прибыло у игрока (инвентарь, курсор) или выброшено им из окна». Поэтому не наказан тот, у кого из того же ящика
 * взял другой игрок или вытянула воронка, и тот, кто взял и вернул. Взял хоть что-то: в доме,
 * у старосты, в таверне или лавке — минус {@code theftHouse} (5) за сундук, в банке — минус {@code theftBank} (75), и
 * {@code theftFreezeDays} (10) дней репутация не растёт. Свой сундук (поставил сам и не подарил) и творческий режим — не кража.
 */
public final class Theft {
    private Theft() {}

    /** Что лежало в сундуке и что было у игрока, когда он открыл; что выбросил, пока окно открыто. */
    private record Open(BlockPos chest, Marks.Kind kind, Map<Item, Integer> had, Map<Item, Integer> carried, Map<Item, Integer> tossed) {}

    private static final Map<UUID, BlockPos> CLICKED = new HashMap<>();
    private static final Map<UUID, Open> OPEN = new HashMap<>();

    static void register(IEventBus bus) {
        bus.addListener((PlayerInteractEvent.RightClickBlock e) -> {
            if (e.getEntity() instanceof ServerPlayer p) CLICKED.put(p.getUUID(), e.getPos().immutable());
        });
        bus.addListener((PlayerContainerEvent.Open e) -> {
            if (e.getEntity() instanceof ServerPlayer p) opened(p, CLICKED.remove(p.getUUID()), e.getContainer());
        });
        bus.addListener((PlayerContainerEvent.Close e) -> {
            if (e.getEntity() instanceof ServerPlayer p) closed(p, e.getContainer());
        });
        bus.addListener((ItemTossEvent e) -> {
            if (e.getPlayer() instanceof ServerPlayer p) tossed(p, e.getEntity().getItem());
        });
    }

    /** Игрок открыл ящик у блока chest (тот, по которому щёлкнул). Не сундук деревни — ничего не помним. */
    static void opened(ServerPlayer p, @Nullable BlockPos chest, AbstractContainerMenu menu) {
        OPEN.remove(p.getUUID());
        if (menu instanceof net.minecraft.world.inventory.ChestMenu m && m.getContainer() instanceof dev.rezus.vivacore.village.Perks.Cell) return; // своя ячейка
        if (chest == null || p.isCreative() || p.isSpectator() || !Reputation.enabled()) return;
        BlockState s = p.serverLevel().getBlockState(chest);
        if (!(s.getBlock() instanceof ChestBlock) && !(s.getBlock() instanceof BarrelBlock)) return;
        if (dev.rezus.vivacore.village.Builds.site(p.server, chest)) return; // стройка: сундуки переносят, это не кража
        Marks.Kind kind = Marks.kindAt(p.server, chest);
        if (kind == null || !watched(kind) || Marks.own(p.server, chest, p.getUUID())) return;
        OPEN.put(p.getUUID(), new Open(chest, kind, count(menu), held(p, menu), new HashMap<>()));
    }

    /** Сломал непустой сундук деревни (её самой, не игрока): та же кража, что из окна. На участке стройки не действует. false — не то. */
    public static boolean broke(ServerPlayer p, BlockPos at, BlockState s) {
        if (!(s.getBlock() instanceof ChestBlock) && !(s.getBlock() instanceof BarrelBlock)) return false;
        Marks.Kind kind = Marks.kindAt(p.server, at);
        if (kind == null || !watched(kind) || !(p.serverLevel().getBlockEntity(at) instanceof net.minecraft.world.RandomizableContainer c)) return false;
        if (c.getLootTable() == null && c.isEmpty()) return false;
        punish(p, at, kind);
        return true;
    }

    /** Выбросил предмет, пока ящик открыт (из окна или клавишей): тоже «прибыло у игрока». */
    static void tossed(ServerPlayer p, ItemStack st) {
        Open o = OPEN.get(p.getUUID());
        if (o != null && !st.isEmpty()) o.tossed.merge(st.getItem(), st.getCount(), Integer::sum);
    }

    /** Закрыл: взял сам — кража. Вернёт, сколько предметов взял. */
    static int closed(ServerPlayer p, AbstractContainerMenu menu) {
        Open o = OPEN.remove(p.getUUID());
        if (o == null) return 0;
        Map<Item, Integer> now = count(menu), mine = held(p, menu);
        int took = 0;
        for (var e : o.had.entrySet()) {
            Item item = e.getKey();
            int gone = e.getValue() - now.getOrDefault(item, 0);
            int got = mine.getOrDefault(item, 0) + o.tossed.getOrDefault(item, 0) - o.carried.getOrDefault(item, 0);
            took += Math.max(0, Math.min(gone, got));
        }
        if (took > 0) punish(p, o.chest, o.kind);
        return took;
    }

    private static boolean watched(Marks.Kind kind) {
        return switch (kind) {
            case HOUSE, ELDER, TAVERN, SHOP, BANK, OTHER -> true; // OTHER — старое здание рядом с новым
            default -> false;
        };
    }

    private static void punish(ServerPlayer p, BlockPos chest, Marks.Kind kind) {
        boolean bank = kind == Marks.Kind.BANK;
        int minus = ResidentConfig.get(bank ? ResidentConfig.THEFT_BANK : ResidentConfig.THEFT_HOUSE);
        VivaCore.LOGGER.info("Viva Core: {} взял из сундука деревни ({}) {}", p.getGameProfile().getName(), kind.id(), chest.toShortString());
        Reputation.add(p, -minus, bank ? "кража из банка" : "кража из сундука");
        if (bank) {
            int days = ResidentConfig.get(ResidentConfig.THEFT_FREEZE);
            Reputation.freeze(p.server, p.getUUID(), days);
            p.sendSystemMessage(Component.translatable("vivacore.resident.theft.bank", minus, days));
        } else {
            p.sendSystemMessage(Component.translatable("vivacore.resident.theft.house", minus));
        }
        Population.feel(p.serverLevel(), chest, 24, bank ? Emotion.SCARED : Emotion.ANGRY, p);
        Speech.one(p.serverLevel(), chest, 24, "feel.theft");
    }

    /** Сколько чего в ящике (без инвентаря игрока). */
    private static Map<Item, Integer> count(AbstractContainerMenu menu) {
        Map<Item, Integer> m = new HashMap<>();
        for (Slot slot : menu.slots) {
            Container c = slot.container;
            if (c instanceof Inventory) continue;
            ItemStack st = slot.getItem();
            if (!st.isEmpty()) m.merge(st.getItem(), st.getCount(), Integer::sum);
        }
        return m;
    }

    /** Что у игрока: инвентарь, броня, вторая рука и предмет на курсоре окна. */
    private static Map<Item, Integer> held(ServerPlayer p, AbstractContainerMenu menu) {
        Map<Item, Integer> m = new HashMap<>();
        Inventory inv = p.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack st = inv.getItem(i);
            if (!st.isEmpty()) m.merge(st.getItem(), st.getCount(), Integer::sum);
        }
        ItemStack cursor = menu.getCarried();
        if (!cursor.isEmpty()) m.merge(cursor.getItem(), cursor.getCount(), Integer::sum);
        return m;
    }

    static void reset() {
        CLICKED.clear();
        OPEN.clear();
    }

    /** Для тестов: следим ли за ящиком, который игрок открыл. */
    static boolean watching(ServerPlayer p) {
        return OPEN.containsKey(p.getUUID());
    }
}
