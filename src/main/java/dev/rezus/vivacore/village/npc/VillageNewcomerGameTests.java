package dev.rezus.vivacore.village.npc;

import dev.rezus.vivacore.VivaCore;
import dev.rezus.vivacore.village.Growth;
import java.util.ArrayList;
import java.util.List;
import dev.rezus.vivacore.builder.MoveIn;
import dev.rezus.vivacore.village.Reputation;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.gametest.framework.AfterBatch;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Р5: новый житель приходит сам на восходе, если есть домик и место по уровню; к игроку переезжает только по его зову (схема Батыра 23.12). */
@GameTestHolder(VivaCore.MOD_ID)
@PrefixGameTestTemplate(false)
public final class VillageNewcomerGameTests {
    private VillageNewcomerGameTests() {}

    private static final String BATCH = "village_newcomer", ROOM = "village_newcomer_room", MOVE = "village_newcomer_move", NEW = "zz_newbie", NEW2 = "zz_newbie2", DEMON = "zz_demon"; // свои имена: тесты пачки идут разом

    /** Настройки до теста: тест с ожиданием может упасть посреди пути — возвращаем их после пачки. */
    private static List<? extends String> savedLevels, savedOff;

    @AfterBatch(batch = BATCH)
    public static void after(ServerLevel level) {
        Residents.test(NEW, null);
        Residents.test(DEMON, null);
        VillageLifeGameTests.after();
    }

    /** Свою пачку: тесты одной пачки идут разом, а этот меняет общие настройки на сотни тиков. */
    @AfterBatch(batch = ROOM)
    public static void afterRoom(ServerLevel level) {
        if (savedLevels != null) ResidentConfig.LEVELS.set(savedLevels);
        if (savedOff != null) ResidentConfig.DISABLED.set(savedOff);
        savedLevels = savedOff = null;
        Residents.test(NEW, null);
        Residents.test(NEW2, null);
        VillageLifeGameTests.after();
    }

    @AfterBatch(batch = MOVE)
    public static void afterMove(ServerLevel level) {
        afterRoom(level);
    }

    private static String key(Component c) {
        return c.getContents() instanceof TranslatableContents t ? t.getKey() : "?";
    }

    /** Условия из файла: демон — только после Незера; чужая сущность без мода — файла нет; редкий реже обычного. */
    @GameTest(template = "empty", batch = BATCH)
    public static void conditionsAndRaces(GameTestHelper h) {
        var server = h.getLevel().getServer();
        ResidentData d = ResidentData.get(server);
        boolean was = d.nether;
        try {
            ResidentFile demon = new ResidentFile(ResidentLook.DEFAULT, 0, List.of(), List.of(), List.of(), true, "demon", "", "nether", false);
            Residents.test(DEMON, demon);
            d.nether = false;
            h.assertFalse(Newcomers.candidates(server).contains(DEMON), "демон пришёл до Незера");
            d.nether = true;
            h.assertTrue(Newcomers.candidates(server).contains(DEMON), "после Незера демона не зовут: пришёл " + d.came.contains(DEMON) + ", выключен "
                    + ResidentConfig.get(ResidentConfig.DISABLED).contains(DEMON) + ", зван " + Residents.file(DEMON).invited() + ", готов " + Newcomers.ready(server, DEMON));
            h.assertTrue(new ResidentFile(ResidentLook.DEFAULT, 0, List.of(), List.of(), List.of(), true, "x", "nosuchmod:thing", "", false).missing(), "чужая сущность без мода — не пропущена");
            h.assertFalse(new ResidentFile(ResidentLook.DEFAULT, 0, List.of(), List.of(), List.of(), true, "x", "minecraft:villager", "", false).missing(), "сущность есть, а файл пропущен");
            Residents.test("zz_rare", new ResidentFile(ResidentLook.DEFAULT, 0, List.of(), List.of(), List.of(), true, "x", "", "", true));
            int rare = 0;
            var rnd = net.minecraft.util.RandomSource.create(7);
            for (int i = 0; i < 1000; i++) if (Newcomers.pick(List.of(DEMON, "zz_rare"), rnd).equals("zz_rare")) rare++;
            h.assertTrue(rare > 120 && rare < 290, "редкий выпал " + rare + " из 1000, ждали около 200");
            h.assertTrue(Newcomers.voice(DEMON, "arrive").equals("vivacore.race.demon.arrive"), "слова народа: " + Newcomers.voice(DEMON, "arrive"));
        } finally {
            d.nether = was;
            Residents.test(DEMON, null);
            Residents.test("zz_rare", null);
        }
        h.succeed();
    }

    /**
     * Схема Батыра 23.12: новичок приходит сам, на восходе, в свободный домик деревни. Мало уровня или нет домика — никто не приходит, староста
     * говорит, чего ждёт. Домик не загружен — утро не тратится. Два свободных домика — всё равно один за утро. На рассвете у деревни никого —
     * первый, кто подойдёт днём, застанет новичка дома (одного). Никто не приходит дважды.
     */
    @GameTest(template = "empty", batch = ROOM, timeoutTicks = 1600)
    public static void newcomerComesAtSunrise(GameTestHelper h) {
        savedLevels = ResidentConfig.LEVELS.get();
        savedOff = ResidentConfig.DISABLED.get();
        ResidentConfig.DISABLED.set(new ArrayList<>(Residents.ids().stream().filter(w -> !w.equals("fisher") && !w.equals("elder")).toList()));
        Residents.test(NEW, new ResidentFile(ResidentLook.DEFAULT, 0, List.of(), List.of(), List.of(), true, "fox", "", "", false));
        Residents.test(NEW2, new ResidentFile(ResidentLook.DEFAULT, 0, List.of(), List.of(), List.of(), true, "rabbit", "", "", false));
        VillageLifeGameTests.Town t = new VillageLifeGameTests.Town(h, 1, 1000);
        // чанк с краю тестовой земли просыпается не сразу: новичка до этого не ставят, в игре он появится через секунду
        t.start(1).thenWaitUntil(() -> {
            for (int x = -1; x <= 13; x += 7) for (int z = -1; z <= 13; z += 7) h.assertTrue(t.level.isPositionEntityTicking(h.absolutePos(new BlockPos(x, 1, z))), "земля ещё не проснулась");
        }).thenExecute(() -> {
            var server = t.level.getServer();
            ServerPlayer p = t.guest(new BlockPos(4, 1, 8));
            List<String> opts = new ArrayList<>();
            Newcomers.options(p, opts);
            h.assertTrue(opts.contains("newcomers") && !opts.contains("invite"), "у старосты: " + opts);
            ResidentConfig.LEVELS.set(List.of("0|24|8|0")); // мест ровно на местных
            h.assertTrue(key(Newcomers.news(p)).equals("vivacore.resident.invite.level"), "мест нет: " + key(Newcomers.news(p)));
            ResidentConfig.LEVELS.set(List.of("0|24|12|0"));
            h.assertTrue(key(Newcomers.news(p)).equals("vivacore.resident.invite.house"), "домика нет: " + key(Newcomers.news(p)));
            sunrise(t);
            h.assertTrue(Population.find(t.level, NEW) == null && Population.find(t.level, NEW2) == null && ResidentData.get(server).came.isEmpty(), "пришёл, когда жить негде");
            t.level.setDayTime(t.level.getDayTime() + 6000);
            Newcomers.tick(t.level);
            h.assertTrue(ResidentData.get(server).came.isEmpty(), "пришёл посреди дня после пустого утра");
            // домик принят, но его участок не загружен: свободна ли кровать — не видно; утро не тратим
            BlockPos far = h.absolutePos(new BlockPos(300000, 1, 300000));
            dev.rezus.vivacore.village.Builds.testCottage(server, net.minecraft.world.level.levelgen.structure.BoundingBox.fromCorners(far, far.offset(4, 4, 4)));
            sunrise(t);
            long day = t.level.getDayTime() / 24000;
            h.assertTrue(ResidentData.get(server).came.isEmpty() && ResidentData.get(server).morning != day, "утро потрачено, хотя домик не загружен");
            t.bed(5); // домик загрузился: кровать видна
            t.bed(9);
            h.assertTrue(key(Newcomers.news(p)).equals("vivacore.resident.invite.soon"), "домики есть: " + key(Newcomers.news(p)));
            Newcomers.tick(t.level);
            Newcomers.tick(t.level); // то же утро — второй не приходит
            h.assertTrue(ResidentData.get(server).came.size() == 1, "за утро пришли: " + ResidentData.get(server).came);
            String first = ResidentData.get(server).came.iterator().next();
            Resident r = Population.find(t.level, first);
            ResidentData.Entry e = ResidentData.get(server).entry(first);
            h.assertTrue(r != null && e.bed != null && e.lodge == 0, "не пришёл, без кровати или не в деревне: " + first + ", житель " + r + ", id " + e.uuid + ", кровать " + e.bed + ", дом " + e.lodge);
            h.assertTrue(r.said().startsWith("vivacore.race."), "первые слова: " + r.said());
            // назавтра на восходе у деревни никого: первый, кто подойдёт днём, застанет второго уже дома
            t.level.setDayTime((t.level.getDayTime() / 24000 + 1) * 24000 + 9000);
            Newcomers.tick(t.level);
            h.assertTrue(ResidentData.get(server).came.size() == 2, "пропущенный рассвет: второй не пришёл: " + ResidentData.get(server).came);
            String second = ResidentData.get(server).came.stream().filter(w -> !w.equals(first)).findFirst().orElse("");
            h.assertTrue(ResidentData.get(server).entry(second).bed != null, "пришёл на рассвете, а дома нет");
            sunrise(t);
            h.assertTrue(ResidentData.get(server).came.size() == 2 && Newcomers.candidates(server).isEmpty(), "кто-то пришёл дважды");
            h.assertTrue(key(Newcomers.news(p)).equals("vivacore.resident.invite.nobody"), "ждать больше некого: " + key(Newcomers.news(p)));
            t.done();
        });
    }

    /** Следующий восход: утро этого дня ещё не смотрели. */
    private static void sunrise(VillageLifeGameTests.Town t) {
        t.level.setDayTime((t.level.getDayTime() / 24000 + 1) * 24000 + 100);
        Newcomers.tick(t.level);
    }

    private static Component ask(ServerPlayer p, Resident r, String what) {
        return what.equals("live") ? Moves.live(p, r) : Moves.leave(p, r);
    }

    /**
     * Схема Батыра 23.12, «Живи у меня»: «Бумага для соседа» сама никого не вселяет; знакомому (3 сердца) житель соглашается и вечером переезжает
     * в комнату — переезд переживает перезапуск сервера; ночью спит в её кровати. Второй переезд в тот же день — отказ. Свободного домика в
     * деревне нет — «Попросить съехать» ничего не двигает; есть — вечером житель возвращается в деревню, домик снова занят, а комната снова
     * ждёт: назавтра игрок зовёт другого без новой бумаги. Дом игрока вечером не загружен — переезд ждёт.
     */
    @GameTest(template = "empty", batch = MOVE, timeoutTicks = 4000)
    public static void residentMovesInAndOut(GameTestHelper h) {
        savedLevels = ResidentConfig.LEVELS.get();
        savedOff = ResidentConfig.DISABLED.get();
        String other = Residents.ids().stream().filter(w -> !w.equals("fisher") && !w.equals("elder") && !Residents.file(w).invited()).sorted().findFirst().orElseThrow();
        ResidentConfig.DISABLED.set(new ArrayList<>(Residents.ids().stream().filter(w -> !w.equals("fisher") && !w.equals("elder") && !w.equals(other)).toList()));
        VillageLifeGameTests.Town t = new VillageLifeGameTests.Town(h, 2, 1000);
        BlockPos door = new BlockPos(10, 1, 12), head = new BlockPos(13, 1, 12);
        for (int x = 10; x <= 14; x++) for (int z = 10; z <= 14; z++) for (int y = 1; y <= 4; y++) {
            boolean wall = x == 10 || x == 14 || z == 10 || z == 14 || y == 4;
            h.setBlock(x, y, z, wall ? Blocks.OAK_PLANKS : Blocks.AIR);
        }
        BlockState d = Blocks.OAK_DOOR.defaultBlockState().setValue(DoorBlock.FACING, Direction.EAST);
        h.setBlock(door, d);
        h.setBlock(door.above(), d.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER));
        BlockState bed = Blocks.RED_BED.defaultBlockState().setValue(BedBlock.FACING, Direction.EAST);
        h.setBlock(head.west(), bed.setValue(BedBlock.PART, BedPart.FOOT));
        h.setBlock(head, bed.setValue(BedBlock.PART, BedPart.HEAD));
        BlockPos at = h.absolutePos(head);
        int[] home = new int[1];
        ServerPlayer[] who = new ServerPlayer[1];
        BlockPos[] old = new BlockPos[1];
        t.start(2).thenExecute(() -> {
            var server = t.level.getServer();
            ServerPlayer p = who[0] = t.guest(new BlockPos(7, 1, 12));
            Reputation.add(p, 60 - Reputation.get(p), "тест");
            Resident fisher = Population.find(t.level, "fisher");
            h.assertTrue(fisher != null, "рыбака нет");
            List<String> opts = new ArrayList<>();
            Moves.options(p, fisher, opts);
            h.assertTrue(opts.isEmpty(), "без дома кнопки переезда: " + opts);
            h.assertTrue(key(Moves.live(p, fisher)).equals("vivacore.resident.move.nohome"), "без дома: " + key(Moves.live(p, fisher)));
            PlayerHomes.Result marked = PlayerHomes.mark(p, h.absolutePos(door));
            h.assertTrue(marked.key().equals("marked"), "дом не отметился: " + marked);
            home[0] = PlayerHomes.homes(server).walled().getFirst().id();
            opts.clear();
            Moves.options(p, fisher, opts);
            h.assertTrue(opts.equals(List.of("live")), "кнопки: " + opts);
            Friends.get(server).bond(p.getUUID(), "fisher").points = 0;
            h.assertTrue(key(Moves.live(p, fisher)).equals("vivacore.resident.move.hearts"), "мало знакомы, а согласился: " + key(Moves.live(p, fisher)));
            Friends.get(server).bond(p.getUUID(), "fisher").points = ResidentConfig.get(ResidentConfig.FRIEND_HEARTS).get(ResidentConfig.get(ResidentConfig.MOVE_HEARTS) - 1);
            h.assertTrue(key(Moves.live(p, fisher)).equals("vivacore.resident.move.room"), "комнаты нет: " + key(Moves.live(p, fisher)));
            MoveIn.handler.accepted(t.level, at, null); // «Бумага для соседа» принята
            h.assertTrue(Lodging.rooms(t.level).size() == 1, "место не ждёт: " + Lodging.rooms(t.level));
            h.assertTrue(ResidentData.get(server).entry("fisher").lodge == 0, "бумага сама вселила жителя");
            old[0] = ResidentData.get(server).entry("fisher").bed;
            h.assertTrue(key(Moves.live(p, fisher)).equals("vivacore.resident.move.live"), "не согласился: " + key(Moves.live(p, fisher)));
            h.assertTrue(key(Moves.live(p, fisher)).equals("vivacore.resident.move.soon"), "согласился дважды");
            Moves.tick(t.level);
            h.assertTrue(ResidentData.get(server).entry("fisher").lodge == 0, "переехал днём, а не вечером");
            // перезапуск сервера посреди переезда: запись читается заново
            var reg = server.registryAccess();
            ResidentData again = ResidentData.load(ResidentData.get(server).save(new CompoundTag(), reg), reg);
            t.level.getDataStorage().set(ResidentData.ID, again);
            h.assertTrue(again.moves.containsKey("fisher") && Moves.today(p), "после перезапуска переезд забыт: " + again.moves.keySet());
            t.level.setDayTime(t.level.getDayTime() / 24000 * 24000 + ResidentConfig.get(ResidentConfig.MOVE_EVENING) + 100);
            Moves.tick(t.level);
            ResidentData.Entry e = ResidentData.get(server).entry("fisher");
            h.assertTrue(e.lodge == home[0] && at.equals(e.bed), "вечером не переехал: дом " + e.lodge + ", кровать " + e.bed);
            h.assertTrue(Lodging.rooms(t.level).isEmpty(), "комната всё ещё ждёт");
            t.level.setDayTime(t.level.getDayTime() / 24000 * 24000 + 17000); // 23:00 — спят все
        }).thenWaitUntil(() -> {
            Resident r = Population.find(t.level, "fisher");
            h.assertTrue(r != null && r.isSleeping() && r.getSleepingPos().orElse(BlockPos.ZERO).equals(at),
                    "не спит в своей комнате: " + (r == null ? "нет" : r.life().doing() + " " + h.relativePos(r.blockPosition())));
        }).thenExecute(() -> {
            var server = t.level.getServer();
            ServerPlayer p = who[0];
            Resident fisher = Population.find(t.level, "fisher");
            List<String> opts = new ArrayList<>();
            Moves.options(p, fisher, opts);
            h.assertTrue(opts.equals(List.of("leave")), "у жильца кнопки: " + opts);
            h.assertTrue(key(ask(p, fisher, "leave")).equals("vivacore.resident.move.today"), "второй переезд за день: " + key(ask(p, fisher, "leave")));
            h.assertTrue(Lodging.rooms(t.level).isEmpty(), "комната занята, а ждёт");
            BlockState was = t.level.getBlockState(old[0]); // старая кровать рыбака — свободного домика в деревне больше нет
            h.assertTrue(was.getBlock() instanceof BedBlock, "старой кровати нет: " + was);
            t.level.setBlock(old[0].relative(was.getValue(BedBlock.FACING).getOpposite()), Blocks.AIR.defaultBlockState(), 2);
            t.level.setBlock(old[0], Blocks.AIR.defaultBlockState(), 2);
            t.level.setDayTime((t.level.getDayTime() / 24000 + 1) * 24000 + 1000);
            String said = key(ask(p, fisher, "leave"));
            h.assertTrue(said.equals("vivacore.resident.move.nowhere"), "съехал в никуда: " + said);
            h.assertTrue(ResidentData.get(server).moves.isEmpty() && ResidentData.get(server).entry("fisher").lodge == home[0], "без места что-то сдвинулось");
            t.bed(9);
            h.assertTrue(key(ask(p, fisher, "leave")).equals("vivacore.resident.move.leave"), "не согласился съехать: " + key(ask(p, fisher, "leave")));
            t.level.setDayTime(t.level.getDayTime() / 24000 * 24000 + ResidentConfig.get(ResidentConfig.MOVE_EVENING) + 100);
            Moves.tick(t.level);
            ResidentData.Entry e = ResidentData.get(server).entry("fisher");
            h.assertTrue(e.lodge == 0 && e.bed != null && !at.equals(e.bed), "не вернулся в домик: дом " + e.lodge + ", кровать " + e.bed);
            h.assertTrue(Moves.village(t.level) == null, "домик снова занят — свободных нет");
            h.assertTrue(Friends.get(server).bond(p.getUUID(), "fisher").hearts() >= ResidentConfig.get(ResidentConfig.MOVE_HEARTS), "дружба пропала");
            // полный круг: бумага — на комнату, а не на жильца; назавтра зовём другого без новой бумаги
            h.assertTrue(Lodging.rooms(t.level).size() == 1 && Lodging.rooms(t.level).getFirst().bed().equals(at), "съехал — комната пропала: " + Lodging.rooms(t.level));
            t.level.setDayTime((t.level.getDayTime() / 24000 + 1) * 24000 + 1000);
            Resident second = Population.find(t.level, other);
            h.assertTrue(second != null, other + " нет");
            Friends.get(server).bond(p.getUUID(), other).points = ResidentConfig.get(ResidentConfig.FRIEND_HEARTS).get(ResidentConfig.get(ResidentConfig.MOVE_HEARTS) - 1);
            // дом игрока вечером не загружен — переезд ждёт, а не отменяется
            ResidentData d0 = ResidentData.get(server);
            d0.moves.put(other, new Moves.Move(home[0], h.absolutePos(new BlockPos(300000, 1, 300000)), p.getUUID(), t.level.getDayTime() / 24000));
            t.level.setDayTime(t.level.getDayTime() / 24000 * 24000 + ResidentConfig.get(ResidentConfig.MOVE_EVENING) + 100);
            Moves.tick(t.level);
            h.assertTrue(d0.moves.containsKey(other) && d0.entry(other).lodge == 0, "дом не загружен, а переезд отменён или прошёл");
            d0.moves.remove(other);
            h.assertTrue(key(Moves.live(p, second)).equals("vivacore.resident.move.live"), "другого позвать нельзя: " + key(Moves.live(p, second)));
            Moves.tick(t.level);
            ResidentData.Entry e2 = ResidentData.get(server).entry(other);
            h.assertTrue(e2.lodge == home[0] && at.equals(e2.bed), other + " не въехал в ту же комнату: дом " + e2.lodge + ", кровать " + e2.bed);
            t.done();
        });
    }
}
