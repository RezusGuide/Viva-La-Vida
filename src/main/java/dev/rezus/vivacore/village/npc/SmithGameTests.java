package dev.rezus.vivacore.village.npc;

import dev.rezus.vivacore.VivaCore;
import dev.rezus.vivacore.gametest.TestPlayers;
import dev.rezus.vivacore.home.HomeData;
import dev.rezus.vivacore.journal.Journal;
import dev.rezus.vivacore.village.Builds;
import dev.rezus.vivacore.village.Plot;
import dev.rezus.vivacore.village.Village;
import dev.rezus.vivacore.village.VillageCats;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.gametest.framework.AfterBatch;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Кузнец (заметка 37): место за деревней, он один и бессмертный, переезд после разговора, листы игроков. Приёмка кузни — в BuildGameTests. */
@GameTestHolder(VivaCore.MOD_ID)
@PrefixGameTestTemplate(false)
public final class SmithGameTests {
    private SmithGameTests() {}

    private static final String LAND = "smith_land", LIFE = "smith_life", SHEETS = "smith_sheets";

    @AfterBatch(batch = LAND)
    public static void afterLand(ServerLevel level) {
        VillageLifeGameTests.after();
    }

    @AfterBatch(batch = LIFE)
    public static void afterLife(ServerLevel level) {
        VillageLifeGameTests.after();
    }

    @AfterBatch(batch = SHEETS)
    public static void afterSheets(ServerLevel level) {
        VillageLifeGameTests.after();
    }

    private static String key(Component c) {
        return c != null && c.getContents() instanceof TranslatableContents t ? t.getKey() : "?";
    }

    private static SmithData data(GameTestHelper h) {
        return SmithData.get(h.getLevel().getServer());
    }

    private static List<Resident> smiths(GameTestHelper h) {
        return h.getLevel().getEntitiesOfClass(Resident.class, new AABB(h.absolutePos(BlockPos.ZERO)).inflate(60), r -> r.who().equals(Smith.ID) && !r.isRemoved());
    }

    // ---------------------------------------------------------------- место

    /** Луг 3×3 чанка — годится; доска, забор или сундук хоть у края — уже чьё-то; вода и лес — негде сесть. Осмотр ничего в мире не меняет. */
    @GameTest(template = "empty", batch = LAND)
    public static void campKeepsAwayFromBuildings(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        ChunkPos c = new ChunkPos(new ChunkPos(h.absolutePos(BlockPos.ZERO)).x + 40, new ChunkPos(h.absolutePos(BlockPos.ZERO)).z + 40);
        int y = 200, x0 = c.getMinBlockX() - 16, z0 = c.getMinBlockZ() - 16;
        try {
            fill(level, x0, z0, y, Blocks.GRASS_BLOCK);
            BlockPos at = SmithCamp.scan(level, c, RandomSource.create(1));
            h.assertTrue(at != null && at.getY() == y + 1 && new ChunkPos(at).equals(c), "на пустом лугу места нет: " + at);
            BlockPos edge = new BlockPos(x0 + 2, y + 1, z0 + 45);
            for (Block b : List.of(Blocks.OAK_PLANKS, Blocks.OAK_FENCE, Blocks.CHEST, Blocks.TORCH, Blocks.DIRT_PATH, Blocks.WHEAT)) {
                level.setBlock(edge, b.defaultBlockState(), 2 | 16);
                h.assertTrue(SmithCamp.scan(level, c, RandomSource.create(1)) == null, "сел рядом с чужим: " + b);
                level.setBlock(edge, Blocks.AIR.defaultBlockState(), 2 | 16);
            }
            for (Block b : List.of(Blocks.SHORT_GRASS, Blocks.MOSS_CARPET)) {
                level.setBlock(edge, b.defaultBlockState(), 2 | 16);
                h.assertTrue(SmithCamp.scan(level, c, RandomSource.create(1)) != null, "помешало: " + b);
            }
            for (String id : List.of("midgard:oak_branch", "midgard:pine_trunk", "midgard:leaf_pile", "midgard:fallen_needles", "farmersdelight:wild_onions", "rusticdelight:wild_cotton"))
                h.assertTrue(SmithCamp.grows(ResourceLocation.parse(id)), "не природа: " + id);
            for (String id : List.of("midgard:stripped_pine_trunk", "midgard:pine_planks", "midgard:white_sandstone", "farmersdelight:stove", "rusticdelight:potted_wild_cotton", "vinery:red_grape_bush"))
                h.assertFalse(SmithCamp.grows(ResourceLocation.parse(id)), "рукотворное принял за природу: " + id);
            level.setBlock(edge, Blocks.AIR.defaultBlockState(), 2 | 16);
            for (Block b : List.of(Blocks.WATER, Blocks.OAK_LEAVES)) {
                fill(level, x0, z0, y, b);
                h.assertTrue(SmithCamp.scan(level, c, RandomSource.create(1)) == null, "сел, где только " + b);
            }
        } finally {
            fill(level, x0, z0, y, Blocks.AIR);
        }
        h.succeed();
    }

    private static void fill(ServerLevel level, int x0, int z0, int y, Block b) {
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
        for (int x = 0; x < 48; x++) for (int z = 0; z < 48; z++) level.setBlock(m.set(x0 + x, y, z0 + z), b.defaultBlockState(), 2 | 16);
    }

    /** Место всегда в 100–200 блоках от границы, а рядом с домом игрока — никогда. Староста называет верную сторону. */
    @GameTest(template = "empty", batch = LAND)
    public static void campIsInTheRing(GameTestHelper h) {
        VillageLifeGameTests.Town t = new VillageLifeGameTests.Town(h, 0, 1000);
        var server = t.level.getServer();
        int near = ResidentConfig.get(ResidentConfig.SMITH_NEAR), far = ResidentConfig.get(ResidentConfig.SMITH_FAR), found = 0;
        for (int i = 0; i < 100; i++) {
            ChunkPos c = SmithCamp.candidate(t.level);
            if (c == null) continue;
            found++;
            GlobalPos mid = GlobalPos.of(t.level.dimension(), c.getMiddleBlockPosition(64));
            h.assertTrue(!Village.near(server, mid, near - 16) && Village.near(server, mid, far + 16), "место не в кольце " + near + "–" + far + ": " + c);
        }
        h.assertTrue(found > 50, "мест нашлось всего " + found + " из 100");
        BlockPos spot = null;
        for (int d = near; d < far + 200 && spot == null; d += 4) if (SmithCamp.ring(t.level, h.absolutePos(new BlockPos(8 + d, 1, 8)))) spot = h.absolutePos(new BlockPos(8 + d, 1, 8));
        h.assertTrue(spot != null, "к востоку от деревни места нет");
        HomeData.get(server).approve(List.of(java.util.UUID.randomUUID()), 4, GlobalPos.of(t.level.dimension(), spot.offset(20, 0, 20)));
        h.assertFalse(SmithCamp.ring(t.level, spot), "сел у дома игрока");
        String[] want = {"n", "ne", "e", "se", "s", "sw", "w", "nw"};
        int[][] to = {{0, -9}, {9, -9}, {9, 0}, {9, 9}, {0, 9}, {-9, 9}, {-9, 0}, {-9, -9}};
        for (int i = 0; i < 8; i++) h.assertTrue(Smith.side(to[i][0], to[i][1]).equals(want[i]), want[i] + ": " + Smith.side(to[i][0], to[i][1]));
        t.close();
        h.succeed();
    }

    // ---------------------------------------------------------------- жизнь

    /**
     * Сидит на стоянке один: сколько ни проверяй и ни подсовывай двойника из старого чанка. Ударить нельзя, кровать новичка не занимает. Первый разговор —
     * и он деревенский: уходит, когда рядом никого, и ждёт у костра без кровати. Место новичка по уровню не тратит.
     */
    @GameTest(template = "empty", batch = LIFE, timeoutTicks = 2400)
    public static void smithIsOneAndMovesIn(GameTestHelper h) {
        VillageLifeGameTests.Town t = new VillageLifeGameTests.Town(h, 2, 1000);
        SmithData d = data(h);
        ServerLevel level = t.level;
        var server = level.getServer();
        BlockPos camp = h.absolutePos(new BlockPos(13, 1, 13));
        t.start(2).thenExecute(() -> {
            h.assertTrue(!Smith.sought(server) && smiths(h).isEmpty(), "кузнец взялся без стоянки");
            SmithCamp.tries = 1_000_000; // обошли всё, места нет
            SmithCamp.search(level, d);
            h.assertTrue(d.camp == null && Smith.sought(server) && key(Smith.rumour(server)).equals("vivacore.smith.rumour.far"), "места нет, а староста молчит");
            SmithCamp.reset();
            h.assertFalse(Smith.sought(server), "ищем заново, а слух остался");
            d.camp = camp;
        }).thenWaitUntil(() -> {
            SmithCamp.stay(level, d);
            h.assertTrue(Population.find(level, Smith.ID) != null, "кузнец не сел на стоянке");
        }).thenExecute(() -> {
            for (int i = 0; i < 10; i++) SmithCamp.stay(level, d);
            Resident twin = Residents.create(level, Smith.ID, Vec3.atBottomCenterOf(camp), 0);
            VillageCats.resident(twin, camp);
            level.addFreshEntity(twin);
            t.settle();
            h.assertTrue(smiths(h).size() == 1, "кузнецов " + smiths(h).size());
            h.assertTrue(ResidentData.get(server).entry(Smith.ID).bed == null, "занял кровать, хотя кузни нет");
            h.assertTrue(dev.rezus.vivacore.village.Elder.home(server) == null || Smith.sought(server), "староста о нём не знает");
            Resident r = smiths(h).getFirst();
            r.hurt(level.damageSources().generic(), 1000);
            h.assertTrue(r.isAlive(), "кузнеца убили");
        }).thenWaitUntil(() -> h.assertTrue(smiths(h).getFirst().life().deed() == Deed.CAMP, "не сидит: " + smiths(h).getFirst().life().doing())).thenExecute(() -> {
            ServerPlayer p = TestPlayers.player(h, new BlockPos(12, 1, 12));
            int came = ResidentData.get(server).came.size();
            h.assertTrue(key(Smith.hello(p)).equals("vivacore.smith.meet"), "первая фраза");
            h.assertTrue(d.joined && d.leaving && !Smith.sought(server) && Smith.options(p).contains("smith.opt.help"), "после разговора: " + Smith.options(p));
            h.assertTrue(ResidentData.get(server).came.size() == came, "занял место новичка");
            h.assertTrue(key(Smith.hello(p)).equals("vivacore.smith.build.wait"), "вторая фраза до колышков");
        }).thenWaitUntil(() -> {
            Smith.leave(level, d);
            h.assertFalse(d.leaving, "со стоянки не ушёл");
        }).thenWaitUntil(() -> {
            t.settle();
            Resident r = Population.find(level, Smith.ID);
            h.assertTrue(r != null && r.life().deed() != Deed.CAMP, "в деревню не пришёл");
        }).thenExecute(() -> {
            h.assertTrue(smiths(h).size() == 1, "после переезда кузнецов " + smiths(h).size());
            h.assertTrue(ResidentData.get(server).entry(Smith.ID).bed == null, "гость занял кровать");
            smithy(h, TestPlayers.player(h, new BlockPos(12, 1, 12)));
            t.bed(9);
            t.settle();
            BlockPos bed = ResidentData.get(server).entry(Smith.ID).bed;
            h.assertTrue(h.absolutePos(new BlockPos(9, 1, 1)).equals(bed), "кузня открыта, а кровать у неё не его: " + bed);
            t.close();
        }).thenSucceed();
    }

    /** Открытая кузня (8…12, 0…4): колышки настоящие, саму стройку пропускаем. */
    private static void smithy(GameTestHelper h, ServerPlayer p) {
        Builds.smithyStakes(p);
        ItemStack stakes = p.getInventory().items.stream().filter(s -> s.is(Builds.STAKE.get())).findFirst().orElseThrow();
        Builds.stake(p, h.absolutePos(new BlockPos(8, 1, 0)), stakes);
        Builds.stake(p, h.absolutePos(new BlockPos(12, 1, 4)), stakes);
        Plot plot = Builds.smithy(p.server);
        h.assertTrue(plot != null, "колышки кузни не приняты");
        plot.state = Plot.State.OPEN;
    }

    // ---------------------------------------------------------------- листы

    /** Просьба по «Дальше» до листа; черновик цел без сдачи; потерянный лист вернут; сдача, правка, «ещё не готово» по дням; приём закрыт — ничего не меняется; файл. */
    @GameTest(template = "empty", batch = SHEETS)
    public static void sheetsAreKept(GameTestHelper h) throws IOException {
        VillageLifeGameTests.Town t = new VillageLifeGameTests.Town(h, 0, 1000);
        var server = t.level.getServer();
        SmithData d = data(h);
        d.joined = true;
        ServerPlayer p = TestPlayers.player(h, new BlockPos(8, 1, 8));
        smithy(h, p);
        List<String> said = new ArrayList<>(List.of(key(Smith.hello(p))));
        h.assertTrue(d.sheets.isEmpty(), "лист выдан до просьбы");
        for (int i = 0; i < 9 && Smith.options(p).equals(List.of("smith.opt.next")); i++) said.add(key(Smith.answer(p, "next")));
        h.assertTrue(said.equals(List.of("vivacore.smith.meet", "vivacore.smith.done", "vivacore.smith.idea.ask", "vivacore.smith.idea.rule", "vivacore.smith.idea.flaw")), "рассказ: " + said);
        h.assertTrue(SmithSheets.has(p) && Journal.opened(p).contains("smith_1"), "нет листа или записи в Летописи");
        SmithData.Sheet s = d.sheets.get(p.getUUID());
        String nick = p.getGameProfile().getName();
        h.assertTrue(s.answers.getFirst().equals(nick), "первая строка не заполнена ником");

        SmithSheets.receive(p, List.of(nick, "лук", "", "", "", "", ""), true);
        h.assertTrue(!s.given && s.answers.get(1).equals("лук"), "неполный лист: сдан " + s.given + ", записано " + s.answers);
        h.assertTrue(key(Smith.hello(p)).equals("vivacore.smith.remind.1"), "не напомнил");
        p.getInventory().clearContent();
        h.assertTrue(key(Smith.hello(p)).equals("vivacore.smith.sheet.lost") && SmithSheets.has(p) && s.answers.get(1).equals("лук"), "потерянный лист не вернул");
        SmithSheets.receive(p, List.of("слишком", "мало"), true);
        h.assertTrue(s.answers.get(1).equals("лук"), "принял лист не из семи строк");

        List<String> full = List.of(nick, "лук", "Тихий", "белый\nс§c синим", "светит", "боится воды", "я".repeat(900));
        SmithSheets.receive(p, full, true);
        h.assertTrue(!s.given && s.empty().isEmpty() && SmithSheets.has(p), "кузнеца рядом нет, а лист сдан");
        h.assertTrue(!s.answers.get(3).contains("\n") && !s.answers.get(3).contains("§") && s.answers.get(6).length() <= dev.rezus.vivacore.village.VillageNetwork.ANSWER, "лист не чищен");
        h.assertTrue(key(Smith.hello(p)).startsWith("vivacore.smith.idea.taken.") && s.given && !SmithSheets.has(p), "дописанный лист не взял");

        List<String> later = new ArrayList<>();
        for (int day = 0; day < 15; day++) {
            t.level.setDayTime(24000L * (day + 3) + 1000);
            later.add(key(Smith.hello(p)));
            h.assertTrue(key(Smith.hello(p)).equals(later.getLast()), "за день сказал две разные строки");
        }
        for (int i = 0; i < 15; i++) h.assertTrue(later.get(i).equals("vivacore.smith.not_yet." + (i < 12 ? i + 1 : 8 + i - 12)), "день " + (i + 1) + ": " + later.get(i));

        List<String> fixed = new ArrayList<>(s.answers);
        fixed.set(2, "Громкий");
        SmithSheets.receive(p, fixed, false);
        h.assertTrue(s.answers.get(2).equals("Тихий"), "сданный лист изменился без кнопки");
        SmithSheets.receive(p, fixed, true);
        h.assertTrue(s.answers.get(2).equals("Громкий") && s.edits == 1, "правка не принята");
        d.closed = true;
        SmithSheets.receive(p, full, true);
        h.assertTrue(s.answers.get(2).equals("Громкий") && s.edits == 1, "приём закрыт, а лист изменился");
        h.assertTrue(key(Smith.answer(p, "rewrite")).equals("vivacore.smith.idea.locked"), "закрытый лист дают править");
        ServerPlayer late = TestPlayers.player(h, new BlockPos(8, 1, 8));
        Smith.hello(late);
        while (Smith.options(late).equals(List.of("smith.opt.next"))) Smith.answer(late, "next");
        h.assertTrue(!SmithSheets.has(late) && !d.sheets.containsKey(late.getUUID()), "приём закрыт, а новый лист выдан");

        t.run("viva admin smith ready on");
        h.assertFalse(d.ready, "«оружие готово» включилось, а выдавать нечего");
        SmithData back = SmithData.load(d.save(new CompoundTag(), server.registryAccess()), server.registryAccess());
        SmithData.Sheet kept = back.sheets.get(p.getUUID());
        h.assertTrue(back.closed && back.joined && back.met.equals(d.met) && kept != null && kept.answers.equals(s.answers) && kept.given && kept.edits == 1 && kept.told == s.told, "после перезапуска не то");
        Path dir = Files.createTempDirectory("viva_smith");
        Path file = SmithSheets.save(dir, d);
        String text = Files.readString(file);
        Files.delete(file);
        Files.delete(dir);
        h.assertTrue(text.contains(nick) && text.contains("Громкий") && text.contains("боится воды") && text.contains("закрыт"), "в файле не всё: " + text);
        t.close();
        h.succeed();
    }
}
