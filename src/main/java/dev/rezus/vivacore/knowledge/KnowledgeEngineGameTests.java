package dev.rezus.vivacore.knowledge;

import com.google.gson.JsonParser;
import dev.rezus.vivacore.VivaConfig;
import dev.rezus.vivacore.VivaCore;
import dev.rezus.vivacore.compat.AStagesBridge;
import dev.rezus.vivacore.gametest.TestPlayers;
import dev.rezus.vivacore.stage.ServerStage;
import dev.rezus.vivacore.stage.Stages;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Движок знаний, задача 18: проверка ингредиентов, стадия по рецепту, проверка на тупик, знания модов, которых нет,
 * руда под маскировкой. Номера теста в «09 Тесты» нет (маскировка руды — тест 13).
 */
@GameTestHolder(VivaCore.MOD_ID)
@PrefixGameTestTemplate(false)
public final class KnowledgeEngineGameTests {
    private static final String EMPTY = "empty";

    private KnowledgeEngineGameTests() {}

    private static Knowledge k(String id, int stage, String items, String more) {
        return KnowledgeLoader.parse("t_" + id, JsonParser.parseString(
                "{\"name\":\"" + id + "\",\"stage\":\"" + Stages.name(stage) + "\",\"items\":[" + items + "]" + more + "}"));
    }

    /** Свои знания и стадия на время теста (как в KnowledgeGameTests). */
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

    private static ServerPlayer player(GameTestHelper h) {
        ServerPlayer p = TestPlayers.player(h, new BlockPos(1, 1, 1));
        p.gameMode.changeGameModeForPlayer(GameType.SURVIVAL);
        return p;
    }

    /** П. 3: доски — в знании стадии 2, которого у игрока нет; верстак (без знания) из них не отдаётся. */
    @GameTest(template = EMPTY, batch = "knowledge_ingredients")
    public static void ingredientCheck(GameTestHelper h) {
        Knowledge planks = k("planks", 2, "\"minecraft:oak_planks\"", "");
        with(h, 2, List.of(planks), () -> {
            for (boolean known : new boolean[] {false, true}) {
                ServerPlayer p = player(h);
                if (known) AStagesBridge.addPlayerStages(p.getUUID(), Set.of(planks.stageKey()));
                for (int i = 1; i <= 4; i++) p.inventoryMenu.getSlot(i).set(new ItemStack(Items.OAK_PLANKS));
                h.assertTrue(p.inventoryMenu.getSlot(0).getItem().is(Items.CRAFTING_TABLE), "нет результата крафта");
                h.assertTrue((KnowledgeEvents.unknownIngredient(p.inventoryMenu, p.inventoryMenu.getSlot(0), p) == null) == known,
                        "неизвестный ингредиент, знание=" + known);
                p.inventoryMenu.clicked(0, 0, ClickType.PICKUP, p);
                boolean got = p.inventoryMenu.getCarried().is(Items.CRAFTING_TABLE);
                h.assertTrue(got == known, "верстак из неизвестных досок: знание=" + known + ", получен=" + got);
            }
            // выключатель
            VivaConfig.KNOWLEDGE_INGREDIENT_CHECK.set(false);
            try {
                ServerPlayer p = player(h);
                for (int i = 1; i <= 4; i++) p.inventoryMenu.getSlot(i).set(new ItemStack(Items.OAK_PLANKS));
                p.inventoryMenu.clicked(0, 0, ClickType.PICKUP, p);
                h.assertTrue(p.inventoryMenu.getCarried().is(Items.CRAFTING_TABLE), "ingredientCheck=false, а крафт закрыт");
            } finally {
                VivaConfig.KNOWLEDGE_INGREDIENT_CHECK.set(true);
            }
        });
    }

    /** П. 5: железный слиток — знание стадии 3; решётка и ведро без знания встают на 3 по рецепту, палка — нет. */
    @GameTest(template = EMPTY, batch = "knowledge_recipe_stage")
    public static void recipeStage(GameTestHelper h) {
        Knowledge ingot = k("ingot", 3, "\"minecraft:iron_ingot\"", "");
        with(h, 1, List.of(ingot), () -> {
            MinecraftServer server = h.getLevel().getServer();
            ServerPlayer p = player(h);
            h.assertTrue(ItemStages.stageOf(Items.IRON_BARS) == 3, "решётка: стадия " + ItemStages.stageOf(Items.IRON_BARS));
            h.assertTrue(ItemStages.sourceOf(Items.IRON_BARS).startsWith("recipe:"), "откуда: " + ItemStages.sourceOf(Items.IRON_BARS));
            h.assertTrue(ItemStages.stageOf(Items.STICK) == 1, "палка: стадия " + ItemStages.stageOf(Items.STICK));
            h.assertTrue(!KnowledgeAccess.allowed(p, new ItemStack(Items.IRON_BARS)), "стадия 1: решётка открыта");
            h.assertTrue(!KnowledgeAccess.allowed(p, Blocks.IRON_BARS), "стадия 1: блок решётки открыт");
            h.assertTrue(KnowledgeAccess.allowed(p, new ItemStack(Items.STICK)), "стадия 1: палка закрыта");
            ServerStage.set(server, 3);
            h.assertTrue(KnowledgeAccess.allowed(p, new ItemStack(Items.IRON_BARS)), "стадия 3: решётка закрыта");
            ServerStage.set(server, 1);
            VivaConfig.KNOWLEDGE_RECIPE_STAGES.set(false);
            try {
                RecipeStages.rebuild(KnowledgeManager.index(server), server.getRecipeManager(), server.registryAccess(), KnowledgeManager.natural(server));
                h.assertTrue(KnowledgeAccess.allowed(p, new ItemStack(Items.IRON_BARS)), "recipeStages=false, а решётка закрыта");
            } finally {
                VivaConfig.KNOWLEDGE_RECIPE_STAGES.set(true);
            }
        });
    }

    /**
     * Природное и превращения в мире (задача 18, найдено на полной сборке): гранит, грязь, багровый стебель — из генерации
     * мира, решётка — нет (только в постройках); ободранное бревно и бетон — превращения в мире, стадия 1.
     */
    @GameTest(template = EMPTY, batch = "knowledge_world")
    public static void worldTransforms(GameTestHelper h) {
        MinecraftServer server = h.getLevel().getServer();
        var natural = KnowledgeManager.natural(server);
        h.assertTrue(natural.contains(Items.GRANITE), "гранит не природный");
        h.assertTrue(natural.contains(Items.MUD), "грязь не природная");
        h.assertTrue(natural.contains(Items.CRIMSON_STEM), "багровый стебель не природный");
        h.assertTrue(!natural.contains(Items.IRON_BARS), "решётка природная");
        h.assertTrue(natural.contains(Items.NETHER_STAR), "звезда Незера (naturalItems) не природная");
        boolean strip = false;
        boolean concrete = false;
        for (WorldTransforms.Transform t : WorldTransforms.all()) {
            if (t.result() == Items.STRIPPED_OAK_LOG && t.needs().get(0)[0] == Items.OAK_LOG) strip = true;
            if (t.result() == Items.WHITE_CONCRETE && t.needs().get(0)[0] == Items.WHITE_CONCRETE_POWDER) concrete = true;
        }
        h.assertTrue(strip, "нет обдирки бревна топором");
        h.assertTrue(concrete, "нет бетона из сухой смеси в воде");
        h.assertTrue(ItemStages.stageOf(Items.WHITE_CONCRETE) == 1, "бетон: стадия " + ItemStages.stageOf(Items.WHITE_CONCRETE));
        h.assertTrue(ItemStages.stageOf(Items.STRIPPED_OAK_LOG) == 1, "ободранное бревно: стадия " + ItemStages.stageOf(Items.STRIPPED_OAK_LOG));
        h.succeed();
    }

    /** Нагрев Create (задача 18): шоколад — смешивание с нагревом, нужна горелка; андезитовый сплав — без нагрева. */
    @GameTest(template = EMPTY, batch = "knowledge_heat")
    public static void heatedRecipe(GameTestHelper h) {
        var rm = h.getLevel().getServer().getRecipeManager();
        var chocolate = rm.byKey(net.minecraft.resources.ResourceLocation.parse("create:mixing/chocolate"));
        var alloy = rm.byKey(net.minecraft.resources.ResourceLocation.parse("create:mixing/andesite_alloy"));
        h.assertTrue(chocolate.isPresent() && alloy.isPresent(), "нет рецептов Create в dev");
        net.minecraft.world.item.Item burner = RecipeHeat.heater(chocolate.get().value());
        h.assertTrue(burner != null && net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(burner).toString().equals("create:blaze_burner"),
                "шоколаду не нужна горелка: " + burner);
        h.assertTrue(RecipeHeat.heater(alloy.get().value()) == null, "андезитовому сплаву нужна горелка");
        h.succeed();
    }

    /** П. 6: верстак изучаем; решётка из слитка закрытой стадии (знание и строка конфига) — тупик; корову изучают взглядом. */
    @GameTest(template = EMPTY, batch = "knowledge_audit")
    public static void auditDeadEnds(GameTestHelper h) {
        Knowledge table = k("table", 1, "\"minecraft:crafting_table\"", ",\"learn\":[{\"type\":\"ingredients\"}]");
        Knowledge ingot = k("ingot", 3, "\"minecraft:iron_ingot\"", "");
        Knowledge bars = k("bars", 1, "\"minecraft:iron_bars\"", ",\"learn\":[{\"type\":\"ingredients\"},{\"type\":\"look_player\"}]");
        Knowledge cow = KnowledgeLoader.parse("t_cow", JsonParser.parseString(
                "{\"name\":\"cow\",\"stage\":\"rozhdenie\",\"entities\":[\"minecraft:cow\"],\"learn\":[{\"type\":\"look\"}]}"));
        // слиток лежит в сундуках (таблица добычи) — для тупика он должен быть закрыт и как природный: строка конфига
        var stagesBefore = VivaConfig.knowledgeItemStages();
        var lines = new java.util.ArrayList<String>(stagesBefore);
        lines.add("minecraft:iron_ingot=samosoznanie");
        VivaConfig.KNOWLEDGE_ITEM_STAGES.set(lines);
        try {
            auditBody(h, table, ingot, bars, cow);
        } finally {
            VivaConfig.KNOWLEDGE_ITEM_STAGES.set(stagesBefore);
        }
    }

    private static void auditBody(GameTestHelper h, Knowledge table, Knowledge ingot, Knowledge bars, Knowledge cow) {
        with(h, 1, List.of(table, ingot, bars, cow), () -> {
            MinecraftServer server = h.getLevel().getServer();
            KnowledgeAudit.Result r = KnowledgeAudit.run(KnowledgeManager.index(server), server.getRecipeManager(), server.registryAccess(), KnowledgeManager.natural(server), 1);
            List<String> dead = r.deadEnds().stream().map(d -> d.knowledge().id()).toList();
            h.assertTrue(dead.equals(List.of("t_bars")), "тупики стадии 1: " + dead + "\n" + KnowledgeAudit.report(r));
            h.assertTrue(r.orphans().stream().anyMatch(o -> o.item() == Items.IRON_BARS), "решётку на стадии 1 не достать — не замечено");
            KnowledgeAudit.Result r3 = KnowledgeAudit.run(KnowledgeManager.index(server), server.getRecipeManager(), server.registryAccess(), KnowledgeManager.natural(server), 3);
            h.assertTrue(r3.deadEnds().isEmpty(), "на стадии 3 тупики: " + KnowledgeAudit.report(r3));
        });
    }

    /** Знание целиком из мода, которого нет, — тихо не грузится; смешанное — грузится без чужих предметов. */
    @GameTest(template = EMPTY, batch = "knowledge_absent_mod")
    public static void absentModSkipped(GameTestHelper h) {
        boolean skipped = false;
        try {
            KnowledgeLoader.parse("t_absent", JsonParser.parseString(
                    "{\"name\":\"a\",\"stage\":\"rozhdenie\",\"items\":[\"vlv_no_such_mod:thing\",\"#vlv_no_such_mod:tag\"]}"));
        } catch (KnowledgeLoader.AbsentMod e) {
            skipped = true;
        }
        h.assertTrue(skipped, "знание из отсутствующего мода загрузилось");
        Knowledge mixed = KnowledgeLoader.parse("t_mixed", JsonParser.parseString(
                "{\"name\":\"m\",\"stage\":\"rozhdenie\",\"items\":[\"minecraft:stone\",\"vlv_no_such_mod:thing\"]}"));
        h.assertTrue(mixed.items().equals(Set.of(Items.STONE)), "смешанное знание: " + mixed.items());
        h.succeed();
    }

    /** П. 4, тест 13: железная руда до стадии 2 даёт игроку булыжник, со стадии 2 — сырое железо. */
    @GameTest(template = EMPTY, batch = "knowledge_ore_mask", timeoutTicks = 100)
    public static void oreMask(GameTestHelper h) {
        MinecraftServer server = h.getLevel().getServer();
        int before = ServerStage.get(server);
        VivaConfig.KNOWLEDGE_ENABLED.set(false); // только маскировка, без своих запретов на кирку
        try {
            OreMasks.apply();
            BlockPos pos = h.absolutePos(new BlockPos(1, 1, 1));
            ServerPlayer p = TestPlayers.player(h, new BlockPos(1, 1, 2));
            p.gameMode.changeGameModeForPlayer(GameType.SURVIVAL);
            p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_PICKAXE));
            ServerStage.set(server, 1);
            String closed = mine(h, p, pos);
            ServerStage.set(server, 2);
            String open = mine(h, p, pos);
            h.assertTrue(closed.contains("cobblestone") && !closed.contains("raw_iron"), "стадия 1: из руды выпало [" + closed + "]");
            h.assertTrue(open.contains("raw_iron"), "стадия 2: из руды выпало [" + open + "]");
        } finally {
            VivaConfig.KNOWLEDGE_ENABLED.set(true);
            ServerStage.set(server, before);
        }
        h.succeed();
    }

    /** Незер до стадии 2 закрыт: событие перехода отменяется; со стадии 2 — нет. */
    @GameTest(template = EMPTY, batch = "knowledge_dimension")
    public static void dimensionGate(GameTestHelper h) {
        MinecraftServer server = h.getLevel().getServer();
        int before = ServerStage.get(server);
        try {
            ServerPlayer p = player(h);
            ServerStage.set(server, 1);
            var closed = new net.neoforged.neoforge.event.entity.EntityTravelToDimensionEvent(p, net.minecraft.world.level.Level.NETHER);
            net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(closed);
            ServerStage.set(server, 2);
            var open = new net.neoforged.neoforge.event.entity.EntityTravelToDimensionEvent(p, net.minecraft.world.level.Level.NETHER);
            net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(open);
            var end = new net.neoforged.neoforge.event.entity.EntityTravelToDimensionEvent(p, net.minecraft.world.level.Level.END);
            net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(end);
            h.assertTrue(closed.isCanceled(), "стадия 1: в Незер пустило");
            h.assertTrue(!open.isCanceled(), "стадия 2: в Незер не пустило");
            h.assertTrue(end.isCanceled(), "стадия 2: в Энд пустило");
        } finally {
            ServerStage.set(server, before);
        }
        h.succeed();
    }

    private static String mine(GameTestHelper h, ServerPlayer p, BlockPos pos) {
        h.getLevel().setBlockAndUpdate(pos, Blocks.IRON_ORE.defaultBlockState());
        p.gameMode.destroyBlock(pos);
        StringBuilder sb = new StringBuilder();
        for (ItemEntity e : h.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(2))) {
            sb.append(e.getItem().getItem()).append(' ');
            e.discard();
        }
        return sb.toString().trim();
    }
}
