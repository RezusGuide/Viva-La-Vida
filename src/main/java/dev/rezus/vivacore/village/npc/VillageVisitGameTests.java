package dev.rezus.vivacore.village.npc;

import dev.rezus.vivacore.VivaCore;
import dev.rezus.vivacore.village.Reputation;
import dev.rezus.vivacore.village.npc.VillageLifeGameTests.Town;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.AfterBatch;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Дом игрока и визиты (Д1, часть 3.3). Дом — избушка 6×6 у восточного края, дверь на север, внутри 4×4×2. */
@GameTestHolder(VivaCore.MOD_ID)
@PrefixGameTestTemplate(false)
public final class VillageVisitGameTests {
    private VillageVisitGameTests() {}

    private static final int MEAL = 1300, NIGHT = 17000, AFTERNOON = 9170; // 15:10 — личное дело
    private static final BlockPos DOOR = new BlockPos(11, 1, 8), INSIDE = new BlockPos(11, 1, 11);

    @AfterBatch(batch = "village_visit_mark")
    public static void afterMark(ServerLevel level) {
        VillageLifeGameTests.after();
    }

    @AfterBatch(batch = "village_visit_out")
    public static void afterOut(ServerLevel level) {
        VillageLifeGameTests.after();
    }

    @AfterBatch(batch = "village_visit_knock")
    public static void afterKnock(ServerLevel level) {
        VillageLifeGameTests.after();
    }

    @AfterBatch(batch = "village_visit_open")
    public static void afterOpen(ServerLevel level) {
        VillageLifeGameTests.after();
    }

    /** Репутация, дыра в крыше, здание деревни, даль — отказ; закрытый дом — отмечен, сохраняется, снимается. */
    @GameTest(template = "empty", batch = "village_visit_mark", timeoutTicks = 1200)
    public static void playerMarksHome(GameTestHelper h) {
        Town t = new Town(h, 0, MEAL);
        VillageLifeGameTests.hut(h, 9, 8);
        loaded(t).thenExecute(() -> {
            ServerPlayer p = owner(t, 40);
            BlockPos door = h.absolutePos(DOOR);
            h.assertTrue(PlayerHomes.mark(p, h.absolutePos(new BlockPos(3, 0, 3))).key().equals("look"), "не дверь");
            h.assertTrue(PlayerHomes.mark(p, door).key().equals("reputation"), "репутации 40 мало");
            Reputation.add(p, 10, "тест");
            h.setBlock(11, 3, 10, Blocks.AIR);
            h.assertTrue(PlayerHomes.mark(p, door).key().equals("open"), "в крыше дыра, а дом отмечен");
            h.setBlock(11, 3, 10, Blocks.OAK_PLANKS);
            t.building("hall", new BlockPos(9, 0, 8), new BlockPos(14, 3, 13));
            h.assertTrue(PlayerHomes.mark(p, door).key().equals("village"), "здание деревни стало домом игрока");
            t.run("viva admin village building remove hall");
            BlockPos point = h.absolutePos(new BlockPos(8, 1, 8));
            t.run("viva admin village set " + (point.getX() + 400) + " " + point.getY() + " " + point.getZ());
            h.assertTrue(PlayerHomes.mark(p, door).key().equals("far"), "дом далеко от деревни");
            t.run("viva admin village set " + point.getX() + " " + point.getY() + " " + point.getZ());

            PlayerHomes.Result ok = PlayerHomes.mark(p, door.above()); // смотрит на верх двери — то же
            h.assertTrue(ok.key().equals("marked") && ok.arg().equals(32), "дом 4×4×2: " + ok);
            ResidentData data = ResidentData.get(t.level.getServer());
            PlayerHomes.Home home = data.homes.get(p.getUUID());
            h.assertTrue(home.inside(h.absolutePos(INSIDE)) && !home.inside(door) && home.outside.equals(door.north()), "внутри, дверь и где стучать");
            h.assertTrue(PlayerHomes.inside(t.level, h.absolutePos(INSIDE)) && !Population.mayOpen(Residents.create(t.level, "fisher", Vec3.atCenterOf(door.north()), 0), door), "чужую дверь не открывают");

            ResidentData copy = ResidentData.load(data.save(new CompoundTag(), t.level.registryAccess()), t.level.registryAccess());
            PlayerHomes.Home back = copy.homes.get(p.getUUID());
            h.assertTrue(back != null && back.cells.equals(home.cells) && back.door.equals(home.door) && copy.all.keySet().equals(data.all.keySet()), "дом не сохранился");
            h.assertTrue(Population.unmark(t.level.getServer(), p.getUUID()) && !PlayerHomes.inside(t.level, h.absolutePos(INSIDE)), "отметка снимается");
            t.done();
        });
    }

    /** Костёр есть только в отмеченном доме — житель ест дома у себя, в чужой не заходит и дверь не трогает. */
    @GameTest(template = "empty", batch = "village_visit_out", timeoutTicks = 1600)
    public static void residentStaysOutOfPlayerHome(GameTestHelper h) {
        Town t = new Town(h, 1, NIGHT);
        VillageLifeGameTests.hut(h, 9, 8);
        h.setBlock(12, 1, 11, Blocks.CAMPFIRE);
        t.start(1).thenExecute(() -> {
            ServerPlayer p = owner(t, 60);
            p.teleportTo(h.absolutePos(new BlockPos(4, 1, 13)).getX(), p.getY(), h.absolutePos(new BlockPos(4, 1, 13)).getZ()); // хозяин не дома
            h.assertTrue(PlayerHomes.mark(p, h.absolutePos(DOOR)).key().equals("marked"), "дом не отмечен");
            Population.spots.scanAll(t.level, h.absolutePos(new BlockPos(8, 1, 8)));
            h.assertTrue(Population.spots.count(Deed.Place.FIRE) == 0, "костёр в доме игрока попал в места деревни");
            t.level.setDayTime(24000 + MEAL);
        }).thenWaitUntil(() -> h.assertTrue(t.first().life().deed() == Deed.MEAL && t.first().life().there(), "не ест: " + t.first().life().doing())).thenIdle(60).thenExecute(() -> {
            Resident r = t.first();
            h.assertFalse(PlayerHomes.inside(t.level, r.blockPosition()), "зашёл в дом игрока");
            h.assertFalse(t.level.getBlockState(h.absolutePos(DOOR)).getValue(DoorBlock.OPEN), "открыл чужую дверь");
            t.done();
        });
    }

    /** Хозяин дома, дверь не открыл — житель стучит, ждёт и уходит; репутация та же, сегодня больше не придёт. */
    @GameTest(template = "empty", batch = "village_visit_knock", timeoutTicks = 2400)
    public static void visitNoAnswer(GameTestHelper h) {
        Town t = new Town(h, 1, NIGHT);
        VillageLifeGameTests.hut(h, 9, 8);
        ServerPlayer[] p = new ServerPlayer[1];
        int[] rep = new int[1];
        t.start(1).thenExecute(() -> {
            p[0] = owner(t, 50);
            h.assertTrue(PlayerHomes.mark(p[0], h.absolutePos(DOOR)).key().equals("marked"), "дом не отмечен");
            rep[0] = Reputation.get(p[0]);
            Population.alwaysVisit = true;
            Population.quiet = true;
            t.level.setDayTime(24000 + AFTERNOON);
        }).thenWaitUntil(() -> h.assertTrue(t.first().life().visitPhase().equals("knock"), "не стучит: " + t.first().life().doing() + " " + t.first().life().visitPhase()))
                .thenExecute(() -> h.assertTrue(t.first().blockPosition().distSqr(h.absolutePos(DOOR)) <= 2, "стучит не у двери: " + t.first().blockPosition()))
                .thenWaitUntil(() -> h.assertFalse(t.first().life().visiting(), "ждёт дольше 25 секунд")).thenExecute(() -> {
                    Resident r = t.first();
                    h.assertTrue(Reputation.get(p[0]) == rep[0] && Population.visitor == null, "не открыли — ничего не стоит");
                    h.assertFalse(PlayerHomes.inside(t.level, r.blockPosition()), "зашёл без хозяина");
                    h.assertTrue(Population.visitFor(t.level, r, Schedule.now(t.level.getDayTime(), 0, ResidentConfig.DAY, 90)) == null, "второй раз за день");
                    t.done();
                });
    }

    /** Открыли — зашёл; закрыли дверь — вышел сам, открыв её изнутри. */
    @GameTest(template = "empty", batch = "village_visit_open", timeoutTicks = 2600)
    public static void visitOpenedAndLeft(GameTestHelper h) {
        Town t = new Town(h, 1, NIGHT);
        VillageLifeGameTests.hut(h, 9, 8);
        t.start(1).thenExecute(() -> {
            ServerPlayer p = owner(t, 50);
            h.assertTrue(PlayerHomes.mark(p, h.absolutePos(DOOR)).key().equals("marked"), "дом не отмечен");
            Population.alwaysVisit = true;
            Population.quiet = true;
            Life.visitSeconds = 600;
            t.level.setDayTime(24000 + AFTERNOON);
        }).thenWaitUntil(() -> h.assertTrue(t.first().life().visitPhase().equals("knock"), "не стучит: " + t.first().life().doing())).thenExecute(() -> door(t, true))
                .thenWaitUntil(() -> {
                    Resident r = t.first();
                    h.assertTrue(r.life().visitPhase().equals("in") && r.life().there() && PlayerHomes.inside(t.level, r.blockPosition()), "не зашёл: " + r.life().visitPhase() + " " + r.blockPosition());
                }).thenExecute(() -> door(t, false))
                .thenWaitUntil(() -> {
                    Resident r = t.first();
                    h.assertTrue(!r.life().visiting() && !PlayerHomes.inside(t.level, r.blockPosition()), "не вышел: " + r.life().visitPhase() + " " + r.blockPosition());
                }).thenExecute(() -> {
                    Life.visitSeconds = 0;
                    t.done();
                });
    }

    // ---------------------------------------------------------------- мелочи

    private static net.minecraft.gametest.framework.GameTestSequence loaded(Town t) {
        return t.h.startSequence().thenWaitUntil(() -> t.h.assertTrue(t.level.isPositionEntityTicking(t.h.absolutePos(new BlockPos(8, 1, 8))), "чанки не готовы"));
    }

    /** Хозяин дома: стоит внутри и смотрит на дверь, репутация — rep. */
    private static ServerPlayer owner(Town t, int rep) {
        ServerPlayer p = t.guest(INSIDE);
        Reputation.add(p, rep - Reputation.get(p), "тест");
        p.lookAt(EntityAnchorArgument.Anchor.EYES, Vec3.atCenterOf(t.h.absolutePos(DOOR)));
        return p;
    }

    private static void door(Town t, boolean open) {
        BlockPos at = t.h.absolutePos(DOOR);
        ((DoorBlock) Blocks.OAK_DOOR).setOpen(null, t.level, t.level.getBlockState(at), at, open);
    }
}
