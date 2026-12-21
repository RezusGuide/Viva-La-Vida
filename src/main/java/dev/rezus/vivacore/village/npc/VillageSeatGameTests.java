package dev.rezus.vivacore.village.npc;

import dev.rezus.vivacore.VivaCore;
import dev.rezus.vivacore.village.Reputation;
import dev.rezus.vivacore.village.npc.VillageLifeGameTests.Town;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.AfterBatch;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Half;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Сиденья, скамейка, люк вместо двери и кражи из сундуков (Д1, после 3.3). */
@GameTestHolder(VivaCore.MOD_ID)
@PrefixGameTestTemplate(false)
public final class VillageSeatGameTests {
    private VillageSeatGameTests() {}

    private static final int MEAL = 1300, NIGHT = 17000, AFTERNOON = 9170, SHOP = 5500;

    @AfterBatch(batch = "village_seat_tavern")
    public static void afterTavern(net.minecraft.server.level.ServerLevel level) {
        VillageLifeGameTests.after();
    }

    @AfterBatch(batch = "village_seat_hatch")
    public static void afterHatch(net.minecraft.server.level.ServerLevel level) {
        VillageLifeGameTests.after();
    }

    @AfterBatch(batch = "village_seat_bench")
    public static void afterBench(net.minecraft.server.level.ServerLevel level) {
        VillageLifeGameTests.after();
    }

    @AfterBatch(batch = "village_seat_theft")
    public static void afterTheft(net.minecraft.server.level.ServerLevel level) {
        VillageLifeGameTests.after();
    }

    @AfterBatch(batch = "village_seat_stall")
    public static void afterStall(net.minecraft.server.level.ServerLevel level) {
        VillageLifeGameTests.after();
    }

    /** Прилавок лицом на юг: покупатель за покупками встаёт перед ним (с юга), а не сзади или сбоку. */
    @GameTest(template = "empty", batch = "village_seat_stall", timeoutTicks = 1600)
    public static void shopperStandsInFrontOfStall(GameTestHelper h) {
        Town t = new Town(h, 1, NIGHT);
        BlockPos stall = new BlockPos(11, 1, 10);
        h.setBlock(stall, dev.rezus.vivacore.shop.Stall.BLOCK.get().defaultBlockState()
                .setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING, Direction.SOUTH));
        t.building("shop", new BlockPos(9, 0, 8), new BlockPos(14, 3, 13));
        t.run("viva admin village building type shop shop");
        Population.quiet = true;
        t.start(1).thenExecute(() -> {
            Population.spots.scanAll(t.level, h.absolutePos(new BlockPos(8, 1, 8)));
            h.assertTrue(Population.spots.count(Deed.Place.SHOP) > 0, "прилавок не найден");
            t.level.setDayTime(24000 + SHOP);
        }).thenWaitUntil(() -> {
            Resident r = t.first();
            h.assertTrue(r.life().deed() == Deed.SHOPPING && r.life().stand() != null && r.blockPosition().equals(r.life().stand()),
                    "не у прилавка: " + r.life().doing() + " " + r.blockPosition() + " " + r.life().where());
        }).thenExecute(() -> {
            Resident r = t.first();
            h.assertTrue(r.life().stand().equals(h.absolutePos(stall.south())), "стоит не перед прилавком: " + h.relativePos(r.life().stand()));
            t.done();
        });
    }

    static BlockState seat() {
        return BuiltInRegistries.BLOCK.get(ResourceLocation.parse("create:light_gray_seat")).defaultBlockState();
    }

    /** Таверна под открытым небом: сиденье у стола. Обед — житель садится на сиденье, не на бочку рядом. */
    @GameTest(template = "empty", batch = "village_seat_tavern", timeoutTicks = 1600)
    public static void residentSitsOnSeat(GameTestHelper h) {
        Town t = new Town(h, 1, NIGHT);
        h.setBlock(new BlockPos(11, 1, 10), seat());
        h.setBlock(new BlockPos(12, 1, 10), Blocks.OAK_FENCE); // ножка стола
        h.setBlock(new BlockPos(12, 2, 10), Blocks.OAK_PRESSURE_PLATE);
        h.setBlock(new BlockPos(10, 1, 10), Blocks.BARREL);
        t.building("tavern", new BlockPos(9, 0, 8), new BlockPos(14, 3, 13));
        t.run("viva admin village building type tavern tavern");
        Population.quiet = true;
        t.start(1).thenExecute(() -> {
            h.assertFalse(Spots.solid(t.level, h.absolutePos(new BlockPos(10, 1, 10))), "на бочке можно стоять");
            h.assertTrue(Spots.seat(h.getBlockState(new BlockPos(11, 1, 10))), "сиденья нет: " + h.getBlockState(new BlockPos(11, 1, 10)));
            Population.spots.scanAll(t.level, h.absolutePos(new BlockPos(8, 1, 8)));
            h.assertTrue(Population.spots.count(Deed.Place.SEAT) > 0, "сиденье не найдено");
            t.level.setDayTime(24000 + MEAL);
        }).thenWaitUntil(() -> h.assertTrue(t.first().life().deed() == Deed.MEAL, "не обедает")).thenIdle(300).thenExecute(() -> {
            Resident r = t.first();
            h.assertTrue(r.isPassenger(), "не сел: " + r.life().doing() + " " + r.blockPosition() + " " + r.life().where());
            h.assertTrue(r.getVehicle().blockPosition().equals(h.absolutePos(new BlockPos(11, 1, 10))), "сел не туда: " + r.getVehicle().blockPosition());
            t.level.setDayTime(24000 + AFTERNOON);
        }).thenWaitUntil(() -> h.assertFalse(t.first().isPassenger(), "не встал после обеда")).thenExecute(t::done);
    }

    /** Вход в таверну — люк вместо двери: житель открывает его, проходит, садится и закрывает люк за собой. */
    @GameTest(template = "empty", batch = "village_seat_hatch", timeoutTicks = 2000)
    public static void residentOpensHatch(GameTestHelper h) {
        Town t = new Town(h, 1, NIGHT);
        VillageLifeGameTests.hut(h, 9, 8);
        BlockPos hatch = new BlockPos(11, 1, 8);
        h.setBlock(hatch.above(), Blocks.AIR);
        h.setBlock(hatch, Blocks.SPRUCE_TRAPDOOR.defaultBlockState().setValue(TrapDoorBlock.HALF, Half.TOP).setValue(TrapDoorBlock.FACING, Direction.NORTH));
        h.setBlock(new BlockPos(12, 1, 11), seat());
        t.building("tavern", new BlockPos(10, 1, 9), new BlockPos(13, 2, 12));
        t.run("viva admin village building type tavern tavern");
        Population.quiet = true;
        t.start(1).thenExecute(() -> {
            h.assertTrue(Routes.hatch(t.level, h.absolutePos(hatch)), "люк не считается входом");
            Population.spots.scanAll(t.level, h.absolutePos(new BlockPos(8, 1, 8)));
            t.level.setDayTime(24000 + MEAL);
        }).thenWaitUntil(() -> h.assertTrue(t.first().life().deed() == Deed.MEAL, "не обедает")).thenIdle(400).thenExecute(() -> {
            Resident r = t.first();
            h.assertTrue(r.isPassenger(), "не вошёл через люк: " + r.life().doing() + " " + r.blockPosition() + " " + r.life().where());
        }).thenWaitUntil(() -> h.assertFalse(h.getBlockState(hatch).getValue(TrapDoorBlock.OPEN), "люк не закрыл")).thenExecute(t::done);
    }

    /** Красивое место — скамейка из люков: житель на прогулке садится на неё лицом вперёд, от спинки. */
    @GameTest(template = "empty", batch = "village_seat_bench", timeoutTicks = 1600)
    public static void residentSitsOnBench(GameTestHelper h) {
        Town t = new Town(h, 1, NIGHT);
        BlockPos sit = new BlockPos(11, 2, 10);
        h.setBlock(sit.below(), Blocks.SPRUCE_TRAPDOOR.defaultBlockState().setValue(TrapDoorBlock.HALF, Half.TOP));
        h.setBlock(sit, Blocks.SPRUCE_TRAPDOOR.defaultBlockState().setValue(TrapDoorBlock.OPEN, true).setValue(TrapDoorBlock.FACING, Direction.NORTH));
        for (int x = 10; x <= 12; x++) h.setBlock(new BlockPos(x, 0, 6), Blocks.WATER); // пруд перед скамейкой
        t.building("view", sit, sit);
        t.run("viva admin village building type view sight");
        Population.quiet = true;
        t.start(1).thenExecute(() -> {
            h.assertTrue(Spots.bench(t.level, h.absolutePos(sit)) && Spots.front(t.level, h.absolutePos(sit)) == Direction.NORTH, "скамейку не видно");
            t.level.setDayTime(24000 + 7300); // прогулка
        }).thenWaitUntil(() -> {
            Resident r = t.first();
            h.assertTrue(r.life().deed() == Deed.WALK && r.blockPosition().equals(h.absolutePos(sit)) && r.isInSittingPose(),
                    "не сел на скамейку: " + r.life().doing() + " " + r.blockPosition());
        }).thenIdle(30).thenExecute(() -> {
            float yaw = net.minecraft.util.Mth.wrapDegrees(t.first().getYRot());
            h.assertTrue(Math.abs(Math.abs(yaw) - 180) < 30, "сидит не лицом к пруду: " + yaw);
            t.done();
        });
    }

    /** Взял из сундука в доме — минус 5; из своего (положил и забрал то же) — ничего; в банке — минус 75 и десять дней не растёт. */
    @GameTest(template = "empty", batch = "village_seat_theft", timeoutTicks = 600)
    public static void theftCostsReputation(GameTestHelper h) {
        Town t = new Town(h, 0, MEAL);
        BlockPos house = new BlockPos(3, 1, 3), bank = new BlockPos(11, 1, 11);
        h.setBlock(house, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.NORTH));
        h.setBlock(bank, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.NORTH));
        t.building("house", new BlockPos(1, 0, 1), new BlockPos(5, 3, 5));
        t.run("viva admin village building type house house");
        t.building("bank", new BlockPos(9, 0, 9), new BlockPos(13, 3, 13));
        t.run("viva admin village building type bank bank");
        h.startSequence().thenIdle(2).thenExecute(() -> {
            ServerPlayer p = t.guest(new BlockPos(7, 1, 7));
            Reputation.add(p, 60 - Reputation.get(p), "тест");
            ChestBlockEntity hc = (ChestBlockEntity) h.getBlockEntity(house), bc = (ChestBlockEntity) h.getBlockEntity(bank);
            hc.setItem(0, new ItemStack(Items.BREAD, 5));
            bc.setItem(0, new ItemStack(Items.GOLD_INGOT, 8));

            ChestMenu m = ChestMenu.threeRows(1, p.getInventory(), hc); // положил свою и забрал её же — не кража
            Theft.opened(p, h.absolutePos(house), m);
            h.assertTrue(Theft.watching(p), "сундук дома не замечен");
            hc.setItem(1, new ItemStack(Items.APPLE, 2));
            hc.removeItem(1, 2);
            h.assertTrue(Theft.closed(p, m) == 0 && Reputation.get(p) == 60, "ничего не взял, а наказан");

            m = ChestMenu.threeRows(2, p.getInventory(), hc);
            Theft.opened(p, h.absolutePos(house), m);
            hc.removeItem(0, 3);
            h.assertTrue(Theft.closed(p, m) == 3 && Reputation.get(p) == 55, "кража в доме: " + Reputation.get(p));

            m = ChestMenu.threeRows(3, p.getInventory(), bc);
            Theft.opened(p, h.absolutePos(bank), m);
            bc.removeItem(0, 1);
            Theft.closed(p, m);
            h.assertTrue(Reputation.get(p) == 0 && Reputation.frozenDays(p.server, p.getUUID()) == 10, "кража в банке: " + Reputation.get(p) + ", дней " + Reputation.frozenDays(p.server, p.getUUID()));
            Reputation.add(p, 10, "тест");
            h.assertTrue(Reputation.get(p) == 0, "после банка репутация растёт");

            p.setGameMode(net.minecraft.world.level.GameType.CREATIVE); // творческий — не кража
            m = ChestMenu.threeRows(4, p.getInventory(), hc);
            Theft.opened(p, h.absolutePos(house), m);
            h.assertFalse(Theft.watching(p), "творческий режим считается кражей");
            t.done();
        });
    }
}
