package dev.rezus.vivacore.shop;

import dev.rezus.vivacore.VivaConfig;
import dev.rezus.vivacore.VivaRegistries;
import dev.rezus.vivacore.orion.block.FacingShapedBlock;
import dev.rezus.vivacore.orders.Orders;
import dev.rezus.vivacore.village.Marks;
import dev.rezus.vivacore.village.Perks;
import dev.rezus.vivacore.village.Reputation;
import dev.rezus.vivacore.village.npc.ResidentConfig;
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
    public static final DeferredItem<BlockItem> ITEM = VivaRegistries.ITEMS.register("shop_stall", () -> new StallItem(BLOCK.get(), new Item.Properties()));
    private static final double REACH = 8;

    public static void init() {}

    /** Ряд в окне: что, сколько, цена, сколько ещё можно сегодня (−1 — без лимита) и почему нельзя. */
    public enum Status { OK, NO_MONEY, STAGE, LIMIT, REPUTATION, NO_ITEMS }

    public record Row(int index, boolean sell, ResourceLocation item, int count, int price, int left, Status status) {}

    /** Кто у какой лавки стоит: кнопку принимаем только рядом. */
    private static final Map<UUID, Counter> AT = new HashMap<>();

    private record Counter(Vec3 at, boolean barn) {}

    /** Номера строк: товары shop.entries — с нуля, товары построенной лавки и амбара (Р4) — отсюда. По ним же считается дневной лимит. */
    private static final int MORE = 1000, BARN = 2000;

    private record Line(int index, ShopEntry entry) {}

    private static List<Line> lines(net.minecraft.server.MinecraftServer server, boolean barn) {
        List<Line> out = new ArrayList<>();
        if (barn) {
            add(out, BARN, ResidentConfig.get(ResidentConfig.BARN_TRADE));
            return out;
        }
        List<ShopEntry> list = Shop.entries();
        for (int i = 0; i < list.size(); i++) if (list.get(i) != null) out.add(new Line(i, list.get(i)));
        if (Perks.built(server, Marks.Kind.SHOP)) add(out, MORE, ResidentConfig.get(ResidentConfig.SHOP_MORE));
        return out;
    }

    private static void add(List<Line> out, int from, List<? extends String> lines) {
        for (int i = 0; i < lines.size(); i++) {
            ShopEntry e = ShopEntry.parse(lines.get(i));
            if (e != null) out.add(new Line(from + i, e));
        }
    }

    public static class StallBlock extends FacingShapedBlock {
        public StallBlock(Properties p) {
            super(p, Shapes.block(), false);
        }

        @Override
        protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
            if (player instanceof ServerPlayer p) {
                known(p.serverLevel(), pos);
                open(p, pos.getCenter());
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
    }

    // ---------------------------------------------------------------- окно

    public static void open(ServerPlayer p, Vec3 at) {
        AT.put(p.getUUID(), new Counter(at, false));
        PacketDistributor.sendToPlayer(p, state(p, false));
    }

    /** Амбар (Р4): то же окно, свои строки. */
    public static void barn(ServerPlayer p, Vec3 at) {
        AT.put(p.getUUID(), new Counter(at, true));
        if (p.connection != null && p.connection.hasChannel(StallNetwork.State.TYPE)) PacketDistributor.sendToPlayer(p, state(p, true));
    }

    static StallNetwork.State state(ServerPlayer p, boolean barn) {
        List<StallNetwork.Row> out = new ArrayList<>();
        boolean closed = Reputation.enabled() && Reputation.shopClosed(p);
        if (!closed) {
            for (Row r : rows(p, barn)) {
                out.add(new StallNetwork.Row(r.index(), r.sell(), r.item().toString(), r.count(), r.price(), r.left(), r.status().ordinal()));
            }
        }
        return new StallNetwork.State(out, wallet(p), card(p), closed, barn);
    }

    /** Строки, которые игрок видит: «Чужаку» — только разрешённое сырьё. */
    static List<Row> rows(ServerPlayer p) {
        return rows(p, false);
    }

    static List<Row> rows(ServerPlayer p, boolean barn) {
        List<Row> out = new ArrayList<>();
        int money = wallet(p) + Math.max(0, card(p));
        for (Line line : lines(p.server, barn)) {
            ShopEntry e = line.entry();
            int i = line.index();
            if (!BuiltInRegistries.ITEM.containsKey(e.item())) continue;
            if (Reputation.enabled() && !Reputation.shopAllows(p, e.item(), e.sell())) continue;
            Item item = BuiltInRegistries.ITEM.get(e.item());
            int price = price(p, e);
            int left = e.dailyLimit() == 0 ? -1 : Math.max(0, e.dailyLimit() - ShopData.get(p.server).used(p.getUUID(), i, Shop.day(p.server)));
            Status s;
            if (!Shop.open(p.server, item)) s = Status.STAGE;
            else if (left == 0 || barn && !e.sell() && Orders.coinsLeft(p) < price) s = Status.LIMIT; // скупка — в общем дневном лимите монет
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
        Counter c = AT.get(p.getUUID());
        if (c == null || p.position().distanceTo(c.at()) > REACH || c.barn() != index >= BARN) return;
        deal(p, index);
        PacketDistributor.sendToPlayer(p, state(p, c.barn()));
    }

    /** Одна сделка по строке index. true — состоялась. */
    static boolean deal(ServerPlayer p, int index) {
        if (Reputation.enabled() && Reputation.shopClosed(p)) return false;
        boolean barn = index >= BARN;
        Row r = rows(p, barn).stream().filter(x -> x.index() == index).findFirst().orElse(null);
        if (r == null || r.status() != Status.OK) return false;
        Item item = BuiltInRegistries.ITEM.get(r.item());
        if (r.sell()) {
            if (!pay(p, r.price())) return false;
            ItemStack s = new ItemStack(item, r.count());
            if (!p.getInventory().add(s)) p.drop(s, false);
        } else if (barn) {
            if (!Orders.earn(p, r.price())) return false;
            take(p.getInventory(), item, r.count());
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

    // ---------------------------------------------------------------- переезд на стройку (Р4)

    /** Прилавок в руке: оператор в творческом ставит где угодно, игрок — на участке стройки лавки; прежний прилавок уходит сам. */
    private static final class StallItem extends BlockItem {
        StallItem(net.minecraft.world.level.block.Block block, Properties p) {
            super(block, p);
        }

        @Override
        public InteractionResult place(net.minecraft.world.item.context.BlockPlaceContext c) {
            if (c.getPlayer() == null || c.getPlayer().isCreative()) {
                InteractionResult r = super.place(c);
                if (r.consumesAction() && c.getLevel() instanceof ServerLevel level) known(level, c.getClickedPos().immutable());
                return r;
            }
            if (!(c.getPlayer() instanceof ServerPlayer p)) return InteractionResult.CONSUME; // можно ли — знает только сервер
            BlockPos at = c.getClickedPos();
            if (c.getLevel().dimension() != Level.OVERWORLD || !Perks.stallHere(p.server, at)) {
                p.displayClientMessage(net.minecraft.network.chat.Component.translatable("vivacore.build.stall.where"), true);
                return InteractionResult.FAIL;
            }
            InteractionResult r = super.place(c);
            if (r.consumesAction()) move(p.serverLevel(), at.immutable());
            return r;
        }
    }

    /** Только для тестов (они в другом пакете): поставить прилавок и забыть о переезде; null — прилавка нет. */
    public static void placed(ServerLevel level, @Nullable BlockPos at, Direction facing) {
        ShopData d = ShopData.get(level.getServer());
        d.moved = false;
        d.was = null;
        d.stall = at;
        if (at != null) level.setBlockAndUpdate(at, BLOCK.get().defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, facing));
        d.setDirty();
    }

    /** Только для тестов: сколько строк видит игрок в лавке. */
    public static int count(ServerPlayer p) {
        return rows(p).size();
    }

    /** Только для тестов: сдать урожай амбару. @return сколько шпор заплатили */
    public static int sellToBarn(ServerPlayer p, String item) {
        for (Row r : rows(p, true)) if (!r.sell() && r.item().toString().equals(item)) return deal(p, r.index()) ? r.price() : 0;
        return 0;
    }

    /** Где стоит лавка; null — не поставлена. */
    @Nullable
    public static BlockPos at(net.minecraft.server.MinecraftServer server) {
        return ShopData.get(server).stall;
    }

    /**
     * Прилавок переставили руками, минуя команду, а на прежнем месте его уже нет: запомнить, где он теперь.
     * Иначе при стройке новой лавки старый остался бы стоять (мир к запуску, 24.12: на старом месте бочка).
     */
    static void known(ServerLevel level, BlockPos at) {
        ShopData d = ShopData.get(level.getServer());
        if (d.moved || level.dimension() != Level.OVERWORLD || at.equals(d.stall)) return;
        if (d.stall != null && (!level.isLoaded(d.stall) || level.getBlockState(d.stall).is(BLOCK.get()))) return;
        d.stall = at.immutable();
        d.setDirty();
    }

    /** Новый прилавок стоит на at: старый убрать, но запомнить — стройку могут отменить. */
    static void move(ServerLevel level, BlockPos at) {
        ShopData d = ShopData.get(level.getServer());
        BlockState old = d.stall == null ? null : level.getBlockState(d.stall);
        boolean stands = old != null && old.is(BLOCK.get());
        if (!d.moved) {
            d.moved = true;
            d.was = stands ? d.stall : null;
            d.wasFacing = stands ? old.getValue(BlockStateProperties.HORIZONTAL_FACING).get2DDataValue() : 0;
        }
        if (stands && !d.stall.equals(at)) level.removeBlock(d.stall, false);
        d.stall = at;
        d.setDirty();
    }

    /** Стройка лавки кончилась: принята — прилавок остаётся, отменена — возвращается на старое место. */
    public static void settled(net.minecraft.server.MinecraftServer server, boolean keep) {
        ShopData d = ShopData.get(server);
        if (!d.moved) return;
        if (!keep) {
            ServerLevel level = server.overworld();
            if (d.stall != null && level.getBlockState(d.stall).is(BLOCK.get())) level.removeBlock(d.stall, false);
            d.stall = d.was;
            if (d.was != null && !level.getBlockState(d.was).canBeReplaced()) level.destroyBlock(d.was, true); // место успели занять: вещи не пропадут
            if (d.was != null) level.setBlockAndUpdate(d.was, BLOCK.get().defaultBlockState()
                    .setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.from2DDataValue(d.wasFacing)));
        }
        d.moved = false;
        d.was = null;
        d.setDirty();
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
