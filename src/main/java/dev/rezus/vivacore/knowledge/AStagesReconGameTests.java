package dev.rezus.vivacore.knowledge;

import com.alessandro.astages.api.holder.AHolder;
import com.alessandro.astages.api.util.ARestrictionUtils;
import com.alessandro.astages.api.util.AStagesUtils;
import com.alessandro.astages.engine.ARestrictionManager;
import com.alessandro.astages.engine.server.restriction.item.AItemRestriction;
import com.alessandro.astages.infrastructure.networking.packet.stages.SyncPlayerStagesS2C;
import com.alessandro.astages.api.constant.AOperation;
import dev.rezus.vivacore.VivaConfig;
import dev.rezus.vivacore.VivaCore;
import dev.rezus.vivacore.gametest.TestPlayers;
import io.netty.buffer.Unpooled;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Разведка AStages 2.5.3 (задача 12, пункт 0): тесты 11, 12, 13 из «09 Тесты» на ОДНИХ ограничениях AStages,
 * без движка знаний Viva Core. Результаты печатаются в лог строками «РАЗВЕДКА …» и собраны в docs/astages-recon.md.
 */
@GameTestHolder(VivaCore.MOD_ID)
@PrefixGameTestTemplate(false)
public final class AStagesReconGameTests {
    private static final String EMPTY = "empty";
    private static final int STAGES = 300;
    private static final int PLAYERS = 5;

    private AStagesReconGameTests() {}

    private static void log(String s, Object... args) {
        VivaCore.LOGGER.info("РАЗВЕДКА " + s, args);
    }

    private static void clear(List<String> ids) {
        ids.forEach(ARestrictionManager.ITEM_INSTANCE::removeRestriction);
    }

    /** Тест 11: 300 личных стадий × 5 игроков — выдача, размер пакета входа, цена одной проверки предмета. */
    @GameTest(template = EMPTY, batch = "recon11", timeoutTicks = 400)
    public static void recon11Load(GameTestHelper h) {
        List<Item> items = BuiltInRegistries.ITEM.stream().filter(i -> i != Items.AIR).limit(STAGES * 3L).toList();
        List<String> ids = new ArrayList<>();
        for (int i = 0; i < STAGES; i++) {
            String id = "recon_r" + i;
            ARestrictionUtils.addRestrictionForItem(id, "recon_k" + i, items.subList(i * 3, i * 3 + 3));
            ids.add(id);
        }
        Set<String> all = new HashSet<>();
        for (int i = 0; i < STAGES; i++) all.add("recon_k" + i);

        List<ServerPlayer> players = new ArrayList<>();
        for (int i = 0; i < PLAYERS; i++) players.add(TestPlayers.player(h));
        long t0 = System.nanoTime();
        for (ServerPlayer p : players) AStagesUtils.addStages(AHolder.player(p), all, false, false, false);
        long bulk = System.nanoTime() - t0;
        t0 = System.nanoTime();
        for (ServerPlayer p : players) AStagesUtils.addStage(AHolder.player(p), "recon_one", false, false, false);
        long one = System.nanoTime() - t0;

        RegistryFriendlyByteBuf buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), h.getLevel().registryAccess());
        SyncPlayerStagesS2C.STREAM_CODEC.encode(buf, new SyncPlayerStagesS2C(all, AOperation.LOGIN));
        int bytes = buf.readableBytes();

        // худший случай — новичок: ни одной стадии не знает, предмет без ограничения (перебор всех)
        ServerPlayer rookie = TestPlayers.player(h);
        ItemStack free = new ItemStack(BuiltInRegistries.ITEM.stream().skip(STAGES * 3L + 10).findFirst().orElseThrow());
        double nsFree = perCheck(rookie, free);
        double nsKnown = perCheck(players.get(0), free);
        double nsLast = perCheck(rookie, new ItemStack(items.get(STAGES * 3 - 1)));
        log("11: {} стадий × {} игроков: выдача всех {} мс, по одной {} мс; пакет входа {} байт; проверка предмета: "
                + "новичок/свободный {} мкс, всё изучено/свободный {} мкс, новичок/закрытый {} мкс; инвентарь 41 слот × 5 игроков = {} мс",
                STAGES, PLAYERS, ms(bulk), ms(one), bytes, us(nsFree), us(nsKnown), us(nsLast), ms((long) (nsFree * 41 * 5)));
        clear(ids);
        h.succeed();
    }

    private static double perCheck(ServerPlayer p, ItemStack stack) {
        int n = 2000;
        for (int i = 0; i < n; i++) ARestrictionManager.ITEM_INSTANCE.getRestriction(AHolder.serverAndPlayer(p), stack);
        long t = System.nanoTime();
        for (int i = 0; i < n; i++) ARestrictionManager.ITEM_INSTANCE.getRestriction(AHolder.serverAndPlayer(p), stack);
        return (System.nanoTime() - t) / (double) n;
    }

    private static String ms(long ns) { return String.format(java.util.Locale.ROOT, "%.2f", ns / 1e6); }
    private static String us(double ns) { return String.format(java.util.Locale.ROOT, "%.2f", ns / 1e3); }

    private static AItemRestriction softRestriction(String id, String stage, Item... items) {
        AItemRestriction r = ARestrictionUtils.addRestrictionForItem(id, stage, List.of(items));
        r.allowPickup();
        r.allowInventoryStorage();
        r.allowContainerStorage();
        r.allowMining();
        return r;
    }

    /** Тест 12: что AStages закрывает сам. Не падает на «дырах» — печатает таблицу. */
    @GameTest(template = EMPTY, batch = "recon12", timeoutTicks = 200)
    public static void recon12Coverage(GameTestHelper h) {
        // свои запреты Viva Core выключены: здесь проверяется только AStages
        VivaConfig.KNOWLEDGE_ENABLED.set(false);
        try {
            recon12CoverageBody(h);
        } finally {
            VivaConfig.KNOWLEDGE_ENABLED.set(true);
        }
    }

    private static void recon12CoverageBody(GameTestHelper h) {
        softRestriction("recon12", "recon_unknown", Items.BREAD, Items.STONE, Items.IRON_SWORD, Items.IRON_HELMET,
                Items.CRAFTING_TABLE, Items.BOW, Items.ENDER_PEARL);
        ServerPlayer p = TestPlayers.player(h, new BlockPos(1, 1, 1));
        BlockPos floor = h.absolutePos(new BlockPos(1, 0, 1));
        h.getLevel().setBlockAndUpdate(floor, Blocks.DIRT.defaultBlockState());
        h.getLevel().setBlockAndUpdate(floor.above(), Blocks.AIR.defaultBlockState());

        // еда
        p.getFoodData().setFoodLevel(5);
        p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.BREAD));
        p.gameMode.useItem(p, h.getLevel(), p.getMainHandItem(), InteractionHand.MAIN_HAND);
        log("12: еда ПКМ — {}", p.isUsingItem() ? "НЕ закрыто" : "закрыто");
        p.stopUsingItem();
        p.startUsingItem(InteractionHand.MAIN_HAND);
        log("12: использование в обход ПКМ (startUsingItem) — {}", p.isUsingItem() ? "НЕ закрыто" : "закрыто");
        p.stopUsingItem();
        // установка
        p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.STONE));
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(floor).add(0, 0.5, 0), Direction.UP, floor, false);
        p.setPos(Vec3.atBottomCenterOf(floor.offset(3, 1, 0)));
        p.gameMode.useItemOn(p, h.getLevel(), p.getMainHandItem(), InteractionHand.MAIN_HAND, hit);
        log("12: установка блока — {}", h.getLevel().getBlockState(floor.above()).is(Blocks.STONE) ? "НЕ закрыто" : "закрыто");
        // удар
        Pig pig = h.spawn(EntityType.PIG, new BlockPos(1, 2, 1));
        p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_SWORD));
        p.attack(pig);
        log("12: удар — {}", pig.getHealth() < pig.getMaxHealth() ? "НЕ закрыто" : "закрыто");
        pig.discard();
        // броня в слот инвентаря
        p.inventoryMenu.setCarried(new ItemStack(Items.IRON_HELMET));
        p.inventoryMenu.clicked(5, 0, ClickType.PICKUP, p);
        log("12: броня мышкой в слот — {}", p.getInventory().armor.get(3).is(Items.IRON_HELMET)
                ? "надевается (AStages потом ВЫБРАСЫВАЕТ её на землю в тике)" : "закрыто");
        // крафт 2×2: верстак из досок, ограничен предмет, а не рецепт
        p.inventoryMenu.setCarried(ItemStack.EMPTY);
        for (int i = 1; i <= 4; i++) p.inventoryMenu.getSlot(i).set(new ItemStack(Items.OAK_PLANKS));
        log("12: крафт при ограничении предмета — {}", p.inventoryMenu.getSlot(0).getItem().is(Items.CRAFTING_TABLE)
                ? "НЕ закрыто (нужно отдельное ограничение по id рецепта)" : "закрыто");
        // машины: фейковый игрок (деплойер Create)
        var fake = FakePlayerFactory.getMinecraft(h.getLevel());
        fake.setPos(Vec3.atBottomCenterOf(floor.offset(3, 1, 0)));
        h.getLevel().setBlockAndUpdate(floor.above(), Blocks.AIR.defaultBlockState());
        fake.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.STONE));
        fake.gameMode.useItemOn(fake, h.getLevel(), fake.getMainHandItem(), InteractionHand.MAIN_HAND, hit);
        log("12: деплойер (FakePlayer) ставит блок — {}", h.getLevel().getBlockState(floor.above()).is(Blocks.STONE)
                ? "работает" : "ЗАБЛОКИРОВАН (а должен работать)");
        fake.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        h.getLevel().setBlockAndUpdate(floor.above(), Blocks.AIR.defaultBlockState());

        // совмещение: предмет закрыт и стадией сервера, и знанием
        softRestriction("recon12_stage", "recon_srv", Items.DIAMOND);
        softRestriction("recon12_know", "recon_dia", Items.DIAMOND);
        ItemStack dia = new ItemStack(Items.DIAMOND);
        AStagesUtils.addStage(AHolder.server(), "recon_srv", false, false, false);
        boolean a = ARestrictionManager.ITEM_INSTANCE.getRestriction(AHolder.serverAndPlayer(p), dia) != null;
        AStagesUtils.addStage(AHolder.player(p), "recon_dia", false, false, false);
        boolean b = ARestrictionManager.ITEM_INSTANCE.getRestriction(AHolder.serverAndPlayer(p), dia) != null;
        ServerPlayer q = TestPlayers.player(h);
        AStagesUtils.removeStage(AHolder.server(), "recon_srv", false, false, false);
        AStagesUtils.addStage(AHolder.player(q), "recon_dia", false, false, false);
        boolean c = ARestrictionManager.ITEM_INSTANCE.getRestriction(AHolder.serverAndPlayer(q), dia) != null;
        log("12: стадия+знание на одном предмете: стадия открыта, знания нет — закрыт={} (надо true); стадия открыта и "
                + "знание есть — закрыт={} (надо false); стадия закрыта, знание есть — закрыт={} (надо true)", a, b, c);
        clear(List.of("recon12", "recon12_stage", "recon12_know"));
        h.succeed();
    }

    /** Тест 13: что выпадает из руды под маскировкой. */
    @GameTest(template = EMPTY, batch = "recon13", timeoutTicks = 200)
    public static void recon13OreDrop(GameTestHelper h) {
        // свои запреты Viva Core выключены: здесь проверяется только AStages
        VivaConfig.KNOWLEDGE_ENABLED.set(false);
        try {
            recon13OreDropBody(h);
        } finally {
            VivaConfig.KNOWLEDGE_ENABLED.set(true);
        }
    }

    private static void recon13OreDropBody(GameTestHelper h) {
        ARestrictionUtils.addRestrictionForOre("recon13", "recon_ore", Blocks.IRON_ORE.defaultBlockState(), Blocks.STONE.defaultBlockState());
        BlockPos pos = h.absolutePos(new BlockPos(1, 1, 1));
        ServerPlayer p = TestPlayers.player(h, new BlockPos(1, 1, 2));
        p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_PICKAXE));
        h.getLevel().setBlockAndUpdate(pos, Blocks.IRON_ORE.defaultBlockState());
        p.gameMode.destroyBlock(pos);
        String closed = drops(h, pos);
        AStagesUtils.addStage(AHolder.player(p), "recon_ore", false, false, false);
        h.getLevel().setBlockAndUpdate(pos, Blocks.IRON_ORE.defaultBlockState());
        p.gameMode.destroyBlock(pos);
        String open = drops(h, pos);
        // не игрок: взрыв / машина
        ServerPlayer none = TestPlayers.player(h);
        h.getLevel().setBlockAndUpdate(pos, Blocks.IRON_ORE.defaultBlockState());
        h.getLevel().destroyBlock(pos, true);
        String machine = drops(h, pos);
        log("13: руда под маскировкой, киркой — [{}]; стадия открыта — [{}]; сломано не игроком (бур/взрыв) — [{}]", closed, open, machine);
        ARestrictionManager.ORE_INSTANCE.removeRestriction("recon13");
        h.succeed();
    }

    private static String drops(GameTestHelper h, BlockPos pos) {
        StringBuilder sb = new StringBuilder();
        for (ItemEntity e : h.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(2))) {
            sb.append(e.getItem()).append(' ');
            e.discard();
        }
        return sb.toString().trim();
    }
}
