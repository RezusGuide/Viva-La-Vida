package dev.rezus.vivacore.knowledge;

import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import dev.rezus.vivacore.VivaConfig;
import dev.rezus.vivacore.VivaCore;
import dev.rezus.vivacore.VivaRegistries;
import dev.rezus.vivacore.compat.AStagesBridge;
import dev.rezus.vivacore.gametest.TestPlayers;
import dev.rezus.vivacore.knowledge.item.KnowledgePageItem;
import dev.rezus.vivacore.knowledge.item.MemoryCrystal;
import dev.rezus.vivacore.knowledge.net.KnowledgeNetwork;
import dev.rezus.vivacore.knowledge.net.TabletNetwork;
import dev.rezus.vivacore.stage.ServerStage;
import dev.rezus.vivacore.stage.Stages;
import io.netty.buffer.Unpooled;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.animal.PolarBear; // не свинья: в полной сборке ванильный скот в мир не попадает (Livestock Overhaul)
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.BlastFurnaceMenu;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.FurnaceMenu;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.inventory.SmokerMenu;
import net.minecraft.world.inventory.StonecutterMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Движок знаний (задача 12). Тест 11 — 300 знаний × 5 игроков, тест 12 — запреты, остальное — шесть способов изучения,
 * страница, кристалл, испытание стадии, команды. Каждый тест подставляет свои знания и проходит в одном тике, поэтому
 * соседние тесты подменённый индекс и стадию сервера не видят.
 */
@GameTestHolder(VivaCore.MOD_ID)
@PrefixGameTestTemplate(false)
public final class KnowledgeGameTests {
    private static final String EMPTY = "empty";
    private static final String BATCH = "knowledge";

    private KnowledgeGameTests() {}

    // --- опоры ---

    private static Knowledge k(String id, int stage, String items, String more) {
        return KnowledgeLoader.parse("t_" + id, JsonParser.parseString(
                "{\"name\":\"" + id + "\",\"stage\":\"" + Stages.name(stage) + "\",\"items\":[" + items + "]" + more + "}"));
    }

    private static Knowledge k(String id, String items) {
        return k(id, 1, items, "");
    }

    /** Свои знания и стадия на время теста; потом — как было. */
    private static void with(GameTestHelper h, int stage, List<Knowledge> list, Runnable body) {
        MinecraftServer server = h.getLevel().getServer();
        int before = ServerStage.get(server);
        KnowledgeManager.index(server);
        KnowledgeManager.install(new KnowledgeIndex(list), server);
        ServerStage.set(server, stage);
        try {
            body.run();
        } finally {
            ServerStage.set(server, before);
            KnowledgeManager.resetForTests();
        }
        h.succeed();
    }

    private static boolean knows(ServerPlayer p, Knowledge k) {
        return KnowledgeManager.knows(p.getUUID(), k);
    }

    private static void grant(ServerPlayer p, Knowledge... list) {
        for (Knowledge k : list) AStagesBridge.addPlayerStages(p.getUUID(), Set.of(k.stageKey()));
    }

    private static void hold(ServerPlayer p, Item item) {
        p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(item));
    }

    private static void use(ServerPlayer p) {
        p.gameMode.useItem(p, p.serverLevel(), p.getMainHandItem(), InteractionHand.MAIN_HAND);
    }

    private static void useOn(ServerPlayer p, BlockPos pos) {
        p.gameMode.useItemOn(p, p.serverLevel(), p.getMainHandItem(), InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(pos).add(0, 0.5, 0), Direction.UP, pos, false));
    }

    private static void set(GameTestHelper h, BlockPos pos, Block b) {
        h.getLevel().setBlockAndUpdate(pos, b.defaultBlockState());
    }

    private static ServerPlayer player(GameTestHelper h) {
        ServerPlayer p = TestPlayers.player(h, new BlockPos(1, 1, 1));
        p.gameMode.changeGameModeForPlayer(GameType.SURVIVAL);
        return p;
    }

    private static Item item(String id) {
        return BuiltInRegistries.ITEM.get(ResourceLocation.parse(id));
    }

    // --- данные ---

    /** Файлы из мода читаются, битый id — не падение, стадия с опечаткой — понятная ошибка. */
    @GameTest(template = EMPTY, batch = BATCH)
    public static void knowledgeData(GameTestHelper h) {
        KnowledgeManager.resetForTests();
        KnowledgeIndex index = KnowledgeManager.index(h.getLevel().getServer());
        h.assertTrue(index.all().size() >= 10, "знаний в моде: " + index.all().size());
        // знание без предметов бывает (портал, пиглины) — но что-то одно должно быть
        for (Knowledge k : index.all()) {
            if (k.kind() == Knowledge.Kind.FEAT) continue; // подвиг без предметов: PartBGameTests
            h.assertTrue(!(k.items().isEmpty() && k.blocks().isEmpty() && k.entities().isEmpty()) && !k.learn().isEmpty(),
                    "пустое знание " + k.id());
        }
        h.assertTrue(index.get("bed").items().contains(Items.RED_BED), "тег #minecraft:beds не раскрыт");
        h.assertTrue(index.get("furnace").blocks().contains(Blocks.FURNACE), "блок предмета не попал в знание");

        Knowledge broken = k("broken", "\"minecraft:bread\",\"nosuchmod:thing\",\"#nosuchmod:tag\",\"плохой id\"");
        h.assertTrue(broken.items().equals(Set.of(Items.BREAD)), "неизвестные id: " + broken.items());
        h.assertTrue(broken.learn().size() == 4, "без learn должны работать все способы: " + broken.learn());
        boolean thrown = false;
        try {
            KnowledgeLoader.parse("t_stage", JsonParser.parseString("{\"name\":\"x\",\"stage\":\"ponimane\"}"));
        } catch (JsonParseException e) {
            thrown = e.getMessage().contains("ponimane");
        }
        h.assertTrue(thrown, "опечатка в стадии не замечена");
        h.succeed();
    }

    /** Список знаний доходит до клиента без потерь. */
    @GameTest(template = EMPTY, batch = BATCH)
    public static void knowledgeSync(GameTestHelper h) {
        KnowledgeIndex index = KnowledgeManager.index(h.getLevel().getServer());
        RegistryFriendlyByteBuf buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), h.getLevel().registryAccess());
        KnowledgeNetwork.SyncIndex.CODEC.encode(buf, new KnowledgeNetwork.SyncIndex(index.all(), java.util.Map.of(net.minecraft.world.item.Items.IRON_BARS, 3)));
        KnowledgeNetwork.SyncIndex decoded = KnowledgeNetwork.SyncIndex.CODEC.decode(buf);
        KnowledgeIndex got = new KnowledgeIndex(decoded.all());
        h.assertTrue(decoded.recipeStages().equals(java.util.Map.of(net.minecraft.world.item.Items.IRON_BARS, 3)),
                "стадии по рецепту потеряны: " + decoded.recipeStages());
        for (Knowledge k : index.all()) {
            Knowledge g = got.get(k.id());
            h.assertTrue(g != null && g.items().equals(k.items()) && g.blocks().equals(k.blocks()) && g.entities().equals(k.entities())
                    && g.stage() == k.stage() && g.kind() == k.kind() && g.requires().equals(k.requires()) && g.icon() == k.icon() && g.name().equals(k.name()), "потеряно при передаче: " + k.id());
        }
        h.succeed();
    }

    /** Тест 11: 300 знаний × 5 игроков — размер пакета, цена проверки предмета и изучения в тике. */
    @GameTest(template = EMPTY, batch = BATCH, timeoutTicks = 200)
    public static void knowledgeLoad300(GameTestHelper h) {
        List<Item> items = BuiltInRegistries.ITEM.stream().filter(i -> i != Items.AIR).limit(900).toList();
        List<Knowledge> list = new ArrayList<>();
        for (int i = 0; i < 300; i++) {
            list.add(k("load" + i, String.join(",", items.subList(i * 3, i * 3 + 3).stream()
                    .map(x -> "\"" + BuiltInRegistries.ITEM.getKey(x) + "\"").toList())));
        }
        with(h, 1, list, () -> {
            List<ServerPlayer> players = new ArrayList<>();
            for (int i = 0; i < 5; i++) players.add(player(h));
            Set<String> all = new HashSet<>();
            for (Knowledge k : list) all.add(k.stageKey());
            for (int i = 1; i < 5; i++) AStagesBridge.addPlayerStages(players.get(i).getUUID(), all);
            RegistryFriendlyByteBuf buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), h.getLevel().registryAccess());
            KnowledgeNetwork.SyncIndex.CODEC.encode(buf, new KnowledgeNetwork.SyncIndex(list, java.util.Map.of()));

            ServerPlayer rookie = players.get(0);
            ItemStack closed = new ItemStack(items.get(899));
            double check = 0;
            for (int round = 0; round < 2; round++) { // первый круг — прогрев
                long t = System.nanoTime();
                for (int i = 0; i < 20000; i++) {
                    if (KnowledgeAccess.allowed(rookie, closed)) h.fail("закрытый предмет доступен");
                }
                check = (System.nanoTime() - t) / 20000.0;
            }
            for (int i = 1; i < 5; i++) {
                for (int s = 0; s < 36; s++) players.get(i).getInventory().setItem(s, new ItemStack(items.get(s * 7)));
                Learning.scanInventory(players.get(i));
            }
            long t = System.nanoTime();
            for (int n = 0; n < 50; n++) for (int i = 1; i < 5; i++) Learning.scanInventory(players.get(i));
            double scan = (System.nanoTime() - t) / 200.0;
            t = System.nanoTime();
            for (int n = 0; n < 50; n++) for (ServerPlayer p : players) Learning.look(p, 1);
            double look = (System.nanoTime() - t) / 250.0;
            double tick = 5 * (scan / VivaConfig.knowledgeInventoryInterval() + look / VivaConfig.knowledgeLookInterval());
            VivaCore.LOGGER.info("ТЕСТ 11 (Viva Core): 300 знаний × 5 игроков: пакет знаний {} байт; проверка предмета {} мкс; "
                            + "инвентарь {} мкс, взгляд {} мкс на игрока; в среднем {} мс на тик сервера",
                    buf.readableBytes(), f(check / 1e3), f(scan / 1e3), f(look / 1e3), f(tick / 1e6));
            h.assertTrue(tick < 1e6, "изучение дороже 1 мс на тик: " + tick / 1e6);
        });
    }

    private static String f(double v) {
        return String.format(Locale.ROOT, "%.3f", v);
    }

    // --- тест 12: запреты ---

    /** Без знания нельзя есть, стрелять, ставить, бить, надевать; можно носить, класть в сундук, ломать блоки. */
    @GameTest(template = EMPTY, batch = BATCH)
    public static void knowledgeRestrictions(GameTestHelper h) {
        Knowledge all = k("all", "\"minecraft:bread\",\"minecraft:stone\",\"minecraft:iron_sword\",\"minecraft:iron_helmet\",\"minecraft:iron_pickaxe\"");
        with(h, 1, List.of(all), () -> {
            checkUse(h, player(h), false);
            ServerPlayer wise = player(h);
            grant(wise, all);
            checkUse(h, wise, true);

            ServerPlayer p = player(h);
            SimpleContainer box = new SimpleContainer(27);
            p.getInventory().setItem(0, new ItemStack(Items.BREAD));
            ChestMenu menu = ChestMenu.threeRows(1, p.getInventory(), box);
            menu.clicked(54, 0, ClickType.QUICK_MOVE, p);
            h.assertTrue(box.getItem(0).is(Items.BREAD), "неизвестный предмет не положить в сундук");
            menu.clicked(0, 0, ClickType.QUICK_MOVE, p);
            h.assertTrue(p.getInventory().contains(new ItemStack(Items.BREAD)), "неизвестный предмет не взять из сундука");
            BlockPos pos = h.absolutePos(new BlockPos(1, 1, 2));
            set(h, pos, Blocks.STONE);
            p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            h.assertTrue(p.gameMode.destroyBlock(pos), "неизвестный блок не ломается — софтлок");
        });
    }

    /** Закрытый предмет в руке не мешает говорить с жителем: новичок появляется с такой книгой в первой ячейке. */
    @GameTest(template = EMPTY, batch = BATCH)
    public static void lockedItemStillTalks(GameTestHelper h) {
        with(h, 1, List.of(k("all", "\"minecraft:iron_sword\"")), () -> {
            ServerPlayer p = player(h);
            p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_SWORD));
            var resident = net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.get(net.minecraft.resources.ResourceLocation.parse("vivacore:resident")).create(h.getLevel());
            PolarBear bear = h.spawn(EntityType.POLAR_BEAR, new BlockPos(1, 2, 1));
            var toResident = new net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.EntityInteractSpecific(p, InteractionHand.MAIN_HAND, resident, Vec3.ZERO);
            var toBear = new net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.EntityInteractSpecific(p, InteractionHand.MAIN_HAND, bear, Vec3.ZERO);
            net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(toResident);
            net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(toBear);
            var talk = new net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.EntityInteract(p, InteractionHand.MAIN_HAND, resident);
            net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(talk);
            resident.discard();
            bear.discard();
            h.assertTrue(!toResident.isCanceled() && !talk.isCanceled(), "житель не ответил: в руке закрытый предмет");
            h.assertTrue(toBear.isCanceled(), "на звере закрытый предмет по-прежнему не работает");
        });
    }

    private static void checkUse(GameTestHelper h, ServerPlayer p, boolean ok) {
        BlockPos floor = h.absolutePos(new BlockPos(1, 0, 1));
        set(h, floor, Blocks.DIRT);
        set(h, floor.above(), Blocks.AIR);
        p.setPos(Vec3.atBottomCenterOf(floor.offset(2, 1, 0)));
        String tail = ", знание=" + ok;

        p.getFoodData().setFoodLevel(5);
        hold(p, Items.BREAD);
        use(p);
        h.assertTrue(p.isUsingItem() == ok, "еда ПКМ" + tail);
        p.stopUsingItem();
        p.startUsingItem(InteractionHand.MAIN_HAND);
        h.assertTrue(p.isUsingItem() == ok, "использование в обход ПКМ" + tail);
        p.stopUsingItem();

        hold(p, Items.STONE);
        useOn(p, floor);
        h.assertTrue(h.getLevel().getBlockState(floor.above()).is(Blocks.STONE) == ok, "установка блока" + tail);
        set(h, floor.above(), Blocks.AIR);

        PolarBear pig = h.spawn(EntityType.POLAR_BEAR, new BlockPos(1, 2, 1));
        hold(p, Items.IRON_SWORD);
        p.attack(pig);
        h.assertTrue((pig.getHealth() < pig.getMaxHealth()) == ok, "удар" + tail);
        pig.discard();

        p.inventoryMenu.setCarried(new ItemStack(Items.IRON_HELMET));
        p.inventoryMenu.clicked(5, 0, ClickType.PICKUP, p);
        h.assertTrue(p.getItemBySlot(EquipmentSlot.HEAD).is(Items.IRON_HELMET) == ok, "броня мышкой" + tail);
        h.assertTrue(p.inventoryMenu.getCarried().isEmpty() == ok, "броня пропала с курсора" + tail);
        p.inventoryMenu.setCarried(ItemStack.EMPTY);
        p.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
        p.getInventory().clearContent();
        hold(p, Items.IRON_HELMET);
        use(p);
        h.assertTrue(p.getItemBySlot(EquipmentSlot.HEAD).is(Items.IRON_HELMET) == ok, "броня ПКМ" + tail);
        // в обход всех проверок (раздатчик, мод) — вернётся в инвентарь, а не на землю
        p.getInventory().clearContent();
        p.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.IRON_HELMET));
        KnowledgeEvents.returnUnknownArmor(p);
        h.assertTrue(p.getItemBySlot(EquipmentSlot.HEAD).isEmpty() == !ok, "броня в обход слота" + tail);
        h.assertTrue(ok || p.getInventory().contains(new ItemStack(Items.IRON_HELMET)), "снятая броня пропала");
        p.getInventory().clearContent();

        // неизвестной киркой копаешь как рукой
        hold(p, Items.IRON_PICKAXE);
        var ore = Blocks.IRON_ORE.defaultBlockState();
        h.assertTrue(p.hasCorrectToolForDrops(ore, h.getLevel(), floor) == ok, "добыча киркой" + tail);
        h.assertTrue((p.getDigSpeed(ore, floor) > 1.01f) == ok, "скорость кирки " + p.getDigSpeed(ore, floor) + tail);
        p.getInventory().clearContent();
    }

    /** Неизвестный блок не открыть; известный с неизвестным предметом в руке — можно, но предмет блок не съест. */
    @GameTest(template = EMPTY, batch = BATCH)
    public static void knowledgeBlockUse(GameTestHelper h) {
        Knowledge lever = k("lever", "\"minecraft:lever\"");
        Knowledge bread = k("bread", "\"minecraft:bread\"");
        with(h, 1, List.of(lever, bread), () -> {
            BlockPos pos = h.absolutePos(new BlockPos(1, 1, 1));
            set(h, pos.below(), Blocks.STONE);
            var off = Blocks.LEVER.defaultBlockState().setValue(LeverBlock.FACE, AttachFace.FLOOR);
            h.getLevel().setBlockAndUpdate(pos, off);
            ServerPlayer p = player(h);
            p.setPos(Vec3.atBottomCenterOf(pos.offset(2, 0, 0)));
            useOn(p, pos);
            h.assertTrue(h.getLevel().getBlockState(pos).equals(off), "неизвестный рычаг переключился");
            grant(p, lever);
            hold(p, Items.BREAD);
            useOn(p, pos);
            h.assertTrue(!h.getLevel().getBlockState(pos).equals(off), "с неизвестным предметом в руке не нажать известный рычаг");

            BlockPos box = pos.offset(0, 0, 1);
            set(h, box, Blocks.COMPOSTER);
            p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.BREAD, 64));
            useOn(p, box);
            h.assertTrue(p.getMainHandItem().getCount() == 64, "неизвестный предмет ушёл в блок");
            grant(p, bread);
            useOn(p, box);
            h.assertTrue(p.getMainHandItem().getCount() == 63, "известный предмет блок не принял");
        });
    }

    /** Слот готового продукта чужого мода — для проверки knowledge.resultSlots. */
    private static final class ModResultSlot extends Slot {
        ModResultSlot(Container c, int slot) {
            super(c, slot, 0, 0);
        }
    }

    /** Печь, коптильня, плавильня и слоты модов из конфига: неизвестный продукт не забрать (дыра задачи 12). Тест 12. */
    @GameTest(template = EMPTY, batch = BATCH)
    public static void knowledgeFurnace(GameTestHelper h) {
        Knowledge ingot = k("ingot", "\"minecraft:iron_ingot\"");
        with(h, 1, List.of(ingot), () -> {
            for (int type = 0; type < 3; type++) {
                SimpleContainer box = new SimpleContainer(3);
                box.setItem(2, new ItemStack(Items.IRON_INGOT, 5));
                ServerPlayer p = player(h);
                var data = new SimpleContainerData(4);
                AbstractContainerMenu menu = switch (type) {
                    case 0 -> new FurnaceMenu(1, p.getInventory(), box, data);
                    case 1 -> new SmokerMenu(1, p.getInventory(), box, data);
                    default -> new BlastFurnaceMenu(1, p.getInventory(), box, data);
                };
                for (ClickType click : List.of(ClickType.PICKUP, ClickType.QUICK_MOVE, ClickType.SWAP, ClickType.THROW)) {
                    menu.clicked(2, 0, click, p);
                    h.assertTrue(box.getItem(2).getCount() == 5 && menu.getCarried().isEmpty(), "печь " + type + " отдала неизвестное: " + click);
                }
                h.assertTrue(!menu.getSlot(2).mayPickup(p), "слот печи разрешает забрать неизвестное");
                // вход печи и топливо — не продукт: положил по ошибке — забери
                box.setItem(0, new ItemStack(Items.IRON_INGOT));
                menu.clicked(0, 0, ClickType.QUICK_MOVE, p);
                h.assertTrue(box.getItem(0).isEmpty(), "предмет застрял во входе печи");
                grant(p, ingot);
                menu.clicked(2, 0, ClickType.QUICK_MOVE, p);
                h.assertTrue(box.getItem(2).isEmpty(), "печь " + type + " не отдала известное");
            }
            SimpleContainer pot = new SimpleContainer(new ItemStack(Items.IRON_INGOT));
            ServerPlayer p = player(h);
            List<? extends String> before = VivaConfig.KNOWLEDGE_RESULT_SLOTS.get();
            Slot slot = new ModResultSlot(pot, 0);
            h.assertTrue(slot.mayPickup(p), "незнакомый слот закрыт без строки в конфиге");
            VivaConfig.KNOWLEDGE_RESULT_SLOTS.set(List.of(ModResultSlot.class.getName()));
            boolean closed = !slot.mayPickup(p);
            VivaConfig.KNOWLEDGE_RESULT_SLOTS.set(before);
            h.assertTrue(closed, "слот из knowledge.resultSlots не закрыт");
        });
    }

    /** Крафт: 2×2, Shift, камнерез. Результат виден как «???», но не забирается; со знанием — забирается. */
    @GameTest(template = EMPTY, batch = BATCH)
    public static void knowledgeCraft(GameTestHelper h) {
        Knowledge table = k("table", "\"minecraft:crafting_table\",\"minecraft:stone_slab\"");
        with(h, 1, List.of(table), () -> {
            for (boolean known : new boolean[] {false, true}) {
                for (ClickType click : new ClickType[] {ClickType.PICKUP, ClickType.QUICK_MOVE}) {
                    ServerPlayer p = player(h);
                    if (known) grant(p, table);
                    for (int i = 1; i <= 4; i++) p.inventoryMenu.getSlot(i).set(new ItemStack(Items.OAK_PLANKS));
                    h.assertTrue(p.inventoryMenu.getSlot(0).getItem().is(Items.CRAFTING_TABLE), "нет результата крафта");
                    p.inventoryMenu.clicked(0, 0, click, p);
                    boolean got = p.inventoryMenu.getCarried().is(Items.CRAFTING_TABLE)
                            || p.getInventory().contains(new ItemStack(Items.CRAFTING_TABLE));
                    h.assertTrue(got == known, "крафт " + click + ", знание=" + known + ", получено=" + got);
                    h.assertTrue(p.inventoryMenu.getSlot(1).getItem().isEmpty() == known, "ингредиенты, знание=" + known);
                }
                ServerPlayer p = player(h);
                if (known) grant(p, table);
                StonecutterMenu cutter = new StonecutterMenu(2, p.getInventory(), ContainerLevelAccess.create(h.getLevel(), p.blockPosition()));
                cutter.getSlot(0).set(new ItemStack(Items.STONE));
                for (int i = 0; i < cutter.getNumRecipes(); i++) {
                    cutter.clickMenuButton(p, i);
                    if (cutter.getSlot(1).getItem().is(Items.STONE_SLAB)) break;
                }
                h.assertTrue(cutter.getSlot(1).getItem().is(Items.STONE_SLAB), "камнерез не предложил плиту");
                cutter.clicked(1, 0, ClickType.PICKUP, p);
                h.assertTrue(cutter.getCarried().is(Items.STONE_SLAB) == known, "камнерез, знание=" + known);
            }
        });
    }

    /** Машины (деплойер Create — FakePlayer) и творческий режим знания не проверяют. */
    @GameTest(template = EMPTY, batch = BATCH)
    public static void knowledgeMachines(GameTestHelper h) {
        Knowledge stone = k("stone", "\"minecraft:stone\"");
        with(h, 1, List.of(stone), () -> {
            BlockPos floor = h.absolutePos(new BlockPos(1, 0, 1));
            set(h, floor, Blocks.DIRT);
            set(h, floor.above(), Blocks.AIR);
            var fake = FakePlayerFactory.getMinecraft(h.getLevel());
            fake.setPos(Vec3.atBottomCenterOf(floor.offset(2, 1, 0)));
            hold(fake, Items.STONE);
            useOn(fake, floor);
            fake.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            h.assertTrue(h.getLevel().getBlockState(floor.above()).is(Blocks.STONE), "деплойер заблокирован знанием");
            ServerPlayer p = player(h);
            h.assertTrue(!KnowledgeAccess.allowed(p, new ItemStack(Items.STONE)), "выживание: предмет должен быть закрыт");
            p.gameMode.changeGameModeForPlayer(GameType.CREATIVE);
            h.assertTrue(KnowledgeAccess.allowed(p, new ItemStack(Items.STONE)), "творческий режим заблокирован");
        });
    }

    /** Стадия и знание вместе: без знания решает стадия мода из конфига, со знанием — только знание. Тесты 12, 31. */
    @GameTest(template = EMPTY, batch = BATCH)
    public static void knowledgeStages(GameTestHelper h) {
        Knowledge shaft = k("shaft", 3, "\"create:shaft\"", "");
        with(h, 1, List.of(shaft), () -> {
            MinecraftServer server = h.getLevel().getServer();
            ServerPlayer p = player(h);
            ItemStack cog = new ItemStack(item("create:cogwheel"));
            ItemStack known = new ItemStack(item("create:shaft"));
            ItemStack brass = new ItemStack(item("create:brass_ingot"));
            h.assertTrue(!KnowledgeAccess.allowed(p, cog), "стадия 1: Create открыт");
            h.assertTrue(Learning.learn(p, shaft) == Learning.Result.STAGE_CLOSED, "знание закрытой стадии изучилось");
            ServerStage.set(server, 3);
            h.assertTrue(ServerStage.get(server) == 3, "стадия не сохранилась в AStages: " + ServerStage.get(server));
            h.assertTrue(KnowledgeAccess.allowed(p, cog), "стадия 3: шестерня без знания закрыта");
            h.assertTrue(!KnowledgeAccess.allowed(p, brass), "стадия 3: латунь открыта раньше времени");
            h.assertTrue(!KnowledgeAccess.allowed(p, known), "стадия 3: вал без знания открыт");
            h.assertTrue(Learning.learn(p, shaft) == Learning.Result.LEARNED && KnowledgeAccess.allowed(p, known), "вал не изучился");
            ServerStage.set(server, 4);
            h.assertTrue(KnowledgeAccess.allowed(p, brass), "стадия 4: латунь закрыта");
            h.assertTrue(KnowledgeAccess.allowed(p, new ItemStack(Items.DIRT)), "обычный предмет закрыт");
        });
    }

    // --- шесть способов изучения ---

    /** 1: ингредиенты хоть раз были в инвентаре; прогресс «2 из 4», сохранение, стадия открылась позже. */
    @GameTest(template = EMPTY, batch = BATCH)
    public static void learnIngredients(GameTestHelper h) {
        // поршень: доски, булыжник, железо, красная пыль
        Knowledge piston = k("piston", 2, "\"minecraft:piston\"", ",\"learn\":[{\"type\":\"ingredients\"}]");
        with(h, 1, List.of(piston), () -> {
            MinecraftServer server = h.getLevel().getServer();
            ServerPlayer p = player(h);
            p.getInventory().setItem(3, new ItemStack(Items.BIRCH_PLANKS));
            Learning.scanInventory(p);
            p.getInventory().clearContent(); // достаточно, что предмет был когда-то
            p.getInventory().setItem(5, new ItemStack(Items.COBBLESTONE));
            Learning.scanInventory(p);
            h.assertTrue(Learning.progress(p, piston).equals(new KnowledgeRecipes.Progress(2, 4)), "прогресс: " + Learning.progress(p, piston));

            var saved = KnowledgeProgress.CODEC.encodeStart(JsonOps.INSTANCE, p.getData(VivaRegistries.KNOWLEDGE_PROGRESS)).getOrThrow();
            h.assertTrue(KnowledgeProgress.CODEC.parse(JsonOps.INSTANCE, saved).getOrThrow().has(Items.COBBLESTONE), "прогресс не сохраняется");

            Learning.onItemSeen(p, Items.IRON_INGOT);
            Learning.onItemSeen(p, Items.REDSTONE);
            h.assertTrue(Learning.progress(p, piston).complete() && !knows(p, piston), "изучено при закрытой стадии");
            ServerStage.set(server, 2);
            Learning.recheck(p);
            h.assertTrue(knows(p, piston), "стадия открылась, а накопленное не засчиталось");
        });
    }

    /** 2: подобрал предмет или добыл блок. */
    @GameTest(template = EMPTY, batch = BATCH)
    public static void learnPickup(GameTestHelper h) {
        Knowledge bread = k("bread", 1, "\"minecraft:bread\"", ",\"learn\":[{\"type\":\"pickup\"}]");
        Knowledge ore = k("ore", 1, "\"minecraft:coal_ore\"", ",\"learn\":[{\"type\":\"pickup\"}]");
        Knowledge look = k("look", 1, "\"minecraft:dirt\"", ",\"learn\":[{\"type\":\"look\"}]");
        with(h, 1, List.of(bread, ore, look), () -> {
            ServerPlayer p = player(h);
            p.getInventory().setItem(0, new ItemStack(Items.BREAD));
            p.getInventory().setItem(1, new ItemStack(Items.DIRT));
            Learning.scanInventory(p);
            h.assertTrue(knows(p, bread), "находка не засчиталась");
            h.assertTrue(!knows(p, look), "изучено способом, которого нет в файле");
            BlockPos pos = h.absolutePos(new BlockPos(1, 1, 2));
            set(h, pos, Blocks.COAL_ORE);
            p.gameMode.destroyBlock(pos);
            h.assertTrue(knows(p, ore), "добытый блок не засчитался");
        });
    }

    /** 3: взгляд ~1,5 с на блок и на моба; сквозь стену, издалека, с перерывом — нет. */
    @GameTest(template = EMPTY, batch = BATCH, timeoutTicks = 200)
    public static void learnLook(GameTestHelper h) {
        // моб стоит в соседнем чанке: сервер не сразу подключает там сущностей, и луч их не находит (1 прогон из 10)
        BlockPos from = h.absolutePos(BlockPos.ZERO);
        ChunkPos a = new ChunkPos(from), b = new ChunkPos(from.offset(1, 0, 16));
        ChunkPos.rangeClosed(a, b).forEach(c -> h.getLevel().setChunkForced(c.x, c.z, true));
        h.runAfterDelay(20, () -> {
            learnLookReady(h);
            ChunkPos.rangeClosed(a, b).forEach(c -> h.getLevel().setChunkForced(c.x, c.z, false));
        });
    }

    private static void learnLookReady(GameTestHelper h) {
        Knowledge gold = k("gold", 1, "\"minecraft:gold_block\"", ",\"learn\":[{\"type\":\"look\"}]");
        Knowledge pigK = k("pig", 1, "", ",\"entities\":[\"minecraft:polar_bear\"],\"learn\":[{\"type\":\"look\"}]");
        with(h, 1, List.of(gold, pigK), () -> {
            BlockPos eye = h.absolutePos(new BlockPos(1, 40, 1)); // в пустом воздухе, выше соседних тестов
            ServerPlayer p = player(h);
            p.setPos(eye.getX() + 0.5, eye.getY() - p.getEyeHeight() + 0.5, eye.getZ() + 0.5);
            p.setYRot(0); // +Z
            p.setXRot(0);
            p.setYHeadRot(0);
            int step = VivaConfig.knowledgeLookInterval(), need = VivaConfig.knowledgeLookTicks() / step;
            BlockPos near = eye.offset(0, 0, 6), far = eye.offset(0, 0, 10), wall = eye.offset(0, 0, 3);
            set(h, far, Blocks.GOLD_BLOCK);
            look(p, need + 2, step);
            h.assertTrue(!knows(p, gold), "изучено с 10 блоков");
            set(h, near, Blocks.GOLD_BLOCK);
            set(h, wall, Blocks.STONE);
            look(p, need + 2, step);
            h.assertTrue(!knows(p, gold), "изучено сквозь стену");
            set(h, wall, Blocks.AIR);
            look(p, need - 1, step);
            set(h, wall, Blocks.STONE);
            look(p, 1, step);
            set(h, wall, Blocks.AIR);
            look(p, need - 1, step);
            h.assertTrue(!knows(p, gold), "изучено мельком: счёт не сбросился");
            look(p, 1, step);
            h.assertTrue(knows(p, gold), "взгляд 1,5 с не засчитался");
            set(h, near, Blocks.AIR);
            set(h, far, Blocks.AIR);

            PolarBear pig = h.spawn(EntityType.POLAR_BEAR, new BlockPos(1, 2, 1));
            pig.setNoAi(true);
            pig.setPos(eye.getX() + 0.5, eye.getY(), eye.getZ() + 14.5);
            look(p, need, step);
            boolean seen = knows(p, pigK);
            pig.discard();
            h.assertTrue(seen, "моб с 14 блоков не изучен");
        });
    }

    private static void look(ServerPlayer p, int times, int step) {
        for (int i = 0; i < times; i++) Learning.look(p, step);
    }

    /**
     * Livestock Overhaul ставит своих животных вместо ванильных (23.12): знание о корове узнают взглядом на его корову. Без мода — только
     * ванильные. Номера в «09 Тесты» нет.
     */
    @GameTest(template = EMPTY, batch = BATCH)
    public static void livestockCounts(GameTestHelper h) {
        KnowledgeIndex real = KnowledgeManager.index(h.getLevel().getServer());
        h.assertTrue(real.byLook(EntityType.COW).contains(real.get("cow")), "ванильная корова не учит");
        if (!net.neoforged.fml.ModList.get().isLoaded("dragnlivestock")) {
            h.succeed();
            return;
        }
        for (String a : List.of("cow", "mooshroom", "pig", "sheep", "chicken", "horse", "donkey", "mule", "llama", "camel", "goat", "rabbit", "bee", "frog", "cod", "salmon")) {
            var own = net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getOptional(net.minecraft.resources.ResourceLocation.parse("dragnlivestock:o_" + a));
            var vanilla = net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.get(net.minecraft.resources.ResourceLocation.parse(a));
            h.assertTrue(own.isPresent(), "в моде нет o_" + a);
            h.assertTrue(real.of(own.get()).equals(real.of(vanilla)) && real.byLook(own.get()).equals(real.byLook(vanilla)), "o_" + a + " учит не тому же, что " + a);
        }
        Knowledge cow = real.get("cow");
        with(h, 1, List.of(cow), () -> {
            BlockPos eye = h.absolutePos(new BlockPos(1, 60, 1));
            ServerPlayer p = player(h);
            p.setPos(eye.getX() + 0.5, eye.getY() - p.getEyeHeight() + 0.5, eye.getZ() + 0.5);
            p.setYRot(0);
            p.setXRot(0);
            p.setYHeadRot(0);
            var beast = net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.get(net.minecraft.resources.ResourceLocation.parse("dragnlivestock:o_cow")).create(h.getLevel());
            beast.setNoGravity(true);
            beast.setPos(eye.getX() + 0.5, eye.getY(), eye.getZ() + 6.5);
            h.assertTrue(h.getLevel().addFreshEntity(beast), "o_cow не встала в мир");
            int step = VivaConfig.knowledgeLookInterval();
            look(p, VivaConfig.knowledgeLookTicks() / step, step);
            boolean seen = knows(p, cow);
            beast.discard();
            h.assertTrue(seen, "взгляд на o_cow не учит корове");
        });
    }

    /** 4: у другого игрока предмет в руках или надет. Сам луч взгляда — общий с learnLook. */
    @GameTest(template = EMPTY, batch = BATCH)
    public static void learnFromPlayer(GameTestHelper h) {
        Knowledge helmet = k("helmet", 1, "\"minecraft:iron_helmet\"", ",\"learn\":[{\"type\":\"look_player\"}]");
        Knowledge bow = k("bow", 1, "\"minecraft:bow\"", ",\"learn\":[{\"type\":\"look_player\"}]");
        Knowledge hidden = k("hidden", 1, "\"minecraft:shield\"", ",\"learn\":[{\"type\":\"pickup\"}]");
        with(h, 1, List.of(helmet, bow, hidden), () -> {
            ServerPlayer other = player(h);
            other.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.IRON_HELMET));
            other.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.BOW));
            other.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.SHIELD));
            Set<Knowledge> shown = Learning.shownBy(KnowledgeManager.index(h.getLevel().getServer()), other);
            h.assertTrue(shown.equals(Set.of(helmet, bow)), "видно у игрока: " + shown.stream().map(Knowledge::id).toList());
        });
    }

    /** 5 и 6: страница и кристалл. */
    @GameTest(template = EMPTY, batch = BATCH)
    public static void learnPageAndCrystal(GameTestHelper h) {
        Knowledge bread = k("bread", "\"minecraft:bread\"");
        Knowledge late = k("late", 3, "\"minecraft:bow\"", "");
        with(h, 1, List.of(bread, late), () -> {
            ServerPlayer p = player(h);
            p.setItemInHand(InteractionHand.MAIN_HAND, KnowledgePageItem.of(late.id()));
            use(p);
            h.assertTrue(!knows(p, late) && !p.getMainHandItem().isEmpty(), "страница закрытой стадии сработала или пропала");
            p.setItemInHand(InteractionHand.MAIN_HAND, KnowledgePageItem.of(bread.id()));
            use(p);
            h.assertTrue(knows(p, bread) && p.getMainHandItem().isEmpty(), "страница не изучена или не потрачена");
            p.setItemInHand(InteractionHand.MAIN_HAND, KnowledgePageItem.of(bread.id()));
            use(p);
            h.assertTrue(!p.getMainHandItem().isEmpty(), "страница известного знания потрачена зря");

            ServerPlayer rookie = player(h);
            hold(rookie, VivaRegistries.MEMORY_CRYSTAL.get());
            rookie.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.BREAD));
            use(rookie);
            h.assertTrue(!rookie.getMainHandItem().has(VivaRegistries.MEMORY), "незнающий записал кристалл");
            // владелец записал — отдал — другой изучил; у владельца осталось
            hold(p, VivaRegistries.MEMORY_CRYSTAL.get());
            p.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.BREAD));
            use(p);
            ItemStack crystal = p.getMainHandItem();
            h.assertTrue(new MemoryCrystal(bread.id(), p.getGameProfile().getName()).equals(crystal.get(VivaRegistries.MEMORY)), "кристалл не записан");
            rookie.setItemInHand(InteractionHand.MAIN_HAND, crystal.copy());
            use(rookie);
            h.assertTrue(knows(rookie, bread) && knows(p, bread), "кристалл не передал знание или забрал у владельца");
            h.assertTrue(rookie.getMainHandItem().isEmpty(), "кристалл не потрачен");
        });
    }

    // --- испытание стадии и команды ---

    /** Испытание: каждое знание знает хотя бы один игрок; все они не в сети (TestPlayers нет в списке игроков). */
    @GameTest(template = EMPTY, batch = BATCH)
    public static void stageTrial(GameTestHelper h) {
        String run = Long.toHexString(System.nanoTime()); // файлы стадий остаются от прошлых прогонов
        Knowledge a = k("trial_a" + run, 2, "\"minecraft:bread\"", ""), b = k("trial_b" + run, 2, "\"minecraft:bow\"", "");
        with(h, 1, List.of(a, b), () -> {
            MinecraftServer server = h.getLevel().getServer();
            ServerPlayer p = player(h), q = player(h);
            h.assertTrue(StageTrial.missing(server, 2).size() == 2 && !StageTrial.isReady(server, 2), "никто не знает, а не хватает " + StageTrial.missing(server, 2).size());
            grant(p, a);
            AStagesBridge.forget(p); // как после выхода: читаем из файла
            // 1 из 2 при 60 % (вниз → нужно 1) — уже хватает
            h.assertTrue(StageTrial.missing(server, 2).equals(List.of(b)), "осталось одно знание");
            h.assertTrue(StageTrial.isReady(server, 2) == (1 >= StageTrial.requiredFor(2, 2)), "порог 60 % от 2 знаний");
            grant(q, b);
            AStagesBridge.forget(q);
            h.assertTrue(StageTrial.isReady(server, 2), "всё известно двум разным игрокам, а испытание закрыто");
            h.assertTrue(!StageTrial.isReady(server, 3), "стадия без знаний открыла испытание");
        });
    }

    /** Старый конфиг переносится под знания Г1 один раз; что Батыр правил руками — не трогаем, до переноса и после. */
    @GameTest(template = EMPTY, batch = "design_migration")
    public static void oldConfigMovesToDesignA(GameTestHelper h) {
        var trial = List.copyOf(VivaConfig.KNOWLEDGE_TRIAL_PERCENT.get());
        var table = List.copyOf(VivaConfig.STORY_TABLE.get());
        var stages = List.copyOf(VivaConfig.KNOWLEDGE_ITEM_STAGES.get());
        int tenths = VivaConfig.CYBER_KNOWLEDGE_TENTHS.get(), points = VivaConfig.BOND_POINTS_PER_KNOWLEDGE.get();
        var mode = VivaConfig.PROJECT_MODE.get();
        try {
            VivaConfig.designMigrationForTests(false);
            VivaConfig.KNOWLEDGE_TRIAL_PERCENT.set(List.of(60, 60, 60, 60, 60));
            VivaConfig.CYBER_KNOWLEDGE_TENTHS.set(3);
            VivaConfig.BOND_POINTS_PER_KNOWLEDGE.set(1);
            VivaConfig.PROJECT_MODE.set(dev.rezus.vivacore.project.Project.Mode.STAGE);
            VivaConfig.STORY_TABLE.set(List.of("1|50|fullmoon|fullmoon", "2|30|zombie|zombie,bloodmoon", "2|70|boss:yeti|boss",
                    "3|40|meteor|meteor,weather:rain", "3|80|marauders|marauders", "4|20|noticed|noticed", "4|50|outbreak|outbreak,weather:snow",
                    "4|80|army|", "5|0|nuke|nuke*0.2"));
            VivaConfig.KNOWLEDGE_ITEM_STAGES.set(stages.stream().filter(s -> !s.startsWith("ntgl=")).toList());
            h.assertTrue(VivaConfig.migrateForTests(), "перенос сработал");
            h.assertTrue(VivaConfig.KNOWLEDGE_TRIAL_PERCENT.get().equals(List.of(80, 65, 65, 60, 60)), "испытания 80 и 65 %");
            h.assertTrue(VivaConfig.CYBER_KNOWLEDGE_TENTHS.get() == 4 && VivaConfig.BOND_POINTS_PER_KNOWLEDGE.get() == 2, "вместимость и близость");
            h.assertTrue(VivaConfig.STORY_TABLE.get().equals(VivaConfig.STORY_TABLE.getDefault()) && VivaConfig.STORY_TABLE.get().contains("4|55|boss:mech_titan|boss:mech_titan"), "пороги событий");
            h.assertTrue(VivaConfig.PROJECT_MODE.get() == dev.rezus.vivacore.project.Project.Mode.PART, "Пуск — вместе со знаниями");
            h.assertTrue(VivaConfig.KNOWLEDGE_ITEM_STAGES.get().contains("ntgl=ponimanie"), "оружейная библиотека — стадия 4");
            VivaConfig.CYBER_KNOWLEDGE_TENTHS.set(3);
            VivaConfig.PROJECT_MODE.set(dev.rezus.vivacore.project.Project.Mode.STAGE);
            VivaConfig.migrateForTests();
            h.assertTrue(VivaConfig.CYBER_KNOWLEDGE_TENTHS.get() == 3 && VivaConfig.PROJECT_MODE.get() == dev.rezus.vivacore.project.Project.Mode.STAGE,
                    "вернули руками после переноса — так и осталось");
            VivaConfig.designMigrationForTests(false);
            VivaConfig.KNOWLEDGE_TRIAL_PERCENT.set(List.of(70, 60, 60, 60, 60));
            VivaConfig.STORY_TABLE.set(List.of("2|30|zombie|zombie"));
            VivaConfig.migrateForTests();
            h.assertTrue(VivaConfig.KNOWLEDGE_TRIAL_PERCENT.get().equals(List.of(70, 60, 60, 60, 60)) && VivaConfig.STORY_TABLE.get().equals(List.of("2|30|zombie|zombie")),
                    "правленое руками не тронуто");
        } finally {
            VivaConfig.designMigrationForTests(true);
            VivaConfig.KNOWLEDGE_TRIAL_PERCENT.set(trial);
            VivaConfig.STORY_TABLE.set(table);
            VivaConfig.KNOWLEDGE_ITEM_STAGES.set(stages);
            VivaConfig.CYBER_KNOWLEDGE_TENTHS.set(tenths);
            VivaConfig.BOND_POINTS_PER_KNOWLEDGE.set(points);
            VivaConfig.PROJECT_MODE.set(mode);
        }
        h.succeed();
    }

    /** Перенос под Г2 и баланс 21.12: прежние значения меняются, свои строки и числа Батыра остаются. Номера в «09 Тесты» нет. */
    @GameTest(template = EMPTY, batch = "design_migration")
    public static void oldConfigMovesToDesignB(GameTestHelper h) {
        List<net.neoforged.neoforge.common.ModConfigSpec.ConfigValue<java.util.List<? extends String>>> lists =
                List.of(VivaConfig.STORY_TABLE, VivaConfig.ORDERS_POOL, VivaConfig.PROJECT_NEEDS, VivaConfig.SHOP_ENTRIES);
        List<java.util.List<? extends String>> was = new java.util.ArrayList<>();
        lists.forEach(v -> was.add(v.get()));
        var levels = VivaConfig.BOND_LEVELS.get();
        var bonus = VivaConfig.CYBER_STAGE_BONUS.get();
        var coins = VivaConfig.ORDERS_DAILY_COINS.get();
        int magic = VivaConfig.VILLAGE_MAGIC_ORDERS.get();
        try {
            VivaConfig.designBMigrationForTests(false);
            VivaConfig.BOND_LEVELS.set(List.of(5, 15, 35, 70, 120, 200));
            VivaConfig.CYBER_STAGE_BONUS.set(List.of(0, 5, 15, 30, 50));
            VivaConfig.ORDERS_DAILY_COINS.set(List.of(24, 40, 64, 110, 160));
            VivaConfig.VILLAGE_MAGIC_ORDERS.set(10);
            // как было в файле до 21.12
            VivaConfig.STORY_TABLE.set(List.of("1|50|fullmoon|fullmoon", "2|37|zombie|zombie,bloodmoon", "2|48|boss:yeti|boss",
                    "3|50|meteor|meteor,weather:rain", "3|60|marauders|marauders", "4|58|noticed|noticed", "4|62|outbreak|outbreak,weather:snow",
                    "4|68|army|", "5|0|nuke|nuke*0.2"));
            VivaConfig.ORDERS_POOL.set(VivaConfig.ORDERS_POOL.getDefault().stream().map(x -> x.replace("wheat_flour|32|", "wheat_flour|16|").replace("shaft|64|", "shaft|32|")).toList());
            VivaConfig.PROJECT_NEEDS.set(VivaConfig.PROJECT_NEEDS.getDefault().stream().filter(x -> !x.contains("sturdy_sheet") && !x.contains("levitite"))
                    .map(x -> x.replace("andesite_alloy|512", "andesite_alloy|1024").replace("dish_block|8", "dish_block|16")).toList());
            VivaConfig.SHOP_ENTRIES.set(VivaConfig.SHOP_ENTRIES.getDefault().stream()
                    .filter(x -> !x.contains("brass") && !x.contains("pearl") && !x.contains("rubber")).toList());
            h.assertTrue(VivaConfig.migrateForTests(), "перенос сработал");
            for (var v : lists) h.assertTrue(v.get().equals(v.getDefault()), v.getPath() + " — как по умолчанию: " + v.get());
            h.assertTrue(VivaConfig.STORY_TABLE.get().contains("4|50|army|"), "порог армии");
            h.assertTrue(VivaConfig.BOND_LEVELS.get().equals(List.of(5, 20, 60, 140, 230, 330)) && VivaConfig.CYBER_STAGE_BONUS.get().equals(List.of(0, 5, 15, 35, 55))
                    && VivaConfig.ORDERS_DAILY_COINS.get().equals(VivaConfig.ORDERS_DAILY_COINS.getDefault()) && VivaConfig.VILLAGE_MAGIC_ORDERS.get() == 16, "числа");
            VivaConfig.designBMigrationForTests(false);
            VivaConfig.VILLAGE_MAGIC_ORDERS.set(7);
            VivaConfig.ORDERS_POOL.set(List.of("flour|bring|3|create:wheat_flour|20|20", "shafts|bring|3|create:shaft|32|18"));
            VivaConfig.SHOP_ENTRIES.set(List.of("sell|create:brass_ingot|1|1|1", "buy|minecraft:bone|32|2|8"));
            VivaConfig.migrateForTests();
            h.assertTrue(VivaConfig.VILLAGE_MAGIC_ORDERS.get() == 7, "своё число осталось");
            h.assertTrue(VivaConfig.ORDERS_POOL.get().equals(List.of("flour|bring|3|create:wheat_flour|20|20", "shafts|bring|3|create:shaft|64|18")), "своя строка осталась, прежняя — новая");
            h.assertTrue(VivaConfig.SHOP_ENTRIES.get().stream().filter(x -> x.contains("brass")).toList().equals(List.of("sell|create:brass_ingot|1|1|1")), "второй латуни нет");
        } finally {
            VivaConfig.designBMigrationForTests(true);
            for (int i = 0; i < lists.size(); i++) lists.get(i).set(was.get(i));
            VivaConfig.BOND_LEVELS.set(levels);
            VivaConfig.CYBER_STAGE_BONUS.set(bonus);
            VivaConfig.ORDERS_DAILY_COINS.set(coins);
            VivaConfig.VILLAGE_MAGIC_ORDERS.set(magic);
        }
        h.succeed();
    }

    /** Перенос под баланс 22.12 (заметка 26): 128 стержней → 64, пороги репутации 60 → 70; свои числа Батыра остаются. Номера в «09 Тесты» нет. */
    @GameTest(template = EMPTY, batch = "design_migration")
    public static void oldConfigMovesToBalanceC(GameTestHelper h) {
        var needs = VivaConfig.PROJECT_NEEDS.get();
        var levels = VivaConfig.REPUTATION_LEVELS.get();
        try {
            VivaConfig.balanceCMigrationForTests(false);
            VivaConfig.PROJECT_NEEDS.set(VivaConfig.PROJECT_NEEDS.getDefault().stream().map(x -> x.replace("blaze_rod|64", "blaze_rod|128")).toList());
            VivaConfig.REPUTATION_LEVELS.set(List.of(60, 30, 15, 5));
            h.assertTrue(VivaConfig.migrateForTests(), "перенос сработал");
            h.assertTrue(VivaConfig.PROJECT_NEEDS.get().equals(VivaConfig.PROJECT_NEEDS.getDefault()) && VivaConfig.PROJECT_NEEDS.get().contains("engine|minecraft:blaze_rod|64"),
                    "стержней 64: " + VivaConfig.PROJECT_NEEDS.get());
            h.assertTrue(VivaConfig.REPUTATION_LEVELS.get().equals(VivaConfig.REPUTATION_LEVELS.getDefault()), "пороги по умолчанию: " + VivaConfig.REPUTATION_LEVELS.get());
            VivaConfig.balanceCMigrationForTests(false);
            VivaConfig.PROJECT_NEEDS.set(List.of("engine|minecraft:blaze_rod|100"));
            VivaConfig.REPUTATION_LEVELS.set(List.of(80, 40, 20, 5));
            VivaConfig.migrateForTests();
            h.assertTrue(VivaConfig.PROJECT_NEEDS.get().equals(List.of("engine|minecraft:blaze_rod|100")) && VivaConfig.REPUTATION_LEVELS.get().equals(List.of(80, 40, 20, 5)),
                    "свои числа Батыра остались");
        } finally {
            VivaConfig.balanceCMigrationForTests(true);
            VivaConfig.PROJECT_NEEDS.set(needs);
            VivaConfig.REPUTATION_LEVELS.set(levels);
        }
        h.succeed();
    }

    /** Стадия 1 открывает вторую сама, как пройден порог испытания (Батыр 16.12), без команды; стадия 2 — нет (у неё своё испытание). */
    @GameTest(template = EMPTY, batch = BATCH)
    public static void stageOneOpensItself(GameTestHelper h) {
        String run = Long.toHexString(System.nanoTime());
        Knowledge a = k("auto_a" + run, 1, "\"minecraft:bread\"", ""), b = k("auto_b" + run, 1, "\"minecraft:bow\"", ""),
                c = k("auto_c" + run, 1, "\"minecraft:apple\"", ""), d = k("auto_d" + run, 2, "\"minecraft:stick\"", "");
        with(h, 1, List.of(a, b, c, d), () -> {
            MinecraftServer server = h.getLevel().getServer();
            ServerPlayer p = player(h);
            StageTrial.autoInTests = true;
            try {
                // 3 знания стадии 1: порог 60 % → хватает одного, 80 % → двух; без знаний стадия стоит
                int need = StageTrial.requiredFor(3, 1);
                h.assertTrue(!StageTrial.advanceIfReady(server) && ServerStage.get(server) == 1, "стадия 1 открылась без знаний");
                List<Knowledge> own = List.of(a, b, c);
                for (int i = 0; i < need; i++) {
                    h.assertTrue(ServerStage.get(server) == 1, i + " из 3 (порог " + need + ") — рано");
                    Learning.learn(p, own.get(i));
                }
                h.assertTrue(ServerStage.get(server) == 2, "порог " + need + " из 3 — стадия 2 не открылась сама");
                Learning.learn(p, d);
                h.assertTrue(ServerStage.get(server) == 2, "стадия 2 открыла третью без испытания");
            } finally {
                StageTrial.autoInTests = false;
            }
            h.assertTrue(VivaConfig.knowledgeAutoAdvance(1) && !VivaConfig.knowledgeAutoAdvance(2), "по умолчанию сама — только стадия 1");
        });
    }

    /**
     * Испытание стадии 3 (21.12, часть C): 19 стержней при знаниях — нет; 20 стержней без порога знаний — нет; 20 и порог —
     * стадия 4. Порог — knowledge.trialPercent стадии 3 (65 %): 5 знаний, нужно 3. Воронка берёт только стержни.
     */
    @GameTest(template = EMPTY, batch = BATCH)
    public static void rodTrialOpensStageFour(GameTestHelper h) {
        String run = Long.toHexString(System.nanoTime());
        List<Knowledge> five = new java.util.ArrayList<>();
        for (int i = 0; i < 5; i++) five.add(k("rod_" + i + run, 3, "\"minecraft:" + List.of("bread", "bow", "apple", "stick", "bone").get(i) + "\"", ""));
        MinecraftServer server = h.getLevel().getServer();
        int rodsBefore = dev.rezus.vivacore.project.RodTrial.have(server);
        with(h, 3, five, () -> {
            ServerPlayer p = player(h);
            StageTrial.autoInTests = true;
            try {
                int need = StageTrial.requiredFor(5, 3), rods = dev.rezus.vivacore.project.RodTrial.need();
                h.assertTrue(need == 3 && rods == 20, "порог 3 из 5 и 20 стержней, а " + need + " и " + rods);
                var rod = new ItemStack(net.minecraft.world.item.Items.BLAZE_ROD, 64);
                h.assertTrue(dev.rezus.vivacore.project.RodTrial.room(server, new ItemStack(net.minecraft.world.item.Items.STICK)) == 0, "палку не берёт");
                // 20 стержней, знаний меньше порога (2 из 5 = 40 %) — стадия стоит
                dev.rezus.vivacore.project.RodTrial.set(server, 0);
                Learning.learn(p, five.get(0));
                Learning.learn(p, five.get(1));
                h.assertTrue(dev.rezus.vivacore.project.RodTrial.room(server, rod) == 20, "воронка возьмёт 20");
                h.assertTrue(dev.rezus.vivacore.project.RodTrial.give(server, 25, p) == 20, "сверх 20 не берёт");
                h.assertTrue(ServerStage.get(server) == 3, "20 стержней без порога знаний — стадия 4 открылась");
                Learning.learn(p, five.get(2));
                h.assertTrue(ServerStage.get(server) == 4, "20 стержней и 60 % — стадия 4 не открылась");
                h.assertTrue(dev.rezus.vivacore.project.RodTrial.give(server, 1, p) == 0, "после стадии 3 сбор закрыт");
                // 19 стержней при пройденном пороге — стадия стоит; двадцатый — открывает
                ServerStage.set(server, 3);
                dev.rezus.vivacore.project.RodTrial.set(server, 0);
                dev.rezus.vivacore.project.RodTrial.give(server, 19, null);
                h.assertTrue(ServerStage.get(server) == 3, "19 стержней — стадия 4 открылась");
                dev.rezus.vivacore.project.RodTrial.give(server, 1, null);
                h.assertTrue(ServerStage.get(server) == 4, "двадцатый стержень от воронки не открыл стадию 4");
            } finally {
                StageTrial.autoInTests = false;
                dev.rezus.vivacore.project.RodTrial.set(server, rodsBefore);
            }
        });
    }

    /** Испытание по доле (задача 19, п. 10): на одно знание меньше порога — не пройдено, ровно порог — пройдено; вниз. */
    @GameTest(template = EMPTY, batch = BATCH)
    public static void stageTrialPercent(GameTestHelper h) {
        h.assertTrue(StageTrial.required(102, 60) == 61, "60 % от 102 — 61, а не " + StageTrial.required(102, 60));
        h.assertTrue(!StageTrial.ready(60, 102, 60), "60 из 102 при 60 % открыли испытание");
        h.assertTrue(StageTrial.ready(61, 102, 60), "61 из 102 при 60 % не открыли испытание");
        h.assertTrue(StageTrial.required(4, 60) == 2 && StageTrial.required(4, 100) == 4, "округление вниз");
        h.assertTrue(StageTrial.required(1, 60) == 1, "хотя бы одно знание");
        h.assertTrue(!StageTrial.ready(0, 0, 60), "стадия без знаний открыла испытание");
        // значение по умолчанию, а не из файла: в старом run/config остаётся 60
        h.assertTrue(VivaConfig.KNOWLEDGE_TRIAL_PERCENT.getDefault().equals(List.of(80, 65, 65, 60, 60)), "по умолчанию 80, 65, 65, 60, 60 %");
        h.succeed();
    }

    /** Команды stage set, status, info; выдача и отзыв. Разбор имени игрока — в runServer: в GameTest нет кэша профилей. */
    @GameTest(template = EMPTY, batch = BATCH)
    public static void knowledgeCommands(GameTestHelper h) {
        Knowledge a = k("cmd_a" + Long.toHexString(System.nanoTime()), "\"minecraft:bread\""), b = k("cmd_b", 2, "\"minecraft:bow\"", "");
        with(h, 1, List.of(a, b), () -> {
            MinecraftServer server = h.getLevel().getServer();
            ServerPlayer p = player(h);
            h.assertTrue(run(server, "viva admin stage set 2") == 2 && ServerStage.get(server) == 2, "/viva admin stage set не сработала");
            h.assertTrue(run(server, "viva admin stage 1") == 1 && run(server, "viva admin stage") == 1, "/viva admin stage не сработала");
            h.assertTrue(run(server, "viva admin knowledge status rozhdenie") == 1, "status: знания нет ни у кого");
            h.assertTrue(KnowledgeCommands.change(p.getUUID(), List.of(a), true) == 1 && knows(p, a) && !knows(p, b), "grant одного знания");
            h.assertTrue(run(server, "viva admin knowledge status 1") == 0, "status: знание есть, а команда говорит, что нет");
            h.assertTrue(KnowledgeCommands.change(p.getUUID(), List.of(a, b), true) == 1 && knows(p, b), "grant all");
            h.assertTrue(KnowledgeCommands.change(p.getUUID(), List.of(a), false) == 1 && !knows(p, a) && knows(p, b), "revoke одного знания");
            h.assertTrue(run(server, "viva knowledge info " + a.id()) == 1, "info из консоли");
            h.assertTrue(run(server, "viva knowledge info nosuch") == -1 && run(server, "viva admin knowledge status x") == -1, "ошибка не отвергнута");
        });
    }

    /** Результат команды; -1 — ошибка. */
    private static int run(MinecraftServer server, String command) {
        try {
            return server.getCommands().getDispatcher().execute(command, server.createCommandSourceStack().withSuppressedOutput());
        } catch (com.mojang.brigadier.exceptions.CommandSyntaxException e) {
            return -1;
        }
    }

    // --- планшет (задача 13; своего номера в «09 Тесты» нет) ---

    /** Заметка: до 30 символов, без §, только к изученному; другому игроку не приходит. */
    @GameTest(template = EMPTY, batch = BATCH)
    public static void tabletNote(GameTestHelper h) {
        Knowledge bread = k("bread", "\"minecraft:bread\""), stone = k("stone", "\"minecraft:stone\"");
        with(h, 1, List.of(bread, stone), () -> {
            ServerPlayer author = player(h), other = player(h);
            grant(author, bread);
            grant(other, bread);
            String saved = Tablet.setNote(author, bread.id(), "  §cя".repeat(40));
            h.assertTrue(saved != null && saved.length() <= VivaConfig.knowledgeNoteLength() && saved.indexOf('§') < 0, "заметка: " + saved);
            h.assertTrue(Tablet.setNote(author, stone.id(), "x") == null, "заметка к неизученному сохранилась");
            h.assertTrue(Tablet.setNote(author, "nosuch", "x") == null, "заметка к несуществующему сохранилась");
            h.assertTrue(saved.equals(Tablet.state(author, "").notes().get(bread.id())), "автор не видит свою заметку");
            h.assertTrue(Tablet.state(other, "").notes().isEmpty(), "чужая заметка видна");
            Tablet.setNote(author, bread.id(), "");
            h.assertTrue(Tablet.state(author, "").notes().isEmpty(), "пустая заметка не удалилась");
        });
    }

    /** Данные экрана: прогресс, испытание, «маска спадает» один раз — и без потерь в пакете. */
    @GameTest(template = EMPTY, batch = BATCH)
    public static void tabletSync(GameTestHelper h) {
        Knowledge furnace = k("furnace", "\"minecraft:furnace\""), bread = k("bread", "\"minecraft:bread\"");
        Knowledge future = k("future", 2, "\"minecraft:torch\"", "");
        with(h, 1, List.of(furnace, bread, future), () -> {
            ServerPlayer p = player(h);
            grant(p, bread);
            TabletNetwork.State s = Tablet.state(p, bread.id());
            h.assertTrue(s.stage() == 1 && !s.revealed() && !s.unmask() && s.page().equals(bread.id()), "вид до правды: " + s);
            h.assertTrue(s.missing().equals(List.of(furnace.id())), "испытание: " + s.missing());
            h.assertTrue(s.progress().size() == 1 && s.progress().getFirst().id().equals(furnace.id()), "прогресс раскрывает лишнее: " + s.progress());
            RegistryFriendlyByteBuf buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), h.getLevel().registryAccess());
            TabletNetwork.State.CODEC.encode(buf, s);
            h.assertTrue(TabletNetwork.State.CODEC.decode(buf).equals(s), "потеряно при передаче");

            p.setData(VivaRegistries.ZHIVA, p.getData(VivaRegistries.ZHIVA).withState(dev.rezus.vivacore.zhiva.ZhivaState.REVEALED));
            TabletNetwork.State first = Tablet.state(p, Tablet.PAGE_ZHIVA);
            h.assertTrue(first.revealed() && first.unmask(), "маска не спала");
            h.assertTrue(!Tablet.state(p, "").unmask(), "маска спадает второй раз");
        });
    }
}
