package dev.rezus.vivacore.protection;

import dev.rezus.vivacore.VivaConfig;
import dev.rezus.vivacore.VivaCore;
import dev.rezus.vivacore.compat.RaidDeparture;
import dev.rezus.vivacore.compat.SableCompat;
import dev.rezus.vivacore.orion.block.OrionBlocks;
import dev.rezus.vivacore.structures.SiteType;
import dev.rezus.vivacore.structures.Structures;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Тест 34, задача 9 — таран кораблём Sable (необязательный, только с Sable в run/mods; итог — в лог
 * «Viva Core Sable таран: …», прогон не валит). Платформа 3×3 из досок разгоняется (~10 м/с) в стенку в коробке
 * постройки: листва (тег sable:fragile), каменный кирпич, стена ОРИОНа.
 * <p>
 * По коду Sable 2.0.6 таран ломает только блоки с свойством sable:fragile (тег #sable:fragile: листва, бамбук, арбуз,
 * тыква, кактус, лёд, лилия) — FragileBlockCallback.onHit → ServerLevel.destroyBlock, без событий; блоки-взрывчатка
 * взрываются (ExplosiveBlockCallback → взрыв проходит через ExplosionEvent.Detonate — его фильтрует защита).
 * В шаблонах построек хрупких блоков нет.
 */
@GameTestHolder(VivaCore.MOD_ID)
@PrefixGameTestTemplate(false)
public final class SableRamGameTests {
    private SableRamGameTests() {}

    @GameTest(template = "wheels", batch = "protect_sable_ram", timeoutTicks = 200, required = false)
    public static void sableRamIntoSite(GameTestHelper h) {
        if (!ModList.get().isLoaded("sable")) {
            h.succeed();
            return;
        }
        MinecraftServer server = h.getLevel().getServer();
        Structures.resetForTests(server);
        int margin = VivaConfig.protectionMargin();
        VivaConfig.PROTECTION_MARGIN.set(0);
        BoundingBox box = BoundingBox.fromCorners(h.absolutePos(new BlockPos(7, 0, 0)), h.absolutePos(new BlockPos(11, 7, 13)));
        Structures.setPlacedForTests(server, SiteType.LAB, box, box.getCenter());
        for (int x = 0; x < 12; x++) {
            for (int z = 0; z < 14; z++) h.setBlock(new BlockPos(x, 0, z), Blocks.OBSIDIAN);
        }
        Block[] wall = {Blocks.OAK_LEAVES, Blocks.STONE_BRICKS, OrionBlocks.ORION_WALL.get(), Blocks.OAK_LEAVES, Blocks.STONE_BRICKS};
        for (int i = 0; i < wall.length; i++) {
            for (int y = 1; y <= 3; y++) h.setBlock(new BlockPos(8, y, 5 + i), wall[i]);
        }
        Vec3 at = Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(3, 2, 7)));
        var src = server.createCommandSourceStack().withPosition(at).withLevel(h.getLevel()).withPermission(4);
        server.getCommands().performPrefixedCommand(src, "sable spawn platform 1 minecraft:oak_planks");
        Vec3[] speed = new Vec3[1];
        BlockPos[] plot = new BlockPos[1];
        Vec3[] shipAt = new Vec3[2];
        h.runAfterDelay(5, () -> {
            var hit = h.getLevel().clip(new net.minecraft.world.level.ClipContext(at.add(0.2, 5, 0.2), at.add(0.2, -5, 0.2),
                    net.minecraft.world.level.ClipContext.Block.COLLIDER, net.minecraft.world.level.ClipContext.Fluid.NONE,
                    net.minecraft.world.phys.shapes.CollisionContext.empty()));
            if (h.getLevel().getBlockState(hit.getBlockPos()).is(Blocks.OAK_PLANKS)) plot[0] = hit.getBlockPos().immutable();
        });
        h.runAfterDelay(25, () -> {
            if (plot[0] != null) shipAt[0] = SableCompat.toWorld(h.getLevel(), Vec3.atCenterOf(plot[0]));
            server.getCommands().performPrefixedCommand(src, "sable physics impulse @l linear 45 0 0");
        });
        h.runAfterDelay(28, () -> {
            if (plot[0] != null) speed[0] = SableCompat.velocity(h.getLevel(), Vec3.atCenterOf(plot[0]));
        });
        h.runAfterDelay(80, () -> {
            int leaves = 0;
            int bricks = 0;
            int orion = 0;
            for (int i = 0; i < wall.length; i++) {
                for (int y = 1; y <= 3; y++) {
                    var s = h.getBlockState(new BlockPos(8, y, 5 + i));
                    if (wall[i] == Blocks.OAK_LEAVES && !s.is(Blocks.OAK_LEAVES)) leaves++;
                    if (wall[i] == Blocks.STONE_BRICKS && !s.is(Blocks.STONE_BRICKS)) bricks++;
                    if (wall[i] == OrionBlocks.ORION_WALL.get() && !s.is(OrionBlocks.ORION_WALL.get())) orion++;
                }
            }
            if (plot[0] != null) shipAt[1] = SableCompat.toWorld(h.getLevel(), Vec3.atCenterOf(plot[0]));
            VivaCore.LOGGER.info("Viva Core Sable таран: корабль найден {}, скорость после толчка {} блоков/с, был {} → стал {} (стенка у x={});"
                    + " сломано в коробке: листва {} из 6, кирпич {} из 6, стена ОРИОНа {} из 3", plot[0] != null, speed[0], shipAt[0], shipAt[1],
                    h.absolutePos(new BlockPos(8, 1, 5)).getX(), leaves, bricks, orion);
            server.getCommands().performPrefixedCommand(src, "sable remove @l");
            Structures.resetForTests(server);
            VivaConfig.PROTECTION_MARGIN.set(margin);
            h.assertTrue(bricks == 0 && orion == 0, "кирпич и стена ОРИОНа в коробке целы");
            h.succeed();
        });
    }

    /** Уборка корабля набега: за край мира никого, экипаж исчезает, остальные у корабля. Иначе сервер вечно ждёт такой чанк (30.12). */
    @GameTest(template = "empty", batch = "world_edge")
    public static void raidDepartureKeepsInsideWorld(GameTestHelper h) {
        var pig = h.spawn(net.minecraft.world.entity.EntityType.PIG, new BlockPos(1, 1, 1));
        var crew = h.spawn(net.minecraft.world.entity.EntityType.PILLAGER, new BlockPos(3, 1, 3));
        crew.addTag("hostile_skies_raid_" + java.util.UUID.randomUUID());
        Vec3 at = pig.position(), ship = at.add(2, 0, 0);
        RaidDeparture.begin(ship);
        try {
            pig.teleportTo(-18_527_200, 100, 42_523_440);
            h.assertTrue(pig.position().distanceTo(ship) < 0.01 && !pig.isRemoved(), "зверь не у корабля: " + pig.position());
            pig.teleportTo(Double.NaN, 100, 0);
            h.assertTrue(pig.position().distanceTo(ship) < 0.01, "унесло в никуда: " + pig.position());
            pig.teleportTo(at.x, at.y, at.z);
            h.assertTrue(pig.position().distanceTo(at) < 0.01, "обычный перенос сломан: " + pig.position());
            crew.teleportTo(-18_527_200, 100, 42_523_440);
            h.assertTrue(crew.isRemoved(), "экипаж остался");
        } finally {
            RaidDeparture.end();
        }
        h.assertTrue(!RaidDeparture.running(), "уборка не закончилась");
        pig.discard();
        h.succeed();
    }

    /** Корабль набега убирают вместе с сиденьями: экипаж исчезает, зверь остаётся у места корабля. Нужен Sable. */
    @GameTest(template = "wheels", batch = "sable_seat_removed", timeoutTicks = 200)
    public static void raidShipRemovedWithRiders(GameTestHelper h) {
        if (!ModList.get().isLoaded("sable")) {
            h.succeed();
            return;
        }
        for (int x = 0; x < 12; x++) for (int z = 0; z < 14; z++) h.setBlock(new BlockPos(x, 0, z), Blocks.OBSIDIAN);
        var level = h.getLevel();
        Vec3 at = Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(5, 2, 7)));
        var src = level.getServer().createCommandSourceStack().withPosition(at).withLevel(level).withPermission(4);
        level.getServer().getCommands().performPrefixedCommand(src, "sable spawn platform 1 minecraft:oak_planks");
        var pig = net.minecraft.world.entity.EntityType.PIG.create(level);
        var crew = net.minecraft.world.entity.EntityType.PILLAGER.create(level);
        crew.addTag("hostile_skies_raid_" + java.util.UUID.randomUUID());
        h.runAfterDelay(20, () -> {
            var hit = level.clip(new net.minecraft.world.level.ClipContext(at.add(0.2, 5, 0.2), at.add(0.2, -5, 0.2),
                    net.minecraft.world.level.ClipContext.Block.COLLIDER, net.minecraft.world.level.ClipContext.Fluid.NONE,
                    net.minecraft.world.phys.shapes.CollisionContext.empty()));
            h.assertTrue(level.getBlockState(hit.getBlockPos()).is(Blocks.OAK_PLANKS), "корабль не найден");
            BlockPos seat = hit.getBlockPos().above();
            int i = 0;
            for (var mob : new net.minecraft.world.entity.Mob[]{pig, crew}) {
                BlockPos p = seat.east(i++);
                level.setBlockAndUpdate(p, com.simibubi.create.AllBlocks.SEATS.get(net.minecraft.world.item.DyeColor.WHITE).getDefaultState());
                mob.moveTo(at.x, at.y + 1, at.z);
                level.addFreshEntity(mob);
                com.simibubi.create.content.contraptions.actors.seat.SeatBlock.sitDown(level, p, mob);
            }
        });
        h.runAfterDelay(40, () -> {
            h.assertTrue(pig.isPassenger() && crew.isPassenger(), "не сели");
            RaidDeparture.begin(at);
            try {
                level.getServer().getCommands().performPrefixedCommand(src, "sable remove @l");
            } finally {
                RaidDeparture.end();
            }
        });
        h.runAfterDelay(50, () -> {
            VivaCore.LOGGER.info("Viva Core Sable: корабль убран, зверь у {} (корабль был у {}), экипаж убран {}", pig.position(), at, crew.isRemoved());
            h.assertTrue(!pig.isPassenger() && !pig.isRemoved() && pig.position().distanceTo(at) < 24, "зверя унесло: " + pig.position());
            h.assertTrue(crew.isRemoved(), "экипаж остался: " + crew.position());
            pig.discard();
            h.succeed();
        });
    }

    /** Сохранить и загрузить сиденье корабля с сидящим, дважды, и ещё раз с уже испорченным местом: сидящий у корабля. */
    @GameTest(template = "wheels", batch = "sable_seat_loaded", timeoutTicks = 200)
    public static void shipRiderStaysAfterLoad(GameTestHelper h) {
        if (!ModList.get().isLoaded("sable")) {
            h.succeed();
            return;
        }
        for (int x = 0; x < 12; x++) for (int z = 0; z < 14; z++) h.setBlock(new BlockPos(x, 0, z), Blocks.OBSIDIAN);
        var level = h.getLevel();
        Vec3 at = Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(5, 2, 7)));
        var src = level.getServer().createCommandSourceStack().withPosition(at).withLevel(level).withPermission(4);
        level.getServer().getCommands().performPrefixedCommand(src, "sable spawn platform 1 minecraft:oak_planks");
        var pig = net.minecraft.world.entity.EntityType.PIG.create(level);
        h.runAfterDelay(20, () -> {
            var hit = level.clip(new net.minecraft.world.level.ClipContext(at.add(0.2, 5, 0.2), at.add(0.2, -5, 0.2),
                    net.minecraft.world.level.ClipContext.Block.COLLIDER, net.minecraft.world.level.ClipContext.Fluid.NONE,
                    net.minecraft.world.phys.shapes.CollisionContext.empty()));
            h.assertTrue(level.getBlockState(hit.getBlockPos()).is(Blocks.OAK_PLANKS), "корабль не найден");
            BlockPos seat = hit.getBlockPos().above();
            level.setBlockAndUpdate(seat, com.simibubi.create.AllBlocks.SEATS.get(net.minecraft.world.item.DyeColor.WHITE).getDefaultState());
            pig.moveTo(at.x, at.y + 1, at.z);
            level.addFreshEntity(pig);
            com.simibubi.create.content.contraptions.actors.seat.SeatBlock.sitDown(level, seat, pig);
        });
        h.runAfterDelay(40, () -> {
            h.assertTrue(pig.isPassenger(), "не сел");
            var saved = new net.minecraft.nbt.CompoundTag();
            pig.getVehicle().save(saved);
            for (int i = 0; i < 3; i++) {
                var seat = net.minecraft.world.entity.EntityType.loadEntityRecursive(saved, level, e -> e);
                Vec3 p = seat.getFirstPassenger().position();
                h.assertTrue(p.distanceTo(at) < 24, "загрузка " + i + ": место " + p + ", корабль у " + at);
                saved = new net.minecraft.nbt.CompoundTag();
                seat.save(saved);
                if (i == 1) { // место, испорченное старой версией
                    var pos = saved.getList("Passengers", 10).getCompound(0).getList("Pos", 6);
                    pos.set(0, net.minecraft.nbt.DoubleTag.valueOf(-20475063));
                    pos.set(2, net.minecraft.nbt.DoubleTag.valueOf(-20474985));
                }
            }
            pig.discard();
            level.getServer().getCommands().performPrefixedCommand(src, "sable remove @l");
            h.succeed();
        });
    }
}
