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

    /** Позвали — наутро пришёл, занял свободную кровать, деревне +1 житель; уровень мал или кровати нет — староста объясняет. */
    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 1600)
    public static void invitedComesInTheMorning(GameTestHelper h) {
        var levels = ResidentConfig.LEVELS.get();
        var off = ResidentConfig.DISABLED.get();
        List<String> others = new ArrayList<>(Residents.ids().stream().filter(w -> !w.equals("fisher") && !w.equals("elder")).toList());
        ResidentConfig.DISABLED.set(others); // в деревне один рыбак: вторая кровать — для новичка
        Residents.test(NEW, new ResidentFile(ResidentLook.DEFAULT, 0, List.of(), List.of(), List.of(), true, "fox"));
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
