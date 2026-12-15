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
