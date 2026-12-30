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

    /** Прибавки убранного Improved Mobs снимаются при загрузке моба, остальное цело. С самим модом проверять нечего. */
    @GameTest(template = "empty")
    public static void leftoverMobBonusesAreStripped(net.minecraft.gametest.framework.GameTestHelper h) {
        if (net.neoforged.fml.ModList.get().isLoaded("improvedmobs")) {
            h.succeed();
            return;
        }
        var made = new java.util.ArrayList<net.minecraft.world.entity.Entity>();
        try {
            // полный: 20 × (1 + 2 + 1) = 80, после загрузки остаётся чужая прибавка — 40
            var full = reload(h, made, bonus(h, net.minecraft.world.entity.EntityType.ZOMBIE, 80));
            double damage = net.minecraft.world.entity.EntityType.ZOMBIE.create(h.getLevel()).getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE);
            h.assertTrue(full.getMaxHealth() == 40 && full.getHealth() == 40, "здоровье не выше нового предела: " + full.getHealth() + " из " + full.getMaxHealth());
            h.assertTrue(full.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE) == damage, "урон прежний");
            var again = reload(h, made, full);
            h.assertTrue(again.getMaxHealth() == 40 && again.getHealth() == 40 && !MobLeftovers.strip(again), "второй заход ничего не меняет");
            var hurt = reload(h, made, bonus(h, net.minecraft.world.entity.EntityType.ZOMBIE, 3));
            h.assertTrue(hurt.isAlive() && hurt.getHealth() == 3 && hurt.getMaxHealth() == 40, "раненый жив, раны прежние: " + hurt.getHealth());

            var wolf = net.minecraft.world.entity.EntityType.WOLF.create(h.getLevel());
            wolf.setTame(true, true);
            wolf.setOwnerUUID(java.util.UUID.randomUUID());
            wolf.setHealth(wolf.getMaxHealth());
            float wolfHealth = wolf.getHealth();
            var pet = (net.minecraft.world.entity.animal.Wolf) reload(h, made, at(h, wolf));
            h.assertTrue(pet.isTame() && pet.getHealth() == wolfHealth && pet.getMaxHealth() == wolfHealth, "питомец цел: " + pet.getHealth());
            var boss = net.minecraft.world.entity.EntityType.WITHER.create(h.getLevel());
            boss.setHealth(200);
            var wither = reload(h, made, at(h, boss));
            h.assertTrue(wither.getHealth() == 200 && wither.getMaxHealth() == boss.getMaxHealth(), "босс цел, раны прежние: " + wither.getHealth());

            var p = dev.rezus.vivacore.gametest.TestPlayers.player(h);
            var health = p.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH);
            health.addTransientModifier(leftover());
            net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(new net.neoforged.neoforge.event.entity.EntityJoinLevelEvent(p, h.getLevel(), true));
            h.assertTrue(health.hasModifier(MobLeftovers.MODIFIER), "игроков не трогаем");
            health.removeModifier(MobLeftovers.MODIFIER);
        } finally {
            made.forEach(net.minecraft.world.entity.Entity::discard);
        }
        h.succeed();
    }

    private static net.minecraft.world.entity.ai.attributes.AttributeModifier leftover() {
        return new net.minecraft.world.entity.ai.attributes.AttributeModifier(MobLeftovers.MODIFIER, 2,
                net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
    }

    /** Моб с прибавками Improved Mobs и с одной чужой. */
    private static net.minecraft.world.entity.LivingEntity bonus(net.minecraft.gametest.framework.GameTestHelper h,
            net.minecraft.world.entity.EntityType<? extends net.minecraft.world.entity.LivingEntity> type, float healthNow) {
        var m = type.create(h.getLevel());
        var max = m.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH);
        max.addPermanentModifier(leftover());
        max.addPermanentModifier(new net.minecraft.world.entity.ai.attributes.AttributeModifier(
                net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("vivacore", "test_bonus"), 1,
                net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
        m.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE).addPermanentModifier(leftover());
        m.setHealth(healthNow);
        h.assertTrue(m.getHealth() == healthNow && m.getMaxHealth() == 80, "с прибавками: " + m.getHealth() + " из " + m.getMaxHealth());
        return at(h, m);
    }

    private static <T extends net.minecraft.world.entity.LivingEntity> T at(net.minecraft.gametest.framework.GameTestHelper h, T m) {
        m.moveTo(h.absolutePos(new net.minecraft.core.BlockPos(1, 1, 1)).getBottomCenter());
        return m;
    }

    /** Сохранить и добавить в мир так, как игра добавляет мобов сохранённого чанка: событие приходит с loadedFromDisk. */
    private static net.minecraft.world.entity.LivingEntity reload(net.minecraft.gametest.framework.GameTestHelper h,
            java.util.List<net.minecraft.world.entity.Entity> made, net.minecraft.world.entity.LivingEntity old) {
        var tag = new net.minecraft.nbt.CompoundTag();
        h.assertTrue(old.save(tag), "сохранился: " + old);
        old.discard();
        var back = net.minecraft.world.entity.EntityType.create(tag, h.getLevel()).orElseThrow();
        h.getLevel().addLegacyChunkEntities(java.util.stream.Stream.of(back));
        made.add(back);
        h.assertTrue(h.getLevel().getEntity(back.getUUID()) == back, "в мире: " + back);
        return (net.minecraft.world.entity.LivingEntity) back;
    }
}
