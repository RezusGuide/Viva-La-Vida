package dev.rezus.vivacore.compat;

import dev.rezus.vivacore.VivaConfig;
import dev.rezus.vivacore.VivaCore;
import dev.rezus.vivacore.gametest.TestPlayers;
import dev.rezus.vivacore.knowledge.KnowledgeManager;
import dev.rezus.vivacore.knowledge.StageTrial;
import dev.rezus.vivacore.knowledge.TestKnowledge;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Portal;
import net.minecraft.world.level.portal.DimensionTransition;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.CommonHooks;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Рай закрыт до космоса (25.12): войти нельзя, выйти можно, доле изученного он не мешает. */
@GameTestHolder(VivaCore.MOD_ID)
@PrefixGameTestTemplate(false)
public final class AetherGameTests {
    private AetherGameTests() {}

    private static final String BATCH = "aether";

    /** Событие переноса, мод не нужен: игрок, кот и вещь не проходят; команда проходит; открыли — проходят все. */
    @GameTest(template = "empty", batch = BATCH)
    public static void aetherIsClosed(GameTestHelper h) {
        ServerPlayer p = TestPlayers.player(h, new BlockPos(1, 2, 1));
        p.setGameMode(GameType.SURVIVAL);
        TestKnowledge.with(p.server, 5, java.util.List.of(), () -> { // последняя стадия: иначе измерения закрыты и без нас
            Entity cat = EntityType.CAT.create(h.getLevel()), item = EntityType.ITEM.create(h.getLevel());
            for (Entity e : new Entity[]{p, cat, item}) {
                h.assertFalse(CommonHooks.onTravelToDimension(e, AetherGate.AETHER), "закрыто: " + e);
                h.assertTrue(CommonHooks.onTravelToDimension(e, Level.NETHER), "в другие миры — как раньше: " + e);
            }
            EventHooks.onEntityTeleportCommand(p, 0, 100, 0);
            h.assertTrue(CommonHooks.onTravelToDimension(p, AetherGate.AETHER), "командой — можно");
            h.assertFalse(CommonHooks.onTravelToDimension(cat, AetherGate.AETHER), "команда пускает только того, кого назвали");
            VivaConfig.AETHER_OPEN.set(true);
            try {
                h.assertTrue(CommonHooks.onTravelToDimension(cat, AetherGate.AETHER), "настройка открывает");
            } finally {
                VivaConfig.AETHER_OPEN.set(false);
            }
        });
        h.succeed();
    }

    /** Умения рая не идут в долю изученного; открыли — идут. */
    @GameTest(template = "empty", batch = BATCH)
    public static void aetherIsNotCounted(GameTestHelper h) {
        var index = KnowledgeManager.index(h.getLevel().getServer());
        h.assertTrue(java.util.stream.IntStream.rangeClosed(1, 5).allMatch(s -> index.skillsOf(s).stream().noneMatch(k -> AetherGate.unreachable(k.id()))), "умений рая в доле нет");
        h.assertTrue(AetherGate.unreachable("aether_portal") && !AetherGate.unreachable("druzhba_eto_magiya"), "только рай");
        h.assertTrue(index.all().size() - index.shown().size() == index.all().stream().filter(k -> k.id().contains("aether")).count(), "в Летописи нет всех знаний рая");
        int closed = index.skillsOf(3).size();
        VivaConfig.AETHER_OPEN.set(true);
        try {
            long back = index.skillsOf(3).stream().filter(k -> k.id().startsWith("aether_")).count();
            h.assertTrue(index.skillsOf(3).size() == closed + back, "открыли — считаются снова");
        } finally {
            VivaConfig.AETHER_OPEN.set(false);
        }
        h.succeed();
    }

    /** Знание рая уже изучено: доля не растёт и не переваливает за сто, само знание остаётся. */
    @GameTest(template = "empty", batch = BATCH)
    public static void aetherKnownIsNotCounted(GameTestHelper h) {
        ServerPlayer p = TestPlayers.player(h, new BlockPos(1, 2, 1));
        var server = h.getLevel().getServer();
        var portal = TestKnowledge.elder("aether_portal", 3, "minecraft:stick");
        var zanite = TestKnowledge.elder("aether_zanite", 3, "minecraft:bone");
        var earth = TestKnowledge.of("gate_earth", 3, "minecraft:clay");
        TestKnowledge.with(server, 3, java.util.List.of(portal, zanite, earth), () -> {
            for (var k : java.util.List.of(portal, zanite)) dev.rezus.vivacore.compat.AStagesBridge.addPlayerStages(p.getUUID(), java.util.Set.of(k.stageKey()));
            h.assertTrue(StageTrial.percent(server, 3) == 0 && !StageTrial.percentReached(server, 3, 1), "изученный рай долю не поднимает: " + StageTrial.percent(server, 3));
            h.assertTrue(KnowledgeManager.knows(p.getUUID(), portal) && KnowledgeManager.knows(p.getUUID(), zanite), "изученное не отобрано");
            dev.rezus.vivacore.compat.AStagesBridge.addPlayerStages(p.getUUID(), java.util.Set.of(earth.stageKey()));
            h.assertTrue(StageTrial.percent(server, 3) == 100, "земное изучено — ровно сто: " + StageTrial.percent(server, 3));
            h.assertTrue(KnowledgeManager.index(server).shown().equals(java.util.List.of(earth)), "в Летописи только земное");
        });
        h.succeed();
    }

    /** С самим Aether: вода в рамке портала не зажигает, горящий портал не уводит; в раю — зажигает и уводит. */
    @GameTest(template = "empty", batch = BATCH)
    public static void aetherPortalStaysDark(GameTestHelper h) {
        if (!ModList.get().isLoaded("aether")) {
            h.succeed();
            return;
        }
        ServerLevel here = h.getLevel();
        Block portal = BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("aether", "aether_portal"));
        BlockPos at = h.absolutePos(new BlockPos(1, 30, 1));
        frame(here, at);
        here.setBlockAndUpdate(at, Blocks.WATER.defaultBlockState());
        h.assertFalse(here.getBlockState(at).is(portal), "вода портал не зажгла");
        VivaConfig.AETHER_OPEN.set(true);
        try {
            here.setBlockAndUpdate(at, Blocks.AIR.defaultBlockState());
            here.setBlockAndUpdate(at, Blocks.WATER.defaultBlockState());
            h.assertTrue(here.getBlockState(at).is(portal), "открыто — зажигает: проверка сама исправна");
        } finally {
            VivaConfig.AETHER_OPEN.set(false);
        }
        ServerPlayer p = TestPlayers.player(h, new BlockPos(1, 2, 1));
        Entity cat = EntityType.CAT.create(here);
        cat.moveTo(at.getCenter());
        h.assertTrue(((Portal) portal).getPortalDestination(here, p, at) == null && ((Portal) portal).getPortalDestination(here, cat, at) == null, "горящий портал не уводит");
        clear(here, at);

        ServerLevel sky = here.getServer().getLevel(AetherGate.AETHER);
        if (sky != null) {
            BlockPos there = new BlockPos(at.getX(), 200, at.getZ());
            frame(sky, there);
            sky.setBlockAndUpdate(there, Blocks.WATER.defaultBlockState());
            h.assertTrue(sky.getBlockState(there).is(portal), "в раю портал зажигается: выход есть");
            cat.moveTo(there.getCenter());
            DimensionTransition out = null;
            Entity lost = EntityType.CAT.create(sky);
            lost.moveTo(there.getCenter());
            ResourceKey<Level> to = (out = ((Portal) portal).getPortalDestination(sky, lost, there)) == null ? null : out.newLevel().dimension();
            h.assertTrue(to == Level.OVERWORLD, "из рая портал ведёт на землю: " + to);
            clear(sky, there);
        }
        h.succeed();
    }

    /** Рамка 4×5 из светокамня, внутри пусто; {@code at} — нижний угол проёма. */
    private static void frame(ServerLevel level, BlockPos at) {
        for (int x = -1; x <= 2; x++) for (int y = -1; y <= 3; y++) {
            boolean edge = x == -1 || x == 2 || y == -1 || y == 3;
            level.setBlock(at.offset(x, y, 0), (edge ? Blocks.GLOWSTONE : Blocks.AIR).defaultBlockState(), 3);
        }
    }

    private static void clear(ServerLevel level, BlockPos at) {
        for (int x = -2; x <= 3; x++) for (int y = -2; y <= 4; y++) for (int z = -1; z <= 1; z++) level.setBlock(at.offset(x, y, z), Blocks.AIR.defaultBlockState(), 18);
    }
}
