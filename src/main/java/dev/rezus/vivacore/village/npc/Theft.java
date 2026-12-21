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
import net.neoforged.neoforge.event.entity.player.PlayerContainerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/**
 * Кража из сундука или бочки деревни. Открыл — запомнили, что лежало; закрыл — сколько стало меньше. Взял хоть что-то: в доме,
 * у старосты, в таверне или лавке — минус {@code theftHouse} (5) за сундук, в банке — минус {@code theftBank} (75), и
 * {@code theftFreezeDays} (10) дней репутация не растёт. Свой сундук (поставил сам и не подарил) и творческий режим — не кража.
 */
public final class Theft {
    private Theft() {}

    /** Что лежало в сундуке, когда игрок его открыл. */
    private record Open(BlockPos chest, Marks.Kind kind, Map<Item, Integer> had) {}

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
    }

    /** Игрок открыл ящик у блока chest (тот, по которому щёлкнул). Не сундук деревни — ничего не помним. */
    static void opened(ServerPlayer p, @Nullable BlockPos chest, AbstractContainerMenu menu) {
        OPEN.remove(p.getUUID());
        if (chest == null || p.isCreative() || p.isSpectator() || !Reputation.enabled()) return;
        BlockState s = p.serverLevel().getBlockState(chest);
        if (!(s.getBlock() instanceof ChestBlock) && !(s.getBlock() instanceof BarrelBlock)) return;
        Marks.Kind kind = Marks.kindAt(p.server, chest);
        if (kind == null || !watched(kind) || Marks.own(p.server, chest, p.getUUID())) return;
        OPEN.put(p.getUUID(), new Open(chest, kind, count(menu)));
    }

    /** Закрыл: стало меньше — кража. Вернёт, сколько предметов взял. */
    static int closed(ServerPlayer p, AbstractContainerMenu menu) {
        Open o = OPEN.remove(p.getUUID());
        if (o == null) return 0;
        Map<Item, Integer> now = count(menu);
        int took = 0;
        for (var e : o.had.entrySet()) took += Math.max(0, e.getValue() - now.getOrDefault(e.getKey(), 0));
        if (took > 0) punish(p, o.chest, o.kind);
        return took;
    }

    private static boolean watched(Marks.Kind kind) {
        return switch (kind) {
            case HOUSE, ELDER, TAVERN, SHOP, BANK -> true;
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

    static void reset() {
        CLICKED.clear();
        OPEN.clear();
    }

    /** Для тестов: следим ли за ящиком, который игрок открыл. */
    static boolean watching(ServerPlayer p) {
        return OPEN.containsKey(p.getUUID());
    }
}
