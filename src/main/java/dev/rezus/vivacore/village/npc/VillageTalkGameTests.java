package dev.rezus.vivacore.village.npc;

import dev.rezus.vivacore.VivaCore;
import dev.rezus.vivacore.gametest.TestPlayers;
import dev.rezus.vivacore.orders.Order;
import dev.rezus.vivacore.village.Builds;
import dev.rezus.vivacore.village.Reputation;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Р3: разговор с жителем — дружба, подарки, история и вещь на память, молчание чужака, автор просьбы, слова на каждый случай. */
@GameTestHolder(VivaCore.MOD_ID)
@PrefixGameTestTemplate(false)
public final class VillageTalkGameTests {
    private VillageTalkGameTests() {}

    private static final String BATCH = "village_talk";

    @net.minecraft.gametest.framework.AfterBatch(batch = "village_talk_bubbles")
    public static void afterBubbles(net.minecraft.server.level.ServerLevel level) {
        VillageLifeGameTests.after();
    }

    private static Resident fisher(GameTestHelper h) {
        for (int x = 0; x < 5; x++) for (int z = 0; z < 5; z++) h.setBlock(x, 0, z, Blocks.STONE);
        Resident r = Residents.spawn(h.getLevel(), "fisher", Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(2, 1, 2))), 0);
        r.setNoAi(true);
        return r;
    }

    /** Игрок «Свой»: жители с ним говорят. Новый игрок — новая дружба (у каждого свой uuid). */
    private static ServerPlayer own(GameTestHelper h) {
        ServerPlayer p = TestPlayers.player(h, new BlockPos(2, 1, 3));
        Reputation.add(p, 60 - Reputation.get(p), "тест");
        return p;
    }

    static String key(Component c) {
        return c.getContents() instanceof TranslatableContents t ? t.getKey() : "?";
    }

    /** Подарок раз в день; любимый — вдвое дружбы; на 3 сердцах — история и вещь на память, один раз. */
    @GameTest(template = "empty", batch = BATCH)
    public static void giftsMakeFriends(GameTestHelper h) {
        Resident r = fisher(h);
        ServerPlayer p = own(h);
        Friends f = Friends.get(h.getLevel().getServer());
        Friends.Bond b = f.bond(p.getUUID(), "fisher");
        p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.NAUTILUS_SHELL));
        String love = key(Talks.gift(p, r));
        h.assertTrue(love.startsWith("vivacore.resident.fisher.gift.love."), "раковина — любимое: " + love);
        h.assertTrue(b.points == 2 && p.getMainHandItem().isEmpty(), "очки " + b.points + ", раковину взял");
        p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.DIRT, 3));
        h.assertTrue(key(Talks.gift(p, r)).startsWith("vivacore.resident.fisher.gift.enough."), "второй подарок за день");
        h.assertTrue(p.getMainHandItem().getCount() == 3 && b.points == 2, "второй подарок не взят");
        b.giftDay = -1; // назавтра
        int three = ResidentConfig.get(ResidentConfig.FRIEND_HEARTS).get(2);
        b.points = three - 1;
        Component line = Talks.gift(p, r);
        h.assertTrue(b.points == three && b.hearts() == 3 && key(line).startsWith("vivacore.resident.fisher.gift.fine."), "обычный подарок: " + b.points);
        h.assertTrue(line.getSiblings().stream().anyMatch(c -> key(c).equals("vivacore.resident.fisher.story.3")), "на 3 сердцах — история: " + line);
        ItemStack keep = ItemStack.EMPTY;
        for (ItemStack s : p.getInventory().items) if (s.is(Builds.KEEPSAKE.get())) keep = s;
        h.assertTrue(!keep.isEmpty() && key(keep.get(DataComponents.ITEM_NAME)).equals("vivacore.resident.fisher.keepsake.3"), "вещь на память на 3 сердца");
        h.assertFalse(key(Talks.hello(p, r)).contains("story"), "история второй раз не звучит");
        h.assertTrue(key(Talks.hello(p, r)).startsWith("vivacore.resident.fisher.hello.friend."), "на 3 сердцах — как другу");
        h.succeed();
    }

    /** «Чужак» — молчит, вопросов нет. */
    @GameTest(template = "empty", batch = BATCH)
    public static void strangerGetsSilence(GameTestHelper h) {
        Resident r = fisher(h);
        ServerPlayer p = TestPlayers.player(h, new BlockPos(2, 1, 3));
        Reputation.add(p, 5 - Reputation.get(p), "тест");
        h.assertTrue(Talks.silent(p), "чужак не молчаливый: " + Reputation.level(p));
        h.assertTrue(key(Talks.hello(p, r)).startsWith("vivacore.resident.silent."), "чужаку — молчание: " + key(Talks.hello(p, r)));
        h.succeed();
    }

    /** У просьбы есть автор; сдал — автор рад: «спасибо» при встрече (один раз), «уже сделано» на вопрос о просьбе. */
    @GameTest(template = "empty", batch = BATCH)
    public static void orderHasAuthor(GameTestHelper h) {
        Resident r = fisher(h);
        ServerPlayer p = own(h);
        h.assertTrue("fisher".equals(Talks.author("fish")) && "elder".equals(Talks.author("coal")) && Talks.author("nobody") == null, "авторы заказов");
        Talks.orderDone(p, new Order("fish", Order.Type.BRING, 1, "minecraft:cod", 8, 2));
        Friends.Bond b = Friends.get(h.getLevel().getServer()).bond(p.getUUID(), "fisher");
        h.assertTrue(b.points == ResidentConfig.get(ResidentConfig.FRIEND_ORDER) && b.thanks, "дружба за просьбу");
        h.assertTrue(key(Talks.hello(p, r)).startsWith("vivacore.resident.fisher.order.thanks."), "первая встреча — спасибо");
        h.assertTrue(key(Talks.hello(p, r)).startsWith("vivacore.resident.fisher.hello."), "потом — обычное приветствие");
        h.assertTrue(key(Talks.order(p, r)).startsWith("vivacore.resident.fisher.order.done."), "о просьбе — уже сделано");
        h.succeed();
    }

    /** Просьбу можно сдать автору в лапы: не собрано — говорит, какая; собрано — забирает, благодарит сразу; потом — «уже сделано». */
    @GameTest(template = "empty", batch = BATCH)
    public static void orderGoesToAuthor(GameTestHelper h) {
        Resident r = fisher(h);
        ServerPlayer p = own(h);
        // id срочного заказа рыбака: в обычном наборе дня его не бывает, значит не столкнётся с настоящим заказом (как «fish»)
        Order fish = new Order("urgent_library_1", Order.Type.BRING, 1, "minecraft:cod", 4, 2);
        var was = dev.rezus.vivacore.orders.Orders.urgent;
        dev.rezus.vivacore.orders.Orders.urgent = x -> List.of(fish); // заказ дня, не трогая общий набор
        try {
            Component ask = Talks.order(p, r);
            h.assertTrue(key(ask).startsWith("vivacore.resident.fisher.order.ask.") && ask.getContents() instanceof TranslatableContents t
                    && t.getArgs().length == 1 && key((Component) t.getArgs()[0]).startsWith("vivacore.orders."), "просьба с названием: " + ask);
            p.getInventory().add(new ItemStack(Items.COD, 5));
            String k = key(Talks.order(p, r));
            h.assertTrue(k.startsWith("vivacore.resident.fisher.order.thanks."), "сдал в лапы: " + k + ", заказы " + dev.rezus.vivacore.orders.Orders.today(p).stream().map(o -> o.id() + ":" + o.type()).toList()
                    + ", сдано " + dev.rezus.vivacore.orders.Orders.done(p) + ", рыбы " + p.getInventory().countItem(Items.COD));
            h.assertTrue(p.getInventory().countItem(Items.COD) == 1, "взял четыре рыбы: осталось " + p.getInventory().countItem(Items.COD));
            Friends.Bond b = Friends.get(h.getLevel().getServer()).bond(p.getUUID(), "fisher");
            h.assertTrue(b.points == ResidentConfig.get(ResidentConfig.FRIEND_ORDER) && !b.thanks, "дружба есть, второго спасибо не будет");
            h.assertTrue(key(Talks.order(p, r)).startsWith("vivacore.resident.fisher.order.done."), "второй раз — уже сделано");
        } finally {
            dev.rezus.vivacore.orders.Orders.urgent = was;
        }
        h.succeed();
    }

    /** Инструмент, оружие, броня и вещь с чарами — не подарок: житель не берёт, дружба не растёт. Любимое берёт всегда. */
    @GameTest(template = "empty", batch = BATCH)
    public static void giftKeepsTools(GameTestHelper h) {
        Resident r = fisher(h);
        ServerPlayer p = own(h);
        for (ItemStack s : List.of(new ItemStack(Items.IRON_PICKAXE), new ItemStack(Items.DIAMOND_SWORD), new ItemStack(Items.IRON_HELMET), new ItemStack(Items.SHEARS))) {
            p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, s);
            String k = key(Talks.gift(p, r));
            h.assertTrue(k.equals("vivacore.resident.gift.keep") && p.getMainHandItem().getCount() == 1, "взял " + s + ": " + k);
        }
        ItemStack charmed = new ItemStack(Items.STICK);
        charmed.enchant(h.getLevel().registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.ENCHANTMENT).getOrThrow(net.minecraft.world.item.enchantment.Enchantments.KNOCKBACK), 1);
        p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, charmed);
        h.assertTrue(key(Talks.gift(p, r)).equals("vivacore.resident.gift.keep"), "взял палку с чарами");
        h.assertTrue(Friends.get(h.getLevel().getServer()).bond(p.getUUID(), "fisher").points == 0, "дружба за отказ");
        p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(Items.BREAD, 2));
        h.assertTrue(key(Talks.gift(p, r)).startsWith("vivacore.resident.fisher.gift.") && p.getMainHandItem().getCount() == 1, "хлеб не взял");
        h.succeed();
    }

    /** Облачко у места: игрок у таверны, житель рядом — фраза к таверне; второй раз сразу — нет (пауза места и жителя). Чувство — без паузы. */
    @GameTest(template = "empty", batch = "village_talk_bubbles", timeoutTicks = 1600)
    public static void bubbleAtPlace(GameTestHelper h) {
        VillageLifeGameTests.Town t = new VillageLifeGameTests.Town(h, 1, 1300);
        t.start(1).thenExecute(() -> {
            Resident r = t.first();
            r.setNoAi(true);
            r.teleportTo(h.absolutePos(new BlockPos(10, 1, 10)).getX() + 0.5, h.absolutePos(new BlockPos(10, 1, 10)).getY(), h.absolutePos(new BlockPos(10, 1, 10)).getZ() + 0.5);
            t.building("tavern", new BlockPos(12, 1, 12), new BlockPos(14, 3, 14));
            t.run("viva admin village building type tavern tavern");
            ServerPlayer p = t.guest(new BlockPos(11, 1, 9));
            Reputation.add(p, 60 - Reputation.get(p), "тест");
            Speech.reset();
            Speech.tick(t.level);
            String said = r.said();
            h.assertTrue(said.startsWith("vivacore.resident." + r.who() + ".place.tavern"), "у таверны: «" + said + "»");
            r.say("");
            Speech.tick(t.level);
            h.assertTrue(r.said().isEmpty(), "второй раз сразу: " + r.said());
            h.assertTrue(Speech.bubble(r, "feel.hit") && r.said().startsWith("vivacore.resident." + r.who() + ".feel.hit."), "чувство без паузы: " + r.said());
            t.done();
        });
    }

    /** «Что делаешь?»: личное дело — своё, обед — как обедает, в гостях — сидит, чужое дело — вечерние слова. */
    @GameTest(template = "empty", batch = BATCH)
    public static void doingWords(GameTestHelper h) {
        h.assertTrue(Talks.doingKey("fisher", Deed.FISHING).equals("doing.fishing"), "рыбалка");
        h.assertTrue(Talks.doingKey("fisher", Deed.EXERCISE).equals("doing.exercise"), "зарядка");
        h.assertTrue(Talks.doingKey("fisher", Deed.MEAL).equals("feel.meal"), "обед");
        h.assertTrue(Talks.doingKey("fisher", Deed.VISIT).equals("visit.chat"), "в гостях");
        h.assertTrue(Talks.doingKey("fisher", Deed.GARDENING).equals("doing.evening"), "чужое дело");
        h.assertTrue(Talks.doingKey("fisher", null).equals("doing.evening"), "без дела");
        h.succeed();
    }

    /** Слова на каждый случай есть у всех семерых: приветствия, личные дела и распорядок, просьбы, подарки, истории, вещи на память, имя. */
    @GameTest(template = "empty", batch = BATCH)
    public static void everyResidentHasWords(GameTestHelper h) {
        for (String who : List.of("fisher", "counter", "grumbler", "gardener", "painter", "reader", "trader")) {
            List<String> need = new java.util.ArrayList<>(List.of("hello.1", "hello.friend.1", "hello.cold.1", "order.ask.1", "order.none.1", "order.done.1",
                    "order.thanks.1", "gift.love.1", "gift.fine.1", "gift.enough.1", "feel.meal.1", "visit.chat.1", "story.3", "story.5", "keepsake",
                    "keepsake.lore", "keepsake.3", "keepsake.3.lore", "name", "doing.exercise.1", "doing.shopping.1", "doing.walk.1", "doing.evening.1", "doing.sleep.1"));
            for (ResidentFile.Chore c : Residents.file(who).personal()) need.add("doing." + c.deed().id() + ".1");
            for (String n : need) h.assertTrue(Talks.known("vivacore.resident." + who + "." + n), "нет слов: " + who + "." + n);
            h.assertFalse(Residents.file(who).orders().isEmpty() || Residents.file(who).gifts().isEmpty(), who + ": нет просьб или любимых подарков");
            for (String v : List.of("knock", "enter", "leave"))
                h.assertTrue(Life.visitLine(who, v, net.minecraft.util.RandomSource.create(1)).startsWith("vivacore.resident." + who + ".visit."), who + ": в гостях общие слова «" + v + "»");
        }
        // новые жители (Р5): то же, просьбы — с 23.12
        for (String who : Residents.ids().stream().filter(w -> Residents.file(w).invited() && !w.equals(Smith.ID)).toList()) { // у кузнеца свой разговор: SmithGameTests
            List<String> need = new java.util.ArrayList<>(List.of("hello.1", "hello.friend.1", "hello.cold.1", "order.ask.1", "order.none.1", "order.done.1", "order.thanks.1", "gift.love.1", "gift.fine.1",
                    "gift.enough.1", "feel.meal.1", "visit.chat.1", "story.3", "story.5", "keepsake", "keepsake.lore", "keepsake.3", "keepsake.3.lore", "name"));
            for (ResidentFile.Chore c : Residents.file(who).personal()) need.add("doing." + c.deed().id() + ".1");
            for (String n : need) h.assertTrue(Talks.known("vivacore.resident." + who + "." + n), "нет слов: " + who + "." + n);
        }
        h.succeed();
    }
}
