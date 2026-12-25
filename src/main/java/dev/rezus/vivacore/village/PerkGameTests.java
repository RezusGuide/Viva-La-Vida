package dev.rezus.vivacore.village;

import dev.rezus.vivacore.VivaCore;
import dev.rezus.vivacore.VivaRegistries;
import dev.rezus.vivacore.gametest.TestPlayers;
import dev.rezus.vivacore.orders.Orders;
import dev.rezus.vivacore.shop.Stall;
import dev.rezus.vivacore.village.npc.ResidentConfig;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.ItemStackHandler;

/** Пользы зданий (Р4). В той же пачке, что стройки: каждый тест — за один тик, с возвратом данных. */
@GameTestHolder(VivaCore.MOD_ID)
@PrefixGameTestTemplate(false)
public final class PerkGameTests {
    private PerkGameTests() {}

    private static final BlockPos A = new BlockPos(1, 1, 1), C = new BlockPos(7, 1, 7), AT = new BlockPos(6, 1, 6);

    private static ServerPlayer survivor(GameTestHelper h) {
        ServerPlayer p = TestPlayers.player(h, new BlockPos(5, 1, 5));
        p.setGameMode(GameType.SURVIVAL);
        p.getInventory().clearContent();
        Reputation.set(p.server, p.getUUID(), 50);
        return p;
    }

    /** Здание id на участке у старой таверны; отметка старой таверны убрана, чтобы участок подошёл любому. */
    private static Plot plot(GameTestHelper h, String id) {
        MinecraftServer server = h.getLevel().getServer();
        ReputationData.get(server).buildings.remove("tavern");
        ReputationData.get(server).kinds.remove("tavern");
        h.setBlock(AT, Blocks.AIR); // блок прошлого теста на этом месте
        Builds.Refusal no = Builds.start(h.getLevel(), null, Builds.building(id), h.absolutePos(A), h.absolutePos(C));
        h.assertTrue(no == null, "стройка не началась: " + (no == null ? "" : no.reason()));
        return Builds.active(server);
    }

    private static boolean use(GameTestHelper h, ServerPlayer p, Block block) {
        h.setBlock(AT, block);
        return Perks.use(p, h.absolutePos(AT));
    }

    /** Блюдо дня: до печати нет, после — раз в день, с эффектом; завтра другое; с печью в руках печь остаётся печью. */
    @GameTest(template = "empty", batch = "builds")
    public static void tavernFeedsOnceADay(GameTestHelper h) {
        BuildGameTests.with(h, () -> {
            ServerPlayer p = survivor(h);
            Plot plot = plot(h, "tavern");
            h.assertFalse(use(h, p, Blocks.CAMPFIRE), "пока строят — очаг обычный");
            Builds.open(p.server, plot);
            h.assertTrue(use(h, p, Blocks.CAMPFIRE) && p.getActiveEffects().isEmpty(), "до печати — только подсказка");
            Builds.accept(p.server, plot, List.of());
            p.getFoodData().setFoodLevel(5);
            Perks.Dish today = Perks.dish(1000), next = Perks.dish(1001);
            h.assertTrue(today != null && next != null && !today.id().equals(next.id()), "блюда по кругу");
            h.assertFalse(!use(h, p, Blocks.CAMPFIRE), "очаг накормил");
            h.assertTrue(p.getFoodData().getFoodLevel() == 5 + ResidentConfig.get(ResidentConfig.DISH_FOOD), "сытость: " + p.getFoodData().getFoodLevel());
            h.assertTrue(p.hasEffect(today.effect()) && p.getEffect(today.effect()).getDuration() == today.seconds() * 20, "эффект блюда " + today);
            p.removeAllEffects();
            h.assertTrue(use(h, p, Blocks.CAMPFIRE) && p.getActiveEffects().isEmpty(), "второй раз за день не кормят");
            h.assertFalse(use(h, p, Blocks.FURNACE), "а печь после блюда — обычная печь");
            Builds.testDay = 1001L;
            h.assertTrue(use(h, p, Blocks.FURNACE) && p.hasEffect(next.effect()), "завтра — другое блюдо, и из печи тоже");
            p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.COD));
            Builds.testDay = 1002L;
            h.assertFalse(use(h, p, Blocks.CAMPFIRE), "с рыбой в руке очаг жарит рыбу");
            for (Perks.Dish d : Perks.dishes()) h.assertTrue(net.minecraft.locale.Language.getInstance().has("vivacore.dish." + d.id()), "нет названия " + d.id());
            h.assertTrue(Perks.dishes().size() == ResidentConfig.get(ResidentConfig.TAVERN_DISHES).size(), "все строки блюд разобраны");
        });
    }

    /** Ячейка: своя у каждого, из любого сундука банка, переживает смерть; в чужое здание не лезет. */
    @GameTest(template = "empty", batch = "builds")
    public static void bankKeepsOwnCell(GameTestHelper h) {
        BuildGameTests.with(h, () -> {
            ServerPlayer p = survivor(h), other = survivor(h);
            Plot plot = plot(h, "bank");
            Builds.accept(p.server, plot, List.of());
            h.setBlock(AT, Blocks.CHEST);
            BlockPos at = h.absolutePos(AT);
            Perks.Cell cell = new Perks.Cell(p, 3, at);
            cell.setItem(4, new ItemStack(Items.DIAMOND, 7));
            cell.getItem(4).shrink(2);
            cell.setChanged(); // так меню сообщает о взятом из стопки
            h.assertTrue(new Perks.Cell(p, 3, at).getItem(4).getCount() == 5, "в ячейке осталось пять");
            h.assertTrue(new Perks.Cell(other, 3, at).isEmpty(), "у другого игрока ячейка своя");
            h.assertTrue(cell.stillValid(p) && !cell.stillValid(other), "чужую ячейку не открыть");
            ItemStackHandler back = new ItemStackHandler(Perks.CELL);
            back.deserializeNBT(p.server.registryAccess(), p.getData(VivaRegistries.BANK_CELL).serializeNBT(p.server.registryAccess()));
            h.assertTrue(back.getSlots() == Perks.CELL && back.getStackInSlot(4).getCount() == 5, "ячейка сохраняется");
            h.assertTrue(new Perks.Cell(p, 1, at).getItem(4).getCount() == 5, "рядов стало меньше — вещи на месте");
            h.assertTrue(Perks.use(p, at), "сундук банка открывает ячейку");
            h.setBlock(new BlockPos(12, 1, 3), Blocks.CHEST);
            h.assertFalse(Perks.use(p, h.absolutePos(new BlockPos(12, 1, 3))), "сундук вне банка — обычный");
        });
    }

    /** Библиотека: страница с тем, чего игрок не знает, раз в семь дней. */
    @GameTest(template = "empty", batch = "builds")
    public static void libraryGivesPageOnceAWeek(GameTestHelper h) {
        BuildGameTests.with(h, () -> {
            ServerPlayer p = survivor(h);
            Builds.accept(p.server, plot(h, "library"), List.of());
            h.assertTrue(use(h, p, Blocks.BOOKSHELF), "полка ответила");
            h.assertTrue(pages(p) == 1, "страниц: " + pages(p));
            int days = ResidentConfig.get(ResidentConfig.LIBRARY_DAYS);
            p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            Builds.testDay = 1000L + days - 1;
            use(h, p, Blocks.BOOKSHELF);
            h.assertTrue(pages(p) == 0 && Perks.wait(p) == 1, "рано: осталось дней " + Perks.wait(p));
            Builds.testDay = 1000L + days;
            use(h, p, Blocks.BOOKSHELF);
            h.assertTrue(pages(p) == 1, "неделя прошла — новая страница");
        });
    }

    private static int pages(ServerPlayer p) {
        return p.getInventory().countItem(VivaRegistries.KNOWLEDGE_PAGE.get());
    }

    /** Переезд прилавка: вне стройки не поставить, на участке — ставится и убирает старый; отменили — старый вернулся; приняли — остался. */
    @GameTest(template = "empty", batch = "builds")
    public static void shopCounterMoves(GameTestHelper h) {
        BuildGameTests.with(h, () -> {
            ServerPlayer p = survivor(h);
            MinecraftServer server = p.server;
            BlockPos before = Stall.at(server), old = h.absolutePos(new BlockPos(10, 1, 3));
            Stall.placed(h.getLevel(), old, Direction.WEST);
            try {
                p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Stall.ITEM.get()));
                h.assertFalse(put(h, p, AT), "стройки нет — прилавок не ставится");
                Plot plot = plot(h, "shop");
                h.assertTrue(Builds.missing(h.getLevel(), plot).stream().anyMatch(c -> key(c).equals("vivacore.build.check.stall")), "староста просит прилавок");
                p.getInventory().clearContent();
                Builds.ready(p);
                h.assertTrue(p.getInventory().countItem(Stall.ITEM.get()) == 1, "и даёт его");
                h.assertFalse(put(h, p, new BlockPos(12, 1, 3)), "мимо участка — нельзя");
                h.assertTrue(put(h, p, AT), "на участок не встал: в руке " + p.getMainHandItem() + ", там " + h.getBlockState(AT));
                h.assertTrue(h.absolutePos(AT).equals(Stall.at(server)) && h.getLevel().getBlockState(old).isAir(),
                        "старый прилавок убран: " + Stall.at(server) + " " + h.getLevel().getBlockState(old));
                h.assertTrue(Builds.missing(h.getLevel(), plot).stream().noneMatch(c -> key(c).equals("vivacore.build.check.stall")), "прилавок на месте");
                h.getLevel().setBlockAndUpdate(old, Blocks.BARREL.defaultBlockState()); // место старого прилавка заняли бочкой с вещами
                ((net.minecraft.world.Container) h.getLevel().getBlockEntity(old)).setItem(0, new ItemStack(net.minecraft.world.item.Items.DIAMOND, 3));
                Builds.restore(server, plot);
                var loose = h.getLevel().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new net.minecraft.world.phys.AABB(old).inflate(2));
                h.assertTrue(loose.stream().filter(e -> e.getItem().is(net.minecraft.world.item.Items.DIAMOND)).mapToInt(e -> e.getItem().getCount()).sum() == 3
                        && loose.stream().anyMatch(e -> e.getItem().is(net.minecraft.world.item.Items.BARREL)), "бочка и вещи выпали, не пропали: " + loose);
                loose.forEach(net.minecraft.world.entity.Entity::discard);
                h.assertTrue(old.equals(Stall.at(server)) && h.getLevel().getBlockState(old).is(Stall.BLOCK.get())
                        && !h.getLevel().getBlockState(h.absolutePos(AT)).is(Stall.BLOCK.get()), "отменили — прилавок на старом месте");
                int goods = Stall.count(p);
                plot = plot(h, "shop");
                p.getInventory().clearContent();
                p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Stall.ITEM.get()));
                h.assertTrue(put(h, p, AT), "ставим снова");
                Builds.accept(server, plot, List.of());
                h.assertTrue(h.absolutePos(AT).equals(Stall.at(server)), "приняли — остался в лавке");
                h.assertTrue(Stall.count(p) == goods + ResidentConfig.get(ResidentConfig.SHOP_MORE).size(), "товаров стало больше: " + goods + " → " + Stall.count(p));
                h.assertTrue(Perks.any(server) && key(Elder.answer(p, "uses")).equals("vivacore.perk.list")
                        && Elder.options(p).contains("news") && key(Elder.answer(p, "news")).equals("vivacore.village.level.now"), "староста рассказывает, что нового");
            } finally {
                Stall.placed(h.getLevel(), before, Direction.NORTH);
                h.setBlock(AT, Blocks.AIR);
                h.getLevel().removeBlock(old, false);
            }
        });
    }

    /** Прилавок переставили руками (мир к запуску, 24.12): первый клик по новому месту — и мод знает, где лавка. Номера в «09 Тесты» нет. */
    @GameTest(template = "empty", batch = "builds")
    public static void shopCounterFound(GameTestHelper h) {
        ServerPlayer p = survivor(h);
        BlockPos before = Stall.at(p.server), old = h.absolutePos(new BlockPos(10, 1, 3)), now = old.east(2);
        try {
            Stall.placed(h.getLevel(), old, Direction.WEST);
            h.getLevel().setBlockAndUpdate(now, Stall.BLOCK.get().defaultBlockState());
            click(h, p, now);
            h.assertTrue(old.equals(Stall.at(p.server)), "прежний прилавок на месте — он и главный");
            h.getLevel().setBlockAndUpdate(old, Blocks.BARREL.defaultBlockState());
            click(h, p, now);
            h.assertTrue(now.equals(Stall.at(p.server)), "вместо прежнего бочка — лавка там, где кликнули: " + Stall.at(p.server));
        } finally {
            Stall.placed(h.getLevel(), before, Direction.NORTH);
            h.getLevel().removeBlock(old, false);
            h.getLevel().removeBlock(now, false);
        }
        h.succeed();
    }

    private static void click(GameTestHelper h, ServerPlayer p, BlockPos at) {
        h.getLevel().getBlockState(at).useWithoutItem(h.getLevel(), p, new net.minecraft.world.phys.BlockHitResult(at.getCenter(), Direction.UP, at, false));
    }

    private static String key(Component c) {
        return c != null && c.getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents t ? t.getKey() : "";
    }

    private static boolean put(GameTestHelper h, ServerPlayer p, BlockPos at) {
        BlockPos floor = h.absolutePos(at.below());
        var hit = new BlockHitResult(floor.getCenter().add(0, 0.5, 0), Direction.UP, floor, false);
        return Stall.ITEM.get().place(new BlockPlaceContext(p, InteractionHand.MAIN_HAND, p.getMainHandItem(), hit)).consumesAction();
    }

    /**
     * Амбар: урожай покупают, пока не кончился общий дневной лимит монет. Без Numismatics платить нечем — тогда урожай остаётся у игрока;
     * с модом проверяется на копии сборки.
     */
    @GameTest(template = "empty", batch = "builds")
    public static void barnBuysWithinDailyCap(GameTestHelper h) {
        BuildGameTests.with(h, () -> {
            ServerPlayer p = survivor(h);
            h.assertFalse(use(h, p, Blocks.HAY_BLOCK), "амбара нет — стог как стог");
            Builds.accept(p.server, plot(h, "barn"), List.of());
            h.assertTrue(use(h, p, Blocks.HAY_BLOCK), "стог открыл амбар");
            p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.CARROT, 32));
            h.assertTrue(use(h, p, Blocks.HAY_BLOCK), "с морковью в руке — тоже");
            p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.OAK_PLANKS));
            h.assertFalse(use(h, p, Blocks.HAY_BLOCK), "с досками — строят");
            p.getInventory().clearContent();
            p.getInventory().add(new ItemStack(Items.CARROT, 40));
            int left = Orders.coinsLeft(p);
            boolean money = net.minecraft.core.registries.BuiltInRegistries.ITEM.containsKey(net.minecraft.resources.ResourceLocation.parse("numismatics:spur"));
            int paid = Stall.sellToBarn(p, "minecraft:carrot");
            if (!money) {
                h.assertTrue(paid == 0 && p.getInventory().countItem(Items.CARROT) == 40, "нечем платить — урожай не забирают");
                return;
            }
            h.assertTrue(paid > 0 && Stall.wallet(p) == paid && Orders.coinsLeft(p) == left - paid, "заплачено " + paid + " в счёт лимита");
            h.assertTrue(p.getInventory().countItem(Items.CARROT) == 8, "забрали 32 морковки");
            h.assertTrue(Orders.earn(p, Orders.coinsLeft(p)) && Orders.coinsLeft(p) == 0, "лимит выбран");
            p.getInventory().add(new ItemStack(Items.WHEAT, 32));
            h.assertTrue(Stall.sellToBarn(p, "minecraft:wheat") == 0 && p.getInventory().countItem(Items.WHEAT) == 32, "лимит кончился — урожай остаётся у игрока");
        });
    }
}
