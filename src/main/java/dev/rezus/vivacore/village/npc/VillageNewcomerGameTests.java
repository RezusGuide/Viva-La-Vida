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
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Р5: новый житель приходит по приглашению старосты — только если есть место и уровень деревни позволяет. */
@GameTestHolder(VivaCore.MOD_ID)
@PrefixGameTestTemplate(false)
public final class VillageNewcomerGameTests {
    private VillageNewcomerGameTests() {}

    private static final String BATCH = "village_newcomer", ROOM = "village_newcomer_room", NEW = "zz_newbie", DEMON = "zz_demon"; // свои имена: тесты пачки идут разом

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
        VillageLifeGameTests.after();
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

    /** Позвали — наутро пришёл, занял свободную кровать, деревне +1 житель; уровень мал или кровати нет — староста объясняет. */
    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 1600)
    public static void invitedComesInTheMorning(GameTestHelper h) {
        var levels = ResidentConfig.LEVELS.get();
        var off = ResidentConfig.DISABLED.get();
        List<String> others = new ArrayList<>(Residents.ids().stream().filter(w -> !w.equals("fisher") && !w.equals("elder")).toList());
        ResidentConfig.DISABLED.set(others); // в деревне один рыбак: вторая кровать — для новичка
        Residents.test(NEW, new ResidentFile(ResidentLook.DEFAULT, 0, List.of(), List.of(), List.of(), true, "fox", "", "", false));
        Runnable restore = () -> {
            ResidentConfig.LEVELS.set(levels);
            ResidentConfig.DISABLED.set(off);
        };
        VillageLifeGameTests.Town t = new VillageLifeGameTests.Town(h, 1, 1000);
        t.start(1).thenExecute(() -> {
            try {
                ServerPlayer p = t.guest(new BlockPos(4, 1, 8));
                h.assertTrue(Population.find(t.level, NEW) == null, "новичок пришёл без приглашения");
                List<String> opts = new ArrayList<>();
                Newcomers.options(p, opts);
                h.assertTrue(opts.contains("invite"), "у старосты нет приглашения: " + opts);
                h.assertTrue(key(Newcomers.invite(p)).equals("vivacore.resident.invite.level"), "на Хуторе мест нет: " + key(Newcomers.invite(p)));
                ResidentConfig.LEVELS.set(List.of("0|24|12|0"));
                h.assertTrue(Growth.free(t.level.getServer()) > 0, "мест нет и на 12");
                h.assertTrue(key(Newcomers.invite(p)).equals("vivacore.resident.invite.house"), "кровати нет: " + key(Newcomers.invite(p)));
                t.bed(5);
                h.assertTrue(key(Newcomers.invite(p)).equals("vivacore.resident.invite.done"), "не позвали");
                h.assertTrue(key(Newcomers.invite(p)).equals("vivacore.resident.invite.waiting"), "позвали дважды");
                Newcomers.tick(t.level);
                h.assertTrue(Population.find(t.level, NEW) == null, "пришёл в тот же день");
                t.level.setDayTime(t.level.getDayTime() + 24000);
                Newcomers.tick(t.level);
                Resident r = Population.find(t.level, NEW);
                h.assertTrue(r != null && ResidentData.get(t.level.getServer()).entry(NEW).bed != null, "наутро не пришёл или без кровати");
                h.assertTrue(r.said().equals("vivacore.race.fox.arrive"), "первые слова: " + r.said());
                h.assertTrue(!Growth.arrived(t.level.getServer(), NEW), "деревня не засчитала жителя");
                opts.clear();
                Newcomers.options(p, opts);
                h.assertFalse(opts.contains("invite"), "звать больше некого, а кнопка есть");
            } finally {
                restore.run();
            }
            t.done();
        });
    }

    /**
     * Главный случай Р5: игрок ставит «Бумагу для соседа» в своём доме — всем жителям есть где жить, место ждёт; староста зовёт новичка — наутро
     * тот приходит, живёт в этой комнате и ночью спит в её кровати.
     */
    @GameTest(template = "empty", batch = ROOM, timeoutTicks = 4000)
    public static void newcomerMovesIntoPlayersRoom(GameTestHelper h) {
        savedLevels = ResidentConfig.LEVELS.get();
        savedOff = ResidentConfig.DISABLED.get();
        ResidentConfig.DISABLED.set(new ArrayList<>(Residents.ids().stream().filter(w -> !w.equals("fisher") && !w.equals("elder")).toList()));
        Residents.test(NEW, new ResidentFile(ResidentLook.DEFAULT, 0, List.of(), List.of(), List.of(), true, "human", "", "", false));
        VillageLifeGameTests.Town t = new VillageLifeGameTests.Town(h, 1, 1000);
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
        t.start(1).thenExecute(() -> {
            ServerPlayer p = t.guest(new BlockPos(7, 1, 12));
            Reputation.add(p, 60 - Reputation.get(p), "тест");
            PlayerHomes.Result marked = PlayerHomes.mark(p, h.absolutePos(door));
            h.assertTrue(marked.key().equals("marked"), "дом не отметился: " + marked);
            MoveIn.handler.accepted(t.level, at, null); // «Бумага для соседа» принята
            h.assertTrue(Lodging.rooms(t.level).size() == 1 && Lodging.rooms(t.level).getFirst().bed().equals(at), "место не ждёт соседа: " + Lodging.rooms(t.level));
            home[0] = PlayerHomes.homes(t.level.getServer()).walled().getFirst().id();
            ResidentConfig.LEVELS.set(List.of("0|24|12|0"));
            h.assertTrue(key(Newcomers.invite(p)).equals("vivacore.resident.invite.done"), "не позвали: " + key(Newcomers.invite(p)));
            t.level.setDayTime(t.level.getDayTime() + 24000);
            Newcomers.tick(t.level);
            h.assertTrue(ResidentData.get(t.level.getServer()).came.contains(NEW), "наутро не пришёл");
        }).thenWaitUntil(() -> { // появляется при расселении — сразу или в следующий обход деревни
            ResidentData.Entry e = ResidentData.get(t.level.getServer()).entry(NEW);
            h.assertTrue(Population.find(t.level, NEW) != null, "не появился в мире: пришёл " + ResidentData.get(t.level.getServer()).came.contains(NEW) + ", дом " + e.lodge
                    + ", кровать " + e.bed + ", места " + Lodging.rooms(t.level).size() + ", звали " + ResidentData.get(t.level.getServer()).invitedDay + ", сейчас " + t.level.getDayTime()
                    + ", свободно " + dev.rezus.vivacore.village.Growth.free(t.level.getServer()) + ", кого звать " + Newcomers.candidates(t.level.getServer())
                    + ", место " + h.relativePos(Population.home(t.level, NEW)) + " тикает " + t.level.isPositionEntityTicking(Population.home(t.level, NEW)) + ", uuid " + e.uuid);
        }).thenExecute(() -> {
            ResidentData.Entry e = ResidentData.get(t.level.getServer()).entry(NEW);
            h.assertTrue(e.lodge == home[0] && at.equals(e.bed), "живёт не в комнате дома: дом " + e.lodge + " из " + home[0] + ", кровать " + (e.bed == null ? null : h.relativePos(e.bed)));
            h.assertTrue(Lodging.rooms(t.level).isEmpty(), "комната всё ещё ждёт");
            Routes.Trial trial = Population.trial(t.level, NEW);
            h.assertTrue(trial != null && trial.ok(), "дороги домой нет: " + (trial == null ? null : trial.reason() + " " + trial.where()));
            t.level.setDayTime(t.level.getDayTime() / 24000 * 24000 + 17000); // 23:00 — спят все
        }).thenWaitUntil(() -> {
            Resident r = Population.find(t.level, NEW);
            h.assertTrue(r != null && r.isSleeping() && r.getSleepingPos().orElse(BlockPos.ZERO).equals(at),
                    "не спит в своей комнате: " + (r == null ? "нет" : r.life().doing() + " " + h.relativePos(r.blockPosition())));
        }).thenExecute(t::done);
    }
}
