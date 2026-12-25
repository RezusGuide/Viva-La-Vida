package dev.rezus.vivacore.village;

import dev.rezus.vivacore.VivaCore;
import dev.rezus.vivacore.builder.BuilderGameTests;
import dev.rezus.vivacore.builder.BuilderItems;
import dev.rezus.vivacore.builder.Paper;
import dev.rezus.vivacore.builder.Papers;
import dev.rezus.vivacore.builder.PapersData;
import dev.rezus.vivacore.home.HomeData;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Стройка и бумага строителя вместе: от «Готово! Зови строителя» до имён на бумаге (Р1 + Р2). Номера в «09 Тесты» нет. */
@GameTestHolder(VivaCore.MOD_ID)
@PrefixGameTestTemplate(false)
public final class BuildPaperGameTests {
    private BuildPaperGameTests() {}

    @GameTest(template = "empty", batch = "builds")
    public static void sealOpensBuilding(GameTestHelper h) {
        BuildGameTests.with(h, () -> {
            MinecraftServer server = h.getLevel().getServer();
            ServerPlayer cat = BuilderGameTests.player(h), a = BuilderGameTests.player(h);
            for (ServerPlayer p : List.of(cat, a)) HomeData.get(server).rememberName(p.getUUID(), BuilderGameTests.nick(p));
            BuilderGameTests.nicks(List.of(BuilderGameTests.nick(cat)), () -> {
                Plot plot = BuildGameTests.start(h);
                cat.setPos(plot.box.getCenter().getCenter());
                cat.getInventory().add(new ItemStack(BuilderItems.BLANK.get()));
                cat.getInventory().add(new ItemStack(BuilderItems.STAMP.get()));
                int was = PapersData.get(server).open();
                Papers.openBlank(cat);
                h.assertTrue(Papers.issue(cat, draft(plot, a, true)) != null, "строится — принимать нечего");

                Builds.ready(a);
                h.assertTrue(plot.state == Plot.State.BUILDING && PapersData.get(server).open() == was, "пусто — староста строителя не зовёт");
                BuildGameTests.walls(h);
                h.setBlock(6, 1, 6, net.minecraft.world.level.block.Blocks.CAMPFIRE);
                h.setBlock(5, 1, 6, net.minecraft.world.level.block.Blocks.OAK_STAIRS);
                Builds.ready(a);
                Builds.ready(a);
                h.assertTrue(plot.state == Plot.State.OPEN && PapersData.get(server).open() == was + 1, "временно открыто, заявка одна");
                Papers.openBlank(cat);
                h.assertTrue(Papers.issue(cat, draft(plot, a, false)) == null && plot.state == Plot.State.OPEN && PapersData.get(server).open() == was, "«почти» — работает дальше, заявка закрыта");
                h.setBlock(6, 1, 6, net.minecraft.world.level.block.Blocks.AIR);
                Builds.ready(a);
                h.assertTrue(PapersData.get(server).open() == was, "после «почти» разобрали очаг — строителя не зовут"); // № 15
                h.setBlock(6, 1, 6, net.minecraft.world.level.block.Blocks.CAMPFIRE);
                Builds.ready(a);
                h.assertTrue(PapersData.get(server).open() == was + 1, "доделали — позвали снова");
                Papers.openBlank(cat);
                h.assertTrue(Papers.issue(cat, draft(plot, a, true)) == null, "печать");
                h.assertTrue(plot.state == Plot.State.ACCEPTED && plot.names.equals(List.of(BuilderGameTests.nick(a))) && Builds.active(server) == null, "построили: " + plot.state + " " + plot.names);
                h.assertTrue(PapersData.get(server).open() == was && Builds.built(server, "tavern"), "заявки нет, таверна построена");
                ItemStack paper = cat.getInventory().items.stream().filter(s -> s.has(BuilderItems.CONTENT.get()) && s.get(BuilderItems.CONTENT.get()).stamped()).findFirst().orElse(ItemStack.EMPTY);
                h.assertTrue(!paper.isEmpty() && paper.get(BuilderItems.CONTENT.get()).names().equals(plot.names) && paper.get(BuilderItems.CONTENT.get()).kind() == Paper.Kind.BUILDING, "бумага у строителя");
                h.assertTrue(PapersData.get(server).paper(plot.key()) != null, "бумага записана");
            });
        });
    }

    private static Papers.Draft draft(Plot plot, ServerPlayer by, boolean stamp) {
        return new Papers.Draft(Paper.Kind.BUILDING, plot.key(), List.of(by.getUUID()), "", 7, "", stamp);
    }
}
