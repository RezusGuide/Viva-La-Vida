package dev.rezus.vivacore.protection;

import dev.rezus.vivacore.VivaConfig;
import dev.rezus.vivacore.VivaCore;
import dev.rezus.vivacore.stage.ServerStage;
import dev.rezus.vivacore.structures.SiteType;
import dev.rezus.vivacore.structures.Structures;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Spore и постройки (задача 17). Тест 34 — сущности Spore не меняют блоки в коробке постройки; тест 4 — «Spore
 * закрыта до Понимания»: до стадии protection.sporeOpenStage сущности Spore в мир не попадают. Spore в dev нет:
 * тики и появление проверяются на ванильных сущностях — список пространств имён Spore на время теста подменяется на
 * minecraft (поэтому каждый тест — в своей пачке, в конце всё возвращается).
 */
@GameTestHolder(VivaCore.MOD_ID)
@PrefixGameTestTemplate(false)
public final class SporeGuardGameTests {
    private SporeGuardGameTests() {}

    private static void protect(GameTestHelper h) {
        MinecraftServer server = h.getLevel().getServer();
        Structures.resetForTests(server);
        BoundingBox box = BoundingBox.fromCorners(h.absolutePos(BlockPos.ZERO), h.absolutePos(new BlockPos(11, 7, 13)));
        Structures.setPlacedForTests(server, SiteType.CRASH, box, box.getCenter());
    }

    @GameTest(template = "wheels", batch = "spore_blocks")
    public static void sporeCannotChangeBlocksInSite(GameTestHelper h) {
        protect(h);
        try {
            BlockPos inside = h.absolutePos(new BlockPos(3, 1, 3));
            h.getLevel().setBlock(inside, Blocks.STONE.defaultBlockState(), 3);
            SporeGuard.runAsSpore(() -> h.getLevel().setBlock(inside, Blocks.MYCELIUM.defaultBlockState(), 3));
            h.assertTrue(h.getLevel().getBlockState(inside).is(Blocks.STONE), "Spore не ставит блок в коробке");
            SporeGuard.runAsSpore(() -> h.getLevel().destroyBlock(inside, true));
            h.assertTrue(h.getLevel().getBlockState(inside).is(Blocks.STONE), "Spore не ломает блок в коробке");
            BlockPos outside = h.absolutePos(new BlockPos(3, 1, 13 + VivaConfig.protectionMargin() + 3));
            SporeGuard.runAsSpore(() -> h.getLevel().setBlock(outside, Blocks.MYCELIUM.defaultBlockState(), 3));
            h.assertTrue(h.getLevel().getBlockState(outside).is(Blocks.MYCELIUM), "за коробкой Spore растёт как обычно");
            h.getLevel().setBlock(outside, Blocks.AIR.defaultBlockState(), 3);
            h.getLevel().setBlock(inside, Blocks.DIRT.defaultBlockState(), 3);
            h.assertTrue(h.getLevel().getBlockState(inside).is(Blocks.DIRT), "не во время тика Spore блоки в коробке меняются (как раньше)");
            h.assertTrue(!SporeGuard.active(), "счётчик тиков Spore вернулся к нулю");
        } finally {
            Structures.resetForTests(h.getLevel().getServer());
        }
        h.succeed();
    }

    /** Отказ — до выпадения: блок в постройке цел, значит и предмета нет; вне постройки ломается и роняет, как раньше. */
    @GameTest(template = "wheels", batch = "spore_drops")
    public static void sporeLeavesNoDrops(GameTestHelper h) {
        // точка снаружи бывает в соседнем чанке: пока он не загружен целиком, предмет там есть, а поиском не находится
        var far = new net.minecraft.world.level.ChunkPos(h.absolutePos(new BlockPos(3, 1, 13 + VivaConfig.protectionMargin() + 3)));
        h.getLevel().setChunkForced(far.x, far.z, true);
        h.runAfterDelay(20, () -> {
            try {
                dropsOnlyOutside(h);
            } finally {
                h.getLevel().setChunkForced(far.x, far.z, false);
            }
        });
    }

    private static void dropsOnlyOutside(GameTestHelper h) {
        protect(h);
        try {
            var level = h.getLevel();
            BlockPos inside = h.absolutePos(new BlockPos(3, 1, 3)), outside = h.absolutePos(new BlockPos(3, 1, 13 + VivaConfig.protectionMargin() + 3));
            boolean[] broke = new boolean[2];
            for (BlockPos b : List.of(inside, outside)) level.setBlock(b, Blocks.OAK_PLANKS.defaultBlockState(), 3);
            SporeGuard.runAsSpore(() -> {
                broke[0] = level.destroyBlock(inside, true);
                broke[1] = level.destroyBlock(outside, true);
            });
            h.assertTrue(!broke[0] && level.getBlockState(inside).is(Blocks.OAK_PLANKS) && planks(level, inside) == 0, "в постройке: блок цел, предмета нет");
            h.assertTrue(broke[1] && level.getBlockState(outside).isAir() && planks(level, outside) == 1, "снаружи: сломан, предмет один");
            level.setBlock(inside, Blocks.AIR.defaultBlockState(), 3);
            level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new net.minecraft.world.phys.AABB(outside).inflate(2)).forEach(net.minecraft.world.entity.Entity::discard);
        } finally {
            Structures.resetForTests(h.getLevel().getServer());
        }
        h.succeed();
    }

    private static int planks(net.minecraft.world.level.Level level, BlockPos at) {
        return level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new net.minecraft.world.phys.AABB(at).inflate(2), e -> e.getItem().is(Blocks.OAK_PLANKS.asItem()))
                .stream().mapToInt(e -> e.getItem().getCount()).sum();
    }

    @GameTest(template = "wheels", batch = "spore_tick")
    public static void sporeTickTurnsGuardOn(GameTestHelper h) {
        protect(h);
        List<? extends String> before = VivaConfig.protectionSporeNamespaces();
        try {
            ArmorStand stand = EntityType.ARMOR_STAND.create(h.getLevel());
            h.assertTrue(stand != null, "стойка создаётся");
            VivaConfig.PROTECTION_SPORE_NAMESPACES.set(List.of("spore", "inqui"));
            SporeGuard.onTickPre(new EntityTickEvent.Pre(stand));
            h.assertTrue(!SporeGuard.active(), "тик ванильной сущности — не Spore");
            SporeGuard.onTickPost(new EntityTickEvent.Post(stand));
            VivaConfig.PROTECTION_SPORE_NAMESPACES.set(List.of("minecraft"));
            SporeGuard.onTickPre(new EntityTickEvent.Pre(stand));
            BlockPos inside = h.absolutePos(new BlockPos(4, 1, 4));
            boolean changed = h.getLevel().setBlock(inside, Blocks.MYCELIUM.defaultBlockState(), 3);
            SporeGuard.onTickPost(new EntityTickEvent.Post(stand));
            h.assertTrue(!changed && !h.getLevel().getBlockState(inside).is(Blocks.MYCELIUM), "во время тика «Spore» блок в коробке не меняется");
            h.assertTrue(!SporeGuard.active(), "после тика проверка выключена");
        } finally {
            VivaConfig.PROTECTION_SPORE_NAMESPACES.set(before);
            Structures.resetForTests(h.getLevel().getServer());
        }
        h.succeed();
    }

    /**
     * Задача 22, п. 5 (номера в «09 Тесты» нет): дракон Ice and Fire не меняет блоки в зоне щита. Мода в dev нет —
     * вместо дракона стойка, чей тип на время теста вписан в protection.blockGuardTypes.
     */
    @GameTest(template = "wheels", batch = "dragon_shield")
    public static void dragonCannotBurnUnderShield(GameTestHelper h) {
        List<? extends String> before = VivaConfig.protectionGuardTypes();
        BlockPos shield = h.absolutePos(new BlockPos(3, 1, 3));
        BlockPos house = h.absolutePos(new BlockPos(5, 1, 5));
        h.assertTrue(before.contains("iceandfire:fire_dragon") && VivaConfig.shieldHostileProjectiles().contains("iceandfire:fire_dragon_charge"),
                "драконы и их шары есть в списках по умолчанию");
        try {
            VivaConfig.PROTECTION_GUARD_TYPES.set(List.of("minecraft:armor_stand"));
            ArmorStand dragon = EntityType.ARMOR_STAND.create(h.getLevel());
            h.getLevel().setBlock(house, Blocks.OAK_PLANKS.defaultBlockState(), 3);
            dev.rezus.vivacore.shield.Shields.set(h.getLevel(), shield, 1);
            SporeGuard.onTickPre(new EntityTickEvent.Pre(dragon));
            h.getLevel().destroyBlock(house, false);
            h.getLevel().setBlockAndUpdate(house.above(), Blocks.FIRE.defaultBlockState());
            SporeGuard.onTickPost(new EntityTickEvent.Post(dragon));
            h.assertTrue(h.getLevel().getBlockState(house).is(Blocks.OAK_PLANKS) && h.getLevel().getBlockState(house.above()).isAir(),
                    "под щитом дракон не ломает и не поджигает");
            dev.rezus.vivacore.shield.Shields.clear(h.getLevel(), shield);
            SporeGuard.onTickPre(new EntityTickEvent.Pre(dragon));
            h.getLevel().destroyBlock(house, false);
            SporeGuard.onTickPost(new EntityTickEvent.Post(dragon));
            h.assertTrue(h.getLevel().getBlockState(house).isAir(), "без щита дракон ломает как обычно");
            realDragon(h, shield, house);
        } finally {
            dev.rezus.vivacore.shield.Shields.clear(h.getLevel(), shield);
            VivaConfig.PROTECTION_GUARD_TYPES.set(before);
        }
        h.succeed();
    }

    /** Только в полной сборке: настоящий дракон Ice and Fire дышит (его же код разрушения) на доски под щитом и без него. */
    private static void realDragon(GameTestHelper h, BlockPos shield, BlockPos house) {
        if (!net.neoforged.fml.ModList.get().isLoaded("iceandfire")) return;
        VivaConfig.PROTECTION_GUARD_TYPES.set(List.of("iceandfire:fire_dragon"));
        var type = net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.get(
                net.minecraft.resources.ResourceLocation.parse("iceandfire:fire_dragon"));
        net.minecraft.world.entity.Entity dragon = type.create(h.getLevel());
        h.assertTrue(dragon != null, "дракон создаётся");
        dragon.setPos(Vec3.atCenterOf(house.above(3)));
        dev.rezus.vivacore.shield.Shields.set(h.getLevel(), shield, 1);
        h.getLevel().setBlock(house, Blocks.OAK_PLANKS.defaultBlockState(), 3);
        breathe(h, dragon, house);
        h.assertTrue(h.getLevel().getBlockState(house).is(Blocks.OAK_PLANKS), "Ice and Fire: под щитом доски целы");
        dev.rezus.vivacore.shield.Shields.clear(h.getLevel(), shield);
        breathe(h, dragon, house);
        h.assertTrue(!h.getLevel().getBlockState(house).is(Blocks.OAK_PLANKS), "Ice and Fire: без щита доски сгорели");
        for (BlockPos p : BlockPos.betweenClosed(house.offset(-3, 0, -3), house.offset(3, 3, 3)))
            h.getLevel().setBlock(p, Blocks.AIR.defaultBlockState(), 3);
        VivaCore.LOGGER.info("Viva Core GameTest: щит против настоящего дракона Ice and Fire — проверено");
    }

    private static void breathe(GameTestHelper h, net.minecraft.world.entity.Entity dragon, BlockPos at) {
        SporeGuard.onTickPre(new EntityTickEvent.Pre(dragon));
        try {
            Class<?> base = Class.forName("com.iafenvoy.iceandfire.entity.DragonBaseEntity");
            var m = Class.forName("com.iafenvoy.iceandfire.entity.util.dragon.IafDragonDestructionManager")
                    .getMethod("destroyAreaBreath", net.minecraft.world.level.Level.class, BlockPos.class, base);
            for (int i = 0; i < 40; i++) m.invoke(null, h.getLevel(), at, dragon);
        } catch (ReflectiveOperationException ex) {
            throw new IllegalStateException(ex);
        } finally {
            SporeGuard.onTickPost(new EntityTickEvent.Post(dragon));
        }
    }

    @GameTest(template = "empty", batch = "spore_stage")
    public static void sporeLockedBeforeUnderstanding(GameTestHelper h) {
        MinecraftServer server = h.getLevel().getServer();
        List<? extends String> before = VivaConfig.protectionSporeNamespaces();
        int stage = ServerStage.get(server);
        try {
            VivaConfig.PROTECTION_SPORE_NAMESPACES.set(List.of("minecraft"));
            Vec3 at = Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(0, 1, 0)));
            ServerStage.set(server, VivaConfig.sporeOpenStage() - 1);
            ArmorStand early = new ArmorStand(h.getLevel(), at.x, at.y, at.z);
            h.assertTrue(!h.getLevel().addFreshEntity(early) && h.getLevel().getEntity(early.getUUID()) == null,
                    "до стадии «Понимание» сущность «Spore» в мир не попадает");
            ArmorStand fromDisk = new ArmorStand(h.getLevel(), at.x, at.y, at.z);
            h.getLevel().addLegacyChunkEntities(java.util.stream.Stream.of(fromDisk));
            h.assertTrue(h.getLevel().getEntity(fromDisk.getUUID()) == null, "и из сохранённого чанка тоже");
            ServerStage.set(server, VivaConfig.sporeOpenStage());
            ArmorStand open = new ArmorStand(h.getLevel(), at.x, at.y, at.z);
            h.assertTrue(h.getLevel().addFreshEntity(open), "со стадии «Понимание» — появляется");
            open.discard();
        } finally {
            VivaConfig.PROTECTION_SPORE_NAMESPACES.set(before);
            ServerStage.set(server, stage);
        }
        h.succeed();
    }

    /** Тест 28: рейды Hostile Skies — со стадии protection.hostileSkiesRaidStage (самого мода в dev нет — проверяется замок). */
    @GameTest(template = "empty", batch = "skies_stage")
    public static void airRaidsLockedByStage(GameTestHelper h) {
        MinecraftServer server = h.getLevel().getServer();
        int stage = ServerStage.get(server);
        try {
            ServerStage.set(server, VivaConfig.hostileSkiesRaidStage() - 1);
            h.assertTrue(AirRaidGate.locked(server), "до стадии рейдов корабли не прилетают");
            ServerStage.set(server, VivaConfig.hostileSkiesRaidStage());
            h.assertTrue(!AirRaidGate.locked(server), "со стадии рейдов — прилетают");
        } finally {
            ServerStage.set(server, stage);
        }
        h.succeed();
    }
}
