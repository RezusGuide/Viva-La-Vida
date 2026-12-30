package dev.rezus.vivacore.compat;

import dev.rezus.vivacore.VivaCore;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Правки рывков, которые можно проверить без самих модов. Миксины в Sable и Hostile Skies проверяются только на полной сборке. */
@GameTestHolder(VivaCore.MOD_ID)
@PrefixGameTestTemplate(false)
public final class LoadFixGameTests {
    private LoadFixGameTests() {}

    /** Постройка без записей воздуха выходит такой же, как с ними, в два прохода, как у Hostile Skies. */
    @GameTest(template = "empty", batch = "loadfix")
    public static void loadFixSkipAirSamePlace(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos from = h.absolutePos(BlockPos.ZERO).above(60);
        Vec3i size = new Vec3i(14, 12, 14);
        BlockPos plain = from.above(20), fast = from.above(40);
        try {
            for (int x = 1; x < 13; x++) for (int z = 1; z < 13; z++) set(level, from.offset(x, 1, z), Blocks.OAK_PLANKS);
            for (int y = 2; y < 10; y++) set(level, from.offset(6, y, 6), Blocks.OAK_FENCE);
            set(level, from.offset(7, 5, 6), Blocks.OAK_FENCE);
            set(level, from.offset(3, 2, 3), Blocks.REDSTONE_WIRE);
            set(level, from.offset(4, 2, 3), Blocks.WHITE_CARPET);
            level.setBlock(from.offset(5, 2, 5), Blocks.OAK_STAIRS.defaultBlockState().setValue(StairBlock.WATERLOGGED, true), Block.UPDATE_CLIENTS);
            set(level, from.offset(9, 2, 9), Blocks.CHEST);
            ((ChestBlockEntity) level.getBlockEntity(from.offset(9, 2, 9))).setItem(3, new ItemStack(Items.IRON_INGOT, 7));
            StructureTemplate t = new StructureTemplate();
            t.fillFromWorld(level, from, size, false, null);

            LoadFixes.Fix.AIR.force(true);
            long skipped = LoadFixes.AIR_SKIPPED.sum();
            for (boolean first : new boolean[]{true, false}) {
                t.placeInWorld(level, plain, plain, new StructurePlaceSettings(), level.random, Block.UPDATE_CLIENTS);
                t.placeInWorld(level, fast, fast, LoadFixes.skipAir(new StructurePlaceSettings(), first), level.random, Block.UPDATE_CLIENTS);
            }
            h.assertTrue(LoadFixes.AIR_SKIPPED.sum() - skipped > 2 * 2000, "воздух пропущен: " + (LoadFixes.AIR_SKIPPED.sum() - skipped));
            int solid = 0;
            for (BlockPos p : BlockPos.betweenClosed(BlockPos.ZERO, new BlockPos(size.getX() - 1, size.getY() - 1, size.getZ() - 1))) {
                var a = level.getBlockState(plain.offset(p));
                var b = level.getBlockState(fast.offset(p));
                h.assertTrue(a == b, "разные блоки в " + p.toShortString() + ": " + a + " и " + b);
                if (!a.isAir()) solid++;
                BlockEntity ea = level.getBlockEntity(plain.offset(p)), eb = level.getBlockEntity(fast.offset(p));
                h.assertTrue((ea == null) == (eb == null), "данные блока в " + p.toShortString());
                if (ea != null) h.assertTrue(ea.saveCustomOnly(level.registryAccess()).equals(eb.saveCustomOnly(level.registryAccess())), "сундук тот же");
            }
            h.assertTrue(solid > 150, "постройка на месте: " + solid);

            // чужой блок на месте воздуха второй проход, как и раньше, убирает
            BlockPos alien = fast.offset(2, 8, 2);
            set(level, alien, Blocks.STONE);
            t.placeInWorld(level, fast, fast, LoadFixes.skipAir(new StructurePlaceSettings(), false), level.random, Block.UPDATE_CLIENTS);
            h.assertTrue(level.getBlockState(alien).isAir(), "второй проход чистит чужое");
        } finally {
            LoadFixes.Fix.AIR.force(null);
            for (BlockPos base : new BlockPos[]{from, plain, fast}) {
                if (level.getBlockEntity(base.offset(9, 2, 9)) instanceof ChestBlockEntity c) c.clearContent();
                for (BlockPos p : BlockPos.betweenClosed(base, base.offset(13, 11, 13))) level.setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
            }
        }
        h.succeed();
    }

    /** Стрела без предмета в сохранение не просится (ваниль на ней падает), обычная — как раньше. */
    @GameTest(template = "empty", batch = "loadfix")
    public static void loadFixArrowWithoutItem(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos at = h.absolutePos(BlockPos.ZERO);
        Arrow empty = new Arrow(level, at.getX(), at.getY() + 2, at.getZ(), ItemStack.EMPTY, null);
        Arrow normal = new Arrow(level, at.getX(), at.getY() + 2, at.getZ(), new ItemStack(Items.ARROW), null);
        boolean fails = false;
        try {
            empty.saveWithoutId(new CompoundTag());
        } catch (RuntimeException e) {
            fails = true;
        }
        h.assertTrue(fails, "ваниль всё ещё не умеет сохранять стрелу без предмета — иначе миксин не нужен");
        try {
            LoadFixes.Fix.ARROWS.force(false);
            h.assertTrue(empty.shouldBeSaved(), "ключ выключен — всё как в ванили");
            LoadFixes.Fix.ARROWS.force(true);
            h.assertFalse(empty.shouldBeSaved(), "стрелу без предмета не сохраняем");
            h.assertTrue(normal.shouldBeSaved(), "обычная стрела сохраняется");
        } finally {
            LoadFixes.Fix.ARROWS.force(null);
        }
        h.succeed();
    }

    private static void set(ServerLevel level, BlockPos at, Block block) {
        level.setBlock(at, block.defaultBlockState(), Block.UPDATE_CLIENTS);
    }

    /** Прибавки убранного Improved Mobs снимаются при загрузке моба, чужие остаются. С самим модом проверять нечего. */
    @GameTest(template = "empty")
    public static void leftoverMobBonusesAreStripped(net.minecraft.gametest.framework.GameTestHelper h) {
        if (net.neoforged.fml.ModList.get().isLoaded("improvedmobs")) {
            h.succeed();
            return;
        }
        var multiply = net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_MULTIPLIED_BASE;
        var health = net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH;
        var damage = net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE;
        var own = net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("vivacore", "test_bonus");
        var z = net.minecraft.world.entity.EntityType.ZOMBIE.create(h.getLevel());
        z.moveTo(h.absolutePos(new net.minecraft.core.BlockPos(1, 1, 1)).getBottomCenter());
        double base = z.getAttributeValue(damage);
        z.getAttribute(health).addPermanentModifier(new net.minecraft.world.entity.ai.attributes.AttributeModifier(MobLeftovers.MODIFIER, 2, multiply));
        z.getAttribute(damage).addPermanentModifier(new net.minecraft.world.entity.ai.attributes.AttributeModifier(MobLeftovers.MODIFIER, 1, multiply));
        z.getAttribute(health).addPermanentModifier(new net.minecraft.world.entity.ai.attributes.AttributeModifier(own, 1, multiply));
        z.setHealth(z.getMaxHealth());
        h.assertTrue(z.getHealth() == 80, "с прибавками: " + z.getHealth());
        var tag = new net.minecraft.nbt.CompoundTag();
        h.assertTrue(z.save(tag), "сохранился");
        var back = net.minecraft.world.entity.EntityType.create(tag, h.getLevel()).orElseThrow();
        // так игра добавляет мобов из сохранённого чанка: событие приходит с loadedFromDisk
        h.getLevel().addLegacyChunkEntities(java.util.stream.Stream.of(back));
        var m = (net.minecraft.world.entity.LivingEntity) back;
        try {
            h.assertTrue(m.getMaxHealth() == 40 && m.getHealth() == 40, "осталась только чужая прибавка: " + m.getHealth() + " из " + m.getMaxHealth());
            h.assertTrue(m.getAttributeValue(damage) == base, "урон прежний: " + m.getAttributeValue(damage));
        } finally {
            back.discard();
        }
        h.succeed();
    }
}
