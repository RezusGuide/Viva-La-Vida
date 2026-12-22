package dev.rezus.vivacore.shop;

import dev.rezus.vivacore.VivaConfig;
import dev.rezus.vivacore.VivaCore;
import dev.rezus.vivacore.knowledge.Knowledge;
import dev.rezus.vivacore.knowledge.KnowledgeManager;
import dev.rezus.vivacore.stage.ServerStage;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * Магазин (см. package-info). Автомат — блок {@code numismatics:creative_vendor}; Viva Core раз в
 * {@code shop.syncSeconds} переписывает ему товар, режим и цену из конфига через NBT (ключи Numismatics 1.1.0:
 * {@code Filter}, {@code Mode} 0 = SELL / 1 = BUY, {@code Prices}{монета: число}, {@code Owner}). Закрытый стадией товар —
 * пустой фильтр: автомат ничего не продаёт. Лимит — ПКМ по автомату отменяется, если сделки на сегодня кончились;
 * иначе на следующем тике сделка засчитывается по изменению числа предметов у игрока.
 */
public final class Shop {
    private Shop() {}

    public static final ResourceLocation VENDOR = ResourceLocation.fromNamespaceAndPath("numismatics", "creative_vendor");
    /** Хозяин автоматов — «никто»: игроки не могут открыть настройки (Numismatics пускает только хозяина и доверенных). */
    static final UUID NOBODY = new UUID(0L, 0L);

    private record Pending(BlockPos pos, int entry, Item item, int before) {}

    private static final Map<UUID, Pending> PENDING = new HashMap<>();

    public static List<ShopEntry> entries() {
        List<ShopEntry> out = new ArrayList<>();
        for (String line : VivaConfig.shopEntries()) {
            ShopEntry e = ShopEntry.parse(line);
            if (e == null) VivaCore.LOGGER.warn("Viva Core: магазин — строка не разобрана: {}", line);
            out.add(e);
        }
        return out;
    }

    @Nullable
    static Block vendorBlock() {
        return BuiltInRegistries.BLOCK.containsKey(VENDOR) ? BuiltInRegistries.BLOCK.get(VENDOR) : null;
    }

    /** Предмет можно продавать на этой стадии: ни одно знание с ним не выше стадии сервера (знаний нет — открыт). */
    public static boolean open(MinecraftServer server, Item item) {
        int stage = ServerStage.get(server);
        List<Knowledge> ks = KnowledgeManager.index(server).about(item);
        if (ks.isEmpty()) return true;
        for (Knowledge k : ks) if (k.stage() <= stage) return true;
        return false;
    }

    /** Поставить ряд автоматов от pos вправо (лицом к facing). @return сколько поставлено (−1 — нет Numismatics) */
    public static int place(ServerLevel level, BlockPos pos, Direction facing) {
        Block block = vendorBlock();
        if (block == null) return -1;
        ShopData data = ShopData.get(level.getServer());
        for (BlockPos old : data.clear()) {
            if (level.getBlockState(old).is(block)) level.removeBlock(old, false);
        }
        List<ShopEntry> list = entries();
        Direction right = facing.getCounterClockWise();
        int n = 0;
        for (int i = 0; i < list.size(); i++) {
            if (list.get(i) == null) continue;
            BlockPos at = pos.relative(right, n);
            BlockState state = block.defaultBlockState();
            if (state.hasProperty(BlockStateProperties.HORIZONTAL_FACING)) state = state.setValue(BlockStateProperties.HORIZONTAL_FACING, facing);
            level.setBlockAndUpdate(at, state);
            data.put(at, i);
            apply(level, at, list.get(i));
            n++;
        }
        return n;
    }

    /** Убрать все автоматы магазина. */
    public static int remove(ServerLevel level) {
        Block block = vendorBlock();
        int n = 0;
        for (BlockPos pos : ShopData.get(level.getServer()).clear()) {
            if (block != null && level.getBlockState(pos).is(block)) {
                level.removeBlock(pos, false);
                n++;
            }
        }
        return n;
    }

    /** Записать автомату товар, режим и цену. @return true, если товар сейчас открыт */
    static boolean apply(ServerLevel level, BlockPos pos, ShopEntry e) {
        BlockEntity be = level.getBlockEntity(pos);
        Item item = BuiltInRegistries.ITEM.containsKey(e.item()) ? BuiltInRegistries.ITEM.get(e.item()) : null;
        if (be == null) return false;
        boolean open = item != null && open(level.getServer(), item);
        var reg = level.registryAccess();
        CompoundTag tag = be.saveWithoutMetadata(reg);
        CompoundTag before = tag.copy();
        tag.putUUID("Owner", NOBODY);
        tag.remove("Selling");
        if (open) tag.put("Filter", new ItemStack(item, e.count()).save(reg));
        else tag.remove("Filter");
        tag.putInt("Mode", e.sell() ? 0 : 1);
        CompoundTag prices = new CompoundTag();
        int[] coins = ShopEntry.coins(e.spurs());
        for (int i = 0; i < ShopEntry.COINS.length; i++) prices.putInt(ShopEntry.COINS[i], coins[i]);
        tag.put("Prices", prices);
        if (!tag.equals(before)) {
            be.loadWithComponents(tag, reg);
            be.setChanged();
            level.sendBlockUpdated(pos, be.getBlockState(), be.getBlockState(), 3);
        }
        return open;
    }

    public static void onServerTick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        if (!PENDING.isEmpty()) settle(server);
        if (server.getTickCount() % (VivaConfig.shopSyncSeconds() * 20) != 0) return;
        ShopData data = ShopData.get(server);
        if (data.vendors.isEmpty()) return;
        ServerLevel level = server.overworld();
        List<ShopEntry> list = entries();
        data.vendors().forEach((pos, i) -> {
            if (i < list.size() && list.get(i) != null && level.isLoaded(pos)) apply(level, pos, list.get(i));
        });
    }

    /** ПКМ по автомату магазина: лимит на сегодня. Shift + ПКМ (меню) не считается. */
    public static void onRightClick(PlayerInteractEvent.RightClickBlock event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || event.getEntity().isShiftKeyDown()) return;
        if (p.level() != p.server.overworld()) return;
        Integer i = ShopData.get(p.server).vendors.get(event.getPos());
        if (i == null) return;
        List<ShopEntry> list = entries();
        ShopEntry e = i < list.size() ? list.get(i) : null;
        if (e == null || e.dailyLimit() == 0 || !BuiltInRegistries.ITEM.containsKey(e.item())) return;
        if (!allowed(p.server, p.getUUID(), i, e)) {
            event.setCanceled(true);
            p.sendSystemMessage(Component.translatable("vivacore.shop.limit", e.dailyLimit()));
            return;
        }
        Item item = BuiltInRegistries.ITEM.get(e.item());
        PENDING.put(p.getUUID(), new Pending(event.getPos(), i, item, p.getInventory().countItem(item)));
    }

    /** Ещё можно торговать по строке сегодня. */
    public static boolean allowed(MinecraftServer server, UUID player, int entry, ShopEntry e) {
        return e.dailyLimit() == 0 || ShopData.get(server).used(player, entry, day(server)) < e.dailyLimit();
    }

    /** Засчитать сделки по изменению числа предметов: продал/купил N × count — это N сделок. */
    private static void settle(MinecraftServer server) {
        List<ShopEntry> list = entries();
        for (var it = PENDING.entrySet().iterator(); it.hasNext(); ) {
            var en = it.next();
            it.remove();
            ServerPlayer p = server.getPlayerList().getPlayer(en.getKey());
            Pending pd = en.getValue();
            ShopEntry e = pd.entry() < list.size() ? list.get(pd.entry()) : null;
            if (p == null || e == null) continue;
            int delta = p.getInventory().countItem(pd.item()) - pd.before();
            int deals = (e.sell() ? delta : -delta) / e.count();
            if (deals > 0) record(server, p.getUUID(), pd.entry(), deals);
        }
    }

    public static void record(MinecraftServer server, UUID player, int entry, int deals) {
        ShopData d = ShopData.get(server);
        d.used(player, entry, day(server));
        d.add(player, entry, deals);
    }

    static long day(MinecraftServer server) {
        return server.overworld().getDayTime() / 24000L;
    }
}
