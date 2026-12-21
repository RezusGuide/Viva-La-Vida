package dev.rezus.vivacore.shop;

import dev.rezus.vivacore.VivaCore;
import dev.rezus.vivacore.gametest.TestPlayers;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Магазин Numismatics (задача 19, п. 5; номера в «09 Тесты» нет). */
@GameTestHolder(VivaCore.MOD_ID)
@PrefixGameTestTemplate(false)
public final class ShopGameTests {
    private ShopGameTests() {}

    private static void check(GameTestHelper h, boolean ok, String what) {
        if (!ok) h.fail(what);
    }

    /** Строки конфига и раскладка цены по монетам. */
    @GameTest(template = "empty", batch = "shop")
    public static void shopEntryParse(GameTestHelper h) {
        ShopEntry e = ShopEntry.parse("sell|minecraft:andesite|64|4|8");
        check(h, e != null && e.sell() && e.count() == 64 && e.spurs() == 4 && e.dailyLimit() == 8, "строка sell");
        ShopEntry b = ShopEntry.parse(" buy | minecraft:bone | 32 | 2 | 0 ");
        check(h, b != null && !b.sell() && b.dailyLimit() == 0, "строка buy с пробелами, без лимита");
        check(h, ShopEntry.parse("give|minecraft:stone|1|1|1") == null && ShopEntry.parse("sell|minecraft:stone|65|1|1") == null
                && ShopEntry.parse("sell|minecraft:stone|1|0|1") == null && ShopEntry.parse("sell|stone") == null, "плохие строки");
        int[] c = ShopEntry.coins(100); // sun crown cog sprocket bevel spur
        check(h, c[2] == 1 && c[3] == 2 && c[4] == 0 && c[5] == 4, "100 шпор = 1 cog + 2 sprocket + 4 spur");
        check(h, Shop.entries().stream().allMatch(java.util.Objects::nonNull), "все строки конфига по умолчанию разбираются");
        h.succeed();
    }

    /** Лимит: после N сделок ПКМ по автомату отменяется; новый игровой день — снова можно. */
    @GameTest(template = "empty", batch = "shop")
    public static void shopDailyLimit(GameTestHelper h) {
        var server = h.getLevel().getServer();
        ShopData data = ShopData.get(server);
        BlockPos pos = new BlockPos(31_000, 200, 31_000);
        int entry = 0;
        ShopEntry e = Shop.entries().get(entry);
        data.put(pos, entry);
        try {
            UUID id = UUID.randomUUID();
            check(h, Shop.allowed(server, id, entry, e), "в начале дня можно");
            Shop.record(server, id, entry, e.dailyLimit());
            check(h, !Shop.allowed(server, id, entry, e), "лимит исчерпан");
            check(h, Shop.allowed(server, UUID.randomUUID(), entry, e), "у другого игрока свой лимит");
            ServerPlayer p = TestPlayers.player(h);
            Shop.record(server, p.getUUID(), entry, e.dailyLimit());
            var hit = new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false);
            var event = new PlayerInteractEvent.RightClickBlock(p, InteractionHand.MAIN_HAND, pos, hit);
            if (p.level() == server.overworld()) {
                Shop.onRightClick(event);
                check(h, event.isCanceled(), "ПКМ сверх лимита отменён");
            }
            data.day = Shop.day(server) - 1; // «вчера» — сегодня счёт с нуля
            check(h, Shop.allowed(server, id, entry, e), "новый день — снова можно");
        } finally {
            data.vendors.remove(pos);
            data.setDirty();
        }
        h.succeed();
    }

    /** С Numismatics (jar в run/mods): ряд автоматов, товар, режим и цена в NBT, хозяин — «никто». */
    @GameTest(template = "empty", batch = "shop")
    public static void shopPlacesVendors(GameTestHelper h) {
        if (Shop.vendorBlock() == null) {
            check(h, Shop.place(h.getLevel().getServer().overworld(), BlockPos.ZERO, Direction.NORTH) == -1, "без Numismatics — −1");
            h.succeed();
            return;
        }
        var level = h.getLevel();
        if (level != level.getServer().overworld()) {
            h.succeed();
            return;
        }
        BlockPos at = h.absolutePos(new BlockPos(0, 1, 0));
        int n = Shop.place(level, at, Direction.SOUTH);
        try {
            check(h, n == Shop.entries().size(), "поставлено " + n);
            CompoundTag first = level.getBlockEntity(at).saveWithoutMetadata(level.registryAccess());
            ShopEntry e = Shop.entries().get(0);
            check(h, first.getInt("Mode") == (e.sell() ? 0 : 1), "режим");
            check(h, first.getUUID("Owner").equals(Shop.NOBODY), "хозяин — никто");
            int[] coins = ShopEntry.coins(e.spurs());
            check(h, first.getCompound("Prices").getInt("spur") == coins[5], "цена в шпорах: " + first.getCompound("Prices"));
            check(h, first.contains("Filter") == Shop.open(level.getServer(),
                    net.minecraft.core.registries.BuiltInRegistries.ITEM.get(e.item())), "товар есть, если открыт стадией");
        } finally {
            Shop.remove(level);
        }
        h.succeed();
    }

    /**
     * Лавка одним блоком (21.12): купить за монеты из сумки со сдачей, «нет денег», лимит дня, продать лавке, «закрыто стадией».
     * Номера в «09 Тесты» нет.
     */
    @GameTest(template = "empty", batch = "shop")
    public static void stallDeals(GameTestHelper h) {
        ServerPlayer p = TestPlayers.player(h);
        p.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
        p.getInventory().clearContent();
        var server = h.getLevel().getServer();
        if (!Coins.give(p, 0) && Stall.wallet(p) == 0 && !net.minecraft.core.registries.BuiltInRegistries.ITEM.containsKey(
                net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("numismatics", "spur"))) {
            h.succeed(); // без Numismatics платить нечем
            return;
        }
        Stall.Row sell = Stall.rows(p).stream().filter(r -> r.sell() && r.status() != Stall.Status.STAGE && r.left() != 0).findFirst().orElse(null);
        check(h, sell != null, "в лавке есть открытый товар на продажу");
        check(h, sell.status() == Stall.Status.NO_MONEY && !Stall.deal(p, sell.index()), "без денег — «нет денег», сделки нет");
        Coins.give(p, sell.price() + 5);
        check(h, Stall.wallet(p) == sell.price() + 5, "монеты в сумке");
        var item = net.minecraft.core.registries.BuiltInRegistries.ITEM.get(sell.item());
        check(h, Stall.deal(p, sell.index()), "купил");
        check(h, p.getInventory().countItem(item) == sell.count(), "товар в сумке");
        check(h, Stall.wallet(p) == 5, "сдача: осталось 5 шп.");
        if (sell.left() > 0) {
            Shop.record(server, p.getUUID(), sell.index(), sell.left());
            Coins.give(p, sell.price());
            Stall.Row again = Stall.rows(p).stream().filter(r -> r.index() == sell.index()).findFirst().orElseThrow();
            check(h, again.status() == Stall.Status.LIMIT && !Stall.deal(p, sell.index()), "лимит дня");
        }
        Stall.Row buy = Stall.rows(p).stream().filter(r -> !r.sell() && r.status() != Stall.Status.STAGE && r.left() != 0).findFirst().orElse(null);
        if (buy != null) {
            var bi = net.minecraft.core.registries.BuiltInRegistries.ITEM.get(buy.item());
            check(h, buy.status() == Stall.Status.NO_ITEMS, "нечего продать");
            p.getInventory().add(new net.minecraft.world.item.ItemStack(bi, buy.count()));
            int before = Stall.wallet(p);
            check(h, Stall.deal(p, buy.index()) && Stall.wallet(p) == before + buy.price() && p.getInventory().countItem(bi) == 0, "продал лавке");
        }
        for (Stall.Row r : Stall.rows(p)) {
            if (r.status() == Stall.Status.STAGE) check(h, !Stall.deal(p, r.index()), "закрытое стадией не продаётся");
        }
        h.succeed();
    }
}
