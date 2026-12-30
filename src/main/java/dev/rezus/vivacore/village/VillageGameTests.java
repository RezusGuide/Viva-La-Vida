package dev.rezus.vivacore.village;

import dev.rezus.vivacore.VivaConfig;
import dev.rezus.vivacore.VivaCore;
import dev.rezus.vivacore.VivaRegistries;
import dev.rezus.vivacore.gametest.TestPlayers;
import dev.rezus.vivacore.journal.Journal;
import dev.rezus.vivacore.journal.JournalData;
import dev.rezus.vivacore.knowledge.Knowledge;
import dev.rezus.vivacore.knowledge.KnowledgeManager;
import dev.rezus.vivacore.knowledge.TestKnowledge;
import dev.rezus.vivacore.knowledge.item.MemoryCrystalItem;
import dev.rezus.vivacore.orders.OrdersRegistry;
import dev.rezus.vivacore.protection.SiteProtection;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Cat;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.portal.DimensionTransition;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Деревня, староста и магия (задача 24). Своего номера в «09 Тесты» нет. */
@GameTestHolder(VivaCore.MOD_ID)
@PrefixGameTestTemplate(false)
public final class VillageGameTests {
    private VillageGameTests() {}

    /** Деревня на время теста своя; потом как было. Всё — в одном тике. */
    private static void with(GameTestHelper h, Runnable body) {
        var server = h.getLevel().getServer();
        VillageData d = VillageData.get(server);
        CompoundTag before = d.save(new CompoundTag(), server.registryAccess());
        d.point = null;
        d.box = null;
        d.elder = null;
        d.elderHome = null;
        try {
            body.run();
        } finally {
            Elder.remove(h.getLevel());
            VillageData old = VillageData.load(before, server.registryAccess());
            d.point = old.point;
            d.yaw = old.yaw;
            d.box = old.box;
            d.elder = old.elder;
            d.elderHome = old.elderHome;
            d.introduced.clear();
            d.introduced.addAll(old.introduced);
            d.again.clear();
            d.again.addAll(old.again);
            d.arrived.clear();
            d.arrived.addAll(old.arrived);
            d.met.clear();
            d.met.addAll(old.met);
        }
    }

    private static String key(Component c) {
        return c != null && c.getContents() instanceof TranslatableContents t ? t.getKey() : String.valueOf(c);
    }

    /** Без своей кровати — в деревню, со своей — домой; общий спавн мира не трогаем; точка в стене — выше. */
    @GameTest(template = "empty")
    public static void respawnsInVillage(GameTestHelper h) {
        ServerPlayer p = TestPlayers.player(h, new BlockPos(1, 2, 1));
        BlockPos at = h.absolutePos(new BlockPos(1, 2, 1));
        BlockPos spawn = h.getLevel().getSharedSpawnPos();
        var usual = new DimensionTransition(h.getLevel(), spawn.getCenter(), Vec3.ZERO, 0, 0, DimensionTransition.DO_NOTHING);
        with(h, () -> {
            for (int i = 0; i < 4; i++) h.getLevel().setBlockAndUpdate(at.above(i), Blocks.AIR.defaultBlockState());
            h.assertTrue(Village.respawn(p, usual) == null, "деревни нет — как обычно");
            Village.setPoint(p.server, at, 90);
            var to = Village.respawn(p, usual);
            h.assertTrue(to != null && to.pos().distanceTo(Vec3.atBottomCenterOf(at)) < 0.01 && to.yRot() == 90, "возрождение в деревне: " + to);
            h.getLevel().setBlockAndUpdate(at, Blocks.STONE.defaultBlockState());
            to = Village.respawn(p, usual);
            h.assertTrue(to != null && to.pos().y >= at.getY() + 1, "точка занята камнем — выше");
            h.getLevel().setBlockAndUpdate(at, Blocks.AIR.defaultBlockState());
            p.setRespawnPosition(Level.OVERWORLD, spawn, 0, false, false);
            h.assertTrue(Village.respawn(p, usual) == null, "своя кровать важнее");
            h.assertTrue(Village.respawn(p, DimensionTransition.missingRespawnBlock(h.getLevel(), p, DimensionTransition.DO_NOTHING)) != null,
                    "кровать сломана — снова в деревню");
            h.assertTrue(h.getLevel().getSharedSpawnPos().equals(spawn), "спавн мира на месте");
        });
        h.succeed();
    }

    /** Коробка деревни защищена от мобов и взрывов; игрок в ней ломает (21.12: за блоки деревни — репутация). Магия в коробке блоки не меняет. */
    @GameTest(template = "empty")
    public static void villageIsProtected(GameTestHelper h) {
        ServerPlayer p = TestPlayers.player(h, new BlockPos(1, 2, 1));
        p.setGameMode(GameType.SURVIVAL);
        BlockPos in = h.absolutePos(new BlockPos(1, 1, 1)), out = in.above(2);
        with(h, () -> {
            h.getLevel().setBlockAndUpdate(in, Blocks.STONE.defaultBlockState());
            h.assertFalse(SiteProtection.isProtected(h.getLevel(), in), "коробки нет — не защищено");
            VillageData.get(p.server).box = BoundingBox.fromCorners(in, in.above());
            h.assertTrue(SiteProtection.isProtected(h.getLevel(), in) && !SiteProtection.isProtected(h.getLevel(), out), "ровно коробка");
            var e = new BlockEvent.BreakEvent(h.getLevel(), in, h.getLevel().getBlockState(in), p);
            NeoForge.EVENT_BUS.post(e);
            h.assertFalse(e.isCanceled(), "игрок в деревне ломать может");
            h.assertFalse(SiteProtection.blocksPlayer(h.getLevel(), in), "для игрока деревня не постройка");
            Magic.casting(true);
            try {
                h.assertFalse(h.getLevel().setBlockAndUpdate(in, Blocks.ICE.defaultBlockState()), "заклинание блок в деревне не меняет");
                h.assertTrue(h.getLevel().setBlockAndUpdate(out, Blocks.ICE.defaultBlockState()), "а снаружи — меняет");
            } finally {
                Magic.casting(false);
            }
            h.getLevel().setBlockAndUpdate(out, Blocks.AIR.defaultBlockState());
            h.assertTrue(h.getLevel().setBlockAndUpdate(in, Blocks.AIR.defaultBlockState()), "сам мир — может");
        });
        h.succeed();
    }

    /** Дюп 25.12: заклинание ломает блок деревни «с выпадением» — блок цел, предмета нет; снаружи — как раньше, блок стал предметом. */
    @GameTest(template = "empty")
    public static void magicDoesNotDupe(GameTestHelper h) {
        ServerPlayer p = TestPlayers.player(h, new BlockPos(1, 2, 1));
        p.setGameMode(GameType.SURVIVAL);
        BlockPos in = h.absolutePos(new BlockPos(1, 1, 1)), out = in.east();
        ServerLevel level = h.getLevel();
        with(h, () -> {
            VillageData.get(p.server).box = BoundingBox.fromCorners(in.below(), in.above());
            level.setBlockAndUpdate(in, Blocks.OAK_PLANKS.defaultBlockState());
            level.setBlockAndUpdate(out, Blocks.OAK_PLANKS.defaultBlockState());
            // факел внутри деревни висит на блоке снаружи: сломали опору — факел не должен ни размножиться, ни пропасть
            BlockPos torch = in.above();
            level.setBlockAndUpdate(torch.east(), Blocks.OAK_PLANKS.defaultBlockState());
            level.setBlock(torch, Blocks.WALL_TORCH.defaultBlockState().setValue(net.minecraft.world.level.block.WallTorchBlock.FACING, Direction.WEST), 3);
            int rep = Reputation.get(p);
            Magic.casting(true);
            try {
                var e = new BlockEvent.BreakEvent(level, in, level.getBlockState(in), p);
                NeoForge.EVENT_BUS.post(e);
                h.assertTrue(e.isCanceled(), "заклинанию ломать в деревне нельзя");
                h.assertFalse(level.destroyBlock(in, true, p), "блок деревни не разрушен");
                h.assertTrue(level.destroyBlock(out, true, p), "снаружи — разрушен");
                h.assertTrue(level.destroyBlock(torch.east(), true, p), "опора факела снаружи — разрушена");
            } finally {
                Magic.casting(false);
            }
            h.assertTrue(level.getBlockState(in).is(Blocks.OAK_PLANKS) && level.getBlockState(out).isAir(), "внутри цел, снаружи нет");
            h.assertTrue(items(level, in, 4, Items.OAK_PLANKS) == 2, "доски: два блока сломано — два предмета, а не " + items(level, in, 4, Items.OAK_PLANKS));
            int torches = items(level, in, 4, Items.TORCH) + (level.getBlockState(torch).is(Blocks.WALL_TORCH) ? 1 : 0);
            h.assertTrue(torches == 1, "факел был один и остался один: " + torches);
            h.assertTrue(Reputation.get(p) == rep, "репутация на месте");
            level.setBlockAndUpdate(torch, Blocks.AIR.defaultBlockState());
            level.setBlockAndUpdate(in, Blocks.AIR.defaultBlockState());
        });
        level.getEntitiesOfClass(ItemEntity.class, new AABB(in).inflate(4)).forEach(net.minecraft.world.entity.Entity::discard);
        h.succeed();
    }

    private static int items(ServerLevel level, BlockPos at, double r, net.minecraft.world.item.Item item) {
        return level.getEntitiesOfClass(ItemEntity.class, new AABB(at).inflate(r), i -> i.getItem().is(item)).stream().mapToInt(i -> i.getItem().getCount()).sum();
    }

    /** Портал в Незер в деревне: рамка зажигается огнивом и огненным зарядом, обычный огонь гаснет; выход из Незера — этот же портал. */
    @GameTest(template = "empty")
    public static void netherPortalLights(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        ServerPlayer p = TestPlayers.player(h, new BlockPos(1, 2, 1));
        p.setGameMode(GameType.SURVIVAL);
        BlockPos at = h.absolutePos(new BlockPos(1, 60, 1));
        p.moveTo(at.getX() + 0.5, at.getY() + 1, at.getZ() + 1.5, 180, 0);
        with(h, () -> TestKnowledge.with(p.server, 2, List.of(), () -> { // огниво и заряд заперты знаниями
            VillageData.get(p.server).box = BoundingBox.fromCorners(at.offset(-10, -4, -10), at.offset(10, 10, 10));
            for (net.minecraft.world.item.Item item : List.of(Items.FLINT_AND_STEEL, Items.FIRE_CHARGE)) {
                frame(level, at, Blocks.OBSIDIAN);
                light(p, item, at.offset(1, 0, 0));
                for (int x = 1; x < 3; x++) for (int y = 1; y < 4; y++) h.assertTrue(level.getBlockState(at.offset(x, y, 0)).is(Blocks.NETHER_PORTAL), "портал встал: " + item);
                h.assertTrue(level.getPortalForcer().findClosestPortalPosition(at, false, level.getWorldBorder()).filter(b -> b.closerThan(at, 5)).isPresent(), "из Незера выйдут сюда");
                h.assertTrue(BlockPos.betweenClosedStream(at.offset(-3, -3, -3), at.offset(6, 6, 3)).noneMatch(b -> level.getBlockState(b).is(Blocks.FIRE)), "огня рядом нет");
                level.setBlockAndUpdate(at.offset(0, 2, 0), Blocks.AIR.defaultBlockState()); // рамку сломали — портал погас
                h.assertTrue(level.getBlockState(at.offset(1, 1, 0)).isAir(), "погас");
                light(p, item, at.offset(1, 0, 0));
                h.assertTrue(level.getBlockState(at.offset(1, 1, 0)).isAir(), "рамка не целая — ни портала, ни огня: " + item);
            }
            frame(level, at, Blocks.GLOWSTONE); // рамка рая
            light(p, Items.FLINT_AND_STEEL, at.offset(1, 0, 0));
            h.assertTrue(level.getBlockState(at.offset(1, 1, 0)).isAir(), "рамка рая огнём не зажигается, огонь гаснет");
            frame(level, at, Blocks.AIR);
        }));
        h.succeed();
    }

    private static void frame(ServerLevel level, BlockPos at, net.minecraft.world.level.block.Block block) {
        for (int x = 0; x < 4; x++) for (int y = 0; y < 5; y++)
            level.setBlockAndUpdate(at.offset(x, y, 0), (x == 0 || x == 3 || y == 0 || y == 4 ? block : Blocks.AIR).defaultBlockState());
    }

    /** Щелчок зажигалкой по верху блока. */
    private static void light(ServerPlayer p, net.minecraft.world.item.Item item, BlockPos on) {
        ItemStack s = new ItemStack(item);
        p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, s);
        p.gameMode.useItemOn(p, p.serverLevel(), s, net.minecraft.world.InteractionHand.MAIN_HAND,
                new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(on).add(0, 0.5, 0), Direction.UP, on, false));
    }

    /** С самим модом магии: туннель, стена и рост поперёк границы деревни. Предметов и блоков до и после поровну, деревня цела. */
    @GameTest(template = "empty")
    public static void drawnMagicKeepsVillage(GameTestHelper h) {
        if (!net.neoforged.fml.ModList.get().isLoaded("glyphcast")) {
            h.succeed();
            return;
        }
        ServerLevel level = h.getLevel();
        ServerPlayer p = TestPlayers.player(h, new BlockPos(1, 2, 1));
        p.setGameMode(GameType.SURVIVAL);
        BlockPos at = h.absolutePos(new BlockPos(1, 40, 1));
        AABB all = new AABB(at).inflate(16);
        Direction to = Direction.EAST;
        p.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, to.toYRot(), 0);
        with(h, () -> TestKnowledge.with(p.server, 2, List.of(), () -> {
            // деревня — первые шесть блоков пути, дальше чужая земля
            VillageData.get(p.server).box = BoundingBox.fromCorners(at.offset(-3, -4, -4), at.offset(6, 6, 4));
            List<BlockPos> stones = new java.util.ArrayList<>();
            for (BlockPos b : BlockPos.betweenClosed(at.offset(1, 0, -1), at.offset(12, 2, 1))) stones.add(b.immutable());
            stones.forEach(b -> level.setBlockAndUpdate(b, Blocks.OAK_PLANKS.defaultBlockState()));
            int rep = Reputation.get(p);
            cast(p, "TUNNEL");
            long left = stones.stream().filter(b -> level.getBlockState(b).is(Blocks.OAK_PLANKS)).count();
            int fallen = items(level, at, 16, Items.OAK_PLANKS);
            h.assertTrue(left + fallen == stones.size(), "туннель: было " + stones.size() + ", стоит " + left + ", выпало " + fallen);
            h.assertTrue(stones.stream().allMatch(b -> !SiteProtection.isProtected(level, b) || level.getBlockState(b).is(Blocks.OAK_PLANKS)), "дома деревни целы");
            h.assertTrue(fallen > 0, "вне деревни туннель копает");
            h.assertTrue(Reputation.get(p) == rep, "репутация за нетронутые блоки не снята");
            stones.forEach(b -> level.setBlockAndUpdate(b, Blocks.AIR.defaultBlockState()));
            clear(level, all);

            // стена в трёх шагах, поперёк границы: два столба внутри, три снаружи
            var conjured = BuiltInRegistries.BLOCK.get(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("glyphcast", "conjured_stone"));
            for (BlockPos b : BlockPos.betweenClosed(at.offset(2, -1, -4), at.offset(4, -1, 4))) level.setBlockAndUpdate(b, Blocks.OAK_PLANKS.defaultBlockState());
            VillageData.get(p.server).box = BoundingBox.fromCorners(at.offset(-3, -4, -4), at.offset(6, 6, -1));
            // высокие цветы на месте двух столбов, в деревне и снаружи: мод их обходит
            BlockPos inside = at.offset(3, 0, -1), outside = at.offset(3, 0, 1);
            for (BlockPos b : List.of(inside, outside)) {
                level.setBlockAndUpdate(b.below(), Blocks.GRASS_BLOCK.defaultBlockState());
                net.minecraft.world.level.block.DoublePlantBlock.placeAt(level, Blocks.PEONY.defaultBlockState(), b, 3);
            }
            cast(p, "WALL");
            for (BlockPos b : List.of(inside, outside)) h.assertTrue(level.getBlockState(b).is(Blocks.PEONY) && level.getBlockState(b.above()).is(Blocks.PEONY), "цветок цел: " + b);
            h.assertTrue(level.getEntitiesOfClass(ItemEntity.class, all).isEmpty(), "цветы не стали предметами");
            for (BlockPos b : List.of(inside, outside)) { // убрали сами — их предметы не в счёт
                level.setBlock(b.above(), Blocks.AIR.defaultBlockState(), 18);
                level.setBlock(b, Blocks.AIR.defaultBlockState(), 18);
                level.setBlockAndUpdate(b.below(), Blocks.OAK_PLANKS.defaultBlockState());
            }
            clear(level, all);
            cast(p, "WALL"); // ещё раз по стоящей
            List<BlockPos> wall = new java.util.ArrayList<>();
            for (BlockPos b : BlockPos.betweenClosed(at.offset(-1, -2, -5), at.offset(7, 6, 5))) if (level.getBlockState(b).is(conjured)) wall.add(b.immutable());
            h.assertTrue(wall.size() == 9 && wall.stream().noneMatch(b -> SiteProtection.isProtected(level, b)), "стена — только снаружи, три столба: " + wall);
            for (BlockPos b : wall) level.getBlockState(b).tick(level, b, level.getRandom());
            h.assertTrue(wall.stream().allMatch(b -> level.getBlockState(b).isAir()), "время стены вышло — её нет");
            h.assertTrue(level.getEntitiesOfClass(ItemEntity.class, all).isEmpty(), "от стены предметов не остаётся");
            cast(p, "WALL"); // и на том же месте, когда прежней уже нет
            h.assertTrue(wall.stream().allMatch(b -> level.getBlockState(b).is(conjured)), "снаружи стена встаёт снова");
            for (BlockPos b : wall) level.getBlockState(b).tick(level, b, level.getRandom());
            VillageData.get(p.server).box = BoundingBox.fromCorners(at.offset(-3, -4, -4), at.offset(6, 6, 4));
            for (int i = 0; i < 3; i++) cast(p, "WALL");
            h.assertTrue(BlockPos.betweenClosedStream(at.offset(-1, -2, -5), at.offset(7, 6, 5)).noneMatch(b -> level.getBlockState(b).is(conjured)), "целиком в деревне стена не встаёт");
            h.assertTrue(BlockPos.betweenClosedStream(at.offset(2, -1, -4), at.offset(4, -1, 4)).allMatch(b -> level.getBlockState(b).is(Blocks.OAK_PLANKS)), "пол под стеной цел");
            h.assertTrue(level.getEntitiesOfClass(ItemEntity.class, all).isEmpty(), "повторная стена предметов не даёт");
            for (BlockPos b : BlockPos.betweenClosed(at.offset(2, -1, -4), at.offset(4, -1, 4))) level.setBlockAndUpdate(b, Blocks.AIR.defaultBlockState());

            // саженец в деревне у самой границы: не растёт ни внутри, ни наружу
            BlockPos sapling = at.offset(2, 0, -1);
            level.setBlockAndUpdate(sapling.below(), Blocks.DIRT.defaultBlockState());
            level.setBlockAndUpdate(sapling, Blocks.OAK_SAPLING.defaultBlockState());
            for (int i = 0; i < 20; i++) cast(p, "GROW");
            for (BlockPos b : BlockPos.betweenClosed(at.offset(-6, -1, -8), at.offset(10, 14, 8))) {
                h.assertFalse(level.getBlockState(b).is(net.minecraft.tags.BlockTags.LOGS) || level.getBlockState(b).is(net.minecraft.tags.BlockTags.LEAVES), "дерево из ничего у " + b);
            }
            h.assertTrue(level.getBlockState(sapling).is(Blocks.OAK_SAPLING), "саженец на месте");
            level.setBlockAndUpdate(sapling, Blocks.AIR.defaultBlockState());
            level.setBlockAndUpdate(sapling.below(), Blocks.AIR.defaultBlockState());

            // свой огонёк заклинание гасит и в деревне
            level.setBlockAndUpdate(at, Blocks.LIGHT.defaultBlockState());
            Magic.casting(true);
            try {
                h.assertTrue(level.setBlockAndUpdate(at, Blocks.AIR.defaultBlockState()), "огонёк погас");
            } finally {
                Magic.casting(false);
            }
        }));
        clear(level, all);
        h.succeed();
    }

    /** Перезарядка магии (25.12): одна на все знаки, 5 секунд; раньше срока знак не срабатывает. */
    @GameTest(template = "empty")
    public static void magicCoolsDown(GameTestHelper h) {
        ServerPlayer p = TestPlayers.player(h, new BlockPos(1, 2, 1));
        long now = p.serverLevel().getGameTime();
        h.assertTrue(VivaConfig.magicCooldownSeconds() == 5, "пять секунд");
        h.assertFalse(Magic.cooling(p, null), "первый знак — сразу");
        h.assertTrue(Magic.cooling(p, now) && Magic.cooling(p, now - 99), "раньше пяти секунд — нет");
        h.assertFalse(Magic.cooling(p, now - 100), "через пять секунд — можно");
        h.succeed();
    }

    private static void clear(ServerLevel level, AABB box) {
        level.getEntitiesOfClass(ItemEntity.class, box).forEach(net.minecraft.world.entity.Entity::discard);
    }

    /** Наколдовать и сразу выполнить всё отложенное: время в тесте не идёт, поэтому срок задач сдвигаем. */
    private static void cast(ServerPlayer p, String spell) {
        try {
            Class<?> caster = Class.forName("com.glyphcast.spell.SpellCaster"), scheduler = Class.forName("com.glyphcast.spell.ServerScheduler");
            var last = caster.getDeclaredField("LAST_CAST");
            last.setAccessible(true);
            ((java.util.Map<?, ?>) last.get(null)).remove(p.getUUID());
            int id = ((Enum<?>) Class.forName("com.glyphcast.spell.Spell").getField(spell).get(null)).ordinal();
            caster.getMethod("handleCast", ServerPlayer.class, int.class, Vec3.class, Vec3.class).invoke(null, p, id, p.getLookAngle(), Vec3.ZERO);
            var tasks = scheduler.getDeclaredField("TASKS");
            tasks.setAccessible(true);
            for (Object t : (List<?>) tasks.get(null)) {
                var at = t.getClass().getDeclaredField("runAt");
                at.setAccessible(true);
                at.setLong(t, 0);
            }
            scheduler.getMethod("tick").invoke(null);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("Drawn Magic изменился", e);
        }
    }

    /** Дорога: далеко — ждём кота (без мода кота остаётся метка), дошёл — запомнили; точка есть в Летописи; данные переживают запись. */
    @GameTest(template = "empty")
    public static void wayToVillage(GameTestHelper h) {
        ServerPlayer p = TestPlayers.player(h, new BlockPos(1, 2, 1));
        with(h, () -> {
            VillageData d = VillageData.get(p.server);
            BlockPos far = p.blockPosition().east(500);
            Village.setPoint(p.server, far, 0);
            h.assertTrue(Village.walk(p, false), "далеко — ещё в пути");
            h.assertFalse(d.arrived.contains(p.getUUID()), "не дошёл");
            h.assertTrue(far.equals(dev.rezus.vivacore.knowledge.Tablet.state(p, "").village().orElse(null)), "метка в Летописи");
            Village.setPoint(p.server, p.blockPosition().east(5), 0);
            h.assertFalse(Village.walk(p, false), "рядом — дошёл, больше не проверяем");
            h.assertTrue(d.arrived.contains(p.getUUID()), "запомнили");
            d.box = new BoundingBox(1, 2, 3, 4, 5, 6);
            HolderLookup.Provider reg = p.server.registryAccess();
            VillageData copy = VillageData.load(d.save(new CompoundTag(), reg), reg);
            h.assertTrue(copy.point.equals(d.point) && copy.box.maxZ() == 6 && copy.arrived.equals(d.arrived), "запись и чтение");
        });
        h.succeed();
    }

    /**
     * Пробуждение (21.12, Батыр): кот сначала выговаривается — без кота разговор ждёт его и никуда не ведёт; без разговора
     * (introSeconds 0) сразу ведёт. Ведёт к старосте, а не к точке деревни; место старосты переживает запись. Номера нет.
     */
    @GameTest(template = "empty")
    public static void catTalksThenLeadsToElder(GameTestHelper h) {
        ServerPlayer p = TestPlayers.player(h, new BlockPos(1, 2, 1));
        int every = VivaConfig.villageIntroSeconds();
        with(h, () -> {
            VillageData d = VillageData.get(p.server);
            BlockPos far = p.blockPosition().east(500);
            Village.setPoint(p.server, far, 0);
            h.assertTrue(Village.target(p.server).equals(far), "старосты нет — к точке");
            Cat elder = Elder.place(h.getLevel(), Vec3.atBottomCenterOf(far.north(40)), 0);
            h.assertTrue(Village.target(p.server).equals(far.north(40)) && elder.blockPosition().equals(d.elderHome), "староста есть — к нему");
            d.introduced.remove(p.getUUID());
            for (int i = 0; i < 30; i++) Village.walk(p, false);
            h.assertFalse(d.introduced.contains(p.getUUID()), "кота нет — разговор ждёт его");
            VivaConfig.VILLAGE_INTRO_SECONDS.set(0);
            Village.walk(p, false);
            h.assertTrue(d.introduced.contains(p.getUUID()), "без разговора — сразу дальше");
            HolderLookup.Provider reg = p.server.registryAccess();
            VillageData copy = VillageData.load(d.save(new CompoundTag(), reg), reg);
            h.assertTrue(d.elderHome.equals(copy.elderHome) && copy.introduced.contains(p.getUUID()), "запись и чтение");
            h.assertTrue(net.minecraft.locale.Language.getInstance().has("vivacore.companion.intro." + Village.INTRO_LINES), "строки есть");
        });
        VivaConfig.VILLAGE_INTRO_SECONDS.set(every);
        h.succeed();
    }

    /**
     * /viva admin intro reset (21.12): до выхода ничего не начинается; при входе — у спавна мира, флаги пробуждения, дороги и
     * знакомства сняты, даже если игрок успел дойти после команды. Вещи и репутация те же. Второй вход — обычный.
     */
    @GameTest(template = "empty")
    public static void introResetStartsOver(GameTestHelper h) {
        ServerPlayer p = TestPlayers.player(h, new BlockPos(1, 2, 1));
        with(h, () -> {
            VillageData d = VillageData.get(p.server);
            Village.setPoint(p.server, p.blockPosition(), 0); // стоит в самой деревне, как Батыр
            java.util.UUID id = p.getUUID();
            d.introduced.add(id);
            d.arrived.add(id);
            d.met.add(id);
            p.getInventory().add(new ItemStack(net.minecraft.world.item.Items.BREAD, 3));
            int reputation = Reputation.get(p);
            h.assertFalse(Village.wakeAgain(p), "без команды вход обычный");
            Vec3 before = p.position();
            Village.resetIntro(p);
            h.assertTrue(p.position().equals(before) && !d.introduced.contains(id) && d.again.contains(id), "ждёт следующего входа");
            HolderLookup.Provider reg = p.server.registryAccess();
            h.assertTrue(VillageData.load(d.save(new CompoundTag(), reg), reg).again.contains(id), "переживает перезапуск сервера");
            d.arrived.add(id); // успел дойти до выхода
            d.met.add(id);
            h.assertTrue(Village.wakeAgain(p), "вход после сброса");
            h.assertFalse(d.introduced.contains(id) || d.arrived.contains(id) || d.met.contains(id) || d.again.contains(id), "флаги сняты");
            BlockPos spawn = p.server.overworld().getSharedSpawnPos();
            h.assertTrue(p.level() == p.server.overworld() && Math.hypot(p.getX() - spawn.getX(), p.getZ() - spawn.getZ()) < 24, "проснулся у спавна мира: " + p.position());
            h.assertTrue(p.getInventory().countItem(net.minecraft.world.item.Items.BREAD) == 3 && Reputation.get(p) == reputation, "вещи и репутация те же");
            h.assertFalse(Village.wakeAgain(p), "второй вход — обычный");
        });
        h.succeed();
    }

    /** Староста: житель, неуязвим, один; рыба и бирка его не берут; знакомство — один раз; сказание попадает в журнал. */
    @GameTest(template = "empty")
    public static void elderTalks(GameTestHelper h) {
        ServerPlayer p = TestPlayers.player(h, new BlockPos(1, 2, 1));
        p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(net.minecraft.world.item.Items.NAME_TAG));
        with(h, () -> {
            Cat first = Elder.place(h.getLevel(), p.position(), 0);
            h.assertTrue(first instanceof dev.rezus.vivacore.village.npc.Resident && first.isPersistenceRequired() && first.hasCustomName(), "житель с именем");
            h.assertFalse(first.hurt(h.getLevel().damageSources().playerAttack(p), 100), "удар не действует");
            Cat second = Elder.place(h.getLevel(), p.position(), 0);
            h.assertTrue(first.isRemoved() && !second.isRemoved(), "староста один");
            Cat stale = EntityType.CAT.create(h.getLevel());
            stale.addTag(Elder.TAG);
            stale.setPos(p.position());
            h.assertFalse(h.getLevel().addFreshEntity(stale), "прежний староста из старого чанка не появится");
            var e = new PlayerInteractEvent.EntityInteract(p, InteractionHand.MAIN_HAND, second);
            NeoForge.EVENT_BUS.post(e);
            h.assertTrue(e.isCanceled() && !second.isTame() && p.getMainHandItem().getCount() == 1, "бирку не взял, приручить нельзя (рыба — угощение, ReputationGameTests)");
            h.assertTrue(VillageData.get(p.server).met.contains(p.getUUID()), "познакомились");
            h.assertTrue(key(Elder.hello(p)).startsWith("vivacore.elder.hello.") || key(Elder.hello(p)).equals("vivacore.elder.magic.hint"),
                    "второй раз — обычное приветствие: " + key(Elder.hello(p)));
            p.setData(VivaRegistries.JOURNAL, JournalData.EMPTY);
            TestKnowledge.with(p.server, 1, List.of(), () -> {
                h.assertTrue(key(Elder.answer(p, "tale")).equals("vivacore.journal.entry.tale_1.text"), "первое сказание");
                h.assertTrue(Journal.opened(p).contains("tale_1"), "и оно в журнале");
                h.assertTrue(key(Elder.answer(p, "tale")).equals("vivacore.journal.entry.tale_2.text"), "второе");
                h.assertTrue(key(Elder.answer(p, "tale")).equals("vivacore.elder.tale.later"), "остальные — на следующих стадиях");
                h.assertTrue(Elder.answer(p, "magic") == null && !Elder.options(p).contains("magic"), "мода с магией нет — вопроса нет");
            });
        });
        h.succeed();
    }

    /** Магия: без знания нельзя; староста учит со стадии 2 и после N заказов; страницы и кристаллы это знание не несут. */
    @GameTest(template = "empty")
    public static void elderTeachesMagic(GameTestHelper h) {
        ServerPlayer p = TestPlayers.player(h, new BlockPos(1, 2, 1));
        p.setGameMode(GameType.SURVIVAL);
        int need = VivaConfig.villageMagicOrders();
        Knowledge magic = TestKnowledge.elder(Magic.KNOWLEDGE, 2, "minecraft:book");
        TestKnowledge.with(p.server, 1, List.of(magic), () -> {
            h.assertFalse(Magic.allowed(p), "без знания колдовать нельзя");
            orders(p, need);
            h.assertTrue(Magic.answer(p) == Magic.Answer.EARLY, "стадия 1 — рано");
            h.assertTrue(TestKnowledge.page(p.server, p.getUUID()) == null, "на страницу не попадает");
        });
        TestKnowledge.with(p.server, 2, List.of(magic), () -> {
            orders(p, need - 1);
            h.assertTrue(Magic.answer(p) == Magic.Answer.ORDERS && Magic.left(p) == 1, "не хватает одного заказа");
            h.assertTrue(key(Elder.answer(p, "magic")).equals("vivacore.elder.magic.orders") && !Magic.allowed(p), "пока нет");
            h.assertTrue(TestKnowledge.page(p.server, p.getUUID()) == null, "на страницу не попадает и на своей стадии");
            orders(p, need);
            h.assertTrue(Elder.options(p).contains("magic"), "вопрос о знаках есть");
            h.assertTrue(key(Elder.answer(p, "magic")).equals("vivacore.elder.magic.given"), "научил");
            h.assertTrue(Magic.allowed(p) && KnowledgeManager.knows(p.getUUID(), magic), "теперь можно");
            h.assertTrue(Magic.answer(p) == Magic.Answer.KNOWN, "второй раз не учит");
            ItemStack crystal = new ItemStack(VivaRegistries.MEMORY_CRYSTAL.get());
            h.assertTrue(MemoryCrystalItem.write(p, crystal, magic) == MemoryCrystalItem.Write.ELDER_ONLY && !crystal.has(VivaRegistries.MEMORY),
                    "в кристалл не записать");
        });
        h.succeed();
    }

    private static void orders(ServerPlayer p, int total) {
        p.setData(OrdersRegistry.PROGRESS, p.getData(OrdersRegistry.PROGRESS).withTotal(total));
    }

    /** Полная сборка: в Drawn Magic есть всё, во что вмешиваются миксины; книга закрыта знанием старосты. */
    @GameTest(template = "empty")
    public static void drawnMagicIsLocked(GameTestHelper h) {
        if (!net.neoforged.fml.ModList.get().isLoaded("glyphcast")) {
            h.succeed();
            return;
        }
        ServerPlayer p = TestPlayers.player(h, new BlockPos(1, 2, 1));
        p.setGameMode(GameType.SURVIVAL);
        Knowledge k = KnowledgeManager.index(p.server).get(Magic.KNOWLEDGE);
        h.assertTrue(k != null && k.elderOnly() && k.items().contains(BuiltInRegistries.ITEM.get(Magic.TOME)), "знание закрывает книгу: " + k);
        try {
            var cast = Class.forName("com.glyphcast.spell.SpellCaster").getMethod("handleCast", ServerPlayer.class, int.class, Vec3.class, Vec3.class);
            float hurt = 4;
            p.setHealth(hurt);
            int heal = ((Enum<?>) Class.forName("com.glyphcast.spell.Spell").getField("HEAL").get(null)).ordinal();
            cast.invoke(null, p, heal, p.getLookAngle(), Vec3.ZERO);
            h.assertTrue(p.getHealth() == hurt && !Magic.active(), "без знания исцеление не сработало: " + p.getHealth());
            TestKnowledge.with(p.server, 2, List.of(), () -> { // знания нет в списке — закрывать нечего
                try {
                    cast.invoke(null, p, heal, p.getLookAngle(), Vec3.ZERO);
                } catch (ReflectiveOperationException e) {
                    throw new IllegalStateException(e);
                }
            });
            h.assertTrue(p.getHealth() > hurt && !Magic.active(), "без замка — сработало: " + p.getHealth());
            p.getInventory().clearContent();
            Class.forName("com.glyphcast.item.TomeGift").getMethod("onLogin", ServerPlayer.class).invoke(null, p);
            h.assertTrue(p.getInventory().isEmpty(), "книгу при входе мод больше не дарит");
        } catch (ReflectiveOperationException e) {
            h.fail("Drawn Magic изменился: " + e);
        }
        h.succeed();
    }

    /** Староста уже сказал, что бояться нечего, а машины пришли снова: признаёт раз, в настоящем конце — другими словами. */
    @GameTest(template = "empty", batch = "elder_early_peace")
    public static void elderTakesPeaceBack(GameTestHelper h) {
        var server = h.getLevel().getServer();
        ServerPlayer told = TestPlayers.player(h), calm = TestPlayers.player(h);
        for (ServerPlayer p : List.of(told, calm)) h.assertTrue(key(Elder.hello(p)).equals("vivacore.elder.first"), "знакомство");
        try {
            dev.rezus.vivacore.orion.Orion.cancel(server, "test");
            dev.rezus.vivacore.structures.Structures.setNexusDestroyed(server, true);
            for (String k : List.of("elder.orion", "elder.nexus", "elder.finale")) dev.rezus.vivacore.zhiva.ZhivaStory.first(told, k);
            dev.rezus.vivacore.zhiva.ZhivaStory.recheck(told);
            for (String k : List.of("elder.orion", "elder.nexus")) dev.rezus.vivacore.zhiva.ZhivaStory.first(calm, k);
            dev.rezus.vivacore.zhiva.ZhivaStory.recheck(calm);
            dev.rezus.vivacore.events.Defence.setOver(server, false);
            h.assertTrue(!key(Elder.hello(told)).equals("vivacore.elder.hello.defence"), "машин ещё нет");
            dev.rezus.vivacore.events.Defence.setUnderway(server);
            h.assertTrue(!key(Elder.hello(calm)).equals("vivacore.elder.hello.defence"), "кому о мире не говорил — обычное");
            h.assertTrue(key(Elder.hello(told)).equals("vivacore.elder.hello.defence"), "поторопился — признаёт");
            h.assertTrue(!key(Elder.hello(told)).equals("vivacore.elder.hello.defence"), "один раз");
            dev.rezus.vivacore.events.Defence.setBeforeGunship(server);
            for (ServerPlayer p : List.of(told, calm)) {
                h.assertTrue(key(Elder.hello(p)).equals("vivacore.elder.hello.defence.away"), "между титаном и вертолётом — просит увести бой");
                h.assertTrue(!key(Elder.hello(p)).startsWith("vivacore.elder.hello.defence"), "и это один раз");
            }
            dev.rezus.vivacore.events.Defence.setOver(server, true);
            h.assertTrue(key(Elder.hello(told)).equals("vivacore.elder.hello.finale.again") && key(Elder.hello(calm)).equals("vivacore.elder.hello.finale"), "конец: каждому свои слова");
        } finally {
            dev.rezus.vivacore.events.Defence.setOver(server, false);
            dev.rezus.vivacore.orion.Orion.reset(server);
            dev.rezus.vivacore.structures.Structures.setNexusDestroyed(server, false);
        }
        h.succeed();
    }
}
