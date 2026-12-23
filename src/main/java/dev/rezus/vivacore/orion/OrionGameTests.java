package dev.rezus.vivacore.orion;

import dev.rezus.vivacore.VivaConfig;
import dev.rezus.vivacore.VivaCore;
import dev.rezus.vivacore.gametest.TestPlayers;
import dev.rezus.vivacore.orion.block.CodeTerminalBlock;
import dev.rezus.vivacore.orion.block.CryoCapsuleBlock;
import dev.rezus.vivacore.orion.block.OrionBlocks;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Блоки ОРИОНа, дверь с латунным замком, терминал кода, записка (тест 34 — часть).
 */
@GameTestHolder(VivaCore.MOD_ID)
@PrefixGameTestTemplate(false)
public final class OrionGameTests {
    private static final String AREA = "wheels";

    private OrionGameTests() {}

    private static BlockHitResult hit(BlockPos abs) {
        return new BlockHitResult(Vec3.atCenterOf(abs), Direction.NORTH, abs, false);
    }

    /** Все блоки зарегистрированы, ломаются нужным инструментом и выпадают (двухблочные — один раз, из нижней половины). */
    @GameTest(template = AREA)
    public static void orionBlocksBreakAndDrop(GameTestHelper h) {
        for (Supplier<? extends Block> s : OrionBlocks.all()) {
            Block block = s.get();
            BlockState state = block.defaultBlockState();
            String id = block.builtInRegistryHolder().key().location().toString();
            boolean wood = block == OrionBlocks.SUPPLY_CRATE.get();
            if (wood) {
                h.assertTrue(state.is(BlockTags.MINEABLE_WITH_AXE), id + ": тег топора");
                h.assertTrue(!state.requiresCorrectToolForDrops(), id + ": выпадает и без инструмента");
            } else {
                h.assertTrue(state.is(BlockTags.MINEABLE_WITH_PICKAXE), id + ": тег кирки");
                h.assertTrue(state.requiresCorrectToolForDrops(), id + ": нужен инструмент");
                h.assertTrue(new ItemStack(Items.STONE_PICKAXE).isCorrectToolForDrops(state), id + ": каменная кирка подходит");
                h.assertTrue(!new ItemStack(Items.WOODEN_PICKAXE).isCorrectToolForDrops(state), id + ": деревянная — нет (как железо)");
                h.assertTrue(!ItemStack.EMPTY.isCorrectToolForDrops(state), id + ": рукой не выпадает");
            }
            BlockPos abs = h.absolutePos(new BlockPos(1, 1, 1));
            ItemStack tool = new ItemStack(wood ? Items.IRON_AXE : Items.IRON_PICKAXE);
            boolean twoHigh = state.hasProperty(net.minecraft.world.level.block.state.properties.BlockStateProperties.DOUBLE_BLOCK_HALF);
            List<ItemStack> drops = Block.getDrops(state, h.getLevel(), abs, null, null, tool);
            // ящик снабжения отдаёт содержимое, а не себя (23.12) — OrdersGameTests.supplyCrateHasLoot
            if (!wood) h.assertTrue(drops.size() == 1 && drops.get(0).is(block.asItem()), id + ": выпадает сам: " + drops);
            if (twoHigh) {
                BlockState upper = state.setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.DOUBLE_BLOCK_HALF, DoubleBlockHalf.UPPER);
                h.assertTrue(Block.getDrops(upper, h.getLevel(), abs, null, null, tool).isEmpty(), id + ": верхняя половина не выпадает");
            }
        }
        h.succeed();
    }

    /** Дверь: без ключа не открывается, с ключом открывается, закрывается без ключа, редстоун не открывает. */
    @GameTest(template = AREA)
    public static void orionDoorNeedsKey(GameTestHelper h) {
        // латунный ключ — со стадии латуни (задача 18: стадия по рецепту)
        var server = h.getLevel().getServer();
        int stageBefore = dev.rezus.vivacore.stage.ServerStage.get(server);
        dev.rezus.vivacore.stage.ServerStage.set(server, dev.rezus.vivacore.stage.Stages.NAMES.size());
        try {
            BlockPos rel = new BlockPos(3, 1, 3);
            BlockState lower = OrionBlocks.ORION_DOOR.get().defaultBlockState();
            h.setBlock(rel, lower);
            h.setBlock(rel.above(), lower.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER));
            BlockPos abs = h.absolutePos(rel);
            ServerPlayer p = TestPlayers.player(h, rel.south());

            h.getLevel().getBlockState(abs).useWithoutItem(h.getLevel(), p, hit(abs));
            h.assertTrue(!h.getLevel().getBlockState(abs).getValue(DoorBlock.OPEN), "без ключа — закрыта");

            ItemStack key = new ItemStack(OrionItems.BRASS_KEY.get());
            p.setItemInHand(InteractionHand.MAIN_HAND, key);
            h.getLevel().getBlockState(abs).useItemOn(key, h.getLevel(), p, InteractionHand.MAIN_HAND, hit(abs));
            h.assertTrue(h.getLevel().getBlockState(abs).getValue(DoorBlock.OPEN), "с ключом — открыта");
            h.assertTrue(p.getMainHandItem().is(OrionItems.BRASS_KEY.get()) && p.getMainHandItem().getCount() == 1, "ключ не тратится");
            // сдвижная створка: открытая дверь проходима целиком, полоска для клика — у кромки, куда уехала створка
            var ctx = net.minecraft.world.phys.shapes.CollisionContext.empty();
            h.assertTrue(h.getLevel().getBlockState(abs).getCollisionShape(h.getLevel(), abs, ctx).isEmpty()
                    && h.getLevel().getBlockState(abs.above()).getCollisionShape(h.getLevel(), abs.above(), ctx).isEmpty(),
                    "открытая дверь проходима");
            boolean down = VivaConfig.orionDoorSlidesDown();
            BlockPos strip = down ? abs : abs.above();
            h.assertTrue(!h.getLevel().getBlockState(strip).getShape(h.getLevel(), strip, ctx).isEmpty(), "полоска створки осталась для клика");

            p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            h.getLevel().getBlockState(abs).useWithoutItem(h.getLevel(), p, hit(abs));
            h.assertTrue(!h.getLevel().getBlockState(abs).getValue(DoorBlock.OPEN), "закрыть можно и без ключа");

            h.setBlock(rel.east(), Blocks.REDSTONE_BLOCK);
            h.setBlock(rel.above().east(), Blocks.REDSTONE_BLOCK);
            h.assertTrue(!h.getLevel().getBlockState(abs).getValue(DoorBlock.OPEN), "редстоун не открывает");
            h.assertTrue(OrionBlocks.ORION_DOOR.get().type() == dev.rezus.vivacore.orion.block.OrionDoorBlock.ORION
                    && !OrionBlocks.ORION_DOOR.get().type().canOpenByHand(), "тип двери не открывается рукой (мобы не открывают)");
        } finally {
            dev.rezus.vivacore.stage.ServerStage.set(server, stageBefore);
        }
        h.succeed();
    }

    /** Терминал: неверный код, пауза, верный код, повтор, далеко. */
    @GameTest(template = AREA)
    public static void orionTerminalCode(GameTestHelper h) {
        var server = h.getLevel().getServer();
        int stageBefore = dev.rezus.vivacore.stage.ServerStage.get(server);
        dev.rezus.vivacore.stage.ServerStage.set(server, VivaConfig.orionFinaleStage());
        try {
            terminalCode(h, server);
        } finally {
            dev.rezus.vivacore.stage.ServerStage.set(server, stageBefore);
        }
        h.succeed();
    }

    private static void terminalCode(GameTestHelper h, net.minecraft.server.MinecraftServer server) {
        Orion.reset(server);
        BlockPos rel = new BlockPos(5, 1, 5);
        h.setBlock(rel, OrionBlocks.CODE_TERMINAL.get());
        BlockPos abs = h.absolutePos(rel);
        ServerPlayer near = TestPlayers.player(h, rel.south());
        long t = 1000;
        long cooldown = Math.round(VivaConfig.orionAttemptCooldownSeconds() * 20);
        String code = VivaConfig.orionAccessCode();

        h.assertTrue(Orion.submit(near, abs, "wrong", t) == Orion.Status.WRONG, "неверный код");
        h.assertTrue(!Orion.isProgramCancelled(server), "после неверного кода флага нет");
        h.assertTrue(Orion.submit(near, abs, code, t + 1) == Orion.Status.COOLDOWN, "сразу снова — пауза");
        h.assertTrue(Orion.submit(near, abs, code.toUpperCase(), t + cooldown) == Orion.Status.WRONG || code.equals(code.toUpperCase()),
                "регистр важен");
        h.assertTrue(Orion.submit(near, abs, " " + code, t + 2 * cooldown) == Orion.Status.WRONG, "пробелы важны");
        h.assertTrue(Orion.submit(near, abs, code, t + 3 * cooldown) == Orion.Status.ACCEPTED, "верный код принят");
        h.assertTrue(Orion.isProgramCancelled(server), "флаг мира поставлен");
        h.assertTrue(h.getLevel().getBlockState(abs).getValue(CodeTerminalBlock.UNLOCKED), "терминал unlocked=true");
        h.assertTrue(Orion.submit(near, abs, code, t + 10 * cooldown) == Orion.Status.ALREADY_CANCELLED, "повторно — уже отменено");

        Orion.reset(server);
        ServerPlayer far = TestPlayers.player(h, rel.south(40));
        h.assertTrue(Orion.submit(far, abs, code, t) == Orion.Status.TOO_FAR, "далеко — отказ");
        h.assertTrue(Orion.submit(near, abs.above(), code, t + 20 * cooldown) == Orion.Status.TOO_FAR, "не терминал — отказ");
        h.assertTrue(!Orion.isProgramCancelled(server), "после отказов флага нет");
        Orion.reset(server);
    }

    /** Н1: до стадии 4 верный код не отменяет программу и не тратит попытку; на стадии 4 тот же игрок вводит его сразу. */
    @GameTest(template = AREA)
    public static void earlyTerminalKeepsTry(GameTestHelper h) {
        var server = h.getLevel().getServer();
        int stageBefore = dev.rezus.vivacore.stage.ServerStage.get(server);
        Orion.reset(server);
        try {
            BlockPos rel = new BlockPos(5, 1, 5);
            h.setBlock(rel, OrionBlocks.CODE_TERMINAL.get());
            BlockPos abs = h.absolutePos(rel);
            ServerPlayer p = TestPlayers.player(h, rel.south());
            for (int stage = 1; stage < VivaConfig.orionFinaleStage(); stage++) {
                dev.rezus.vivacore.stage.ServerStage.set(server, stage);
                h.assertTrue(Orion.submit(p, abs, VivaConfig.orionAccessCode(), 1000) == Orion.Status.NOT_STARTED, "стадия " + stage + " — отменять нечего");
                h.assertTrue(!Orion.isProgramCancelled(server) && !h.getLevel().getBlockState(abs).getValue(CodeTerminalBlock.UNLOCKED), "терминал не открыт");
            }
            dev.rezus.vivacore.stage.ServerStage.set(server, VivaConfig.orionFinaleStage());
            h.assertTrue(Orion.submit(p, abs, VivaConfig.orionAccessCode(), 1000) == Orion.Status.ACCEPTED, "попытка не потрачена: код принят в тот же миг");
        } finally {
            Orion.reset(server);
            dev.rezus.vivacore.stage.ServerStage.set(server, stageBefore);
        }
        h.succeed();
    }

    /** Н1: дошёл до лаборатории рано — запись и трофей один раз; на стадии 4, в творческом режиме и вдали — ничего. */
    @GameTest(template = AREA, batch = "sites_plan")
    public static void earlyVisitOnce(GameTestHelper h) {
        var server = h.getLevel().getServer();
        int stageBefore = dev.rezus.vivacore.stage.ServerStage.get(server);
        var was = dev.rezus.vivacore.structures.Structures.box(server, dev.rezus.vivacore.structures.SiteType.LAB);
        var core = was == null ? null : dev.rezus.vivacore.structures.Structures.position(server, dev.rezus.vivacore.structures.SiteType.LAB);
        try {
            BlockPos a = h.absolutePos(new BlockPos(2, 1, 2)), b = h.absolutePos(new BlockPos(5, 4, 5));
            dev.rezus.vivacore.structures.Structures.setPlacedForTests(server, dev.rezus.vivacore.structures.SiteType.LAB,
                    net.minecraft.world.level.levelgen.structure.BoundingBox.fromCorners(a, b), a);
            dev.rezus.vivacore.stage.ServerStage.set(server, 1);
            ServerPlayer p = TestPlayers.player(h, new BlockPos(3, 1, 7)), far = TestPlayers.player(h, new BlockPos(3, 1, 60)), late = TestPlayers.player(h, new BlockPos(3, 1, 7));
            h.assertTrue(!Early.visit(far), "вдали — ничего");
            h.assertTrue(Early.visit(p) && !Early.visit(p), "трофей один раз");
            h.assertTrue(dev.rezus.vivacore.journal.Journal.opened(p).equals(java.util.Set.of("early_1")), "запись в Летописи");
            int lamps = 0;
            for (ItemStack s : p.getInventory().items) if (s.is(OrionBlocks.EMERGENCY_LIGHT_RED_ITEM.get()) && s.has(net.minecraft.core.component.DataComponents.LORE)) lamps += s.getCount();
            h.assertTrue(lamps == 1, "ламп: " + lamps);
            dev.rezus.vivacore.stage.ServerStage.set(server, VivaConfig.orionFinaleStage());
            h.assertTrue(!Early.visit(late), "на стадии 4 поход уже не ранний");
        } finally {
            if (was == null) dev.rezus.vivacore.structures.Structures.forget(server, dev.rezus.vivacore.structures.SiteType.LAB);
            else dev.rezus.vivacore.structures.Structures.setPlacedForTests(server, dev.rezus.vivacore.structures.SiteType.LAB, was, core);
            dev.rezus.vivacore.stage.ServerStage.set(server, stageBefore);
        }
        h.succeed();
    }

    /** Н1: Прото-разум до стадии 4 не ранить, на стадии 4 — можно. Моб Spore есть только в полной сборке. */
    @GameTest(template = AREA)
    public static void protoSleepsEarly(GameTestHelper h) {
        if (!net.neoforged.fml.ModList.get().isLoaded("spore")) {
            h.succeed();
            return;
        }
        var server = h.getLevel().getServer();
        int stageBefore = dev.rezus.vivacore.stage.ServerStage.get(server);
        try {
            var proto = (net.minecraft.world.entity.LivingEntity) net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.get(Early.PROTO).create(h.getLevel());
            proto.setPos(Vec3.atCenterOf(h.absolutePos(new BlockPos(5, 2, 5))));
            ServerPlayer p = TestPlayers.player(h, new BlockPos(3, 1, 5));
            dev.rezus.vivacore.stage.ServerStage.set(server, 3);
            float full = proto.getHealth();
            h.assertTrue(!proto.hurt(h.getLevel().damageSources().playerAttack(p), 50) && proto.getHealth() == full, "стадия 3 — спит");
            dev.rezus.vivacore.stage.ServerStage.set(server, VivaConfig.orionFinaleStage());
            h.assertTrue(proto.hurt(h.getLevel().damageSources().playerAttack(p), 50) && proto.getHealth() < full, "стадия 4 — ранен");
        } catch (NullPointerException e) {
            dev.rezus.vivacore.VivaCore.LOGGER.error("protoSleepsEarly", e); // стек: GameTest пишет только имя ошибки
            throw e;
        } finally {
            dev.rezus.vivacore.stage.ServerStage.set(server, stageBefore);
        }
        h.succeed();
    }

    /** Записка с кодом выдаётся один раз. */
    @GameTest(template = "empty")
    public static void orionNoteOnce(GameTestHelper h) {
        ServerPlayer p = TestPlayers.player(h);
        boolean enabled = VivaConfig.orionGiveNote();
        h.assertTrue(Orion.giveNoteIfNeeded(p) == enabled, "первый вход — записка (если включено)");
        h.assertTrue(!Orion.giveNoteIfNeeded(p), "второй раз — нет");
        int notes = 0;
        for (ItemStack s : p.getInventory().items) if (s.is(OrionItems.CODE_NOTE.get())) notes += s.getCount();
        h.assertTrue(notes == (enabled ? 1 : 0), "записок в инвентаре: " + notes);
        h.succeed();
    }

    /** Капсула занимает 2 блока; сломал любую половину — исчезает целиком, выпадает один предмет. */
    @GameTest(template = AREA)
    public static void orionCapsuleTwoBlocks(GameTestHelper h) {
        CryoCapsuleBlock block = OrionBlocks.CRYO_CAPSULE.get();
        for (boolean breakUpper : new boolean[] {true, false}) {
            BlockPos rel = breakUpper ? new BlockPos(2, 1, 2) : new BlockPos(7, 1, 2);
            BlockPos abs = h.absolutePos(rel);
            BlockState lower = block.defaultBlockState();
            h.setBlock(rel, lower);
            block.setPlacedBy(h.getLevel(), abs, lower, null, ItemStack.EMPTY);
            BlockState upper = h.getLevel().getBlockState(abs.above());
            h.assertTrue(upper.is(block) && upper.getValue(CryoCapsuleBlock.HALF) == DoubleBlockHalf.UPPER, "верхняя половина на месте");
            h.assertTrue(!upper.getShape(h.getLevel(), abs.above()).isEmpty(), "у верхней половины есть форма");

            h.getLevel().destroyBlock(breakUpper ? abs.above() : abs, true);
            h.assertTrue(h.getLevel().getBlockState(abs).isAir() && h.getLevel().getBlockState(abs.above()).isAir(),
                    "сломал " + (breakUpper ? "верх" : "низ") + " — исчезла целиком");
            int items = 0;
            for (ItemEntity e : h.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(abs).inflate(2))) {
                if (e.getItem().is(block.asItem())) items += e.getItem().getCount();
                e.discard();
            }
            h.assertTrue(items == 1, "выпал ровно один предмет капсулы: " + items);
        }
        h.succeed();
    }

    /** Потерянную записку возвращает староста (23.12): не при живой записке, не рано, не после отмены, раз в день. Номера в «09 Тесты» нет. */
    @GameTest(template = AREA, batch = "orion_note")
    public static void elderReturnsLostNote(GameTestHelper h) {
        var server = h.getLevel().getServer();
        var level = server.overworld();
        long time = level.getDayTime();
        var nicks = VivaConfig.BUILDER_NICKS.get();
        ServerPlayer p = TestPlayers.player(h);
        java.util.function.IntSupplier notes = () -> p.getInventory().countItem(OrionItems.CODE_NOTE.get());
        try {
            Orion.reset(server);
            level.setDayTime(24000L * 40 + 1000);
            dev.rezus.vivacore.knowledge.TestKnowledge.with(server, 3, List.of(), () ->
                    h.assertTrue(!Orion.returnNote(p), "до стадии финала не отдаёт"));
            dev.rezus.vivacore.knowledge.TestKnowledge.with(server, 4, List.of(), () -> {
                VivaConfig.BUILDER_NICKS.set(List.of(p.getGameProfile().getName()));
                h.assertTrue(!Orion.returnNote(p), "строителю не отдаёт");
                VivaConfig.BUILDER_NICKS.set(nicks);
                dev.rezus.vivacore.village.Elder.talk(p, p); // сам разговор, а не только проверка
                h.assertTrue(notes.getAsInt() == 1, "потерял — получил: " + notes.getAsInt());
                level.setDayTime(24000L * 41 + 1000);
                h.assertTrue(!Orion.returnNote(p) && notes.getAsInt() == 1, "есть записка — не даёт");
                p.getInventory().clearContent();
                h.assertTrue(Orion.returnNote(p), "другой день — снова отдал");
                p.getInventory().clearContent();
                h.assertTrue(!Orion.returnNote(p) && notes.getAsInt() == 0, "второй раз за день — нет");
                level.setDayTime(24000L * 42 + 1000);
                Orion.cancel(server, "test");
                h.assertTrue(!Orion.returnNote(p) && notes.getAsInt() == 0, "после отмены программы не нужна");
            });
        } finally {
            VivaConfig.BUILDER_NICKS.set(nicks);
            level.setDayTime(time);
            Orion.reset(server);
        }
        h.succeed();
    }
}
