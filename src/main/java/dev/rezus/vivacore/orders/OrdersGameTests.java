package dev.rezus.vivacore.orders;

import net.minecraft.core.registries.BuiltInRegistries;
import dev.rezus.vivacore.shop.ShopEntry;
import net.minecraft.world.level.GameType;
import dev.rezus.vivacore.VivaConfig;
import dev.rezus.vivacore.VivaCore;
import dev.rezus.vivacore.gametest.TestPlayers;
import dev.rezus.vivacore.knowledge.ItemStages;
import dev.rezus.vivacore.stage.ServerStage;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Заказы деревни (задача 23, п. 4; номеров в «09 Тесты» нет). */
@GameTestHolder(VivaCore.MOD_ID)
@PrefixGameTestTemplate(false)
public final class OrdersGameTests {
    private OrdersGameTests() {}

    private static final String BATCH = "orders";

    /** Свой пул, свой день и стадия; потом всё как было. */
    private static void with(GameTestHelper h, int stage, List<String> pool, Runnable body) {
        MinecraftServer server = h.getLevel().getServer();
        int was = ServerStage.get(server);
        List<? extends String> before = VivaConfig.ordersPool();
        ServerStage.set(server, stage);
        if (pool != null) VivaConfig.ORDERS_POOL.set(pool);
        Orders.testDay = OrdersData.get(server).day + 1000;
        try {
            body.run();
        } finally {
            Orders.testDay = null;
            VivaConfig.ORDERS_POOL.set(before);
            ServerStage.set(server, was);
            OrdersData.get(server).day = -1;
        }
        h.succeed();
    }

    /** Пул по умолчанию: строки разобраны, тексты есть, на каждой стадии не меньше пяти; набор — по стадии, через день — другой. */
    @GameTest(template = "empty", batch = BATCH)
    public static void dailyRoll(GameTestHelper h) {
        with(h, 3, null, () -> {
            MinecraftServer server = h.getLevel().getServer();
            var lang = net.minecraft.locale.Language.getInstance();
            for (String line : VivaConfig.ORDERS_POOL.getDefault()) {
                Order o = Order.parse(line);
                h.assertTrue(o != null && lang.has("vivacore.orders." + o.id()) && lang.has("vivacore.orders." + o.id() + ".text"), line);
            }
            for (int s = 1; s <= 5; s++) {
                int stage = s;
                h.assertTrue(Orders.pool().values().stream().filter(o -> o.stage() == stage && !o.gift()).count() >= 5, "заказов стадии " + s);
            }
            List<Order> a = Orders.today(server);
            h.assertTrue(a.stream().noneMatch(Order::gift), "подарки — не в общем наборе");
            h.assertTrue(a.size() == VivaConfig.ordersPerDay() && a.stream().allMatch(o -> o.stage() <= 3) && a.stream().anyMatch(o -> o.stage() == 3),
                    "набор стадии 3: " + a);
            h.assertTrue(Orders.today(server).equals(a), "в тот же день набор тот же");
            var saved = OrdersData.load(OrdersData.get(server).save(new CompoundTag(), server.registryAccess()), server.registryAccess());
            h.assertTrue(saved.today.equals(OrdersData.get(server).today) && saved.roll == OrdersData.get(server).roll, "перезапуск набор не меняет");
            // много дней подряд: вчера могло выпасть 4 из 5 заказов стадии — сегодня берём один новый, остальное с других стадий
            List<Order> was = a;
            for (int i = 0; i < 40; i++) {
                Orders.testDay++;
                List<Order> b = Orders.today(server), yesterday = was;
                h.assertTrue(b.size() == a.size() && b.stream().noneMatch(yesterday::contains), "на следующий день — другие: " + b + " после " + yesterday);
                was = b;
            }
        });
    }

    /** Охота на машины: в набор — только пока армия ОРИОНа живая. */
    @GameTest(template = "empty", batch = BATCH)
    public static void machinesOnlyWithArmy(GameTestHelper h) {
        with(h, 4, List.of("m|kill|4|vivacore:*|4|40", "z|kill|1|minecraft:zombie|6|8"), () -> {
            MinecraftServer server = h.getLevel().getServer();
            boolean was = VivaConfig.ARMY_ENABLED.get();
            try {
                for (boolean on : new boolean[] {false, true}) {
                    VivaConfig.ARMY_ENABLED.set(on);
                    Orders.testDay++;
                    boolean hunt = Orders.today(server).stream().anyMatch(o -> o.id().equals("m"));
                    h.assertTrue(hunt == dev.rezus.vivacore.army.Army.isActive(server), "армия включена: " + on + ", заказ на машины: " + hunt);
                    h.assertTrue(Orders.today(server).stream().anyMatch(o -> o.id().equals("z")), "обычный заказ есть всегда");
                }
            } finally {
                VivaConfig.ARMY_ENABLED.set(was);
            }
        });
    }

    /** Принести: предметы забираются один раз, счёт и лимит монет — у игрока; новый день — снова. */
    @GameTest(template = "empty", batch = BATCH)
    public static void bringOncePerDay(GameTestHelper h) {
        with(h, 1, List.of("a|bring|1|minecraft:bread|8|20", "b|bring|1|#minecraft:logs|4|20"), () -> {
            ServerPlayer p = TestPlayers.player(h), other = TestPlayers.player(h);
            p.getInventory().add(new ItemStack(Items.BREAD, 20));
            p.getInventory().add(new ItemStack(Items.OAK_LOG, 2));
            Orders.press(p, "a");
            Orders.press(p, "a");
            h.assertTrue(p.getInventory().countItem(Items.BREAD) == 12 && Orders.total(p) == 1, "сдан один раз");
            Orders.press(p, "b");
            h.assertTrue(Orders.total(p) == 1 && p.getInventory().countItem(Items.OAK_LOG) == 2, "двух брёвен мало");
            p.getInventory().add(new ItemStack(Items.BIRCH_LOG, 3));
            Orders.press(p, "b");
            h.assertTrue(Orders.total(p) == 2 && p.getInventory().countItem(Items.OAK_LOG) + p.getInventory().countItem(Items.BIRCH_LOG) == 1, "брёвна по тегу");
            boolean coins = ModList.get().isLoaded("numismatics");
            int cap = VivaConfig.ordersDailyCoins().getFirst();
            h.assertTrue(Orders.progress(p).coins() == (coins ? Math.min(cap, 40) : 0), "лимит монет: " + Orders.progress(p).coins());
            h.assertTrue(Orders.total(other) == 0 && Orders.progress(other).done().isEmpty(), "у другого игрока — свой счёт");
            var saved = OrderProgress.CODEC.encodeStart(NbtOps.INSTANCE, p.getData(OrdersRegistry.PROGRESS)).getOrThrow();
            h.assertTrue(OrderProgress.CODEC.parse(NbtOps.INSTANCE, saved).getOrThrow().equals(p.getData(OrdersRegistry.PROGRESS)), "хранение");
            Orders.testDay++;
            Orders.press(p, "a");
            h.assertTrue(Orders.total(p) == 3 && Orders.progress(p).done().size() == 1, "новый день — снова, счёт растёт");
        });
    }

    /**
     * Шпоры за заказ лежат в инвентаре настоящими монетами Numismatics — и у выживающего, и в творческом режиме
     * (проверка Батыра 21.12, п. 1; номера в «09 Тесты» нет). Без Numismatics — только запись в счёте.
     */
    @GameTest(template = "empty", batch = BATCH)
    public static void coinsReachInventory(GameTestHelper h) {
        with(h, 1, List.of("c|bring|1|minecraft:bread|1|27"), () -> {
            boolean coins = ModList.get().isLoaded("numismatics");
            for (GameType mode : List.of(GameType.SURVIVAL, GameType.CREATIVE)) {
                ServerPlayer p = TestPlayers.player(h);
                p.setGameMode(mode);
                p.getInventory().add(new ItemStack(Items.BREAD, 1));
                Orders.press(p, "c");
                h.assertTrue(Orders.total(p) == 1, mode + ": заказ сдан");
                int got = 0;
                for (int i = 0; i < ShopEntry.COINS.length; i++) {
                    var item = BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("numismatics", ShopEntry.COINS[i]));
                    if (item != Items.AIR) got += p.getInventory().countItem(item) * ShopEntry.COIN_VALUES[i];
                }
                h.assertTrue(got == (coins ? 27 : 0), mode + ": в инвентаре монет на " + got + " шп.");
            }
        });
    }

    /** Заказ «поставь» (21.12): считаются блоки нужного вида, лишние уже не подарок; сдан — плюс к репутации. Номера нет. */
    @GameTest(template = "empty", batch = BATCH)
    public static void placeOrder(GameTestHelper h) {
        with(h, 1, List.of("p|place|1|minecraft:hay_block|2|10"), () -> {
            ServerPlayer p = TestPlayers.player(h);
            var hay = net.minecraft.world.level.block.Blocks.HAY_BLOCK.defaultBlockState();
            h.assertFalse(Orders.placed(p, net.minecraft.world.level.block.Blocks.STONE.defaultBlockState()), "не тот блок");
            h.assertTrue(Orders.placed(p, hay) && Orders.placed(p, hay), "два стога — подарки");
            h.assertFalse(Orders.placed(p, hay), "третий уже не в счёт");
            int rep = dev.rezus.vivacore.village.Reputation.get(p);
            Orders.press(p, "p");
            h.assertTrue(Orders.total(p) == 1, "сдан");
            h.assertTrue(dev.rezus.vivacore.village.Reputation.get(p) == Math.min(100, rep + VivaConfig.REPUTATION_ORDER.get()), "плюс к репутации");
        });
    }

    /**
     * Подарки (геймдизайнер, 21.12): сверх обычных заказов, один в день, каждый раз за игру; поставленное не сгорает с новым днём;
     * у другого игрока — свои; закрытые стадией не предлагаются; «чужаку» — нет. Номера нет.
     */
    @GameTest(template = "empty", batch = BATCH)
    public static void giftOncePerGame(GameTestHelper h) {
        with(h, 1, List.of("a|bring|1|minecraft:bread|1|1", "b|bring|1|minecraft:coal|1|1", "c|bring|1|minecraft:stick|1|1", "d|bring|1|minecraft:apple|1|1",
                "g1|place|1|minecraft:hay_block|2|1", "g2|place|1|minecraft:hay_block|2|1", "g3|place|2|minecraft:hay_block|1|1"), () -> {
            ServerPlayer p = TestPlayers.player(h), other = TestPlayers.player(h);
            var hay = net.minecraft.world.level.block.Blocks.HAY_BLOCK.defaultBlockState();
            java.util.Set<String> given = new java.util.HashSet<>();
            for (int n = 1; n <= 2; n++) {
                Order gift = Orders.gift(p);
                h.assertTrue(gift != null && gift.stage() == 1 && given.add(gift.id()), "новый подарок стадии 1: " + gift);
                h.assertTrue(Orders.today(p).size() == VivaConfig.ordersPerDay() + 1 && Orders.today(p).getLast().equals(gift), "пятым, сверх набора");
                h.assertTrue(Orders.placed(p, hay), "первый блок");
                Orders.testDay++;
                h.assertTrue(gift.equals(Orders.gift(p)) && Orders.progress(p).placed().get(gift.id()) == 1, "новый день — начатый подарок тот же");
                h.assertTrue(Orders.placed(p, hay) && !Orders.placed(p, hay), "второй — да, третий — нет");
                Orders.press(p, gift.id());
                Orders.press(p, gift.id());
                h.assertTrue(Orders.total(p) == n && gift.equals(Orders.gift(p)), "сдан один раз; второго сегодня нет");
                h.assertFalse(Orders.placed(p, hay), "и не засчитывается");
                Orders.testDay++;
            }
            var saved = OrderProgress.CODEC.encodeStart(NbtOps.INSTANCE, p.getData(OrdersRegistry.PROGRESS)).getOrThrow();
            h.assertTrue(OrderProgress.CODEC.parse(NbtOps.INSTANCE, saved).getOrThrow().equals(p.getData(OrdersRegistry.PROGRESS)), "хранение");
            ((net.minecraft.nbt.CompoundTag) saved).remove("given");
            ((net.minecraft.nbt.CompoundTag) saved).remove("placed");
            h.assertTrue(OrderProgress.CODEC.parse(NbtOps.INSTANCE, saved).getOrThrow().total() == 2, "прежнее сохранение читается");
            for (int i = 0; i < 10; i++, Orders.testDay++) h.assertTrue(Orders.gift(p) == null && Orders.today(p).size() == VivaConfig.ordersPerDay(), "всё подарено");
            h.assertTrue(Orders.gift(other) != null, "у другого игрока — свои");
            int rep = dev.rezus.vivacore.village.Reputation.get(other);
            dev.rezus.vivacore.village.Reputation.set(other.server, other.getUUID(), 10);
            h.assertTrue(Orders.today(other).isEmpty(), "«чужаку» ни заказов, ни подарка");
            dev.rezus.vivacore.village.Reputation.set(other.server, other.getUUID(), 20);
            h.assertTrue(Orders.today(other).size() == VivaConfig.ordersPerDay(), "«холодно» — на один обычный меньше, подарок есть");
            dev.rezus.vivacore.village.Reputation.set(other.server, other.getUUID(), rep);
            ServerStage.set(p.server, 2);
            h.assertTrue(Orders.gift(p) != null && Orders.gift(p).id().equals("g3"), "стадия 2 — новый подарок");
        });
    }

    /** Подарки в уже созданном конфиге: дописаны один раз по своим стадиям; убранная руками строка не возвращается. Номера нет. */
    @GameTest(template = "empty", batch = "design_migration")
    public static void giftsAddedToOldConfig(GameTestHelper h) {
        List<? extends String> was = VivaConfig.ORDERS_POOL.get();
        List<String> gifts = VivaConfig.ORDERS_POOL.getDefault().stream().filter(x -> x.startsWith("gift_")).map(String::valueOf).toList();
        List<String> old = VivaConfig.ORDERS_POOL.getDefault().stream().filter(x -> !x.startsWith("gift_")).map(String::valueOf).toList();
        try {
            VivaConfig.ORDERS_POOL.set(old);
            VivaConfig.giftsMigrationForTests(false);
            h.assertTrue(VivaConfig.migrateForTests(), "перенос сработал");
            List<? extends String> now = VivaConfig.ORDERS_POOL.get();
            h.assertTrue(gifts.size() == 10 && now.containsAll(gifts) && now.size() == old.size() + 10, "все десять: " + now);
            h.assertTrue(now.stream().filter(x -> !x.startsWith("gift_")).toList().equals(old), "остальное на месте");
            h.assertTrue(now.stream().map(x -> Order.parse(x).stage()).sorted().toList().equals(now.stream().map(x -> Order.parse(x).stage()).toList()), "по стадиям");
            List<String> less = new java.util.ArrayList<>(now);
            less.removeIf(x -> x.startsWith("gift_moon"));
            VivaConfig.ORDERS_POOL.set(less);
            VivaConfig.migrateForTests();
            h.assertTrue(VivaConfig.ORDERS_POOL.get().equals(less), "убранное руками не вернулось");
        } finally {
            VivaConfig.giftsMigrationForTests(true);
            VivaConfig.ORDERS_POOL.set(was);
        }
        h.succeed();
    }

    /** Охота: считаются только мобы из заказа и только убитые игроком. */
    @GameTest(template = "empty", batch = BATCH)
    public static void huntCounts(GameTestHelper h) {
        with(h, 1, List.of("k|kill|1|minecraft:zombie|2|8"), () -> {
            ServerPlayer p = TestPlayers.player(h);
            Orders.press(p, "k");
            kill(h, p, EntityType.ZOMBIE);
            kill(h, p, EntityType.SPIDER);
            h.assertTrue(Orders.progress(p).count().get("k") == 1, "зомби — да, паук — нет");
            Orders.press(p, "k");
            h.assertTrue(Orders.total(p) == 0, "рано");
            kill(h, p, EntityType.ZOMBIE);
            kill(h, p, EntityType.ZOMBIE);
            Orders.press(p, "k");
            h.assertTrue(Orders.total(p) == 1 && Orders.progress(p).count().get("k") == 2, "сдано");
        });
    }

    private static void kill(GameTestHelper h, ServerPlayer p, EntityType<? extends LivingEntity> type) {
        LivingEntity e = type.create(h.getLevel());
        e.setPos(p.position());
        h.getLevel().addFreshEntity(e);
        e.hurt(h.getLevel().damageSources().playerAttack(p), 1000);
        e.discard();
    }

    /** Посылка: одна на руках, далеко — не сдать, на месте — сдана; вчерашняя пропадает. */
    @GameTest(template = "empty", batch = BATCH)
    public static void parcelDelivered(GameTestHelper h) {
        with(h, 1, List.of("d|deliver|1|point:test|1|6", "x|deliver|1|point:nowhere|1|6"), () -> {
            MinecraftServer server = h.getLevel().getServer();
            ServerPlayer p = TestPlayers.player(h);
            BlockPos far = p.blockPosition().offset(500, 0, 0);
            OrdersData.get(server).points.put("test", far);
            h.assertTrue(Orders.today(server).size() == 1, "точки нет — заказа нет");
            Orders.press(p, "d");
            Orders.press(p, "d");
            h.assertTrue(p.getInventory().countItem(OrdersRegistry.PARCEL.get()) == 1, "вторую не дают");
            ItemStack parcel = p.getInventory().items.stream().filter(s -> s.is(OrdersRegistry.PARCEL.get())).findFirst().orElseThrow();
            p.getInventory().clearContent();
            p.setItemInHand(InteractionHand.MAIN_HAND, parcel);
            p.gameMode.useItem(p, p.serverLevel(), p.getMainHandItem(), InteractionHand.MAIN_HAND);
            h.assertTrue(!p.getMainHandItem().isEmpty() && Orders.total(p) == 0, "далеко");
            OrdersData.get(server).points.put("test", p.blockPosition().offset(10, 0, 0));
            p.gameMode.useItem(p, p.serverLevel(), p.getMainHandItem(), InteractionHand.MAIN_HAND);
            h.assertTrue(p.getInventory().countItem(OrdersRegistry.PARCEL.get()) == 0 && Orders.total(p) == 1, "доставлена");
            Orders.testDay++;
            Orders.press(p, "d");
            Orders.testDay++;
            ItemStack old = p.getInventory().items.stream().filter(s -> s.is(OrdersRegistry.PARCEL.get())).findFirst().orElseThrow();
            Orders.deliver(p, old);
            h.assertTrue(old.isEmpty() && Orders.total(p) == 1, "вчерашняя — пропала");
            OrdersData.get(server).points.remove("test");
        });
    }

    /** Монеты и автомат магазина открыты с первой стадии, свой автомат игрока — нет (номер «09 Тесты» — магазин, задача 19). */
    @GameTest(template = "empty", batch = BATCH)
    public static void coinsFromStageOne(GameTestHelper h) {
        for (String i : List.of("spur", "bevel", "sprocket", "cog", "crown", "sun", "creative_vendor")) {
            h.assertTrue(ItemStages.configStage(ResourceLocation.parse("numismatics:" + i)) == 1, i);
        }
        h.assertTrue(VivaConfig.KNOWLEDGE_ITEM_STAGES.getDefault().contains("numismatics=ponimanie"), "свой автомат — стадия 4");
        h.succeed();
    }
}
