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
        int longFrom = VivaConfig.ordersLongFrom();
        VivaConfig.ORDERS_LONG_FROM_TEST.accept(60000000); // площадки тестов далеко от спавна: посылки здесь обычные, на день
        var far = new java.util.LinkedHashMap<>(OrdersData.get(server).far);
        OrdersData.get(server).far.clear();
        try {
            body.run();
        } finally {
            Orders.testDay = null;
            VivaConfig.ORDERS_POOL.set(before);
            ServerStage.set(server, was);
            OrdersData.get(server).day = -1;
            OrdersData.get(server).far.clear();
            OrdersData.get(server).far.putAll(far);
            VivaConfig.ORDERS_LONG_FROM_TEST.accept(longFrom);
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
            h.assertTrue(a.size() == Orders.perDay(server) && a.stream().allMatch(o -> o.stage() <= 3) && a.stream().anyMatch(o -> o.stage() == 3),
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
                Orders.testDay++; // доска общая: сданный сегодня заказ второму игроку не сдать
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
            h.assertTrue(p.getData(dev.rezus.vivacore.VivaRegistries.ZHIVA_BOND).deeds() == 1, "сданный заказ — дело для подарка Живы");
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
                h.assertTrue(Orders.today(p).size() == Orders.today(p.server).size() + 1 && Orders.today(p).getLast().equals(gift), "пятым, сверх набора");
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
            for (int i = 0; i < 10; i++, Orders.testDay++) h.assertTrue(Orders.gift(p) == null && Orders.today(p).size() == Orders.today(p.server).size(), "всё подарено");
            h.assertTrue(Orders.gift(other) != null, "у другого игрока — свои");
            int rep = dev.rezus.vivacore.village.Reputation.get(other);
            dev.rezus.vivacore.village.Reputation.set(other.server, other.getUUID(), 10);
            h.assertTrue(Orders.today(other).isEmpty(), "«чужаку» ни заказов, ни подарка");
            dev.rezus.vivacore.village.Reputation.set(other.server, other.getUUID(), 20);
            h.assertTrue(Orders.today(other).size() == Orders.today(other.server).size(), "«холодно» — на один обычный меньше, подарок есть");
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

    /**
     * Общая доска (решение Батыра, 23.12): двое сдают один заказ — в тот же тик засчитан первому, у второго «сдал <ник>», вещи при нём;
     * охоту второго больше не считают, его посылка пропадает с понятной строкой; перезапуск помнит, новый день — всё открыто. Репутация — с пределом.
     */
    @GameTest(template = "empty", batch = BATCH)
    public static void sharedBoard(GameTestHelper h) {
        with(h, 1, List.of("a|bring|1|minecraft:bread|1|5", "b|bring|1|minecraft:coal|1|5", "c|bring|1|minecraft:stick|1|5",
                "k|kill|1|minecraft:zombie|1|5", "post|deliver|1|point:shared|1|5"), () -> {
            MinecraftServer server = h.getLevel().getServer();
            ServerPlayer p = TestPlayers.player(h), q = TestPlayers.player(h);
            OrdersData.get(server).points.put("shared", p.blockPosition());
            int cap = VivaConfig.REPUTATION_ORDER_PER_DAY.get();
            try {
                h.assertTrue(VivaConfig.ordersShared() && Orders.today(server).size() == 5, "общая доска по умолчанию: " + Orders.today(server));
                int repP = dev.rezus.vivacore.village.Reputation.get(p), repQ = dev.rezus.vivacore.village.Reputation.get(q);
                p.getInventory().add(new ItemStack(net.minecraft.world.item.Items.BREAD));
                q.getInventory().add(new ItemStack(net.minecraft.world.item.Items.BREAD));
                Orders.press(p, "a");
                Orders.press(q, "a"); // тот же тик
                h.assertTrue(Orders.done(p).contains("a") && !Orders.done(q).contains("a"), "засчитан первому");
                h.assertTrue(q.getInventory().countItem(net.minecraft.world.item.Items.BREAD) == 1 && !Orders.handIn(q, "a"), "у второго хлеб при нём, сдать нельзя");
                String name = p.getGameProfile().getName();
                var row = Orders.state(q, false).rows().stream().filter(r -> r.id().equals("a")).findFirst().orElseThrow();
                h.assertTrue(row.done() && row.by().equals(name), "у второго — «сдал " + name + "»: " + row);
                var own = Orders.state(p, false).rows().stream().filter(r -> r.id().equals("a")).findFirst().orElseThrow();
                h.assertTrue(own.done() && own.by().isEmpty(), "у сдавшего — просто «сдано»");
                h.assertTrue(dev.rezus.vivacore.village.Reputation.get(q) == repQ, "второму репутации нет");
                // охота: первый закончил — второму больше не считают
                Orders.press(q, "post"); // посылку второй взял раньше
                kill(h, p, EntityType.ZOMBIE);
                Orders.press(p, "k");
                kill(h, q, EntityType.ZOMBIE);
                h.assertTrue(Orders.done(p).contains("k") && Orders.progress(q).count().getOrDefault("k", 0) == 0, "охоту второго не считают");
                // посылка: первый донёс свою, у второго — пропала с понятной строкой
                Orders.press(p, "post");
                ItemStack mine = p.getInventory().items.stream().filter(x -> x.is(OrdersRegistry.PARCEL.get())).findFirst().orElseThrow();
                Orders.deliver(p, mine);
                ItemStack theirs = q.getInventory().items.stream().filter(x -> x.is(OrdersRegistry.PARCEL.get())).findFirst().orElseThrow();
                Orders.deliver(q, theirs);
                h.assertTrue(Orders.done(p).contains("post") && theirs.isEmpty() && !Orders.done(q).contains("post"), "чужая посылка пропала");
                // предел репутации за заказы: 3 заказа по 2 — набрано не больше 4
                h.assertTrue(dev.rezus.vivacore.village.Reputation.get(p) - repP == Math.min(3 * VivaConfig.REPUTATION_ORDER.get(), cap > 0 ? cap : Integer.MAX_VALUE),
                        "предел репутации за день: +" + (dev.rezus.vivacore.village.Reputation.get(p) - repP));
                // перезапуск
                var reg = server.registryAccess();
                server.overworld().getDataStorage().set(OrdersData.ID, OrdersData.load(OrdersData.get(server).save(new CompoundTag(), reg), reg));
                h.assertTrue(name.equals(Orders.takenBy(q, "a")) && Orders.takenBy(p, "a") == null, "перезапуск помнит, кто сдал");
                // новый день — новый набор, всё открыто; репутация снова растёт
                Orders.testDay++;
                h.assertTrue(Orders.today(server).stream().allMatch(o -> Orders.takenBy(q, o.id()) == null), "новый день — заказы открыты");
                int before = dev.rezus.vivacore.village.Reputation.get(q);
                q.getInventory().add(new ItemStack(net.minecraft.world.item.Items.COAL));
                q.getInventory().add(new ItemStack(net.minecraft.world.item.Items.STICK));
                Orders.press(q, Orders.today(server).stream().anyMatch(o -> o.id().equals("b")) ? "b" : "c");
                h.assertTrue(dev.rezus.vivacore.village.Reputation.get(q) > before || before >= VivaConfig.REPUTATION_MAX.get(), "новый день — репутация за заказ снова есть");
                // доска не общая — как раньше: каждый сдаёт свой
                VivaConfig.ORDERS_SHARED_TEST.accept(false);
                Orders.testDay++;
                for (ServerPlayer x : List.of(p, q)) for (var item : List.of(net.minecraft.world.item.Items.BREAD, net.minecraft.world.item.Items.COAL, net.minecraft.world.item.Items.STICK))
                    x.getInventory().add(new ItemStack(item));
                // «Свои» видят на один заказ меньше: берём тот, что виден обоим
                String both = Orders.today(q).stream().filter(o -> o.type() == Order.Type.BRING && Orders.today(p).contains(o)).findFirst().orElseThrow().id();
                Orders.press(p, both);
                Orders.press(q, both);
                h.assertTrue(Orders.done(p).contains(both) && Orders.done(q).contains(both), "выключено — каждый сдаёт свой");
            } finally {
                VivaConfig.ORDERS_SHARED_TEST.accept(true);
                OrdersData.get(server).points.remove("shared");
            }
        });
    }

    /**
     * Набор общей доски (геймдизайнер, 23.12): своей стадии — не больше половины её пула, разных не хватает — доска короче, без повторов;
     * просьба соседа, который ещё не пришёл, на доску не попадает.
     */
    @GameTest(template = "empty", batch = BATCH)
    public static void sharedRoll(GameTestHelper h) {
        with(h, 2, List.of("s1|bring|2|minecraft:bread|1|5", "s2|bring|2|minecraft:coal|1|5", "s3|bring|2|minecraft:stick|1|5", "s4|bring|2|minecraft:apple|1|5",
                "s5|bring|2|minecraft:dirt|1|5", "s6|bring|2|minecraft:sand|1|5", "o1|bring|1|minecraft:clay_ball|1|5", "o2|bring|1|minecraft:flint|1|5"), () -> {
            MinecraftServer server = h.getLevel().getServer();
            var was = Orders.authorHere;
            try {
                List<Order> a = Orders.today(server);
                long own = a.stream().filter(o -> o.stage() == 2).count();
                h.assertTrue(own == 3 && a.size() == 5 && a.stream().distinct().count() == a.size(), "своей стадии 3 из 6, всего 5 без повторов: " + a);
                Orders.testDay++;
                List<Order> b = Orders.today(server);
                h.assertTrue(b.stream().filter(o -> o.stage() == 2).noneMatch(a::contains), "назавтра — другие три своей стадии: " + b + " после " + a);
                Orders.authorHere = (s, id) -> !id.equals("o1"); // автор «o1» ещё не пришёл
                Orders.testDay++;
                h.assertTrue(Orders.today(server).stream().noneMatch(o -> o.id().equals("o1")), "просьба того, кого нет в деревне");
            } finally {
                Orders.authorHere = was;
            }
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

    private static OrdersNetwork.Row row(ServerPlayer p, String id) {
        return Orders.state(p, false).rows().stream().filter(r -> r.id().equals(id)).findFirst().orElse(null);
    }

    private static ItemStack parcel(ServerPlayer p) {
        return p.getInventory().items.stream().filter(s -> s.is(OrdersRegistry.PARCEL.get())).findFirst().orElse(ItemStack.EMPTY);
    }

    private static int parcels(ServerPlayer p) {
        return p.getInventory().countItem(OrdersRegistry.PARCEL.get());
    }

    /**
     * Дальняя посылка (Мыслитель, 23.12): взяли — ждут пять дней поверх новых наборов; потерял — дают ещё; двое взяли — засчитана первому,
     * второй раз не сдать; перезапуск помнит; срок вышел — пропала. Ближняя — как раньше, на день.
     */
    @GameTest(template = "empty", batch = BATCH)
    public static void farParcel(GameTestHelper h) {
        with(h, 1, List.of("far|deliver|1|point:far|1|6", "near|deliver|1|point:near|1|5", "a|bring|1|minecraft:bread|1|5"), () -> {
            MinecraftServer server = h.getLevel().getServer();
            ServerPlayer p = TestPlayers.player(h), q = TestPlayers.player(h);
            BlockPos spawn = server.overworld().getSharedSpawnPos(), lab = spawn.offset(20000, 0, 0);
            OrdersData.get(server).points.put("far", lab);
            OrdersData.get(server).points.put("near", spawn.offset(100, 0, 0));
            VivaConfig.ORDERS_LONG_FROM_TEST.accept(3000);
            int days = VivaConfig.ordersLongDays();
            try {
                h.assertTrue(days == 5 && row(p, "far").days() == 5 && row(p, "near").days() == 0 && row(p, "a").days() == 0, "пять дней — только у дальней: " + row(p, "far"));
                // никто не взял — уходит с доски вместе с набором, срок не идёт
                Orders.testDay++;
                h.assertTrue(row(p, "far").days() == 5 && OrdersData.get(server).far.isEmpty(), "не взята — срок не идёт");
                Orders.press(p, "far");
                Orders.press(p, "near");
                h.assertTrue(parcels(p) == 2 && row(p, "far").have() == 1, "взяты обе");
                // смена дня: ближняя пропала, дальняя на доске, одна и с меньшим сроком
                Orders.testDay++;
                h.assertTrue(row(p, "far").days() == 4 && row(p, "far").have() == 1 && !row(p, "far").done(), "на второй день: " + row(p, "far"));
                h.assertTrue(Orders.today(server).stream().filter(o -> o.id().equals("far")).count() == 1, "на доске одна");
                h.assertTrue(row(q, "far").have() == 0 && row(q, "far").days() == 4, "второй её видит, но ещё не брал: " + row(q, "far"));
                ItemStack near = p.getInventory().items.stream().filter(s -> ParcelItem.tag(s).getString("order").equals("near")).findFirst().orElseThrow();
                Orders.deliver(p, near);
                h.assertTrue(near.isEmpty() && Orders.total(p) == 0 && parcels(p) == 1, "ближняя опоздала, дальняя цела");
                Orders.deliver(p, parcel(p));
                h.assertTrue(parcels(p) == 1 && Orders.total(p) == 0, "издалека не сдать");
                // при себе — вторую не дают; потерял — дают
                Orders.press(p, "far");
                h.assertTrue(parcels(p) == 1, "вторую не дают");
                ItemStack lost = parcel(p).copy();
                p.getInventory().clearContent();
                Orders.press(p, "far");
                h.assertTrue(parcels(p) == 1, "потерял — дали ещё");
                // второй берёт ту же; срок общий
                Orders.testDay++;
                Orders.press(q, "far");
                h.assertTrue(parcels(q) == 1 && row(q, "far").days() == 3 && row(p, "far").days() == 3, "срок общий: " + row(q, "far"));
                // перезапуск
                var reg = server.registryAccess();
                server.overworld().getDataStorage().set(OrdersData.ID, OrdersData.load(OrdersData.get(server).save(new CompoundTag(), reg), reg));
                h.assertTrue(row(p, "far").have() == 1 && row(q, "far").have() == 1 && row(p, "far").days() == 3, "перезапуск помнит: " + row(p, "far"));
                // первый донёс через новый набор
                Orders.testDay++;
                p.setPos(lab.getX(), 100, lab.getZ());
                q.setPos(lab.getX(), 100, lab.getZ());
                Orders.deliver(p, parcel(p));
                h.assertTrue(Orders.total(p) == 1 && parcels(p) == 0, "донёс — засчитано");
                h.assertTrue(row(p, "far").done() && row(p, "far").by().isEmpty() && row(p, "far").days() == 0, "у него — «сдано»: " + row(p, "far"));
                h.assertTrue(row(q, "far").done() && row(q, "far").by().equals(p.getGameProfile().getName()), "у второго — кто сдал: " + row(q, "far"));
                Orders.deliver(p, lost);
                h.assertTrue(lost.isEmpty() && Orders.total(p) == 1, "нашёл потерянную — второй раз не платят");
                Orders.press(p, "far");
                Orders.press(q, "far");
                h.assertTrue(parcels(p) == 0 && parcels(q) == 1, "после сдачи новую не дают");
                server.overworld().getDataStorage().set(OrdersData.ID, OrdersData.load(OrdersData.get(server).save(new CompoundTag(), reg), reg));
                Orders.testDay++;
                h.assertTrue(row(p, "far") == null && row(q, "far") == null, "назавтра сданной на доске нет, и заново она не выпала");
                Orders.deliver(q, parcel(q));
                h.assertTrue(parcels(q) == 0 && Orders.total(q) == 0, "второй опоздал: посылка пропала, не засчитано");
                // срок вышел: просьба выпадает заново, старая посылка не подходит
                Orders.testDay++;
                h.assertTrue(row(p, "far") != null && row(p, "far").days() == 5 && !row(p, "far").done() && row(p, "far").have() == 0, "заново: " + row(p, "far"));
                Orders.press(p, "far");
                Orders.testDay += 4;
                h.assertTrue(row(p, "far").days() == 1, "последний день: " + row(p, "far"));
                Orders.testDay++;
                Orders.deliver(p, parcel(p));
                h.assertTrue(parcels(p) == 0 && Orders.total(p) == 1, "срок вышел — пропала");
                // время мира отмотали назад — срок не вырос
                Orders.press(p, "far");
                Orders.testDay -= 500;
                h.assertTrue(row(p, "far").days() == 5, "время назад: " + row(p, "far"));
                // доска не общая — каждый сдаёт свою, по разу
                VivaConfig.ORDERS_SHARED_TEST.accept(false);
                Orders.press(q, "far");
                Orders.testDay++;
                Orders.deliver(p, parcel(p));
                h.assertTrue(Orders.total(p) == 2 && !row(q, "far").done(), "не общая: второй ещё несёт");
                Orders.testDay++;
                h.assertTrue(row(p, "far") == null && row(q, "far").days() == 3, "не общая: сдавшему больше не нужна, второму — да");
                Orders.deliver(q, parcel(q));
                h.assertTrue(Orders.total(q) == 1, "не общая: и второй сдал");
            } finally {
                VivaConfig.ORDERS_SHARED_TEST.accept(true);
                OrdersData.get(server).points.remove("far");
                OrdersData.get(server).points.remove("near");
            }
        });
    }

    /** Готовый конфиг (23.12): заказы стадий 2–5 и детали машин в лавке дописываются один раз, свои строки остаются. */
    @GameTest(template = "empty", batch = BATCH)
    public static void launchMigration(GameTestHelper h) {
        List<? extends String> pool = VivaConfig.ORDERS_POOL.get(), shop = VivaConfig.SHOP_ENTRIES.get(), story = VivaConfig.STORY_TABLE.get();
        try {
            VivaConfig.launchMigrationForTests(false);
            VivaConfig.STORY_TABLE.set(List.of("4|50|army|", "4|55|boss:mech_titan|"));
            VivaConfig.ORDERS_POOL.set(List.of("fish|bring|1|#minecraft:fishes|3|1", "own|bring|1|minecraft:dirt|1|1"));
            VivaConfig.SHOP_ENTRIES.set(List.of("sell|minecraft:andesite|64|4|8", "sell|vivacore:servo|4|99|2", "buy|minecraft:bone|32|2|1"));
            h.assertTrue(VivaConfig.migrateForTests(), "перенос идёт");
            h.assertTrue(VivaConfig.STORY_TABLE.get().equals(List.of("4|50|army|", "4|55|boss:mech_titan|boss:mech_titan")), "Джауза приходит снова: " + VivaConfig.STORY_TABLE.get());
            List<? extends String> now = VivaConfig.ORDERS_POOL.get(), goods = VivaConfig.SHOP_ENTRIES.get();
            h.assertTrue(now.contains("fish|bring|1|#minecraft:fishes|3|1") && now.contains("own|bring|1|minecraft:dirt|1|1"), "свои строки остались");
            h.assertTrue(now.stream().filter(x -> x.startsWith("fish|")).count() == 1 && now.stream().anyMatch(x -> x.startsWith("three_knocks|")), "дописаны недостающие: " + now.size());
            h.assertTrue(goods.contains("sell|vivacore:servo|4|99|2") && goods.stream().anyMatch(x -> x.startsWith("sell|vivacore:armor_plate|")) && goods.stream().anyMatch(x -> x.startsWith("sell|minecraft:totem_of_undying|"))
                    && goods.get(goods.size() - 1).startsWith("buy|"), "лавка: " + goods);
            VivaConfig.ORDERS_POOL.set(List.of("own|bring|1|minecraft:dirt|1|1"));
            VivaConfig.migrateForTests();
            h.assertTrue(VivaConfig.ORDERS_POOL.get().size() == 1, "второй раз не дописывает");
        } finally {
            VivaConfig.launchMigrationForTests(true);
            VivaConfig.STORY_TABLE.set(story);
            VivaConfig.ORDERS_POOL.set(pool);
            VivaConfig.SHOP_ENTRIES.set(shop);
        }
        h.succeed();
    }

    /** Ящик снабжения: внутри что-то есть, а сам ящик — только шёлковым касанием, иначе он был бы бесконечным. */
    @GameTest(template = "empty", batch = BATCH)
    public static void supplyCrateHasLoot(GameTestHelper h) {
        var level = h.getLevel();
        var crate = dev.rezus.vivacore.orion.block.OrionBlocks.SUPPLY_CRATE.get();
        boolean diary = false; // дневники экипажа больше взять негде: сундуков с ними в постройках нет
        for (int n = 0; n < 60; n++) {
            var drops = net.minecraft.world.level.block.Block.getDrops(crate.defaultBlockState(), level, h.absolutePos(net.minecraft.core.BlockPos.ZERO), null);
            h.assertTrue(!drops.isEmpty() && drops.stream().noneMatch(s -> s.is(crate.asItem())), "ящик: " + drops);
            diary |= drops.stream().anyMatch(s -> s.is(dev.rezus.vivacore.journal.JournalItems.CREW_DIARY.get()));
        }
        h.assertTrue(diary, "в ящиках нет дневников экипажа");
        var axe = new ItemStack(net.minecraft.world.item.Items.IRON_AXE);
        axe.enchant(level.registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.ENCHANTMENT)
                .getOrThrow(net.minecraft.world.item.enchantment.Enchantments.SILK_TOUCH), 1);
        var silk = net.minecraft.world.level.block.Block.getDrops(crate.defaultBlockState(), level, h.absolutePos(net.minecraft.core.BlockPos.ZERO), null, null, axe);
        h.assertTrue(silk.size() == 1 && silk.get(0).is(crate.asItem()), "шёлк: " + silk);
        h.succeed();
    }

    /** У каждой детали машин есть рецепт (с Chromeware — сильные импланты; без него — ключ, щит и очистка заражённых). */
    @GameTest(template = "empty", batch = BATCH)
    public static void machinePartsAreUsed(GameTestHelper h) {
        boolean chrome = ModList.get().isLoaded("chromeware");
        java.util.Set<net.minecraft.world.item.Item> used = new java.util.HashSet<>();
        for (var r : h.getLevel().getRecipeManager().getRecipes()) {
            List<net.minecraft.world.item.crafting.Ingredient> all = new java.util.ArrayList<>(r.value().getIngredients());
            if (r.value() instanceof com.simibubi.create.content.processing.sequenced.SequencedAssemblyRecipe s) {
                all.add(s.getIngredient());
                s.getSequence().forEach(x -> all.addAll(x.getRecipe().getIngredients()));
            }
            for (var i : all) for (ItemStack s : i.getItems()) used.add(s.getItem());
        }
        for (var i : dev.rezus.vivacore.orion.OrionItems.all()) {
            String id = BuiltInRegistries.ITEM.getKey(i.get()).getPath();
            if (id.equals("brass_key") || id.equals("code_note")) continue;
            boolean always = List.of("combat_chip", "armor_plate", "servo_infected", "armor_plate_infected").contains(id);
            h.assertTrue(used.contains(i.get()) || !chrome && !always, "деталь ни в одном рецепте: " + id);
            h.assertTrue(net.minecraft.locale.Language.getInstance().has("item.vivacore." + id + ".use"), "нет подсказки, для чего деталь: " + id);
        }
        // прежний рецепт Chromeware не остался рядом: каждый рецепт этих имплантов просит деталь
        if (chrome) for (String name : List.of("sandevistan", "mantis_blades", "cyberdeck", "second_heart", "zetatech_berserk", "gorilla_arms",
                "projectile_launch_system", "carapace", "optical_camo", "sandevistan_apogee")) {
            var implant = BuiltInRegistries.ITEM.get(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("chromeware", name));
            int found = 0;
            for (var r : h.getLevel().getRecipeManager().getRecipes()) {
                if (!r.value().getResultItem(h.getLevel().registryAccess()).is(implant)) continue;
                List<net.minecraft.world.item.crafting.Ingredient> all = new java.util.ArrayList<>(r.value().getIngredients());
                if (r.value() instanceof com.simibubi.create.content.processing.sequenced.SequencedAssemblyRecipe s) {
                    all.add(s.getIngredient());
                    s.getSequence().forEach(x -> all.addAll(x.getRecipe().getIngredients()));
                }
                h.assertTrue(all.stream().anyMatch(i -> java.util.Arrays.stream(i.getItems())
                        .anyMatch(x -> BuiltInRegistries.ITEM.getKey(x.getItem()).getNamespace().equals("vivacore"))), "рецепт без детали: " + r.id());
                found++;
            }
            h.assertTrue(found > 0, "нет рецепта: " + name);
        }
        h.succeed();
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
