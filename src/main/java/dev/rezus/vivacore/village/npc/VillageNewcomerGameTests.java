package dev.rezus.vivacore.village.npc;

import dev.rezus.vivacore.VivaCore;
import dev.rezus.vivacore.village.Growth;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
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

    private static final String BATCH = "village_newcomer", NEW = "zz_newbie";

    @AfterBatch(batch = BATCH)
    public static void after(ServerLevel level) {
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
            Residents.test(NEW, demon);
            d.nether = false;
            h.assertFalse(Newcomers.candidates(server).contains(NEW), "демон пришёл до Незера");
            d.nether = true;
            h.assertTrue(Newcomers.candidates(server).contains(NEW), "после Незера демона не зовут");
            h.assertTrue(new ResidentFile(ResidentLook.DEFAULT, 0, List.of(), List.of(), List.of(), true, "x", "nosuchmod:thing", "", false).missing(), "чужая сущность без мода — не пропущена");
            h.assertFalse(new ResidentFile(ResidentLook.DEFAULT, 0, List.of(), List.of(), List.of(), true, "x", "minecraft:villager", "", false).missing(), "сущность есть, а файл пропущен");
            Residents.test("zz_rare", new ResidentFile(ResidentLook.DEFAULT, 0, List.of(), List.of(), List.of(), true, "x", "", "", true));
            int rare = 0;
            var rnd = net.minecraft.util.RandomSource.create(7);
            for (int i = 0; i < 1000; i++) if (Newcomers.pick(List.of(NEW, "zz_rare"), rnd).equals("zz_rare")) rare++;
            h.assertTrue(rare > 120 && rare < 290, "редкий выпал " + rare + " из 1000, ждали около 200");
            h.assertTrue(Newcomers.voice(NEW, "arrive").equals("vivacore.race.demon.arrive"), "слова народа: " + Newcomers.voice(NEW, "arrive"));
        } finally {
            d.nether = was;
            Residents.test(NEW, null);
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
}
