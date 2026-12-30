package dev.rezus.vivacore.builder;

import dev.rezus.vivacore.VivaConfig;
import dev.rezus.vivacore.VivaCore;
import dev.rezus.vivacore.home.HomeData;
import dev.rezus.vivacore.knowledge.TestKnowledge;
import dev.rezus.vivacore.stage.ServerStage;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Бумаги строителя, заявки и переход 2 → 3 (заметка 29, Р2). Номеров в «09 Тесты» нет. */
@GameTestHolder(VivaCore.MOD_ID)
@PrefixGameTestTemplate(false)
public final class PapersGameTests {
    private static final String EMPTY = "empty", BATCH = "design_migration";

    private PapersGameTests() {}

    /** Строитель с бланком и печатью и двое игроков, которых сервер знает; записи мира после теста — прежние. */
    private interface Body {
        void run(MinecraftServer server, ServerPlayer cat, ServerPlayer a, ServerPlayer b, PapersData d);
    }

    private static void with(GameTestHelper h, Body body) {
        MinecraftServer server = h.getLevel().getServer();
        PapersData d = PapersData.get(server);
        var papers = new ArrayList<>(d.papers);
        var requests = new ArrayList<>(d.requests);
        var seen = new HashMap<>(d.seen);
        d.papers.clear();
        d.requests.clear();
        d.seen.clear();
        ServerPlayer cat = BuilderGameTests.player(h), a = BuilderGameTests.player(h), b = BuilderGameTests.player(h);
        HomeData homes = HomeData.get(server);
        for (ServerPlayer p : List.of(cat, a, b)) homes.rememberName(p.getUUID(), BuilderGameTests.nick(p));
        try {
            BuilderGameTests.nicks(List.of(BuilderGameTests.nick(cat)), () -> body.run(server, cat, a, b, d));
        } finally {
            homes.remove(a.getUUID());
            homes.remove(b.getUUID());
            d.papers.clear();
            d.papers.addAll(papers);
            d.requests.clear();
            d.requests.addAll(requests);
            d.seen.clear();
            d.seen.putAll(seen);
            Papers.SESSIONS.remove(cat.getUUID());
        }
    }

    private static Papers.Draft home(List<UUID> who, String title, int marks, String note, boolean stamp) {
        return new Papers.Draft(Paper.Kind.HOME, "", who, title, marks, note, stamp);
    }

    private static String key(Component c) {
        return c == null ? "" : c.getContents() instanceof TranslatableContents t ? t.getKey() : c.getString();
    }

    private static int count(ServerPlayer p) {
        return p.getInventory().countItem(BuilderItems.PAPER.get());
    }

    /** Бланк заполняет и заверяет только строитель; сервер не верит экрану; печать записывает дом каждому жильцу. */
    @GameTest(template = EMPTY, batch = BATCH)
    public static void builderStampsHome(GameTestHelper h) {
        with(h, (server, cat, a, b, d) -> {
            HomeData homes = HomeData.get(server);
            List<UUID> both = List.of(a.getUUID(), b.getUUID());
            Papers.openBlank(a);
            h.assertTrue(key(Papers.issue(a, home(both, "", 0, "", true))).endsWith("not_builder") && !Papers.SESSIONS.containsKey(a.getUUID()), "игроку нельзя");
            h.assertTrue(key(Papers.issue(cat, home(both, "", 0, "", true))).endsWith("no_blank"), "без открытого бланка нельзя");
            cat.getInventory().add(new ItemStack(BuilderItems.BLANK.get()));
            Papers.openBlank(cat);
            h.assertTrue(key(Papers.issue(cat, home(both, "", 0, "", true))).endsWith("no_stamp"), "без печати нельзя");
            cat.getInventory().add(new ItemStack(BuilderItems.STAMP.get()));
            h.assertTrue(key(Papers.issue(cat, home(List.of(), "", 0, "", true))).endsWith("no_members"), "без жильцов нельзя");
            h.assertTrue(key(Papers.issue(cat, home(List.of(UUID.randomUUID()), "", 0, "", true))).endsWith("unknown_player"), "чужой UUID");
            h.assertTrue(key(Papers.issue(cat, home(List.of(cat.getUUID()), "", 0, "", true))).endsWith("unknown_player"), "сам строитель — не жилец");
            h.assertTrue(key(Papers.issue(cat, new Papers.Draft(Paper.Kind.BUILDING, "tavern", both, "", 0, "", true))).endsWith("no_work"), "стройки нет");
            h.assertTrue(key(Papers.issue(cat, new Papers.Draft(Paper.Kind.MOVE_IN, "", List.of(), "", 0, "", true))).startsWith("vivacore."), "без пробной прогулки ордер не заверить");
            h.assertTrue(d.papers.isEmpty() && count(cat) == 0, "после отказов бумаг нет");

            // «почти»: дом не записан
            h.assertTrue(Papers.issue(cat, home(both, "Нора", 1, "#fix.1", false)) == null, "вернул");
            h.assertTrue(homes.homeOf(a.getUUID()).isEmpty() && d.papers.size() == 1 && count(cat) == 2, "по бумаге на жильца, дома нет");
            h.assertTrue(key(Papers.issue(cat, home(both, "", 0, "", true))).endsWith("no_blank"), "бланк закрыт — второй раз нельзя");

            Papers.openBlank(cat);
            String note = "§cкрасный\n" + "ы".repeat(400);
            h.assertTrue(Papers.issue(cat, home(both, "  Нора\n§lпод холмом " + "а".repeat(80), -1, note, true)) == null, "печать");
            Paper p = d.papers.get(0).paper();
            h.assertTrue(d.papers.size() == 1 && p.stamped() && p.names().equals(List.of(BuilderGameTests.nick(a), BuilderGameTests.nick(b))), "печать вместо «почти»: " + p);
            h.assertTrue(p.note().length() == VivaConfig.builderNoteLength() && !p.note().contains("§") && !p.note().contains("\n"), "записка: " + p.note());
            h.assertTrue(p.title().getString().length() <= Papers.TITLE_MAX && p.title().getString().startsWith("Нора"), "название: " + p.title().getString());
            h.assertTrue(p.marks() == 63 && p.quality() == 4, "галочки только свои: " + p.marks());
            var home = homes.homeOf(a.getUUID());
            h.assertTrue(home.isPresent() && home.equals(homes.homeOf(b.getUUID())) && home.get().pos() != null, "дом один на двоих и с местом");

            // второй переехал: первый остался при своём доме и своей бумаге
            Papers.openBlank(cat);
            h.assertTrue(Papers.issue(cat, home(List.of(b.getUUID()), "", 0, "", true)) == null, "второй дом");
            h.assertTrue(homes.homeOf(a.getUUID()).get().members().equals(List.of(a.getUUID())) && homes.homeOf(b.getUUID()).get().members().equals(List.of(b.getUUID())), "дома разные");
            h.assertTrue(d.home(a.getUUID()).paper().equals(p) && !d.home(b.getUUID()).paper().equals(p) && d.home(b.getUUID()).paper().quality() == 1, "бумаги разные");
        });
        h.succeed();
    }

    /** Потерянную бумагу староста отдаёт снова; кого не было, узнают при входе; записи и предмет переживают сохранение. */
    @GameTest(template = EMPTY, batch = BATCH)
    public static void paperIsNotLost(GameTestHelper h) {
        with(h, (server, cat, a, b, d) -> {
            cat.getInventory().add(new ItemStack(BuilderItems.BLANK.get()));
            cat.getInventory().add(new ItemStack(BuilderItems.STAMP.get()));
            h.assertTrue(!Papers.lost(a) && Papers.again(a) == null, "бумаги ещё не было");
            Papers.openBlank(cat);
            h.assertTrue(Papers.issue(cat, home(List.of(a.getUUID()), "Нора", 7, "#praise.1", true)) == null, "печать");
            h.assertTrue(d.papers.get(0).unread().equals(List.of(a.getUUID())), "его не было в игре");
            Papers.tellUnread(a);
            h.assertTrue(d.papers.get(0).unread().isEmpty(), "сказали один раз");
            h.assertTrue(Papers.lost(a) && !Papers.lost(b) && key(Papers.again(a)).equals("vivacore.builder.again") && count(a) == 1, "отдал");
            h.assertTrue(!Papers.lost(a) && Papers.again(a) == null && count(a) == 1, "бумага при себе — второй не даёт");

            var r = server.registryAccess();
            PapersData copy = PapersData.load(d.save(new net.minecraft.nbt.CompoundTag(), r), r);
            h.assertTrue(copy.papers.equals(d.papers) && copy.nextId == d.nextId, "запись мира");
            ItemStack s = Papers.stack(d.papers.get(0).paper());
            h.assertTrue(ItemStack.matches(s, ItemStack.parse(r, s.save(r)).orElseThrow()), "предмет");

            HomeData.get(server).remove(a.getUUID());
            a.getInventory().clearContent();
            h.assertTrue(!Papers.lost(a) && Requests.offered(a), "печать сняли командой — бумаги нет, строителя можно звать снова");
        });
        h.succeed();
    }

    /** Заявка: одна на игрока, место — его кровать; принял дом — заявка закрыта; строитель переносится щелчком. */
    @GameTest(template = EMPTY, batch = BATCH)
    public static void requestLeadsToHome(GameTestHelper h) {
        with(h, (server, cat, a, b, d) -> {
            h.assertTrue(Requests.offered(a) && !Requests.offered(cat), "просить может игрок");
            h.assertTrue(key(Requests.home(a)).endsWith("no_bed") && d.requests.isEmpty(), "нет кровати — нет места");
            BlockPos bed = h.absolutePos(new BlockPos(1, 2, 1));
            a.setRespawnPosition(h.getLevel().dimension(), bed, 0, true, false);
            h.assertTrue(key(Requests.home(a)).equals("vivacore.builder.called") && d.requests.size() == 1, "заявка");
            h.assertTrue(key(Requests.home(a)).endsWith("already") && d.requests.size() == 1, "вторая не нужна");
            var r = server.registryAccess();
            h.assertTrue(PapersData.load(d.save(new net.minecraft.nbt.CompoundTag(), r), r).requests.equals(d.requests), "запись мира");
            h.assertTrue(key(Requests.go(a, d.requests.get(0).id())).endsWith("not_builder") && key(Requests.go(cat, -5)).endsWith("no_request"), "только строитель");

            cat.getInventory().add(new ItemStack(BuilderItems.BLANK.get()));
            cat.getInventory().add(new ItemStack(BuilderItems.STAMP.get()));
            Papers.openBlank(cat);
            h.assertTrue(Papers.SESSIONS.get(cat.getUUID()).pos().pos().equals(bed), "место из заявки");
            h.assertTrue(Papers.issue(cat, home(List.of(a.getUUID()), "", 3, "", false)) == null && d.requests.isEmpty(), "ответил — заявка закрыта");
            h.assertTrue(key(Requests.home(a)).equals("vivacore.builder.called"), "доделал — зовёт снова");
            var form = Papers.form(cat, d, d.requests.get(0), GlobalPos.of(h.getLevel().dimension(), bed), new HouseScan.Result(0, 0, 0, 0, false));
            h.assertTrue(form.members().equals(List.of(a.getUUID())) && form.marks() == 3, "бланк помнит прошлый раз");
            Papers.openBlank(cat);
            cat.setPos(Vec3.atCenterOf(bed).add(500, 0, 0));
            h.assertTrue(key(Papers.issue(cat, home(List.of(a.getUUID()), "", 3, "", true))).endsWith("too_far"), "издалека не заверить");
        });
        h.succeed();
    }

    /** Стадия 3: дома с печатью у всех активных и доля умений; строитель и давно ушедшие не в счёт. */
    @GameTest(template = EMPTY, batch = BATCH)
    public static void homesOpenStageThree(GameTestHelper h) {
        var bread = TestKnowledge.of("a", 2, "minecraft:bread");
        TestKnowledge.with(h.getLevel().getServer(), 2, List.of(bread), () -> with(h, (server, cat, a, b, d) -> {
            long now = System.currentTimeMillis(), day = 86_400_000L;
            HomeData homes = HomeData.get(server);
            int online = (int) server.getPlayerList().getPlayers().stream().filter(p -> !Builder.is(p)).count();
            h.assertTrue(online == 0, "в сети никого: " + online);
            h.assertTrue(HomeTrial.status(server).equals(new HomeTrial.Status(0, 0)) && !HomeTrial.status(server).done(), "никого — не пройдено");
            d.seen.put(cat.getUUID(), now);
            d.seen.put(a.getUUID(), now - day);
            d.seen.put(b.getUUID(), now - (VivaConfig.builderActiveDays() - 1) * day);
            homes.approve(List.of(a.getUUID()), 4, null);
            h.assertTrue(HomeTrial.status(server).equals(new HomeTrial.Status(1, 2)), "один из двух: " + HomeTrial.status(server));
            h.assertTrue(HomeTrial.homeless(server).size() == 1, "Летопись называет, чьего дома ждут: " + HomeTrial.homeless(server));
            h.assertTrue(HomeTrial.status(server, now + 2 * day).equals(new HomeTrial.Status(1, 1)), "второй не заходил дольше срока");
            homes.approve(List.of(b.getUUID()), 4, null);
            h.assertTrue(HomeTrial.status(server).done() && !HomeTrial.advanceIfReady(server) && ServerStage.get(server) == 2, "дома есть, умений нет");
            var skill = java.util.Set.of(bread.stageKey());
            dev.rezus.vivacore.compat.AStagesBridge.addPlayerStages(a.getUUID(), skill);
            h.assertTrue(dev.rezus.vivacore.knowledge.StageTrial.isReady(server, 2), "умения набраны: " + dev.rezus.vivacore.knowledge.StageTrial.missing(server, 2));
            VivaConfig.BUILDER_HOME_TRIAL.set(false);
            h.assertTrue(!HomeTrial.advanceIfReady(server), "выключено в конфиге");
            VivaConfig.BUILDER_HOME_TRIAL.set(true);
            h.assertTrue(HomeTrial.advanceIfReady(server) && ServerStage.get(server) == 3, "стадия 3 открылась");
            h.assertTrue(!HomeTrial.advanceIfReady(server), "второй раз — нет");
            dev.rezus.vivacore.compat.AStagesBridge.removePlayerStages(a.getUUID(), skill);
        }));
        h.succeed();
    }

    /** Осмотр: две комнаты за дверью, кровать считается один раз, улица за дверью не в счёт, дыра в крыше — дом не закрыт. */
    @GameTest(template = EMPTY, batch = BATCH)
    public static void houseScanCounts(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos o = h.absolutePos(new BlockPos(0, 60, 0));
        for (BlockPos p : BlockPos.betweenClosed(o, o.offset(8, 4, 4))) {
            boolean wall = p.getX() == o.getX() || p.getX() == o.getX() + 8 || p.getX() == o.getX() + 4 || p.getZ() == o.getZ() || p.getZ() == o.getZ() + 4
                    || p.getY() == o.getY() || p.getY() == o.getY() + 4;
            level.setBlock(p, wall ? Blocks.OAK_PLANKS.defaultBlockState() : Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
        }
        door(level, o.offset(4, 1, 2));
        door(level, o.offset(8, 1, 2));
        var bed = Blocks.RED_BED.defaultBlockState().setValue(BedBlock.FACING, Direction.SOUTH);
        level.setBlock(o.offset(1, 1, 1), bed.setValue(BedBlock.PART, BedPart.FOOT), Block.UPDATE_CLIENTS);
        level.setBlock(o.offset(1, 1, 2), bed.setValue(BedBlock.PART, BedPart.HEAD), Block.UPDATE_CLIENTS);
        HouseScan.Result r = HouseScan.scan(level, o.offset(2, 1, 2)), again = HouseScan.scan(level, o.offset(6, 1, 2));
        h.assertTrue(r.closed() && r.beds() == 1 && r.rooms() == 2 && r.cells() == 52, "осмотр: " + r);
        h.assertTrue(again.equals(r), "с любой стороны одинаково: " + again);
        h.assertTrue(HouseScan.bed(level, o.offset(6, 1, 2), 16) != null, "кровать рядом");
        level.setBlock(o.offset(2, 4, 2), Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
        h.assertTrue(!HouseScan.scan(level, o.offset(2, 1, 2)).closed(), "дыра в крыше");
        for (BlockPos p : BlockPos.betweenClosed(o, o.offset(8, 4, 4))) level.setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_SUPPRESS_DROPS);
        h.succeed();
    }

    private static void door(ServerLevel level, BlockPos p) {
        var d = Blocks.OAK_DOOR.defaultBlockState().setValue(DoorBlock.FACING, Direction.EAST);
        level.setBlock(p, d.setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER), Block.UPDATE_CLIENTS);
        level.setBlock(p.above(), d.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER), Block.UPDATE_CLIENTS);
    }

    /** Пакеты и бумага доходят по сети такими же: в одиночной игре они не кодируются, ошибка всплыла бы только на сервере. */
    @GameTest(template = EMPTY, batch = BATCH)
    public static void papersCrossNetwork(GameTestHelper h) {
        UUID a = UUID.randomUUID(), b = UUID.randomUUID();
        Component title = Component.translatable("vivacore.paper.home");
        for (Paper.Kind k : Paper.Kind.values()) {
            same(h, Paper.STREAM_CODEC, new Paper(300, k, title, List.of("a", "b"), k.mask(), "ы".repeat(500), true));
            same(h, BuilderNetwork.Form.CODEC, new BuilderNetwork.Form(k, "tavern", List.of(a, b), "Нора", 5, List.of(new BuilderNetwork.Who(a, "A", true)),
                    List.of(new BuilderNetwork.Row("tavern", title)), new HouseScan.Result(2, 1, 3, 400, true), true, title, true, 7, 4, 200));
            same(h, BuilderNetwork.Submit.CODEC, new BuilderNetwork.Submit(new Papers.Draft(k, "tavern", List.of(a, b), "Нора", 63, "ы".repeat(500), true)));
        }
        same(h, BuilderNetwork.RequestList.CODEC, new BuilderNetwork.RequestList(List.of(new BuilderNetwork.RequestRow(4, Paper.Kind.HOME, "A", title,
                new BlockPos(-30000, 70, 5), net.minecraft.world.level.Level.NETHER.location(), 90)), List.of("A", "B")));
        same(h, BuilderNetwork.Go.CODEC, new BuilderNetwork.Go(12));
        same(h, dev.rezus.vivacore.knowledge.net.TabletNetwork.State.CODEC, new dev.rezus.vivacore.knowledge.net.TabletNetwork.State("main", false, false, 2, java.util.Map.of(),
                List.of(), List.of("x"), 3, List.of(), java.util.Optional.empty(), -1, 0, List.of("y"), 1, 2, List.of("A", "Б"),
                java.util.Optional.of(new BlockPos(-17731, 0, 24160)), java.util.Optional.empty(), new dev.rezus.vivacore.project.ProjectNetwork.Phase("fuel", List.of(new dev.rezus.vivacore.project.ProjectNetwork.Row("minecraft:coal", 1, 64, 5)))));
        h.succeed();
    }

    private static <T> void same(GameTestHelper h, net.minecraft.network.codec.StreamCodec<? super net.minecraft.network.RegistryFriendlyByteBuf, T> codec, T value) {
        var buf = new net.minecraft.network.RegistryFriendlyByteBuf(io.netty.buffer.Unpooled.buffer(), h.getLevel().registryAccess(),
                net.neoforged.neoforge.network.connection.ConnectionType.NEOFORGE);
        codec.encode(buf, value);
        T back = codec.decode(buf);
        h.assertTrue(value.equals(back) && buf.readableBytes() == 0, "по сети дошло другое: " + value + " → " + back);
        buf.release();
    }

    /** На стене бумага та же: повесил, сохранил, снял. */
    @GameTest(template = EMPTY, batch = BATCH)
    public static void paperHangsOnWall(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos wall = h.absolutePos(new BlockPos(0, 70, 0)), at = wall.north();
        Paper paper = new Paper(5, Paper.Kind.HOME, Component.literal("Нора"), List.of("a"), 5, "#tip.1", true);
        level.setBlock(wall, Blocks.OAK_PLANKS.defaultBlockState(), Block.UPDATE_CLIENTS);
        ServerPlayer p = BuilderGameTests.player(h);
        p.setPos(Vec3.atCenterOf(at.north(2)));
        ItemStack stack = Papers.stack(paper);
        p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, stack);
        stack.useOn(new net.minecraft.world.item.context.UseOnContext(p, net.minecraft.world.InteractionHand.MAIN_HAND,
                new net.minecraft.world.phys.BlockHitResult(Vec3.atCenterOf(wall), Direction.NORTH, wall, false)));
        h.assertTrue(level.getBlockState(at).is(BuilderItems.PAPER_BLOCK.get()) && level.getBlockState(at).getValue(PaperBlock.STAMPED), "висит: " + level.getBlockState(at));
        h.assertTrue(stack.isEmpty() && level.getBlockEntity(at) instanceof PaperBlock.Entity e && paper.equals(e.paper()), "и помнит текст");
        var r = level.registryAccess();
        var be = level.getBlockEntity(at);
        var copy = new PaperBlock.Entity(at, level.getBlockState(at));
        copy.loadWithComponents(be.saveWithoutMetadata(r), r);
        h.assertTrue(paper.equals(copy.paper()), "запись блока");
        List<ItemStack> drops = Block.getDrops(level.getBlockState(at), level, at, be);
        h.assertTrue(drops.size() == 1 && ItemStack.matches(drops.get(0), Papers.stack(paper)), "сняли — та же бумага: " + drops);
        level.setBlock(at, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
        level.setBlock(wall, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
        h.succeed();
    }
}
