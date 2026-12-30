package dev.rezus.vivacore.village.npc;

import dev.rezus.vivacore.VivaCore;
import dev.rezus.vivacore.gametest.TestPlayers;
import dev.rezus.vivacore.village.Elder;
import dev.rezus.vivacore.village.Marks;
import dev.rezus.vivacore.village.Reputation;
import dev.rezus.vivacore.village.ReputationData;
import dev.rezus.vivacore.village.VillageCats;
import dev.rezus.vivacore.village.VillageData;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.AfterBatch;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestSequence;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Cat;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * День жителей (Д1, часть 3.1): кровати, распорядок, тревога, урон, староста. Деревня одна на мир, поэтому у каждого теста с
 * ней — своя batch: параллельно они бы мешали друг другу.
 */
@GameTestHolder(VivaCore.MOD_ID)
@PrefixGameTestTemplate(false)
public final class VillageLifeGameTests {
    private VillageLifeGameTests() {}

    private static final int NIGHT = 17000, MEAL = 1300, WALK = 7300;

    /** Своя деревня 16×16 на время теста; прежняя возвращается в конце; тест упал — её вернёт {@link #after}. */
    static final class Town {
        final GameTestHelper h;
        final ServerLevel level;
        private final VillageData was;
        private final ResidentData wasResidents;
        private final ReputationData wasMarks;
        private final SmithData wasSmith;
        private final dev.rezus.vivacore.home.HomeData wasHomes;
        private final long time;
        private boolean closed;
        private ServerPlayer guest;

        Town(GameTestHelper h, int beds, int dayTime) {
            open = this;
            this.h = h;
            level = h.getLevel();
            was = VillageData.get(level.getServer());
            wasResidents = ResidentData.get(level.getServer());
            wasMarks = ReputationData.get(level.getServer());
            wasSmith = SmithData.get(level.getServer());
            wasHomes = dev.rezus.vivacore.home.HomeData.get(level.getServer());
            time = level.getDayTime();
            chunks(true);
            // мобы прежних тестов подняли бы тревогу, а снаряд в полёте разнёс бы дом
            for (Entity e : level.getEntities((Entity) null, new AABB(h.absolutePos(BlockPos.ZERO)).inflate(150), x -> x instanceof Enemy || x instanceof net.minecraft.world.entity.projectile.Projectile)) e.discard();
            sweep();
            // два слоя камня: гравий дорожек сверху не осыплется, даже если тест стоит на склоне или над пустотой
            // площадка шире шаблона: тесты прошлых пачек на тех же местах оставляют свои дома — убрать
            for (int x = 0; x < 16; x++) for (int z = 0; z < 16; z++) for (int y = -1; y <= 5; y++) h.setBlock(x, y, z, y <= 0 ? Blocks.STONE : Blocks.AIR);
            for (int i = 0; i < beds; i++) bed(1 + i * 4);
            level.getDataStorage().set(VillageData.ID, new VillageData());
            level.getDataStorage().set(ResidentData.ID, new ResidentData());
            level.getDataStorage().set(ReputationData.ID, new ReputationData());
            level.getDataStorage().set(SmithData.ID, new SmithData());
            level.getDataStorage().set(dev.rezus.vivacore.home.HomeData.ID, new dev.rezus.vivacore.home.HomeData());
            Population.reset();
            level.setDayTime(dayTime);
            BlockPos at = h.absolutePos(new BlockPos(8, 1, 8));
            run("viva admin village set " + text(at));
        }

        /** Постройки прежних тестов вокруг: их кровати, прилавки и крыши жители принимают за свои (от этого тесты падали через раз). */
        private void sweep() {
            int r = ResidentConfig.get(ResidentConfig.RADIUS) + 8;
            BlockPos o = h.absolutePos(new BlockPos(8, 1, 8));
            BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
            for (int cx = o.getX() - r >> 4; cx <= o.getX() + r >> 4; cx++) for (int cz = o.getZ() - r >> 4; cz <= o.getZ() + r >> 4; cz++) {
                var chunk = level.getChunk(cx, cz);
                int top = Math.min(o.getY() + 40, chunk.getHighestFilledSectionIndex() < 0 ? o.getY() - 1
                        : level.getSectionYFromSectionIndex(chunk.getHighestFilledSectionIndex()) * 16 + 15);
                for (int y = top; y >= o.getY(); y--) for (int x = 0; x < 16; x++) for (int z = 0; z < 16; z++) {
                    if (!chunk.getBlockState(m.set(cx * 16 + x, y, cz * 16 + z)).isAir()) level.setBlock(m, Blocks.AIR.defaultBlockState(), 2 | 16 | 32);
                }
            }
        }

        void bed(int x) {
            var bed = Blocks.LIGHT_GRAY_BED.defaultBlockState().setValue(BedBlock.FACING, Direction.NORTH);
            h.setBlock(new BlockPos(x, 1, 2), bed.setValue(BedBlock.PART, BedPart.FOOT));
            h.setBlock(new BlockPos(x, 1, 1), bed.setValue(BedBlock.PART, BedPart.HEAD));
        }

        /** Чанки включаются не сразу, а тестовый сервер тикает быстрее, чем они грузятся, — ждём, пока заселятся; отсюда и запас в timeoutTicks. */
        GameTestSequence start(int residents) {
            return h.startSequence().thenWaitUntil(() -> h.assertTrue(settle().size() == residents, "заселились не все: " + settle().size() + " из " + residents + ", чанк активен: " + level.isPositionEntityTicking(h.absolutePos(new BlockPos(1, 1, 1)))
                    + ", кроватей найдено: " + Population.beds(level, h.absolutePos(new BlockPos(8, 1, 8))).size()));
        }

        /** Первый житель. Нет его — тест падает сам, а не роняет сервер исключением в тике. */
        Resident first() {
            List<Resident> all = settle();
            h.assertTrue(!all.isEmpty(), "жителей нет");
            return all.get(0);
        }

        /** Расселить сейчас, не дожидаясь пяти секунд. */
        List<Resident> settle() {
            Population.settle(level, VillageData.get(level.getServer()).point());
            List<Resident> out = new ArrayList<>();
            for (String who : Residents.ids()) {
                Resident r = Population.find(level, who);
                if (r != null) out.add(r);
            }
            return out;
        }

        private void chunks(boolean on) {
            ChunkPos c = new ChunkPos(h.absolutePos(BlockPos.ZERO));
            for (int x = -1; x <= 2; x++) for (int z = -1; z <= 2; z++) level.setChunkForced(c.x + x, c.z + z, on);
        }

        void close() {
            if (closed) return;
            closed = true;
            Population.clear(level);
            Entity elder = Elder.entity(level.getServer());
            if (elder != null) elder.discard();
            level.getDataStorage().set(VillageData.ID, was);
            level.getDataStorage().set(ResidentData.ID, wasResidents);
            level.getDataStorage().set(ReputationData.ID, wasMarks);
            level.getDataStorage().set(SmithData.ID, wasSmith);
            level.getDataStorage().set(dev.rezus.vivacore.home.HomeData.ID, wasHomes);
            Population.reset();
            Life.visitSeconds = 0;
            level.setDayTime(time);
            chunks(false);
            if (guest != null) level.players().remove(guest);
            open = null;
        }

        /** Тестовый игрок сам в мир не входит; здесь он должен быть в списке игроков. */
        ServerPlayer guest(BlockPos at) {
            guest = TestPlayers.player(h, at);
            guest.setGameMode(GameType.SURVIVAL);
            level.players().add(guest);
            return guest;
        }

        /** Свой игрок (например, с записью сообщений) вместо тестового. */
        ServerPlayer guest(ServerPlayer p) {
            guest = p;
            guest.setGameMode(GameType.SURVIVAL);
            level.players().add(guest);
            return guest;
        }

        void run(String command) {
            level.getServer().getCommands().performPrefixedCommand(level.getServer().createCommandSourceStack().withSuppressedOutput(), command);
        }

        private static String text(BlockPos at) {
            return at.getX() + " " + at.getY() + " " + at.getZ();
        }

        void building(String name, BlockPos a, BlockPos b) {
            run("viva admin village building " + text(h.absolutePos(a)) + " " + text(h.absolutePos(b)) + " " + name);
        }

        /** Отметить дорожку под этим местом командой: гость встаёт сюда и смотрит под ноги. */
        void path(BlockPos at) {
            BlockPos p = h.absolutePos(at);
            var back = guest.position();
            guest.moveTo(p.getX() + 0.5, p.getY(), p.getZ() + 0.5, 0, 90);
            int before = Marks.roads(level.getServer());
            level.getServer().getCommands().performPrefixedCommand(guest.createCommandSourceStack().withPermission(4).withSuppressedOutput(), "viva admin village path");
            guest.moveTo(back.x, back.y, back.z, 0, 0);
            h.assertTrue(Marks.roads(level.getServer()) > before, "дорожка не отметилась: " + at);
        }

        void done() {
            close();
            h.succeed();
        }
    }

    private static Town open;

    /** Дом 6×6 с крышей и дверью к востоку от угла: внутри 4×4, пол — пол деревни. */
    static void hut(GameTestHelper h, int x0, int z0) {
        for (int x = 0; x < 6; x++) for (int z = 0; z < 6; z++) {
            boolean wall = x == 0 || z == 0 || x == 5 || z == 5;
            for (int y = 1; y <= 3; y++) h.setBlock(x0 + x, y, z0 + z, y == 3 || wall ? Blocks.OAK_PLANKS : Blocks.AIR);
        }
        door(h, new BlockPos(x0 + 2, 1, z0));
    }

    static void door(GameTestHelper h, BlockPos at) {
        BlockState d = Blocks.OAK_DOOR.defaultBlockState();
        h.setBlock(at.above(), Blocks.AIR);
        h.setBlock(at, d);
        h.setBlock(at.above(), d.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER));
    }

    static void after() {
        if (open != null) open.close();
    }

    @AfterBatch(batch = "village_life_beds")
    public static void afterBeds(ServerLevel level) {
        after();
    }

    @AfterBatch(batch = "village_life_busy")
    public static void afterBusy(ServerLevel level) {
        after();
    }

    @AfterBatch(batch = "village_life_rush")
    public static void afterRush(ServerLevel level) {
        after();
    }

    @AfterBatch(batch = "village_life_hurt")
    public static void afterHurt(ServerLevel level) {
        after();
    }

    @AfterBatch(batch = "village_life_alarm")
    public static void afterAlarm(ServerLevel level) {
        after();
    }

    @AfterBatch(batch = "village_life_walks")
    public static void afterWalks(ServerLevel level) {
        after();
    }

    @AfterBatch(batch = "village_life_save")
    public static void afterSave(ServerLevel level) {
        after();
    }

    // ---------------------------------------------------------------- без деревни

    /** Час по времени мира, сдвиг жителя, ночь через полночь и смена личного дела. */
    @GameTest(template = "empty", batch = "residents")
    public static void scheduleFollowsClock(GameTestHelper h) {
        Schedule.Slot[] want = {Schedule.Slot.EXERCISE, Schedule.Slot.MEAL, Schedule.Slot.PERSONAL, Schedule.Slot.PERSONAL, Schedule.Slot.PERSONAL, Schedule.Slot.SHOP,
                Schedule.Slot.MEAL, Schedule.Slot.WALK, Schedule.Slot.WALK, Schedule.Slot.PERSONAL, Schedule.Slot.PERSONAL, Schedule.Slot.PERSONAL, Schedule.Slot.MEAL,
                Schedule.Slot.EVENING, Schedule.Slot.SLEEP, Schedule.Slot.SLEEP};
        for (int i = 0; i < 24; i++) {
            Schedule.Slot s = now(48000 + i * 1000L + 10, 0).slot(), w = i < want.length ? want[i] : Schedule.Slot.SLEEP;
            h.assertTrue(s == w, (i + 6) % 24 + " ч: " + s + ", а надо " + w);
        }
        h.assertTrue(now(48900, -20).slot() == Schedule.Slot.MEAL && now(48900, 20).slot() == Schedule.Slot.EXERCISE, "сдвиг −20 минут — раньше всех, +20 — позже");
        h.assertTrue(now(48000 + 17900, 0).key() == now(48000 + 18100, 0).key(), "в полночь сон не начинается заново");
        h.assertTrue(now(48000 + 2100, 0).key() != now(48000 + 3600, 0).key(), "через 90 минут — новое личное дело");
        h.assertTrue(now(48000 + 2100, 0).late() == 100, "опоздание " + now(48000 + 2100, 0).late());
        h.succeed();
    }

    private static Schedule.Now now(long time, int shift) {
        return Schedule.now(time, shift, ResidentConfig.DAY, 90);
    }

    /** У каждого не меньше восьми личных дел, недавние не повторяются, часы соблюдаются. */
    @GameTest(template = "empty", batch = "residents")
    public static void choresVary(GameTestHelper h) {
        for (String who : Residents.ids()) {
            ResidentFile f = Residents.file(who);
            h.assertTrue(f.personal().size() >= 8, who + ": личных дел " + f.personal().size());
            List<Deed> last = new ArrayList<>();
            for (int i = 0; i < 200; i++) {
                Deed d = f.pick(who, i, 9, last);
                h.assertTrue(d != null && !last.contains(d), who + ": повтор или пусто — " + d);
                h.assertTrue(d != Deed.STARGAZING && d != Deed.NAP, who + ": в 9 утра " + d);
                h.assertTrue(d == f.pick(who, i, 9, last), who + ": один отрезок — одно дело");
                f.remember(last, d);
            }
        }
        h.succeed();
    }

    /** Кузнец куёт: в среднем не меньше полутора раз в день и ни разу два дня подряд без наковальни; считать в чужой дом не ходит. */
    @GameTest(template = "empty", batch = "residents")
    public static void smithForges(GameTestHelper h) {
        ResidentFile f = Residents.file(Smith.ID);
        List<Deed> last = new ArrayList<>();
        int forged = 0, idle = 0;
        for (long day = 0; day < 200; day++) {
            int before = forged;
            for (int hour = 0; hour < 24; hour++) for (int half = 0; half < 1000; half += 500) {
                Schedule.Now now = now(day * 24000 + hour * 1000 + half, f.shift());
                if (now.slot() != Schedule.Slot.PERSONAL || now.late() >= 500) continue; // начало каждого отрезка
                Deed d = f.pick(Smith.ID, now.key(), now.hour(), last);
                h.assertTrue(d != Deed.COUNTING, "кузнец ушёл считать");
                f.remember(last, d);
                if (d == Deed.FORGING) forged++;
            }
            idle = forged == before ? idle + 1 : 0;
            h.assertTrue(idle < 2, "день " + day + ": второй день не куёт");
        }
        h.assertTrue(forged >= 300, "за 200 дней ковал раз: " + forged);
        h.succeed();
    }

    // ---------------------------------------------------------------- деревня

    /** Кроватей две — жителей двое; ночью спят в своих, утром встают; сломали кровать — теряют её и находят новую. */
    @GameTest(template = "empty", batch = "village_life_beds", timeoutTicks = 2000)
    public static void residentsSleepInTheirBeds(GameTestHelper h) {
        Town t = new Town(h, 2, NIGHT);
        ResidentData data = ResidentData.get(t.level.getServer());
        t.start(2).thenIdle(110).thenWaitUntil(() -> {
            List<Resident> all = t.settle();
            h.assertTrue(all.size() == 2, "кроватей две, жителей " + all.size());
            for (Resident r : all) h.assertTrue(r.isSleeping() && r.getSleepingPos().get().equals(data.entry(r.who()).bed), r.who() + " не спит в своей кровати: " + r.life().doing());
        }).thenExecute(() -> {
            List<Resident> all = t.settle();
            h.assertFalse(all.get(0).getSleepingPos().equals(all.get(1).getSleepingPos()), "двое в одной кровати");
            t.level.setDayTime(24000 + MEAL);
        }).thenWaitUntil(() -> {
            for (Resident r : t.settle()) h.assertTrue(!r.isSleeping() && r.life().deed() == Deed.MEAL && r.life().there(), r.who() + " не за завтраком: " + r.life().doing());
        }).thenExecute(() -> {
            Resident a = t.first();
            BlockPos bed = data.entry(a.who()).bed;
            h.assertFalse(t.level.getBlockState(bed).getValue(BedBlock.OCCUPIED), "встал, а кровать занята");
            t.level.destroyBlock(bed, false);
            t.settle();
            h.assertTrue(data.entry(a.who()).bed == null && !a.isRemoved(), "кровати нет, житель остался");
            t.bed(9);
            t.settle();
            h.assertTrue(h.absolutePos(new BlockPos(9, 1, 1)).equals(data.entry(a.who()).bed), "новая кровать досталась ему, а не третьему");
            t.done();
        });
    }

    /** В кровати кто-то есть — житель ждёт рядом; освободилась — ложится. */
    @GameTest(template = "empty", batch = "village_life_busy", timeoutTicks = 1800)
    public static void residentWaitsForBed(GameTestHelper h) {
        Town t = new Town(h, 1, NIGHT);
        var guest = h.spawnWithNoFreeWill(EntityType.VILLAGER, new BlockPos(3, 1, 3));
        guest.startSleeping(h.absolutePos(new BlockPos(1, 1, 1)));
        t.start(1).thenIdle(100).thenExecute(() -> {
            Resident r = t.first();
            h.assertTrue(guest.isSleeping() && !r.isSleeping() && r.life().there() && r.distanceToSqr(guest) < 25, "должен стоять рядом: " + r.life().doing());
            guest.discard();
        }).thenWaitUntil(() -> h.assertTrue(t.first().isSleeping(), "кровать свободна, а он не лёг")).thenExecute(t::done);
    }

    /** Время бежит — нового дела не начинают; остановилось — делают то, что по часам. */
    @GameTest(template = "empty", batch = "village_life_rush", timeoutTicks = 1900)
    public static void residentIgnoresRushingTime(GameTestHelper h) {
        Town t = new Town(h, 1, 0);
        boolean[] run = {false};
        h.onEachTick(() -> {
            if (run[0]) t.level.setDayTime(t.level.getDayTime() + 50);
        });
        t.start(1).thenWaitUntil(() -> h.assertTrue(t.first().life().deed() == Deed.EXERCISE, "не зарядка: " + t.first().life().doing()))
                .thenExecute(() -> run[0] = true).thenIdle(100).thenExecute(() -> {
                    Resident r = t.first();
                    h.assertTrue(Population.rushing(), "бег времени не замечен");
                    h.assertTrue(r.life().deed() == Deed.EXERCISE || r.life().deed() == Deed.MEAL, "начал новое дело на бегу: " + r.life().doing());
                    run[0] = false;
                    t.level.setDayTime(24000 + NIGHT);
                }).thenWaitUntil(() -> h.assertTrue(t.first().isSleeping(), "время встало, ночь, а он не спит: " + t.first().life().doing())).thenExecute(t::done);
    }

    /** 30 урона — дома до утра; утром снова за делами. */
    @GameTest(template = "empty", batch = "village_life_hurt", timeoutTicks = 2000)
    public static void hurtResidentStaysHome(GameTestHelper h) {
        Town t = new Town(h, 1, WALK);
        t.start(1).thenWaitUntil(() -> h.assertTrue(t.first().life().deed() == Deed.WALK, "не гуляет: " + t.first().life().doing())).thenExecute(() -> {
            Resident r = t.first();
            r.hurt(t.level.damageSources().generic(), 40);
            h.assertTrue(r.isAlive() && r.getHealth() == r.getMaxHealth(), "житель бессмертен");
            h.assertTrue(r.blockPosition().distSqr(Population.home(t.level, r.who())) < 3, "не дома: " + r.blockPosition());
        }).thenIdle(100).thenExecute(() -> {
            Resident r = t.first();
            h.assertTrue(r.life().deed() == Deed.REST && r.life().there(), "должен сидеть дома: " + r.life().doing());
            t.level.setDayTime(24000 + WALK);
        }).thenWaitUntil(() -> h.assertTrue(t.first().life().deed() == Deed.WALK, "утро прошло, а он дома: " + t.first().life().doing())).thenExecute(t::done);
    }

    /** Враг в деревне — все дома, удар игрока ничего не стоит; без тревоги стоит. Враг ушёл — снова за делами. */
    @GameTest(template = "empty", batch = "village_life_alarm", timeoutTicks = 2400)
    public static void residentsHideFromEnemies(GameTestHelper h) {
        Town t = new Town(h, 1, WALK);
        ServerPlayer p = TestPlayers.player(h, new BlockPos(14, 1, 14));
        p.setGameMode(GameType.SURVIVAL);
        var zombie = h.spawnWithNoFreeWill(EntityType.HUSK, new BlockPos(13, 1, 5));
        int before = Reputation.get(p);
        t.start(1).thenWaitUntil(() -> h.assertTrue(t.first().life().deed() == Deed.REST && t.first().life().there(), "не спрятался: " + t.first().life().doing())).thenExecute(() -> {
            t.first().hurt(t.level.damageSources().playerAttack(p), 5);
            h.assertTrue(Reputation.get(p) == before, "случайный удар при тревоге снизил репутацию");
            zombie.discard();
            // машина ОРИОНа — не Enemy, но прячутся и от неё; отключённая не страшна
            var drone = (dev.rezus.vivacore.army.OrionMachine) h.spawn(dev.rezus.vivacore.army.ArmyEntities.type(dev.rezus.vivacore.army.MachineType.INFANTRY_LIGHT), new BlockPos(13, 1, 5));
            h.assertTrue(Population.danger(t.level, VillageData.get(t.level.getServer()).point()), "машину ОРИОНа не заметили");
            drone.discard();
        }).thenWaitUntil(() -> h.assertTrue(t.first().life().deed() == Deed.WALK, "врага нет, а он прячется: " + t.first().life().doing())).thenExecute(() -> {
            t.first().hurt(t.level.damageSources().playerAttack(p), 5);
            h.assertTrue(before == 0 || Reputation.get(p) < before, "удар без тревоги репутацию снижает");
            t.done();
        });
    }

    /** Староста: незнакомого ждёт на месте, со знакомым гуляет, но в разговоре не уходит; старый кот становится жителем; кот ведёт к нему самому. */
    @GameTest(template = "empty", batch = "village_life_walks", timeoutTicks = 2200)
    public static void elderWalksWhenKnown(GameTestHelper h) {
        Town t = new Town(h, 0, WALK);
        ServerPlayer p = t.guest(new BlockPos(3, 1, 3));
        t.level.getServer().getCommands().performPrefixedCommand(p.createCommandSourceStack().withPermission(4).withSuppressedOutput(), "viva admin elder place");
        h.assertTrue(Elder.entity(t.level.getServer()) instanceof Resident r && r.who().equals("elder") && VillageCats.isVillageCat(r), "староста — житель");
        Resident elder = (Resident) Elder.entity(t.level.getServer());
        BlockPos home = Elder.home(t.level.getServer());
        // тот же староста, каким он лежит в старом мире
        Cat old = EntityType.CAT.create(t.level);
        old.setUUID(elder.getUUID());
        old.setPos(elder.position());
        old.addTag(Elder.TAG);
        old.setNoAi(true);
        elder.discard();
        h.assertTrue(t.level.addFreshEntity(old), "прежний староста загрузился");
        h.startSequence().thenWaitUntil(() -> h.assertTrue(Elder.entity(t.level.getServer()) instanceof Resident, "старый кот не стал жителем")).thenIdle(60).thenExecute(() -> {
            Resident r = (Resident) Elder.entity(t.level.getServer());
            h.assertTrue(old.isRemoved() && home.equals(Elder.home(t.level.getServer())), "место прежнее, кота нет");
            h.assertTrue(r.life().deed() == Deed.WAIT && r.life().there(), "незнакомого ждёт на месте: " + r.life().doing());
            p.interactOn(r, net.minecraft.world.InteractionHand.MAIN_HAND);
            h.assertFalse(Elder.awaited(t.level.getServer()), "теперь знакомы");
        }).thenIdle(60).thenExecute(() -> {
            Resident r = (Resident) Elder.entity(t.level.getServer());
            h.assertTrue(r.life().deed() == Deed.WAIT && r.blockPosition().distSqr(home) < 4, "ушёл посреди разговора: " + r.life().doing());
            p.teleportTo(h.absolutePos(new BlockPos(14, 1, 14)).getX(), p.getY(), h.absolutePos(new BlockPos(14, 1, 14)).getZ());
        }).thenWaitUntil(() -> {
            Resident r = (Resident) Elder.entity(t.level.getServer());
            h.assertTrue(r.life().deed() == Deed.WALK && r.blockPosition().distSqr(home) > 4, "не гуляет: " + r.life().doing() + " " + r.blockPosition());
        }).thenExecute(t::done);
    }

    /** Файлы мира: кровать, сущность и «дома до утра» переживают перезапуск; двойник из старого чанка не появится. */
    @GameTest(template = "empty", batch = "village_life_save", timeoutTicks = 1600)
    public static void residentHasNoDouble(GameTestHelper h) {
        Town t = new Town(h, 1, WALK);
        t.start(1).thenExecute(() -> {
            Resident r = t.first();
            ResidentData data = ResidentData.get(t.level.getServer());
            data.entry(r.who()).home = 77;
            ResidentData copy = ResidentData.load(data.save(new net.minecraft.nbt.CompoundTag(), t.level.registryAccess()), t.level.registryAccess());
            ResidentData.Entry e = copy.entry(r.who());
            h.assertTrue(r.getUUID().equals(e.uuid) && data.entry(r.who()).bed.equals(e.bed) && e.home == 77, "сохранилось не всё");
            Resident twin = Residents.create(t.level, r.who(), r.position(), 0);
            VillageCats.resident(twin, r.blockPosition());
            h.assertFalse(t.level.addFreshEntity(twin), "появился двойник");
            t.done();
        });
    }
}
