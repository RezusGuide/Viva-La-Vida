package dev.rezus.vivacore.orders;

import dev.rezus.vivacore.VivaCore;
import dev.rezus.vivacore.gametest.TestPlayers;
import dev.rezus.vivacore.village.ReputationGameTests;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.locale.Language;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;

/** Заводской заказ деревни (заметка 37, п. 5): общий счёт, сдача частями, плата по вкладу, срок и перезапуск. */
@GameTestHolder(VivaCore.MOD_ID)
@PrefixGameTestTemplate(false)
public final class FactoryGameTests {
    private FactoryGameTests() {}

    private static final String BATCH = "orders_factory";
    private static final FactoryOrder IRON = new FactoryOrder(1, "minecraft:iron_ingot", 100, 3, 100, 50, 2), LOGS = new FactoryOrder(1, "#minecraft:logs", 10, 1, 7, 3, 1);

    /** Свои заказы и чистый счёт; потом всё как было. */
    private static void with(GameTestHelper h, Map<String, FactoryOrder> own, java.util.function.Consumer<FactoryData> body) {
        MinecraftServer server = h.getLevel().getServer();
        FactoryData d = FactoryData.get(server);
        CompoundTag before = d.save(new CompoundTag(), server.registryAccess());
        Map<String, FactoryOrder> files = own == null ? FactoryOrder.all() : FactoryOrder.test(own);
        copy(new FactoryData(), d);
        try {
            body.accept(d);
        } finally {
            FactoryOrder.test(files);
            copy(FactoryData.load(before, server.registryAccess()), d);
        }
        h.succeed();
    }

    private static void copy(FactoryData from, FactoryData to) {
        to.id = from.id;
        to.order = from.order;
        to.have = from.have;
        to.left = from.left;
        to.rest = from.rest;
        to.last = from.last;
        to.off = from.off;
        to.machines = from.machines;
        to.played.clear();
        to.played.addAll(from.played);
        to.givers.clear();
        to.givers.putAll(from.givers);
        to.debts.clear();
        to.debts.putAll(from.debts);
        to.setDirty();
    }

    private static int owed(FactoryData d, UUID who) {
        return d.debts.get(who).getLast().coins();
    }

    /** Файлы разобраны, слова есть на обоих языках сборки, заказ стадии 4 есть, и он больше ручного того же рода. */
    @GameTest(template = "empty", batch = BATCH)
    public static void factoryFiles(GameTestHelper h) {
        with(h, null, d -> {
            h.assertTrue(FactoryOrder.all().size() >= 2 && FactoryOrder.all().values().stream().anyMatch(o -> o.stage() == 4), "заказов мало: " + FactoryOrder.all());
            FactoryOrder.all().forEach((id, o) -> {
                h.assertTrue(Language.getInstance().has("vivacore.orders.factory." + id) && Language.getInstance().has("vivacore.orders.factory." + id + ".text"), "нет слов: " + id);
                h.assertTrue(o.possible() || !ModList.get().isLoaded("create"), "нет такого предмета: " + o.item());
                Orders.pool().values().stream().filter(x -> x.target().equals(o.item()))
                        .forEach(x -> h.assertTrue(o.count() >= x.count() * 8 && (long) (o.coins() + o.bonus()) * x.count() < (long) x.spurs() * o.count(), id + ": за штуку платит не меньше обычного заказа или партия мала, " + x));
            });
        });
    }

    /** Частями, двое: плата по вкладу, а не последнему; за всю партию — премия; лишнего не взяли. */
    @GameTest(template = "empty", batch = BATCH)
    public static void factorySharedByParts(GameTestHelper h) {
        with(h, Map.of("iron", IRON), d -> {
            MinecraftServer server = h.getLevel().getServer();
            ServerPlayer a = TestPlayers.player(h), b = TestPlayers.player(h);
            FactoryOrders.start(server, "iron");
            a.getInventory().add(new ItemStack(Items.IRON_INGOT, 30));
            a.getInventory().add(new ItemStack(Items.GOLD_INGOT, 5));
            FactoryOrders.hand(a);
            h.assertTrue(d.have == 30 && a.getInventory().countItem(Items.IRON_INGOT) == 0 && a.getInventory().countItem(Items.GOLD_INGOT) == 5, "первая часть: " + d.have);
            FactoryOrders.hand(a);
            h.assertTrue(d.have == 30, "пустая сумка изменила счёт");
            a.getInventory().add(new ItemStack(Items.IRON_INGOT, 60));
            FactoryOrders.hand(a);
            var v = FactoryOrders.view(b).getFirst();
            h.assertTrue(v.have() == 90 && v.count() == 100 && v.days() == 3 && v.given() == 0 && v.by().size() == 1 && v.by().getFirst().amount() == 90, "доска второго: " + v);
            UUID gone = UUID.randomUUID(); // третий ушёл с сервера до конца
            FactoryOrders.take(server, 5, gone, "Ушедший");
            b.getInventory().add(new ItemStack(Items.IRON_INGOT, 64));
            h.assertTrue(FactoryOrders.view(b).getFirst().mine() == 5, "в сумке больше остатка — показываем остаток");
            int total = Orders.total(a);
            FactoryOrders.hand(b);
            h.assertTrue(d.order == null && d.rest == 2L * FactoryOrders.DAY && d.last.equals("iron"), "партия собрана, а заказ не закрыт");
            h.assertTrue(b.getInventory().countItem(Items.IRON_INGOT) == 59, "взял лишнее: осталось " + b.getInventory().countItem(Items.IRON_INGOT));
            h.assertTrue(owed(d, gone) == 7 || owed(d, gone) == 8, "ушедшему должны " + owed(d, gone));
            FactoryOrders.pay(a);
            FactoryOrders.pay(b);
            h.assertTrue(!d.debts.containsKey(a.getUUID()) && d.debts.containsKey(gone), "долги: " + d.debts.keySet());
            h.assertTrue(Orders.total(a) == total + 1 && Orders.total(b) == 0, "добрым делом считается заметный вклад");
            h.assertTrue(FactoryOrders.view(a).isEmpty() && FactoryOrders.take(server, 5, gone, "Ушедший") == 0, "закрытый заказ ещё берёт");
        });
    }

    /** Делёж: сумма сходится до шпоры, доли — по вкладу; один внёс 90 %, последний — остаток. */
    @GameTest(template = "empty", batch = BATCH)
    public static void factorySharesAddUp(GameTestHelper h) {
        var givers = new java.util.LinkedHashMap<UUID, FactoryData.Giver>();
        for (int n : new int[] {900, 33, 33, 34}) givers.put(UUID.randomUUID(), new FactoryData.Giver("x", n));
        for (int coins : new int[] {0, 1, 7, 100, 721}) {
            var out = FactoryOrders.shares(givers, coins);
            h.assertTrue(out.values().stream().mapToInt(Integer::intValue).sum() == coins, coins + " поделено на " + out.values());
            h.assertTrue(Math.abs(out.values().iterator().next() - coins * 0.9) <= 1, "доля главного: " + out.values());
        }
        h.succeed();
    }

    /** Срок: пустой сервер его не съедает; вышел — за сданное та же цена без премии; потом отдых и другой заказ. */
    @GameTest(template = "empty", batch = BATCH)
    public static void factoryTimeRunsOut(GameTestHelper h) {
        with(h, Map.of("iron", IRON, "logs", LOGS), d -> {
            MinecraftServer server = h.getLevel().getServer();
            UUID who = UUID.randomUUID();
            FactoryOrders.start(server, "iron");
            FactoryOrders.take(server, 50, who, "Кто-то");
            FactoryOrders.tick(server, List.of(), false, 10 * FactoryOrders.DAY);
            h.assertTrue(d.order != null && FactoryOrders.days(d) == 3, "на пустом сервере время шло");
            FactoryOrders.tick(server, List.of(who), false, FactoryOrders.DAY + 20);
            h.assertTrue(FactoryOrders.days(d) == 2, "дней " + FactoryOrders.days(d));
            d.off = true;
            FactoryOrders.tick(server, List.of(who), false, 10 * FactoryOrders.DAY);
            h.assertTrue(d.order != null && FactoryOrders.take(server, 5, who, "Кто-то") == 0, "остановлен, а живёт");
            d.off = false;
            FactoryOrders.tick(server, List.of(who), false, 2 * FactoryOrders.DAY);
            h.assertTrue(d.order == null && owed(d, who) == 50, "за половину партии — половина без премии");
            FactoryOrders.tick(server, List.of(who), false, FactoryOrders.DAY);
            h.assertTrue(d.order == null, "отдых не выдержан");
            FactoryOrders.tick(server, List.of(who), false, FactoryOrders.DAY);
            FactoryOrders.tick(server, List.of(who), false, 20);
            h.assertTrue(d.id.equals("logs") && d.have == 0 && d.givers.isEmpty(), "следующий — другой заказ, а не " + d.id);
            FactoryOrders.tick(server, List.of(who), false, FactoryOrders.DAY);
            h.assertTrue(d.order == null && d.debts.size() == 1, "никто не принёс — платить некому");
        });
    }

    /** Берём только обычный предмет партии: повреждённое, именное и чужое остаётся в сумке. */
    @GameTest(template = "empty", batch = BATCH)
    public static void factoryTakesOnlyItsOwn(GameTestHelper h) {
        ItemStack named = new ItemStack(Items.IRON_INGOT);
        named.set(DataComponents.CUSTOM_NAME, Component.literal("Счастливый"));
        ItemStack worn = new ItemStack(Items.IRON_PICKAXE);
        worn.setDamageValue(5);
        h.assertTrue(IRON.wants(new ItemStack(Items.IRON_INGOT, 64)) && !IRON.wants(named) && !IRON.wants(new ItemStack(Items.IRON_NUGGET)) && !IRON.wants(ItemStack.EMPTY), "железо");
        h.assertFalse(new FactoryOrder(1, "minecraft:iron_pickaxe", 1, 1, 1, 0, 0).wants(worn), "взял поношенное");
        h.assertTrue(LOGS.wants(new ItemStack(Items.BIRCH_LOG)) && !LOGS.wants(new ItemStack(Items.OAK_PLANKS)), "тег");
        h.assertFalse(new FactoryOrder(1, "нет такого", 1, 1, 1, 0, 0).possible() || new FactoryOrder(1, "nomod:thing", 1, 1, 1, 0, 0).possible(), "предмета нет, а просим");
        h.succeed();
    }

    /** Перезапуск: счёт, условия, вклады, срок и долги на месте; файл сменили посреди сбора — идущий живёт на прежних условиях. */
    @GameTest(template = "empty", batch = BATCH)
    public static void factorySurvivesRestart(GameTestHelper h) {
        with(h, Map.of("iron", IRON), d -> {
            MinecraftServer server = h.getLevel().getServer();
            UUID who = UUID.randomUUID();
            FactoryOrders.start(server, "iron");
            FactoryOrders.take(server, 100, who, "Кто-то");
            FactoryOrders.start(server, "iron");
            FactoryOrders.take(server, 40, who, "Кто-то");
            FactoryOrders.take(server, 7, null, "");
            FactoryOrders.tick(server, List.of(who), false, 20);
            d.left -= 100;
            FactoryOrder.test(Map.of());
            FactoryData back = FactoryData.load(d.save(new CompoundTag(), server.registryAccess()), server.registryAccess());
            h.assertTrue(back.id.equals("iron") && IRON.equals(back.order) && back.have == 47 && back.machines == 7 && back.played.equals(java.util.Set.of(who)) && back.left == d.left && back.last.equals("iron"), "заказ не тот: " + back.id + " " + back.order);
            h.assertTrue(back.givers.get(who).amount == 40 && back.givers.get(who).name.equals("Кто-то"), "вклад не тот");
            h.assertTrue(back.debts.equals(d.debts) && owed(back, who) == 150, "долг не тот: " + back.debts);
        });
    }

    /** Воронка у доски: берёт только нужное и не больше остатка, проба ничего не меняет, назад не отдаёт; вклад — тому, кто поставил воронку. */
    @GameTest(template = "empty", batch = BATCH)
    public static void factoryIntake(GameTestHelper h) {
        with(h, Map.of("iron", IRON), d -> {
            ServerPlayer p = TestPlayers.player(h);
            BlockPos at = h.absolutePos(new BlockPos(1, 1, 1)), hopper = at.above();
            h.getLevel().setBlockAndUpdate(at, OrdersRegistry.BOARD.get().defaultBlockState());
            IItemHandler in = h.getLevel().getCapability(Capabilities.ItemHandler.BLOCK, at, Direction.UP);
            h.assertTrue(in != null, "доска не принимает с конвейера");
            h.assertTrue(in.insertItem(0, new ItemStack(Items.IRON_INGOT, 64), false).getCount() == 64, "заказа нет, а взяла");
            FactoryOrders.start(p.server, "iron");
            h.assertTrue(in.insertItem(0, new ItemStack(Items.IRON_INGOT, 64), true).isEmpty() && d.have == 0, "проба изменила счёт");
            h.assertTrue(in.insertItem(0, new ItemStack(Items.IRON_INGOT, 64), false).isEmpty() && d.have == 64 && d.machines == 64 && d.givers.isEmpty(), "ничья воронка: " + d.have);
            h.assertTrue(in.insertItem(0, new ItemStack(Items.GOLD_INGOT, 5), false).getCount() == 5 && !in.isItemValid(0, new ItemStack(Items.GOLD_INGOT)), "взяла чужое");
            h.assertTrue(in.extractItem(0, 64, false).isEmpty() && in.getStackInSlot(0).isEmpty(), "отдала назад");
            try {
                ReputationGameTests.placedBy(h.getLevel(), hopper, net.minecraft.Util.NIL_UUID); // поставил праздник, а не игрок
                in.insertItem(0, new ItemStack(Items.IRON_INGOT), false);
                h.assertTrue(d.have == 65 && d.machines == 65 && d.givers.isEmpty(), "пустой хозяин стал вкладчиком");
                ReputationGameTests.placedBy(h.getLevel(), hopper, p.getUUID());
                h.assertTrue(in.insertItem(0, new ItemStack(Items.IRON_INGOT, 6), false).isEmpty() && d.givers.get(p.getUUID()).amount == 6, "вклад не хозяину воронки");
                h.assertTrue(FactoryOrders.view(p).getFirst().by().getFirst().name().isEmpty(), "машин на доске не видно");
                h.assertTrue(in.insertItem(0, new ItemStack(Items.IRON_INGOT, 64), false).getCount() == 35, "взяла сверх партии");
            } finally {
                ReputationGameTests.placedBy(h.getLevel(), hopper, null);
            }
            h.assertTrue(d.order == null && in.insertItem(0, new ItemStack(Items.IRON_INGOT, 64), false).getCount() == 64, "партия собрана, а доска ещё берёт");
        });
    }

    /** Чьи машины — неизвестно: их долю получают поровну все, кто играл, остальное — вкладчикам. Ни шпоры не пропало. */
    @GameTest(template = "empty", batch = BATCH)
    public static void factoryNobodysMachines(GameTestHelper h) {
        with(h, Map.of("iron", IRON), d -> {
            MinecraftServer server = h.getLevel().getServer();
            UUID a = UUID.randomUUID(), b = UUID.randomUUID();
            FactoryOrders.start(server, "iron");
            FactoryOrders.tick(server, List.of(a, b), false, 20);
            FactoryOrders.take(server, 60, null, "");
            FactoryOrders.take(server, 30, a, "А");
            FactoryOrders.take(server, 10, b, "Б");
            h.assertTrue(owed(d, a) == 90 && owed(d, b) == 60, "своё и поровну за машины: " + d.debts); // 45 + 45 и 15 + 45
            d.debts.clear();
            FactoryOrders.start(server, "iron");
            FactoryOrders.tick(server, List.of(a), false, 20);
            FactoryOrders.tick(server, List.of(b), false, 20);
            FactoryOrders.take(server, 100, null, "");
            h.assertTrue(owed(d, a) == 75 && owed(d, b) == 75, "поровну: " + d.debts);
            d.debts.clear();
            FactoryOrders.start(server, "iron");
            FactoryOrders.take(server, 100, null, "");
            h.assertTrue(d.order == null && d.debts.isEmpty(), "никто не играл, а должны: " + d.debts);
        });
    }

    /** Оборона: срок стоит и новый заказ не появляется, но сдавать можно. */
    @GameTest(template = "empty", batch = BATCH)
    public static void factoryWaitsForDefence(GameTestHelper h) {
        with(h, Map.of("iron", IRON), d -> {
            MinecraftServer server = h.getLevel().getServer();
            List<UUID> here = List.of(UUID.randomUUID());
            FactoryOrders.tick(server, here, true, 20);
            h.assertTrue(d.order == null, "заказ начался посреди боя");
            FactoryOrders.tick(server, here, false, 20);
            h.assertTrue(d.order != null, "заказ не начался после боя");
            long left = d.left;
            FactoryOrders.tick(server, here, true, 10 * FactoryOrders.DAY);
            h.assertTrue(d.left == left && FactoryOrders.take(server, 5, null, "") == 5, "срок шёл или доска закрылась в бою");
        });
    }
}
