package dev.rezus.vivacore.project;

import dev.rezus.vivacore.VivaConfig;
import dev.rezus.vivacore.VivaCore;
import dev.rezus.vivacore.gametest.TestPlayers;
import dev.rezus.vivacore.stage.ServerStage;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HopperBlock;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** «Пусковой комплекс» (задача 23, п. 6; номеров в «09 Тесты» нет). Тесты — в разных группах: проект на сервере один. */
@GameTestHolder(VivaCore.MOD_ID)
@PrefixGameTestTemplate(false)
public final class ProjectGameTests {
    private ProjectGameTests() {}

    private static final List<String> NEEDS = List.of("foundation|minecraft:iron_ingot|100", "foundation|#minecraft:logs|10", "engine|minecraft:diamond|2");

    /** Свои требования, стадия и чистый проект; undo возвращает всё назад. */
    private static Runnable setup(GameTestHelper h, int stage, Project.Mode mode) {
        MinecraftServer server = h.getLevel().getServer();
        int was = ServerStage.get(server);
        List<? extends String> needs = VivaConfig.projectNeeds();
        Project.Mode before = VivaConfig.projectMode();
        ServerStage.set(server, stage);
        VivaConfig.PROJECT_NEEDS.set(NEEDS);
        VivaConfig.PROJECT_MODE.set(mode);
        ProjectData.get(server).reset();
        return () -> {
            ProjectData.get(server).reset();
            VivaConfig.PROJECT_NEEDS.set(needs);
            VivaConfig.PROJECT_MODE.set(before);
            ServerStage.set(server, was);
        };
    }

    /** Руками: лишнее остаётся, вклад — доля строки, следующая фаза ждёт предыдущую, «Пуск» открывает стадию 5. */
    @GameTest(template = "empty", batch = "project_hand")
    public static void byHandToLaunch(GameTestHelper h) {
        Runnable undo = setup(h, 4, Project.Mode.STAGE);
        try {
            MinecraftServer server = h.getLevel().getServer();
            ProjectData d = ProjectData.get(server);
            ServerPlayer p = TestPlayers.player(h);
            p.getInventory().add(new ItemStack(Items.IRON_INGOT, 64));
            p.getInventory().add(new ItemStack(Items.IRON_INGOT, 64));
            p.getInventory().add(new ItemStack(Items.OAK_LOG, 6));
            p.getInventory().add(new ItemStack(Items.BIRCH_LOG, 6));
            p.getInventory().add(new ItemStack(Items.DIAMOND, 5));
            h.assertTrue(Project.handIn(p, "minecraft:diamond") == 0, "вторая фаза ещё не началась");
            h.assertTrue(Project.handIn(p, "minecraft:iron_ingot") == 100 && p.getInventory().countItem(Items.IRON_INGOT) == 28, "лишнее осталось");
            h.assertTrue(d.people.get(p.getUUID()).permille == 1000 && "foundation".equals(Project.current(d)), "вклад — целая строка");
            boolean coins = ModList.get().isLoaded("numismatics");
            h.assertTrue(d.people.get(p.getUUID()).coins == (coins ? Math.min(VivaConfig.projectCoinsPerLine(), VivaConfig.projectDailyCoins()) : 0), "монеты");
            h.assertTrue(Project.handIn(p, "#minecraft:logs") == 10 && "engine".equals(Project.current(d)), "тег; фаза закрыта");
            h.assertFalse(Project.launch(server, p), "рано");
            h.assertTrue(Project.handIn(p, "minecraft:diamond") == 2 && Project.current(d) == null, "всё собрано");
            h.assertTrue(d.people.get(p.getUUID()).coins <= VivaConfig.projectDailyCoins(), "дневной лимит монет");
            var st = Project.state(p);
            h.assertTrue(st.status() == ProjectNetwork.READY && st.people().getFirst().permille() == 1000, "экран: готово, вклад 100 %");
            ProjectData saved = ProjectData.load(d.save(new CompoundTag(), server.registryAccess()), server.registryAccess());
            h.assertTrue(Project.current(saved) == null && saved.people.get(p.getUUID()).permille == 3000, "перезапуск");
            h.assertTrue(Project.launch(server, p) && ServerStage.get(server) == 5, "пуск открыл стадию 5");
            h.assertFalse(Project.launch(server, p), "второй раз — нет");
        } finally {
            undo.run();
        }
        h.succeed();
    }

    /** До стадии 4 терминал ничего не берёт; режим PART ждёт ещё и знания. */
    @GameTest(template = "empty", batch = "project_early")
    public static void onlyStageFour(GameTestHelper h) {
        Runnable undo = setup(h, 3, Project.Mode.PART);
        try {
            MinecraftServer server = h.getLevel().getServer();
            ServerPlayer p = TestPlayers.player(h);
            p.getInventory().add(new ItemStack(Items.IRON_INGOT, 64));
            h.assertTrue(Project.handIn(p, "minecraft:iron_ingot") == 0 && Project.wanted(server, new ItemStack(Items.IRON_INGOT)) == null, "стадия 3 — рано");
            h.assertTrue(Project.state(p).status() == ProjectNetwork.EARLY, "экран: рано");
            ServerStage.set(server, 4);
            Project.phases().values().forEach(l -> l.forEach(ProjectData.get(server)::fill));
            dev.rezus.vivacore.knowledge.TestKnowledge.with(server, 4, List.of(dev.rezus.vivacore.knowledge.TestKnowledge.of("project_test", 4, "minecraft:bedrock")), () -> {
                h.assertTrue(Project.launch(server, p) && ServerStage.get(server) == 4, "PART: знаний не хватает — стадия 4");
            });
        } finally {
            undo.run();
        }
        h.succeed();
    }

    /** По умолчанию (PART): стадию 5 открывают пуск и доля знаний стадии 4 вместе, в любом порядке; порознь — нет. */
    @GameTest(template = "empty", batch = "project_part")
    public static void launchAndKnowledgeTogether(GameTestHelper h) {
        h.assertTrue(VivaConfig.PROJECT_MODE.getDefault() == Project.Mode.PART, "по умолчанию PART");
        Runnable undo = setup(h, 4, Project.Mode.PART);
        try {
            MinecraftServer server = h.getLevel().getServer();
            ServerPlayer p = TestPlayers.player(h);
            String run = Long.toHexString(System.nanoTime());
            for (boolean knowledgeFirst : new boolean[]{false, true}) {
                ServerStage.set(server, 4);
                ProjectData.get(server).reset();
                var k = dev.rezus.vivacore.knowledge.TestKnowledge.of("part_" + knowledgeFirst + run, 4, "minecraft:bedrock");
                dev.rezus.vivacore.knowledge.TestKnowledge.with(server, 4, List.of(k), () -> {
                    if (knowledgeFirst) dev.rezus.vivacore.knowledge.Learning.learn(p, k);
                    h.assertTrue(Project.holds(server, 4), "до пуска стадия 5 закрыта и для autoAdvanceStages");
                    h.assertTrue(!Project.advanceIfReady(server) && ServerStage.get(server) == 4, "одних знаний мало");
                    Project.phases().values().forEach(l -> l.forEach(ProjectData.get(server)::fill));
                    h.assertTrue(Project.launch(server, p), "пуск");
                    if (!knowledgeFirst) {
                        h.assertTrue(ServerStage.get(server) == 4, "одного пуска мало");
                        dev.rezus.vivacore.knowledge.Learning.learn(p, k);
                        Project.advanceIfReady(server); // на сервере тестов Learning стадию сам не двигает
                    }
                    h.assertTrue(ServerStage.get(server) == 5, "пуск и знания вместе — стадия 5, знания первыми: " + knowledgeFirst);
                });
            }
        } finally {
            undo.run();
        }
        h.succeed();
    }

    /** Автоматика: воронка отдаёт терминалу только нужное. Воронки и желоба Create работают через тот же приёмник. */
    @GameTest(template = "empty", batch = "project_auto", timeoutTicks = 400)
    public static void hopperFeeds(GameTestHelper h) {
        Runnable undo = setup(h, 4, Project.Mode.NONE);
        BlockPos at = new BlockPos(0, 0, 0);
        h.setBlock(at, ProjectTerminalBlock.BLOCK.get());
        h.setBlock(at.above(), Blocks.HOPPER.defaultBlockState().setValue(HopperBlock.FACING, Direction.DOWN));
        HopperBlockEntity hopper = (HopperBlockEntity) h.getLevel().getBlockEntity(h.absolutePos(at.above()));
        hopper.setItem(0, new ItemStack(Items.DIRT, 4));
        hopper.setItem(1, new ItemStack(Items.OAK_LOG, 12));
        h.runAfterDelay(150, () -> {
            try {
                ProjectData d = ProjectData.get(h.getLevel().getServer());
                h.assertTrue(hopper.getItem(0).getCount() == 4 && hopper.getItem(1).getCount() == 2, "земля и лишние брёвна остались: " + hopper.getItem(1));
                h.assertTrue(d.automatic == 1000 && d.people.isEmpty(), "вклад — автоматике");
            } finally {
                undo.run();
                h.setBlock(at.above(), Blocks.AIR);
                h.setBlock(at, Blocks.AIR);
            }
            h.succeed();
        });
    }

    /** Требования по умолчанию: строки разобраны, тексты фаз есть, ничего закрытого на стадии 4 (все моды — только в полной сборке). */
    @GameTest(template = "empty", batch = "project_needs")
    public static void defaultsOpenAtFour(GameTestHelper h) {
        var lang = net.minecraft.locale.Language.getInstance();
        for (String line : VivaConfig.PROJECT_NEEDS.getDefault()) {
            Project.Need n = Project.Need.parse(line);
            h.assertTrue(n != null && lang.has("vivacore.project.phase." + n.phase()) && lang.has("vivacore.project.phase." + n.phase() + ".text")
                    && lang.has("vivacore.project.zhiva." + n.phase()), line);
            String mod = n.item().replace("#", "").split(":")[0];
            if (!ModList.get().isLoaded(mod)) continue;
            h.assertTrue(n.exists(), "нет предмета: " + line);
            int stage = ProjectCommands.stage(h.getLevel().getServer(), n);
            h.assertTrue(stage <= Project.STAGE, line + " — закрыто до стадии " + stage);
        }
        h.succeed();
    }
}
