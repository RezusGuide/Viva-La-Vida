package dev.rezus.vivacore.shop;

import dev.rezus.vivacore.VivaConfig;
import dev.rezus.vivacore.VivaRegistries;
import dev.rezus.vivacore.orion.block.FacingShapedBlock;
import dev.rezus.vivacore.village.Reputation;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;

/**
 * Лавка одним блоком (проверка Батыра 21.12, п. 4): окно, как у доски заказов — товары стадии, цена в шпорах (с поправкой
 * на репутацию в деревне), «купить», остаток дневного лимита, «нет денег» и «закрыто стадией». Платят монетами из сумки
 * (со сдачей) или картой Numismatics (счёт карты, если монет не хватило). Товары и лимит — тот же конфиг shop.entries,
 * учёт сделок — {@link ShopData}. Ставит оператор: /viva admin shop place. Номера в «09 Тесты» нет — {@code ShopGameTests}.
 */
public final class Stall {
    private Stall() {}

    public static final DeferredBlock<StallBlock> BLOCK = VivaRegistries.BLOCKS.register("shop_stall",
            () -> new StallBlock(BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(-1f, 3600000f).noLootTable()
                    .sound(SoundType.WOOD).pushReaction(PushReaction.BLOCK)));
    public static final DeferredItem<BlockItem> ITEM = VivaRegistries.ITEMS.registerSimpleBlockItem(BLOCK);
    private static final double REACH = 8;

    public static void init() {}

    /** Ряд в окне: что, сколько, цена, сколько ещё можно сегодня (−1 — без лимита) и почему нельзя. */
    public enum Status { OK, NO_MONEY, STAGE, LIMIT, REPUTATION, NO_ITEMS }

    public record Row(int index, boolean sell, ResourceLocation item, int count, int price, int left, Status status) {}

    /** Кто у какой лавки стоит: кнопку принимаем только рядом. */
    private static final Map<UUID, Vec3> AT = new HashMap<>();

    public static class StallBlock extends FacingShapedBlock {
        public StallBlock(Properties p) {
            super(p, Shapes.block(), false);
        }

        @Override
        protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
            if (player instanceof ServerPlayer p) open(p, pos.getCenter());
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
    }

    // ---------------------------------------------------------------- окно

    public static void open(ServerPlayer p, Vec3 at) {
        AT.put(p.getUUID(), at);
        PacketDistributor.sendToPlayer(p, state(p));
    }

    static StallNetwork.State state(ServerPlayer p) {
        List<StallNetwork.Row> out = new ArrayList<>();
        boolean closed = Reputation.enabled() && Reputation.shopClosed(p);
        if (!closed) {
            for (Row r : rows(p)) {
                out.add(new StallNetwork.Row(r.index(), r.sell(), r.item().toString(), r.count(), r.price(), r.left(), r.status().ordinal()));
            }
        }
        return new StallNetwork.State(out, wallet(p), card(p), closed);
    }

    /** Строки, которые игрок видит: «Чужаку» — только разрешённое сырьё. */
    static List<Row> rows(ServerPlayer p) {
        List<Row> out = new ArrayList<>();
        List<ShopEntry> list = Shop.entries();
        int money = wallet(p) + Math.max(0, card(p));
        for (int i = 0; i < list.size(); i++) {
            ShopEntry e = list.get(i);
            if (e == null || !BuiltInRegistries.ITEM.containsKey(e.item())) continue;
            if (Reputation.enabled() && !Reputation.shopAllows(p, e.item(), e.sell())) continue;
            Item item = BuiltInRegistries.ITEM.get(e.item());
            int price = price(p, e);
            int left = e.dailyLimit() == 0 ? -1 : Math.max(0, e.dailyLimit() - ShopData.get(p.server).used(p.getUUID(), i, Shop.day(p.server)));
            Status s;
            if (!Shop.open(p.server, item)) s = Status.STAGE;
            else if (left == 0) s = Status.LIMIT;
            else if (e.sell() && money < price) s = Status.NO_MONEY;
            else if (!e.sell() && p.getInventory().countItem(item) < e.count()) s = Status.NO_ITEMS;
            else s = Status.OK;
            out.add(new Row(i, e.sell(), e.item(), e.count(), price, left, s));
        }
        return out;
    }

    /** Цена с поправкой на репутацию: лавка продаёт дороже или дешевле; покупает у игрока по своей цене. */
    static int price(ServerPlayer p, ShopEntry e) {
        if (!e.sell() || !Reputation.enabled()) return e.spurs();
        return Math.max(1, (int) Math.round(e.spurs() * Reputation.price(p)));
    }

    /** Кнопка в окне. */
    static void press(ServerPlayer p, int index) {
        Vec3 at = AT.get(p.getUUID());
        if (at == null || p.position().distanceTo(at) > REACH) return;
        deal(p, index);
        PacketDistributor.sendToPlayer(p, state(p));
    }

    /** Одна сделка по строке index. true — состоялась. */
    static boolean deal(ServerPlayer p, int index) {
        if (Reputation.enabled() && Reputation.shopClosed(p)) return false;
        Row r = rows(p).stream().filter(x -> x.index() == index).findFirst().orElse(null);
        if (r == null || r.status() != Status.OK) return false;
        Item item = BuiltInRegistries.ITEM.get(r.item());
        if (r.sell()) {
            if (!pay(p, r.price())) return false;
            ItemStack s = new ItemStack(item, r.count());
            if (!p.getInventory().add(s)) p.drop(s, false);
        } else {
            take(p.getInventory(), item, r.count());
            Coins.give(p, r.price());
        }
        Shop.record(p.server, p.getUUID(), index, 1);
        p.playNotifySound(SoundEvents.VILLAGER_YES, SoundSource.PLAYERS, 0.4f, 1.3f);
        return true;
    }

    private static void take(Inventory inv, Item item, int n) {
        for (int i = 0; i < inv.getContainerSize() && n > 0; i++) {
            ItemStack s = inv.getItem(i);
            if (!s.is(item)) continue;
            int t = Math.min(n, s.getCount());
            s.shrink(t);
            n -= t;
        }
    }

    // ---------------------------------------------------------------- деньги

    @Nullable
    private static Item coin(int i) {
        ResourceLocation id = ResourceLocation.fromNamespaceAndPath("numismatics", ShopEntry.COINS[i]);
        return BuiltInRegistries.ITEM.containsKey(id) ? BuiltInRegistries.ITEM.get(id) : null;
    }

    /** Сколько шпор монетами в сумке. */
    public static int wallet(ServerPlayer p) {
        int total = 0;
        for (int i = 0; i < ShopEntry.COINS.length; i++) {
            Item c = coin(i);
            if (c != null) total += p.getInventory().countItem(c) * ShopEntry.COIN_VALUES[i];
        }
        return total;
    }

    /** Заплатить: монетами из сумки со сдачей, а не хватает — со счёта карты Numismatics в сумке. */
    static boolean pay(ServerPlayer p, int price) {
        int have = wallet(p);
        if (have >= price) {
            for (int i = 0; i < ShopEntry.COINS.length; i++) {
                Item c = coin(i);
                if (c != null) take(p.getInventory(), c, p.getInventory().countItem(c));
            }
            Coins.give(p, have - price);
            return true;
        }
        Object account = account(p);
        if (account == null) return false;
        try {
            if ((int) account.getClass().getMethod("getBalance").invoke(account) < price) return false;
            return (boolean) account.getClass().getMethod("deduct", int.class, boolean.class).invoke(account, price, false);
        } catch (ReflectiveOperationException | RuntimeException ex) {
            dev.rezus.vivacore.VivaCore.LOGGER.warn("Viva Core: лавка — карта Numismatics не сработала: {}", ex.toString());
            return false;
        }
    }

    /** Баланс карты в сумке; −1 — карты нет. */
    static int card(ServerPlayer p) {
        Object account = account(p);
        if (account == null) return -1;
        try {
            return (int) account.getClass().getMethod("getBalance").invoke(account);
        } catch (ReflectiveOperationException | RuntimeException ex) {
            return -1;
        }
    }

    private static Method cardGet;
    private static Object bank;

    /** Счёт первой привязанной карты в сумке, к которому у игрока есть доступ. Без классов мода — отражением. */
    @Nullable
    private static Object account(ServerPlayer p) {
        try {
            if (cardGet == null) {
                Class<?> card = Class.forName("dev.ithundxr.createnumismatics.content.bank.CardItem");
                cardGet = card.getMethod("get", ItemStack.class);
                bank = Class.forName("dev.ithundxr.createnumismatics.Numismatics").getField("BANK").get(null);
            }
            Class<?> card = cardGet.getDeclaringClass();
            Inventory inv = p.getInventory();
            for (int i = 0; i < inv.getContainerSize(); i++) {
                ItemStack s = inv.getItem(i);
                if (!card.isInstance(s.getItem())) continue;
                Object id = cardGet.invoke(null, s);
                if (!(id instanceof UUID uuid)) continue;
                Object account = bank.getClass().getMethod("getAccount", UUID.class).invoke(bank, uuid);
                if (account != null && (boolean) account.getClass().getMethod("isAuthorized", Player.class).invoke(account, p)) return account;
            }
        } catch (ClassNotFoundException ex) {
            return null; // нет Numismatics
        } catch (ReflectiveOperationException | RuntimeException ex) {
            dev.rezus.vivacore.VivaCore.LOGGER.debug("Viva Core: лавка — карта не прочитана: {}", ex.toString());
        }
        return null;
    }

    // ---------------------------------------------------------------- команды

    /** Поставить лавку (прежняя убирается). */
    static void place(ServerLevel level, BlockPos pos, Direction facing) {
        ShopData d = ShopData.get(level.getServer());
        if (d.stall != null && level.getBlockState(d.stall).is(BLOCK.get())) level.removeBlock(d.stall, false);
        level.setBlockAndUpdate(pos, BLOCK.get().defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, facing));
        d.stall = pos.immutable();
        d.setDirty();
    }

    static boolean remove(ServerLevel level) {
        ShopData d = ShopData.get(level.getServer());
        if (d.stall == null) return false;
        if (level.getBlockState(d.stall).is(BLOCK.get())) level.removeBlock(d.stall, false);
        d.stall = null;
        d.setDirty();
        return true;
    }

    static int maxRows() {
        return VivaConfig.shopEntries().size();
    }
}
