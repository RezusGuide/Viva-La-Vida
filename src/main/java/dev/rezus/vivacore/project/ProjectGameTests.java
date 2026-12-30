package dev.rezus.vivacore.project;

import dev.rezus.vivacore.VivaConfig;
import dev.rezus.vivacore.VivaCore;
import dev.rezus.vivacore.gametest.TestPlayers;
import dev.rezus.vivacore.orion.block.OrionBlocks;
import dev.rezus.vivacore.protection.SiteProtection;
import dev.rezus.vivacore.stage.ServerStage;
import dev.rezus.vivacore.structures.SiteType;
import dev.rezus.vivacore.structures.Structures;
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
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HopperBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.BlockHitResult;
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

    /**
     * Терминал в отсеке есть всегда и один, иначе стержни сдать некуда: новый мир, мир без него, перезапуск, пропажа, терминал оператора,
     * сдача стержня. Отсек — настоящий, из шаблона. Номера в «09 Тесты» нет.
     */
    @GameTest(template = "empty", batch = "project_terminal_at_crash", timeoutTicks = 200)
    public static void terminalAtCrash(GameTestHelper h) {
        MinecraftServer server = h.getLevel().getServer();
        var level = server.overworld();
        Runnable undo = setup(h, 1, Project.Mode.STAGE);
        BlockPos oldSpawn = level.getSharedSpawnPos();
        int oldRadius = level.getGameRules().getInt(GameRules.RULE_SPAWN_RADIUS);
        BlockPos was = ProjectData.get(server).terminal;
        Structures.resetForTests(server);
        ProjectData.get(server).terminal = null;
        try {
            h.assertFalse(ProjectTerminalBlock.ensureAtCrash(server), "отсека ещё нет");
            BoundingBox box = Structures.placeAt(level, SiteType.CRASH, new BlockPos(33000 + level.random.nextInt(500), 0, 30000), Rotation.CLOCKWISE_90);
            BlockPos spawn = Structures.position(server, SiteType.CRASH);
            h.assertTrue(box != null && spawn != null, "отсек поставлен");
            // в игре отсек стоит в чанках спавна, здесь соседние чанки грузим сами
            for (int x = box.minX() - 16; x <= box.maxX() + 31; x += 16) for (int z = box.minZ() - 16; z <= box.maxZ() + 31; z += 16) level.getChunk(x >> 4, z >> 4);
            int consoles = count(level, box, OrionBlocks.DEAD_CONSOLE.get()), capsules = count(level, box, OrionBlocks.CRYO_CAPSULE.get());
            int crates = count(level, box, OrionBlocks.SUPPLY_CRATE.get());
            h.assertTrue(ProjectTerminalBlock.ensureAtCrash(server) && count(level, box, ProjectTerminalBlock.BLOCK.get()) == 1, "в отсеке нет терминала");
            BlockPos at = ProjectData.get(server).terminal;
            h.assertTrue(count(level, box, OrionBlocks.DEAD_CONSOLE.get()) == consoles - 1 && consoles > 1, "консоль для модулей памяти осталась: было " + consoles);
            h.assertTrue(count(level, box, OrionBlocks.CRYO_CAPSULE.get()) == capsules && count(level, box, OrionBlocks.SUPPLY_CRATE.get()) == crates, "капсулы и ящики целы");
            var st = level.getBlockState(at);
            BlockPos front = at.relative(st.getValue(ProjectTerminalBlock.FACING));
            h.assertTrue(level.isEmptyBlock(front.above()) && level.getBlockState(front).getCollisionShape(level, front).isEmpty(), "подход занят: " + front);
            h.assertTrue(at.distSqr(spawn) >= 9 && at.closerThan(spawn, 16), "далеко или на точке пробуждения: " + at + " от " + spawn);
            h.assertTrue(st.getDestroySpeed(level, at) < 0 && SiteProtection.isProtected(level, at), "терминал можно сломать");

            // перезапуск: данные с диска, второго нет
            ProjectData saved = ProjectData.load(ProjectData.get(server).save(new CompoundTag(), server.registryAccess()), server.registryAccess());
            h.assertTrue(at.equals(saved.terminal), "место не записано");
            ProjectData.get(server).terminal = null; // старая запись без места — находит стоящий
            h.assertTrue(ProjectTerminalBlock.ensureAtCrash(server) && at.equals(ProjectData.get(server).terminal)
                    && count(level, box, ProjectTerminalBlock.BLOCK.get()) == 1, "после перезапуска не один");
            // пропал, место занято — возвращается туда же
            level.setBlockAndUpdate(at, Blocks.STONE.defaultBlockState());
            h.assertTrue(ProjectTerminalBlock.ensureAtCrash(server) && level.getBlockState(at).is(ProjectTerminalBlock.BLOCK.get()), "не вернулся");
            h.assertTrue(count(level, box, OrionBlocks.DEAD_CONSOLE.get()) == consoles - 1, "съел вторую консоль");

            // сдача: до 3-й стадии не берёт, на 3-й берёт
            ServerPlayer p = TestPlayers.player(h);
            p.getInventory().add(new ItemStack(Items.BLAZE_ROD, 3));
            int rods = RodTrial.have(server);
            BlockHitResult hit = new BlockHitResult(at.getCenter(), Direction.NORTH, at, false);
            RodTrial.set(server, 0);
            level.getBlockState(at).useWithoutItem(level, p, hit);
            h.assertTrue(RodTrial.have(server) == 0 && p.getInventory().countItem(Items.BLAZE_ROD) == 3, "взял стержни без питания");
            var intake = level.getCapability(net.neoforged.neoforge.capabilities.Capabilities.ItemHandler.BLOCK, at, null);
            h.assertTrue(intake != null && intake.insertItem(0, new ItemStack(Items.BLAZE_ROD, 5), false).getCount() == 5, "воронка проглотила ранние стержни");
            ServerStage.set(server, 3);
            level.getBlockState(at).useWithoutItem(level, p, hit);
            boolean given = RodTrial.have(server) == 3 && p.getInventory().countItem(Items.BLAZE_ROD) == 0;
            RodTrial.set(server, rods);
            h.assertTrue(given, "стержни не сданы");

            // терминал оператора рядом с отсеком считается
            level.setBlockAndUpdate(at, Blocks.AIR.defaultBlockState());
            BlockPos own = new BlockPos(box.maxX() + 5, box.maxY(), box.minZ());
            level.setBlockAndUpdate(own, ProjectTerminalBlock.BLOCK.get().defaultBlockState());
            ProjectData.get(server).terminal = null;
            boolean counted = ProjectTerminalBlock.ensureAtCrash(server) && own.equals(ProjectData.get(server).terminal)
                    && count(level, box, ProjectTerminalBlock.BLOCK.get()) == 0;
            level.setBlockAndUpdate(own, Blocks.AIR.defaultBlockState());
            h.assertTrue(counted, "поставил второй рядом с терминалом оператора");
        } finally {
            Structures.resetForTests(server);
            level.setDefaultSpawnPos(oldSpawn, 0f);
            level.getGameRules().getRule(GameRules.RULE_SPAWN_RADIUS).set(oldRadius, server);
            ProjectData.get(server).terminal = was;
            undo.run();
        }
        h.succeed();
    }

    private static int count(net.minecraft.server.level.ServerLevel level, BoundingBox box, net.minecraft.world.level.block.Block block) {
        int n = 0;
        for (BlockPos q : BlockPos.betweenClosed(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ())) if (level.getBlockState(q).is(block)) n++;
        return n;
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

    /** Подсказка терминала — из рецептов: цепочка называет свои машины, слиток из блока способом не считается, без рецепта — пусто. */
    @GameTest(template = "empty", batch = "project_how")
    public static void howMadeComesFromRecipes(GameTestHelper h) {
        var how = HowMade.of(h.getLevel().getRecipeManager(), h.getLevel().registryAccess(),
                List.of("create:precision_mechanism", "create:brass_ingot", "create:iron_sheet", "create:sturdy_sheet", "minecraft:furnace", "minecraft:dragon_egg"));
        h.assertTrue(ids(how, "create:precision_mechanism").contains("create:deployer"), "точный механизм — автономный активатор: " + how);
        h.assertTrue(ids(how, "create:brass_ingot").contains("create:mechanical_mixer") && !ids(how, "create:brass_ingot").contains("minecraft:crafting_table"),
                "латунь — смеситель, а не верстак из блока: " + how);
        h.assertTrue(ids(how, "create:iron_sheet").contains("create:mechanical_press"), "лист — пресс: " + how);
        h.assertTrue(ids(how, "create:sturdy_sheet").containsAll(List.of("create:spout", "create:mechanical_press")), "прочный лист — носик и пресс: " + how);
        h.assertTrue(ids(how, "minecraft:furnace").equals(List.of("minecraft:crafting_table")), "печь — верстак: " + how);
        h.assertTrue(ids(how, "minecraft:dragon_egg").isEmpty(), "у яйца рецепта нет: " + how);
        h.succeed();
    }

    private static List<String> ids(java.util.Map<String, List<net.minecraft.world.item.Item>> how, String item) {
        return how.getOrDefault(item, List.of()).stream().map(i -> net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(i).toString()).toList();
    }

    /** Летописи — только текущая фаза и только недостающее; до стадии 4 и после пуска — ничего. */
    @GameTest(template = "empty", batch = "project_left")
    public static void journalShowsCurrentPhase(GameTestHelper h) {
        MinecraftServer server = h.getLevel().getServer();
        Runnable undo = setup(h, 3, Project.Mode.NONE);
        try {
            h.assertTrue(Project.left(server).id().isEmpty(), "стадия 3 — рано");
            ServerStage.set(server, 4);
            List<Project.Need> first = Project.phases().get("foundation");
            Project.give(server, first.get(0), 40, null);
            var left = Project.left(server);
            h.assertTrue(left.id().equals("foundation") && left.rows().size() == 2 && left.rows().get(0).need() - left.rows().get(0).have() == 60, "фундамент, железа 60: " + left);
            Project.give(server, first.get(0), 60, null);
            h.assertTrue(Project.left(server).rows().size() == 1, "собранная строка ушла");
            Project.give(server, first.get(1), 10, null);
            h.assertTrue(Project.left(server).id().equals("engine"), "следующая фаза — когда началась");
            Project.give(server, Project.phases().get("engine").get(0), 2, null);
            h.assertTrue(Project.left(server).id().equals(ProjectNetwork.START) && Project.left(server).rows().isEmpty(), "собрано — осталось нажать");
            Project.launch(server, null);
            h.assertTrue(Project.left(server).id().isEmpty(), "после пуска — ничего");
        } finally {
            undo.run();
        }
        h.succeed();
    }
}
