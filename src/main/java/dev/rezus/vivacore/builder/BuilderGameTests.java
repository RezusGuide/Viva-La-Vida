package dev.rezus.vivacore.builder;

import dev.rezus.vivacore.VivaConfig;
import dev.rezus.vivacore.VivaCore;
import dev.rezus.vivacore.compat.AStagesBridge;
import dev.rezus.vivacore.gametest.TestPlayers;
import dev.rezus.vivacore.home.HomeData;
import dev.rezus.vivacore.knowledge.Knowledge;
import dev.rezus.vivacore.knowledge.Learning;
import dev.rezus.vivacore.knowledge.StageTrial;
import dev.rezus.vivacore.knowledge.TestKnowledge;
import dev.rezus.vivacore.orion.Orion;
import dev.rezus.vivacore.village.Reputation;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Роль кота-строителя (заметка 29, Р2). Номеров в «09 Тесты» нет. */
@GameTestHolder(VivaCore.MOD_ID)
@PrefixGameTestTemplate(false)
public final class BuilderGameTests {
    private static final String EMPTY = "empty", BATCH = "design_migration"; // общая пачка: тесты мгновенные, а новая пачка сдвигает места остальных

    private BuilderGameTests() {}

    public static ServerPlayer player(GameTestHelper h) {
        ServerPlayer p = TestPlayers.player(h, new BlockPos(1, 1, 1));
        p.gameMode.changeGameModeForPlayer(GameType.SURVIVAL);
        return p;
    }

    /** Свои ники строителя на время теста. */
    public static void nicks(List<String> list, Runnable body) {
        var before = VivaConfig.BUILDER_NICKS.get();
        VivaConfig.BUILDER_NICKS.set(list);
        try {
            body.run();
        } finally {
            VivaConfig.BUILDER_NICKS.set(before);
        }
    }

    public static String nick(ServerPlayer p) {
        return p.getGameProfile().getName();
    }

    /** Строитель со всеми знаниями не открывает стадию и не двигает пороги событий; обычный игрок — да. */
    @GameTest(template = EMPTY, batch = BATCH)
    public static void builderOpensNoStage(GameTestHelper h) {
        List<Knowledge> list = List.of(TestKnowledge.of("a", 1, "minecraft:bread"), TestKnowledge.of("b", 1, "minecraft:bow"), TestKnowledge.of("c", 1, "minecraft:apple"));
        TestKnowledge.with(h.getLevel().getServer(), 1, list, () -> {
            MinecraftServer server = h.getLevel().getServer();
            ServerPlayer cat = player(h), man = player(h);
            HomeData.get(server).rememberName(cat.getUUID(), nick(cat)); // так он запоминается при входе; самого в сети нет
            Set<String> all = list.stream().map(Knowledge::stageKey).collect(Collectors.toSet());
            AStagesBridge.addPlayerStages(cat.getUUID(), all);
            nicks(List.of("Someone", nick(cat).toUpperCase()), () -> {
                h.assertTrue(Builder.is(cat) && Builder.is(server, cat.getUUID()) && !Builder.is(man) && !Builder.is(server, man.getUUID()), "роль по нику, регистр не важен");
                h.assertTrue(StageTrial.missing(server, 1).size() == 3 && !StageTrial.isReady(server, 1), "все знания у строителя — стадия не пройдена");
                h.assertTrue(!StageTrial.percentReached(server, 1, 1) && StageTrial.percent(server, 1) == 0, "порог событий стоит");
                AStagesBridge.addPlayerStages(man.getUUID(), all);
                h.assertTrue(StageTrial.isReady(server, 1), "у игрока те же знания — пройдена");
                AStagesBridge.removePlayerStages(man.getUUID(), all);
            });
            h.assertTrue(StageTrial.isReady(server, 1), "без роли его знания считались бы");
            AStagesBridge.removePlayerStages(cat.getUUID(), all);
        });
        h.succeed();
    }

    /** Сам он ничего не изучает; имя — из lang; офлайн-сервер узнаёт его по нику, даже если он ещё не заходил. */
    @GameTest(template = EMPTY, batch = BATCH)
    public static void builderIsNotPlayer(GameTestHelper h) {
        Knowledge bread = TestKnowledge.of("bread", 1, "minecraft:bread");
        TestKnowledge.with(h.getLevel().getServer(), 1, List.of(bread), () -> {
            ServerPlayer cat = player(h);
            nicks(List.of(nick(cat), "MasterCat"), () -> {
                cat.refreshDisplayName();
                h.assertTrue(cat.getDisplayName().getContents() instanceof TranslatableContents t && t.getKey().equals("vivacore.builder.name")
                        || cat.getDisplayName().getSiblings().stream().anyMatch(x -> x.getContents() instanceof TranslatableContents t && t.getKey().equals("vivacore.builder.name")),
                        "имя над головой: " + cat.getDisplayName());
                Learning.onItemSeen(cat, Items.BREAD);
                h.assertTrue(!AStagesBridge.hasPlayerStage(cat.getUUID(), bread.stageKey()), "взял хлеб — ничего не изучил");
                h.assertTrue(Builder.is(h.getLevel().getServer(), UUIDUtil.createOfflinePlayerUUID("MasterCat")), "офлайн-сервер: по нику");
                h.assertTrue(!Orion.giveNoteIfNeeded(cat), "записки нет");
                int was = Reputation.get(cat);
                h.assertTrue(Builder.untouchable(cat) && was == Reputation.get(cat), "неприкосновенный");
            });
            h.assertTrue(!Builder.untouchable(cat), "без роли — обычный игрок");
        });
        h.succeed();
    }

    /** Ник, утверждённый Батыром 22.12, стоит по умолчанию; с пустым списком строителя нет. */
    @GameTest(template = EMPTY, batch = BATCH)
    public static void builderNickByDefault(GameTestHelper h) {
        MinecraftServer server = h.getLevel().getServer();
        var id = UUIDUtil.createOfflinePlayerUUID("Bimbus_Senior");
        ServerPlayer man = player(h);
        nicks(List.copyOf(VivaConfig.BUILDER_NICKS.getDefault()), () -> h.assertTrue(Builder.is(server, id) && !Builder.is(man) && Requests.offered(man), "строитель назначен"));
        nicks(List.of(), () -> h.assertTrue(!Builder.is(server, id) && !Requests.offered(man), "пустой список — строителя нет"));
        h.succeed();
    }

    /** Мобы не берут его целью. */
    @GameTest(template = EMPTY, batch = BATCH)
    public static void mobsIgnoreBuilder(GameTestHelper h) {
        ServerPlayer cat = player(h), man = player(h);
        var zombie = h.spawnWithNoFreeWill(EntityType.ZOMBIE, new BlockPos(1, 1, 1));
        nicks(List.of(nick(cat)), () -> {
            zombie.setTarget(cat);
            h.assertTrue(zombie.getTarget() == null, "строитель — не цель");
            zombie.setTarget(man);
            h.assertTrue(zombie.getTarget() == man, "игрок — цель");
            zombie.setTarget(cat);
            h.assertTrue(zombie.getTarget() == man, "и на строителя не переключается");
        });
        zombie.discard();
        h.succeed();
    }
}
