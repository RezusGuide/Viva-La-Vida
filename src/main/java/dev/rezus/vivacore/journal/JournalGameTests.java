package dev.rezus.vivacore.journal;

import dev.rezus.vivacore.VivaConfig;
import dev.rezus.vivacore.VivaCore;
import dev.rezus.vivacore.VivaRegistries;
import dev.rezus.vivacore.army.ArmyEntities;
import dev.rezus.vivacore.army.MachineType;
import dev.rezus.vivacore.gametest.TestPlayers;
import dev.rezus.vivacore.knowledge.Tablet;
import dev.rezus.vivacore.orion.block.OrionBlocks;
import dev.rezus.vivacore.stage.ServerStage;
import dev.rezus.vivacore.zhiva.ZhivaBond;
import java.util.List;
import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.CommonHooks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Журнал Летописи (задача 23, п. 3; номеров в «09 Тесты» нет): источники, стадии, хранение, добыча. */
@GameTestHolder(VivaCore.MOD_ID)
@PrefixGameTestTemplate(false)
public final class JournalGameTests {
    private JournalGameTests() {}

    private static final String BATCH = "journal";

    private static void stage(GameTestHelper h, int stage, Runnable body) {
        MinecraftServer server = h.getLevel().getServer();
        int was = ServerStage.get(server);
        ServerStage.set(server, stage);
        try {
            body.run();
        } finally {
            ServerStage.set(server, was);
        }
        h.succeed();
    }

    private static boolean click(ServerPlayer p, BlockPos at) {
        return CommonHooks.onRightClickBlock(p, InteractionHand.MAIN_HAND, at, new BlockHitResult(Vec3.atCenterOf(at), Direction.UP, at, false)).isCanceled();
    }

    /** Дневник: записи по порядку и только открытых стадий; нечего читать — предмет остаётся. */
    @GameTest(template = "empty", batch = BATCH)
    public static void diaryByStage(GameTestHelper h) {
        stage(h, 1, () -> {
            ServerPlayer p = TestPlayers.player(h);
            p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(JournalItems.CREW_DIARY.get(), 3));
            for (int i = 0; i < 3; i++) p.gameMode.useItem(p, p.serverLevel(), p.getMainHandItem(), InteractionHand.MAIN_HAND);
            h.assertTrue(Journal.opened(p).equals(java.util.Set.of("crew_1", "crew_2")), "стадия 1 — две записи: " + Journal.opened(p));
            h.assertTrue(p.getMainHandItem().getCount() == 1, "третий дневник не потрачен");
            var state = Tablet.state(p, Tablet.PAGE_JOURNAL);
            h.assertTrue(state.journal().size() == Journal.entries().stream().filter(x -> !x.source().equals(Journal.EARLY)).count() && state.journal().stream().filter(x -> !x.id().isEmpty()).count() == 2,
                    "экрану — две открытые, остальные без имени");
            ServerStage.set(p.server, 2);
            p.gameMode.useItem(p, p.serverLevel(), p.getMainHandItem(), InteractionHand.MAIN_HAND);
            h.assertTrue(Journal.opened(p).contains("crew_3") && p.getMainHandItem().isEmpty(), "стадия 2 — следующая запись");
            var saved = JournalData.CODEC.encodeStart(net.minecraft.nbt.NbtOps.INSTANCE, p.getData(VivaRegistries.JOURNAL)).getOrThrow();
            h.assertTrue(JournalData.CODEC.parse(net.minecraft.nbt.NbtOps.INSTANCE, saved).getOrThrow().equals(p.getData(VivaRegistries.JOURNAL)), "хранение");
        });
    }

    /** Модуль читают терминал кода и консоль отсека; сам по себе — нет. Терминал при первом использовании открывает свою запись. */
    @GameTest(template = "empty", batch = BATCH)
    public static void terminalsRead(GameTestHelper h) {
        stage(h, 4, () -> {
            ServerPlayer p = TestPlayers.player(h);
            BlockPos lab = h.absolutePos(new BlockPos(0, 0, 0));
            h.getLevel().setBlock(lab, OrionBlocks.CODE_TERMINAL.get().defaultBlockState(), 3);
            p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(JournalItems.MEMORY_MODULE.get(), 2));
            p.gameMode.useItem(p, p.serverLevel(), p.getMainHandItem(), InteractionHand.MAIN_HAND);
            h.assertTrue(Journal.opened(p).isEmpty() && p.getMainHandItem().getCount() == 2, "без терминала модуль молчит");
            h.assertTrue(click(p, lab) && Journal.opened(p).contains("orion_1") && p.getMainHandItem().getCount() == 1, "терминал кода прочёл модуль");
            h.getLevel().setBlock(lab, OrionBlocks.DEAD_CONSOLE.get().defaultBlockState(), 3);
            h.assertTrue(click(p, lab) && Journal.opened(p).contains("orion_2") && p.getMainHandItem().isEmpty(), "консоль отсека — тоже");
            h.assertTrue(click(p, lab) && Journal.opened(p).contains("pod_1"), "консоль с пустой рукой — запись отсека");
            h.getLevel().setBlock(lab, OrionBlocks.CODE_TERMINAL.get().defaultBlockState(), 3);
            h.assertTrue(!click(p, lab) && Journal.opened(p).contains("lab_1"), "терминал кода: запись лаборатории, экран открывается как раньше");
            h.getLevel().setBlock(lab, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
        });
    }

    /** Воспоминания Живы: по уровню близости и стадии; тайна — только после правды. */
    @GameTest(template = "empty", batch = BATCH)
    public static void zhivaRemembers(GameTestHelper h) {
        stage(h, 4, () -> {
            ServerPlayer p = TestPlayers.player(h);
            Journal.checkBond(p);
            h.assertTrue(Journal.opened(p).isEmpty(), "близости нет — молчит");
            p.setData(VivaRegistries.ZHIVA_BOND, ZhivaBond.DEFAULT.withPoints(VivaConfig.bondLevels().get(3)));
            Journal.checkBond(p);
            h.assertTrue(Journal.opened(p).equals(java.util.Set.of("zhiva_1", "zhiva_2", "zhiva_3")), "уровень 4, правды нет: " + Journal.opened(p));
            p.setData(VivaRegistries.ZHIVA, p.getData(VivaRegistries.ZHIVA).withState(dev.rezus.vivacore.zhiva.ZhivaState.REVEALED));
            Journal.checkBond(p);
            h.assertTrue(Journal.opened(p).contains("zhiva_4"), "после правды — четвёртая");
        });
    }

    /** Модуль памяти: у титана всегда, убит не игроком — нет. Записей хватает, у каждой есть текст ru и en. */
    @GameTest(template = "wheels", batch = "journal_titan", timeoutTicks = 600)
    public static void modulesDrop(GameTestHelper h) {
        ServerPlayer p = TestPlayers.player(h, new BlockPos(2, 1, 2));
        LivingEntity titan = (LivingEntity) ArmyEntities.type(MachineType.MECH_TITAN).spawn(h.getLevel(), h.absolutePos(new BlockPos(7, 1, 7)),
                net.minecraft.world.entity.MobSpawnType.SPAWN_EGG);
        ((net.minecraft.world.entity.Mob) titan).setNoAi(true);
        titan.die(h.getLevel().damageSources().playerAttack(p));
        titan.setHealth(0);
        h.runAfterDelay(MachineType.MECH_TITAN.deathTicks + 10, () -> { // титан рушится, добыча — в конце
            List<ItemEntity> got = h.getLevel().getEntitiesOfClass(ItemEntity.class, titan.getBoundingBox().inflate(12));
            h.assertTrue(got.stream().anyMatch(i -> i.getItem().is(JournalItems.MEMORY_MODULE.get())), "у титана — модуль памяти");
            got.forEach(Entity::discard);
            titan.discard();
            for (String line : VivaConfig.JOURNAL_MOBS.getDefault()) h.assertTrue(line.split("\\|").length == 3, line);
            var drop = Journal.Drop.of("vivacore:tank", VivaConfig.JOURNAL_MOBS.getDefault());
            h.assertTrue(drop != null && drop.item() == JournalItems.MEMORY_MODULE.get() && drop.chance() < 0.1, "с танка — редко");
            for (int s = 1; s <= 5; s++) {
                int stage = s;
                h.assertTrue(Journal.entries().stream().filter(e -> e.stage() == stage).count() >= 4, "записей стадии " + s + " не меньше четырёх");
            }
            var lang = net.minecraft.locale.Language.getInstance();
            for (Journal.Entry e : Journal.entries()) {
                h.assertTrue(lang.has("vivacore.journal.entry." + e.id()) && lang.has("vivacore.journal.entry." + e.id() + ".text"), "нет текста " + e.id());
                h.assertTrue(lang.has("vivacore.journal.section." + e.section().name().toLowerCase(Locale.ROOT)), "нет раздела " + e.section());
            }
            h.succeed();
        });
    }

    /** Н7: подсказка о латунном ключе приходит сама с 4-й стадией и один раз. */
    @GameTest(template = "empty", batch = "journal_hint")
    public static void stageHintOpensItself(GameTestHelper h) {
        var server = h.getLevel().getServer();
        int before = dev.rezus.vivacore.stage.ServerStage.get(server);
        try {
            ServerPlayer p = dev.rezus.vivacore.gametest.TestPlayers.player(h);
            dev.rezus.vivacore.stage.ServerStage.set(server, 3);
            Journal.checkHints(p);
            h.assertTrue(!Journal.opened(p).contains("hint_key"), "на 3-й стадии подсказки нет");
            dev.rezus.vivacore.stage.ServerStage.set(server, 4);
            Journal.checkHints(p);
            h.assertTrue(Journal.opened(p).contains("hint_key") && Journal.next(p, Journal.HINT) == null, "на 4-й — открыта, один раз");
        } finally {
            dev.rezus.vivacore.stage.ServerStage.set(server, before);
        }
        h.succeed();
    }
}
