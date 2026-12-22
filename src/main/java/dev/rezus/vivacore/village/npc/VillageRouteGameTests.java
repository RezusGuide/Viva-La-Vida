package dev.rezus.vivacore.village.npc;

import dev.rezus.vivacore.VivaCore;
import dev.rezus.vivacore.village.npc.VillageLifeGameTests.Town;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.AfterBatch;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Здания с типом и маршруты жителей (Д1, часть 3.2). Дорожки и здания размечаем теми же командами, что и оператор. */
@GameTestHolder(VivaCore.MOD_ID)
@PrefixGameTestTemplate(false)
public final class VillageRouteGameTests {
    private VillageRouteGameTests() {}

    private static final int MEAL = 1300, NIGHT = 17000;

    @AfterBatch(batch = "village_route_roads")
    public static void afterRoads(ServerLevel level) {
        VillageLifeGameTests.after();
    }

    @AfterBatch(batch = "village_route_hole")
    public static void afterHole(ServerLevel level) {
        VillageLifeGameTests.after();
    }

    @AfterBatch(batch = "village_route_walk")
    public static void afterWalk(ServerLevel level) {
        VillageLifeGameTests.after();
    }

    @AfterBatch(batch = "village_route_tavern")
    public static void afterTavern(ServerLevel level) {
        VillageLifeGameTests.after();
    }

    @AfterBatch(batch = "village_route_closed")
    public static void afterClosed(ServerLevel level) {
        VillageLifeGameTests.after();
    }

    @AfterBatch(batch = "village_route_home")
    public static void afterHome(ServerLevel level) {
        VillageLifeGameTests.after();
    }

    // ---------------------------------------------------------------- маршруты

    /** Обычно — по дороге, даже длиннее; спешит — напрямик; крюк втрое не стоит того; дороги нет — напрямик. */
    @GameTest(template = "empty", batch = "village_route_roads", timeoutTicks = 1600)
    public static void routePriorities(GameTestHelper h) {
        Town t = new Town(h, 0, MEAL);
        for (int z = 4; z <= 8; z++) gravel(h, 1, z, 14, z); // П-образная: 21 шаг вместо 13
        for (int x = 1; x <= 14; x++) gravel(h, x, 4);
        BlockPos a = new BlockPos(1, 1, 8), b = new BlockPos(14, 1, 8);
        loaded(t).thenExecute(() -> {
            t.guest(new BlockPos(1, 1, 8));
            t.path(new BlockPos(1, 1, 8));
            List<BlockPos> walk = route(t, a, b, false), hurry = route(t, a, b, true);
            h.assertTrue(walk.stream().allMatch(p -> gravelUnder(h, p)), "обычный шаг сошёл с дороги: " + walk);
            h.assertTrue(hurry.size() == 14 && hurry.stream().allMatch(p -> p.getZ() == 8), "спешит, а идёт не напрямик: " + hurry);

            // вторая дорога: крюк больше чем втрое длиннее прямого пути
            for (int z = 10; z <= 15; z++) gravel(h, 6, z, 9, z);
            for (int x = 6; x <= 9; x++) gravel(h, x, 15);
            t.path(new BlockPos(6, 1, 10));
            List<BlockPos> across = route(t, new BlockPos(6, 1, 10), new BlockPos(9, 1, 10), false);
            h.assertTrue(across.size() == 4, "ради дороги сделал крюк втрое: " + across);

            t.run("viva admin village path clear");
            List<BlockPos> none = route(t, a, b, false);
            h.assertTrue(none.size() == 14 && none.stream().allMatch(p -> p.getZ() == 8), "отметок нет, а идёт не напрямик: " + none);
            t.done();
        });
    }

    /** Дыра в дороге — обход сбоку и снова дорога; взорвали и сломали руками — одинаково. Двери — проход, замурованное место — нет пути. */
    @GameTest(template = "empty", batch = "village_route_hole", timeoutTicks = 1600)
    public static void routeGoesAroundHole(GameTestHelper h) {
        Town t = new Town(h, 0, MEAL);
        for (int x = 1; x <= 14; x++) gravel(h, x, 8);
        BlockPos a = new BlockPos(1, 1, 8), b = new BlockPos(14, 1, 8);
        loaded(t).thenExecute(() -> {
            t.guest(new BlockPos(1, 1, 8));
            t.path(new BlockPos(1, 1, 8));
            h.setBlock(7, 0, 8, Blocks.AIR); // отметка осталась, блока нет: взрыв
            Population.routes.forget();
            around(h, route(t, a, b, false), "взрыв");
            t.run("viva admin village path clear"); // яма без отметки: сломал игрок
            t.path(new BlockPos(1, 1, 8));
            t.path(new BlockPos(14, 1, 8));
            around(h, route(t, a, b, false), "игрок");

            // стена поперёк с дверью: только через дверь
            for (int z = 0; z < 16; z++) for (int y = 0; y < 3; y++) h.setBlock(11, y, z, Blocks.STONE);
            VillageLifeGameTests.door(h, new BlockPos(11, 1, 3));
            Population.routes.forget();
            h.assertTrue(route(t, a, b, true).contains(new BlockPos(11, 1, 3)), "через дверь не пошёл");
            // табличка «Не входить» на стене у двери (текст на двух строках) — дверь как стена; сняли — снова ходит
            BlockPos sign = new BlockPos(10, 2, 4);
            h.setBlock(sign, Blocks.OAK_WALL_SIGN.defaultBlockState().setValue(net.minecraft.world.level.block.WallSignBlock.FACING, net.minecraft.core.Direction.WEST));
            if (h.getBlockEntity(sign) instanceof net.minecraft.world.level.block.entity.SignBlockEntity s) s.setText(new net.minecraft.world.level.block.entity.SignText()
                    .setMessage(1, net.minecraft.network.chat.Component.literal("Посторонним НЕ")).setMessage(2, net.minecraft.network.chat.Component.literal("входить!")), true);
            Population.routes.forget();
            List<BlockPos> kept = Population.routes.now(t.level, h.absolutePos(a), h.absolutePos(b), true); // в обход стены за краем площадки — можно
            h.assertTrue(kept == null || !kept.contains(h.absolutePos(new BlockPos(11, 1, 3))), "табличка «Не входить», а пошёл через дверь");
            h.setBlock(sign, Blocks.AIR);
            Population.routes.forget();
            h.assertTrue(route(t, a, b, true).contains(new BlockPos(11, 1, 3)), "табличку сняли, а через дверь не идёт");

            for (int x = 13; x <= 15; x++) for (int z = 7; z <= 9; z++) for (int y = 1; y < 4; y++) if (x != 14 || z != 8 || y == 3) h.setBlock(x, y, z, Blocks.STONE);
            Population.routes.forget();
            h.assertTrue(Population.routes.now(t.level, h.absolutePos(a), h.absolutePos(b), false) == null, "замуровано, а путь есть");
            t.done();
        });
    }

    private static void around(GameTestHelper h, List<BlockPos> route, String why) {
        h.assertTrue(route.stream().noneMatch(p -> p.getX() == 7 && p.getZ() == 8), why + ": прошёл через дыру " + route);
        long off = route.stream().filter(p -> !gravelUnder(h, p)).count();
        h.assertTrue(off >= 1 && off <= 3 && gravelUnder(h, route.getLast()), why + ": после дыры не вернулся на дорогу " + route);
    }

    /** Живьём: идёт по дороге в таверну, на ходу дорогу перед ним сломали — обошёл и дошёл. */
    @GameTest(template = "empty", batch = "village_route_walk", timeoutTicks = 2600)
    public static void residentFollowsRoad(GameTestHelper h) {
        Town t = new Town(h, 1, NIGHT);
        for (int z = 4; z <= 13; z++) gravel(h, 1, z);
        for (int x = 1; x <= 14; x++) gravel(h, x, 13);
        List<BlockPos> steps = new ArrayList<>();
        boolean[] state = new boolean[2]; // идёт; сломали
        h.onEachTick(() -> {
            if (!state[0]) return;
            BlockPos at = local(h, t.first().blockPosition());
            if (steps.isEmpty() || !steps.getLast().equals(at)) steps.add(at);
            if (!state[1] && at.getZ() >= 12) {
                state[1] = true;
                h.setBlock(8, 0, 13, Blocks.AIR);
            }
        });
        t.start(1).thenWaitUntil(() -> h.assertTrue(t.first().isSleeping(), "не спит")).thenExecute(() -> {
            t.guest(new BlockPos(4, 1, 8)); // при игроке житель не переносится, а идёт
            t.path(new BlockPos(1, 1, 8));
            t.building("tavern", new BlockPos(13, 1, 12), new BlockPos(14, 3, 14));
            t.run("viva admin village building type tavern tavern");
            t.level.setDayTime(24000 + MEAL);
            state[0] = true;
        }).thenWaitUntil(() -> {
            Resident r = t.first();
            h.assertTrue(r.life().deed() == Deed.MEAL && r.life().there() && local(h, r.blockPosition()).getX() >= 12, "не дошёл до таверны: " + r.life().doing() + " " + local(h, r.blockPosition()));
        }).thenExecute(() -> {
            state[0] = false;
            h.assertTrue(state[1], "дорогу не успели сломать: " + steps);
            h.assertTrue(steps.stream().noneMatch(p -> p.getX() == 8 && p.getZ() == 13 && p.getY() < 1), "провалился в дыру: " + steps);
            long off = steps.stream().filter(p -> p.getX() > 3 && p.getX() < 11 && p.getZ() < 11).count();
            h.assertTrue(off == 0, "срезал мимо дороги: " + steps);
            t.done();
        });
    }

    // ---------------------------------------------------------------- здания

    /** Таверна отмечена, но без типа — ест у костра, как раньше; с типом — внутри неё; тип сняли — снова у костра. */
    @GameTest(template = "empty", batch = "village_route_tavern", timeoutTicks = 2600)
    public static void residentGoesToTypedBuilding(GameTestHelper h) {
        Town t = new Town(h, 1, NIGHT);
        h.setBlock(3, 1, 12, Blocks.CAMPFIRE);
        VillageLifeGameTests.hut(h, 9, 8);
        t.building("tavern", new BlockPos(9, 0, 8), new BlockPos(14, 5, 13));
        t.start(1).thenExecute(() -> {
            Population.spots.scanAll(t.level, h.absolutePos(new BlockPos(8, 1, 8)));
            t.level.setDayTime(24000 + MEAL);
        }).thenWaitUntil(() -> meal(t, false)).thenExecute(() -> {
            t.run("viva admin village building type tavern tavern");
            t.level.setDayTime(48000 + MEAL);
        }).thenIdle(30).thenWaitUntil(() -> meal(t, true)).thenExecute(() -> {
            t.run("viva admin village building type tavern none");
            t.level.setDayTime(72000 + MEAL);
        }).thenIdle(30).thenWaitUntil(() -> meal(t, false)).thenExecute(t::done);
    }

    private static void meal(Town t, boolean inside) {
        Resident r = t.first();
        BlockPos at = local(t.h, r.blockPosition());
        t.h.assertTrue(r.life().deed() == Deed.MEAL && r.life().there(), "не за едой: " + r.life().doing());
        boolean in = at.getX() > 9 && at.getX() < 14 && at.getZ() > 8 && at.getZ() < 13 && at.getY() == 1;
        t.h.assertTrue(inside ? in : at.distSqr(new BlockPos(3, 1, 12)) <= 12, (inside ? "не в таверне: " : "не у костра: ") + at);
    }

    /** До места не дойти — не стоит у стены: облачко, и он дома. */
    @GameTest(template = "empty", batch = "village_route_closed", timeoutTicks = 3000)
    public static void residentGivesUpAndGoesHome(GameTestHelper h) {
        Town t = new Town(h, 1, NIGHT);
        VillageLifeGameTests.hut(h, 9, 8);
        for (int y = 1; y <= 2; y++) h.setBlock(11, y, 8, Blocks.STONE); // двери нет
        t.building("tavern", new BlockPos(10, 1, 9), new BlockPos(13, 2, 12));
        t.run("viva admin village building type tavern tavern");
        t.start(1).thenWaitUntil(() -> h.assertTrue(t.first().isSleeping(), "не спит")).thenExecute(() -> {
            t.guest(new BlockPos(4, 1, 8));
            t.level.setDayTime(24000 + MEAL);
        }).thenWaitUntil(() -> h.assertTrue(t.first().life().deed() == Deed.MEAL && !t.first().life().there(), "не пошёл: " + t.first().life().doing()))
                .thenWaitUntil(() -> h.assertTrue(t.first().life().deed() == Deed.REST && t.first().life().there(), "не вернулся домой: " + t.first().life().doing()))
                .thenExecute(t::done);
    }

    /** Дом назначен — жилец переезжает в его кровать, прежний хозяин кровати — в свободную; дом убрали — всё остаётся. */
    @GameTest(template = "empty", batch = "village_route_home", timeoutTicks = 2400)
    public static void residentLivesInAssignedHouse(GameTestHelper h) {
        Town t = new Town(h, 2, NIGHT);
        ResidentData data = ResidentData.get(t.level.getServer());
        BlockPos in = h.absolutePos(new BlockPos(5, 1, 1)), out = h.absolutePos(new BlockPos(1, 1, 1));
        Resident[] who = new Resident[2]; // кто переедет; кто уступит
        t.start(2).thenExecute(() -> {
            for (Resident r : t.settle()) who[in.equals(data.entry(r.who()).bed) ? 1 : 0] = r;
            h.assertTrue(who[0] != null && who[1] != null, "кровати розданы не так");
            t.building("home", new BlockPos(4, 0, 0), new BlockPos(6, 4, 3));
            t.run("viva admin village building home home " + who[0].who());
            t.settle();
            h.assertTrue(out.equals(data.entry(who[0].who()).bed), "без типа жильцов не бывает");
            t.run("viva admin village building type home house");
            t.run("viva admin village building home home " + who[0].who());
            t.settle();
            h.assertTrue(in.equals(data.entry(who[0].who()).bed) && out.equals(data.entry(who[1].who()).bed), "не поменялись кроватями");
        }).thenWaitUntil(() -> {
            for (Resident r : who) h.assertTrue(r.isSleeping() && r.getSleepingPos().get().equals(data.entry(r.who()).bed), r.who() + " не спит в новой кровати: " + r.life().doing());
        }).thenExecute(() -> {
            t.run("viva admin village building remove home");
            t.settle();
            h.assertTrue(in.equals(data.entry(who[0].who()).bed), "дом убрали — переезжать незачем");
            t.done();
        });
    }

    // ---------------------------------------------------------------- мелочи

    /** Чанки включаются не сразу: без них команда path не увидит дорожку. */
    private static net.minecraft.gametest.framework.GameTestSequence loaded(Town t) {
        return t.h.startSequence().thenWaitUntil(() -> t.h.assertTrue(t.level.isPositionEntityTicking(t.h.absolutePos(new BlockPos(8, 1, 8))), "чанки не готовы"));
    }

    /** Место внутри теста. {@code h.relativePos} здесь не годится: даёт координаты с обратным знаком. */
    private static BlockPos local(GameTestHelper h, BlockPos at) {
        return at.subtract(h.absolutePos(BlockPos.ZERO));
    }

    private static void gravel(GameTestHelper h, int x, int z) {
        h.setBlock(x, 0, z, Blocks.GRAVEL);
    }

    private static void gravel(GameTestHelper h, int x1, int z1, int x2, int z2) {
        gravel(h, x1, z1);
        gravel(h, x2, z2);
    }

    private static boolean gravelUnder(GameTestHelper h, BlockPos at) {
        return h.getBlockState(at.below()).is(Blocks.GRAVEL);
    }

    private static List<BlockPos> route(Town t, BlockPos a, BlockPos b, boolean hurry) {
        List<BlockPos> r = Population.routes.now(t.level, t.h.absolutePos(a), t.h.absolutePos(b), hurry);
        t.h.assertTrue(r != null, "пути нет: " + a + " → " + b);
        return r.stream().map(p -> local(t.h, p)).toList();
    }
}
