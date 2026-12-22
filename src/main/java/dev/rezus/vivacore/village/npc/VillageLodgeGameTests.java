package dev.rezus.vivacore.village.npc;

import dev.rezus.vivacore.VivaCore;
import dev.rezus.vivacore.village.Reputation;
import dev.rezus.vivacore.village.npc.VillageLifeGameTests.Town;
import java.util.List;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.AfterBatch;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestSequence;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ButtonBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Р7: житель в доме игрока. «Дом-ловушка» — вход калиткой, коридор с тремя поворотами, раздвижная дверь Create, мастерская с пилой и
 * дробильным колесом прямо на пути, лестница с люком на второй этаж, там кровать (красная — у жильца любая); за стеной спавнер.
 * Дней по умолчанию — один, при VIVA_LODGE_DAYS=10 — десять.
 */
@GameTestHolder(VivaCore.MOD_ID)
@PrefixGameTestTemplate(false)
public final class VillageLodgeGameTests {
    private VillageLodgeGameTests() {}

    private static final int NIGHT = 17000;
    private static final BlockPos POINT = new BlockPos(2, 1, 3), GATE = new BlockPos(5, 1, 8), SLIDE = new BlockPos(10, 1, 10), SAW = new BlockPos(12, 1, 12),
            WHEEL = new BlockPos(8, 1, 13), LADDER = new BlockPos(14, 1, 14), HATCH = new BlockPos(14, 4, 14), BED = new BlockPos(7, 13, 7),
            UPSTAIRS = new BlockPos(10, 13, 10), STAIRS = new BlockPos(8, 7, 6), SPIRAL = new BlockPos(13, 12, 13), SPAWNER = new BlockPos(2, 1, 11), WALL = new BlockPos(8, 1, 7);

    @AfterBatch(batch = "village_lodge_live")
    public static void afterLive(ServerLevel level) {
        VillageLifeGameTests.after();
    }

    @AfterBatch(batch = "village_lodge_iron")
    public static void afterIron(ServerLevel level) {
        VillageLifeGameTests.after();
    }

    @AfterBatch(batch = "village_lodge_wall")
    public static void afterWall(ServerLevel level) {
        VillageLifeGameTests.after();
    }

    @AfterBatch(batch = "village_lodge_doors")
    public static void afterDoors(ServerLevel level) {
        VillageLifeGameTests.after();
    }

    @AfterBatch(batch = "village_lodge_jolt")
    public static void afterJolt(ServerLevel level) {
        VillageLifeGameTests.after();
    }

    /** Дом-ловушка: пробная прогулка проходит мимо пилы и колеса; житель живёт там дни подряд — ночует в своей кровати, без урона, не теряется. */
    @GameTest(template = "empty", batch = "village_lodge_live", timeoutTicks = 40000)
    public static void lodgerLivesInTrapHouse(GameTestHelper h) {
        int days = days();
        Town t = new Town(h, 1, NIGHT);
        trapHouse(t);
        String[] who = new String[1];
        float[] health = new float[1];
        String[] bad = new String[1];
        boolean[] gate = new boolean[1];
        GameTestSequence s = started(t).thenWaitUntil(() -> h.assertTrue(t.level.getBlockEntity(h.absolutePos(WHEEL))
                instanceof com.simibubi.create.content.kinetics.base.KineticBlockEntity k && k.getSpeed() != 0, "дробильное колесо стоит")).thenExecute(() -> {
            ServerPlayer p = owner(t);
            h.setBlock(GATE.above(), Blocks.OAK_PLANKS);
            h.assertTrue(PlayerHomes.mark(p, h.absolutePos(GATE)).key().equals("gate"), "низкую калитку приняли за вход");
            h.setBlock(GATE.above(), Blocks.AIR);
            PlayerHomes.Result marked = PlayerHomes.mark(p, h.absolutePos(GATE));
            h.assertTrue(marked.key().equals("marked"), "калитка — не вход: " + marked);
            PlayerHomes.Home home = PlayerHomes.homes(t.level.getServer()).marked(p.getUUID()).walls();
            h.assertTrue(home.inside(h.absolutePos(new BlockPos(12, 1, 14))) && home.inside(h.absolutePos(UPSTAIRS)), "мастерская за дверью и второй этаж — не дом");
            Resident r = t.first();
            who[0] = r.who();
            h.assertTrue(Population.lodge(t.level, r.who(), p.getUUID(), h.absolutePos(BED)).equals("done"), "не подселился");
            t.h.setBlock(1, 1, 1, Blocks.AIR); // деревенской кровати нет: спать есть где только в доме
            t.h.setBlock(1, 1, 2, Blocks.AIR);
            Population.quiet = true;
            Routes.Trial trial = Population.trial(t.level, r.who());
            h.assertTrue(trial != null && trial.ok(), "пробная прогулка не прошла: " + (trial == null ? null : trial.reason() + " " + trial.where()));
            List<BlockPos> way = trial.route();
            for (BlockPos c : way) {
                h.assertTrue(cheb(c, h.absolutePos(SAW)) > 1 && cheb(c, h.absolutePos(WHEEL)) > 1, "дорога у пилы или колеса: " + h.relativePos(c));
            }
            h.assertTrue(way.contains(h.absolutePos(GATE)) && way.contains(h.absolutePos(SLIDE)) && way.contains(h.absolutePos(LADDER.above())), "дорога не через калитку, дверь и лестницу");
            h.assertTrue(way.contains(h.absolutePos(STAIRS)) && way.contains(h.absolutePos(SPIRAL)), "дорога не по ступенькам и винтовой");
            health[0] = r.getHealth();
        });
        for (int d = 1; d <= days; d++) {
            long day = d * 24000L;
            // 23:00: у каждого свой сдвиг распорядка до двух часов, в 23 спят все
            s = s.thenExecute(() -> {
                peak = 0;
                t.level.setDayTime(day + NIGHT);
            })
                    .thenWaitUntil(() -> watch(t, who[0], bad, () -> h.assertTrue(r(t, who[0]).isSleeping()
                            && r(t, who[0]).getSleepingPos().orElse(BlockPos.ZERO).equals(h.absolutePos(BED)), "не спит в своей кровати: " + r(t, who[0]).life().doing()
                            + " " + h.relativePos(r(t, who[0]).blockPosition()))))
                    .thenExecute(() -> {
                        gate[0] = false;
                        t.level.setDayTime(day + 24000 + 6000); // 12:00 — днём в деревне (после личного дела, если оно дома)
                    })
                    .thenWaitUntil(() -> watch(t, who[0], bad, () -> {
                        Resident r = r(t, who[0]);
                        gate[0] |= r.blockPosition().equals(h.absolutePos(GATE));
                        h.assertTrue(!r.isSleeping() && !house(t, r.blockPosition()) && r.life().there(), "днём не вышел: " + r.life().doing() + " " + r.blockPosition());
                    }))
                    .thenExecute(() -> h.assertTrue(gate[0], "вышел не через калитку"))
                    .thenExecute(() -> {
                        Resident r = r(t, who[0]);
                        h.assertTrue(bad[0] == null, bad[0]);
                        h.assertTrue(r.getHealth() >= health[0] && r.life().jolts == 0, "получил урон: " + r.getHealth() + ", механизмы " + r.life().jolts);
                        h.assertTrue(r.life().lostTimes == 0, "не дошёл " + r.life().lostTimes + " раз");
                        VivaCore.LOGGER.info("Р7, дом-ловушка: день {} из {} прожит, нагрузка жителей до {} мс на тик, мобов у дома убрано {}", day / 24000, days, String.format(java.util.Locale.ROOT, "%.3f", peak), monsters);
                        var g = t.level.getBlockState(h.absolutePos(GATE)); // не getValue сразу: пропал блок — тест падает, а не сервер
                        var hatch = t.level.getBlockState(h.absolutePos(HATCH));
                        h.assertTrue(g.hasProperty(FenceGateBlock.OPEN) && !g.getValue(FenceGateBlock.OPEN), "калитку не закрыл: " + g + ", мобов у дома убрано " + monsters);
                        h.assertTrue(hatch.hasProperty(TrapDoorBlock.OPEN) && !hatch.getValue(TrapDoorBlock.OPEN), "люк не закрыл: " + hatch);
                    });
        }
        s.thenExecute(t::done);
    }

    /** Тот же дом, но в мастерскую — железная дверь, кнопка в коридоре: житель жмёт кнопку и туда, и обратно; дверь потом закрыта. */
    @GameTest(template = "empty", batch = "village_lodge_iron", timeoutTicks = 12000)
    public static void ironDoorWithButton(GameTestHelper h) {
        Town t = new Town(h, 1, NIGHT);
        trapHouse(t, true);
        String[] who = new String[1];
        started(t).thenExecute(() -> {
            ServerPlayer p = owner(t);
            h.assertTrue(PlayerHomes.mark(p, h.absolutePos(GATE)).key().equals("marked"), "дом не отмечен");
            Resident r = t.first();
            who[0] = r.who();
            h.assertTrue(Population.lodge(t.level, r.who(), p.getUUID(), h.absolutePos(BED)).equals("done"), "не подселился");
            t.h.setBlock(1, 1, 1, Blocks.AIR);
            t.h.setBlock(1, 1, 2, Blocks.AIR);
            Population.quiet = true;
            t.level.setDayTime(24000 + NIGHT);
        }).thenWaitUntil(() -> h.assertTrue(r(t, who[0]).isSleeping() && r(t, who[0]).getSleepingPos().orElse(BlockPos.ZERO).equals(h.absolutePos(BED)),
                "через железную дверь не дошёл: " + r(t, who[0]).life().doing() + " " + r(t, who[0]).blockPosition()))
                .thenExecute(() -> t.level.setDayTime(2 * 24000 + 6000))
                .thenWaitUntil(() -> h.assertTrue(!r(t, who[0]).isSleeping() && !house(t, r(t, who[0]).blockPosition()) && r(t, who[0]).life().there(),
                        "обратно через железную дверь не вышел: " + r(t, who[0]).life().doing() + " " + r(t, who[0]).blockPosition()))
                .thenWaitUntil(() -> h.assertFalse(t.level.getBlockState(h.absolutePos(SLIDE)).getValue(DoorBlock.OPEN), "железная дверь осталась открытой"))
                .thenExecute(() -> {
                    h.assertTrue(r(t, who[0]).life().lostTimes == 0 && r(t, who[0]).life().jolts == 0, "терялся или попал в механизм");
                    t.done();
                });
    }

    /** Стену ставят поперёк коридора, пока он идёт домой: ночует в таверне (или на площади), не ломает; стену убрали — следующей ночью снова дома. */
    @GameTest(template = "empty", batch = "village_lodge_wall", timeoutTicks = 12000)
    public static void wallAcrossTheWay(GameTestHelper h) {
        Town t = new Town(h, 1, NIGHT);
        trapHouse(t);
        String[] who = new String[1];
        started(t).thenExecute(() -> {
            ServerPlayer p = owner(t);
            h.assertTrue(PlayerHomes.mark(p, h.absolutePos(GATE)).key().equals("marked"), "дом не отмечен");
            Resident r = t.first();
            who[0] = r.who();
            h.assertTrue(Population.lodge(t.level, r.who(), p.getUUID(), h.absolutePos(BED)).equals("done"), "не подселился");
            t.h.setBlock(1, 1, 1, Blocks.AIR);
            t.h.setBlock(1, 1, 2, Blocks.AIR);
            Population.quiet = true;
            t.level.setDayTime(24000 + NIGHT);
        }).thenWaitUntil(() -> h.assertTrue(lodge(t).inside(r(t, who[0]).blockPosition()), "не дошёл до коридора: " + h.relativePos(r(t, who[0]).blockPosition()))).thenExecute(() -> {
            for (int y = 1; y <= 3; y++) h.setBlock(WALL.atY(y), Blocks.OAK_PLANKS);
            PlayerHomes.changed(t.level, h.absolutePos(WALL));
        }).thenWaitUntil(() -> watch(t, who[0], new String[1], () -> h.assertTrue(r(t, who[0]).life().exiled(t.level), "не понял, что дороги нет: " + r(t, who[0]).life().doing())))
                .thenWaitUntil(() -> h.assertTrue(!lodge(t).inside(r(t, who[0]).blockPosition()) && r(t, who[0]).life().there(),
                        "не ушёл ночевать в деревню: " + h.relativePos(r(t, who[0]).blockPosition())))
                .thenExecute(() -> {
                    h.assertTrue(t.level.getBlockState(h.absolutePos(WALL)).is(Blocks.OAK_PLANKS), "сломал стену");
                    for (int y = 1; y <= 3; y++) h.setBlock(WALL.atY(y), Blocks.AIR);
                    PlayerHomes.changed(t.level, h.absolutePos(WALL));
                })
                // объём дома пересчитывают раз в пять секунд: раньше этого он решил бы, что стена ещё стоит, и ночевал бы в таверне снова
                .thenWaitUntil(() -> h.assertTrue(lodge(t).inside(h.absolutePos(WALL)), "дом не пересчитан после сноса стены"))
                .thenExecute(() -> t.level.setDayTime(2 * 24000 + NIGHT))
                .thenWaitUntil(() -> h.assertTrue(r(t, who[0]).isSleeping() && r(t, who[0]).getSleepingPos().orElse(BlockPos.ZERO).equals(h.absolutePos(BED)),
                        "стену убрали, а домой не вернулся: " + r(t, who[0]).life().doing() + " " + h.relativePos(r(t, who[0]).blockPosition()) + clue(t, who[0])))
                .thenExecute(t::done);
    }

    /** Железная дверь: с кнопкой рядом — проход, без — «закрыто редстоуном». Пила в коридоре — «рядом опасно», низкий проход — «слишком низко». */
    @GameTest(template = "empty", batch = "village_lodge_doors", timeoutTicks = 600)
    public static void doorsAndTrialReasons(GameTestHelper h) {
        Town t = new Town(h, 0, NIGHT);
        h.startSequence().thenExecute(() -> {
            for (int x = 0; x < 16; x++) for (int z = 0; z < 16; z++) for (int y = 1; y <= 3; y++) h.setBlock(x, y, z, Blocks.STONE);
            for (int x = 1; x <= 14; x++) for (int y = 1; y <= 2; y++) h.setBlock(x, y, 8, Blocks.AIR);
            BlockState iron = Blocks.IRON_DOOR.defaultBlockState().setValue(DoorBlock.FACING, Direction.EAST);
            h.setBlock(7, 1, 8, iron);
            h.setBlock(7, 2, 8, iron.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER));
            BlockPos a = h.absolutePos(new BlockPos(2, 1, 8)), b = h.absolutePos(new BlockPos(13, 1, 8));
            Population.routes.forget();
            Routes.Trial locked = Population.routes.trial(t.level, a, b, null);
            h.assertTrue(!locked.ok() && locked.reason().equals("redstone"), "железная дверь без кнопки: " + locked.reason() + " " + locked.where());
            h.setBlock(6, 2, 8, Blocks.STONE_BUTTON.defaultBlockState().setValue(ButtonBlock.FACE, AttachFace.WALL).setValue(ButtonBlock.FACING, Direction.SOUTH));
            Routes.Trial open = Population.routes.trial(t.level, a, b, null);
            h.assertTrue(open.ok(), "с кнопкой не прошёл: " + open.reason() + " " + open.where());
            h.setBlock(10, 1, 8, block("create", "mechanical_saw"));
            Routes.Trial saw = Population.routes.trial(t.level, a, b, null);
            h.assertTrue(!saw.ok() && saw.reason().equals("danger") && h.absolutePos(new BlockPos(10, 1, 8)).equals(saw.where()), "пила: " + saw.reason() + " " + saw.where());
            h.setBlock(10, 1, 8, Blocks.AIR);
            h.setBlock(10, 2, 8, Blocks.STONE);
            Routes.Trial low = Population.routes.trial(t.level, a, b, null);
            h.assertTrue(!low.ok() && low.reason().equals("low"), "низко: " + low.reason() + " " + low.where());
            // ступенька вверх, а потолок над ней низкий (житель ростом 1,8): помеха видна на пробной прогулке; подняли потолок — проходит
            h.setBlock(10, 2, 8, Blocks.AIR);
            h.setBlock(11, 1, 8, Blocks.OAK_STAIRS.defaultBlockState().setValue(net.minecraft.world.level.block.StairBlock.FACING, Direction.EAST));
            for (int x = 12; x <= 14; x++) h.setBlock(x, 1, 8, Blocks.STONE);
            for (int x = 11; x <= 14; x++) h.setBlock(x, 3, 8, Blocks.AIR);
            BlockPos up = h.absolutePos(new BlockPos(13, 2, 8));
            Routes.Trial step = Population.routes.trial(t.level, a, up, null);
            h.assertTrue(!step.ok() && step.reason().equals("low") && h.absolutePos(new BlockPos(10, 3, 8)).equals(step.where()), "низкий потолок над ступенькой: " + step.reason() + " " + step.where());
            h.setBlock(10, 3, 8, Blocks.AIR);
            Routes.Trial raised = Population.routes.trial(t.level, a, up, null);
            h.assertTrue(raised.ok(), "потолок подняли, а не прошёл: " + raised.reason() + " " + raised.where());
            // лестница из плит: нижняя, потом верхняя
            h.setBlock(11, 1, 8, Blocks.OAK_SLAB);
            h.setBlock(12, 1, 8, Blocks.OAK_SLAB.defaultBlockState().setValue(net.minecraft.world.level.block.SlabBlock.TYPE, net.minecraft.world.level.block.state.properties.SlabType.TOP));
            Routes.Trial slabs = Population.routes.trial(t.level, a, up, null);
            h.assertTrue(slabs.ok(), "по плитам не прошёл: " + slabs.reason() + " " + slabs.where());
            h.assertTrue(Routes.ladder(Blocks.VINE.defaultBlockState()) && !Routes.ladder(Blocks.SCAFFOLDING.defaultBlockState()), "лестницы по тегу climbable");
            t.done();
        });
    }

    /** Удар механизма: урона нет, он у своей двери, место запомнено (туда дорога больше не ведёт), домой до утра не сидит. */
    @GameTest(template = "empty", batch = "village_lodge_jolt", timeoutTicks = 2000)
    public static void mechanismSendsToDoor(GameTestHelper h) {
        Town t = new Town(h, 1, NIGHT);
        trapHouse(t);
        started(t).thenExecute(() -> {
            ServerPlayer p = owner(t);
            h.assertTrue(PlayerHomes.mark(p, h.absolutePos(GATE)).key().equals("marked"), "дом не отмечен");
            Resident r = t.first();
            h.assertTrue(Population.lodge(t.level, r.who(), p.getUUID(), h.absolutePos(BED)).equals("done"), "не подселился");
            Population.quiet = true;
            BlockPos hit = h.absolutePos(new BlockPos(8, 1, 11)); // в стороне от дороги: иначе домой не пройти совсем
            r.teleportTo(hit.getX() + 0.5, hit.getY(), hit.getZ() + 0.5);
            float was = r.getHealth();
            var crush = t.level.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE)
                    .getHolderOrThrow(ResourceKey.create(Registries.DAMAGE_TYPE, ResourceLocation.fromNamespaceAndPath("create", "crush")));
            r.hurt(new DamageSource(crush), 4);
            PlayerHomes.Home home = lodge(t);
            h.assertTrue(r.getHealth() == was && r.life().jolts == 1, "урон прошёл: " + r.getHealth() + " из " + was);
            h.assertTrue(r.blockPosition().closerThan(home.door, 2.5), "не у двери: " + h.relativePos(r.blockPosition()));
            h.assertTrue(ResidentData.get(t.level.getServer()).entry(r.who()).home == 0, "отправлен домой до утра");
            h.assertTrue(ResidentData.get(t.level.getServer()).avoid.contains(hit.asLong()), "место не запомнено");
            Population.routes.forget();
            h.assertTrue(Population.routes.risky(t.level, hit), "место удара не считается опасным");
            Routes.Trial trial = Population.trial(t.level, r.who());
            h.assertTrue(trial != null && trial.ok(), "домой дороги нет: " + (trial == null ? null : trial.reason() + " " + trial.where()));
            t.done();
        });
    }

    // ---------------------------------------------------------------- дом-ловушка

    /**
     * Дом 11×11 в юго-восточном углу, четыре уровня: низ y1..3 → приставная лестница с люком → второй y5..7 → прямые ступеньки → третий y9..11 →
     * винтовая 2×2 (поворот на каждой ступеньке) → четвёртый y13..14, там кровать; крыша y15. Точка деревни — в северо-западном углу.
     */
    static void trapHouse(Town t) {
        trapHouse(t, false);
    }

    /** iron — вместо раздвижной двери железная, кнопка в коридоре рядом. */
    static void trapHouse(Town t, boolean iron) {
        GameTestHelper h = t.h;
        for (int x = 0; x < 16; x++) for (int z = 0; z < 16; z++) for (int y = 6; y <= 17; y++) h.setBlock(x, y, z, Blocks.AIR);
        for (int x = 5; x <= 15; x++) for (int z = 5; z <= 15; z++) for (int y = 1; y <= 15; y++) h.setBlock(x, y, z, Blocks.OAK_PLANKS);
        carve(h, 6, 8, 8, 8, 1, 3); // коридор: на восток,
        carve(h, 8, 6, 8, 7, 1, 3); // на север,
        carve(h, 9, 6, 10, 6, 1, 3); // на восток,
        carve(h, 10, 7, 10, 9, 1, 3); // на юг — к раздвижной двери
        carve(h, 7, 11, 14, 14, 1, 3); // мастерская
        carve(h, 6, 6, 14, 14, 5, 7); // второй этаж
        carve(h, 6, 6, 14, 14, 9, 11); // третий
        carve(h, 6, 6, 14, 14, 13, 14); // четвёртый
        // прямые ступеньки со второго на третий, вдоль z=6 на восток; в полу третьего над ними проём — голове есть место
        for (int i = 0; i < 4; i++) h.setBlock(7 + i, 5 + i, 6, Blocks.OAK_STAIRS.defaultBlockState().setValue(net.minecraft.world.level.block.StairBlock.FACING, Direction.EAST));
        carve(h, 7, 6, 9, 6, 8, 8);
        // винтовая 2×2 с третьего на четвёртый: каждая ступенька — поворот
        Direction[] turn = {Direction.EAST, Direction.SOUTH, Direction.WEST, Direction.WEST};
        BlockPos[] steps = {new BlockPos(12, 9, 12), new BlockPos(13, 10, 12), new BlockPos(13, 11, 13), new BlockPos(12, 12, 13)};
        for (int i = 0; i < 4; i++) h.setBlock(steps[i], Blocks.SPRUCE_STAIRS.defaultBlockState().setValue(net.minecraft.world.level.block.StairBlock.FACING, turn[i]));
        h.setBlock(12, 12, 12, Blocks.AIR);
        h.setBlock(13, 12, 12, Blocks.AIR);
        h.setBlock(13, 12, 13, Blocks.AIR);
        h.setBlock(GATE, Blocks.OAK_FENCE_GATE.defaultBlockState().setValue(FenceGateBlock.FACING, Direction.EAST));
        h.setBlock(GATE.above(), Blocks.AIR); // проём в два блока, внизу калитка
        BlockState slide = iron ? Blocks.IRON_DOOR.defaultBlockState() : block("create", "andesite_door").defaultBlockState();
        h.assertTrue(slide.getBlock() instanceof DoorBlock, "нет раздвижной двери Create");
        slide = slide.setValue(DoorBlock.FACING, Direction.SOUTH);
        h.setBlock(SLIDE, slide);
        h.setBlock(SLIDE.above(), slide.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER));
        if (iron) h.setBlock(SLIDE.north().above(), Blocks.STONE_BUTTON.defaultBlockState().setValue(ButtonBlock.FACE, AttachFace.WALL).setValue(ButtonBlock.FACING, Direction.EAST));
        h.setBlock(SAW, block("create", "mechanical_saw"));
        // колесо крутится: мотор сверху (житель обходит работающий механизм, а не стоящий)
        h.setBlock(WHEEL, block("create", "crushing_wheel").defaultBlockState().setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.AXIS, Direction.Axis.Y));
        h.setBlock(WHEEL.above(), com.simibubi.create.AllBlocks.CREATIVE_MOTOR.getDefaultState().setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.FACING, Direction.DOWN));
        for (int y = 1; y <= 3; y++) h.setBlock(LADDER.atY(y), Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.WEST));
        h.setBlock(HATCH, Blocks.OAK_TRAPDOOR.defaultBlockState().setValue(TrapDoorBlock.HALF, Half.TOP).setValue(TrapDoorBlock.FACING, Direction.NORTH));
        BlockState bed = Blocks.RED_BED.defaultBlockState().setValue(BedBlock.FACING, Direction.NORTH);
        h.setBlock(BED.south(), bed.setValue(BedBlock.PART, BedPart.FOOT));
        h.setBlock(BED, bed.setValue(BedBlock.PART, BedPart.HEAD));
        h.setBlock(SPAWNER, Blocks.SPAWNER);
        BlockPos point = h.absolutePos(POINT);
        t.run("viva admin village set " + point.getX() + " " + point.getY() + " " + point.getZ());
    }

    private static void carve(GameTestHelper h, int x0, int z0, int x1, int z1, int y0, int y1) {
        for (int x = x0; x <= x1; x++) for (int z = z0; z <= z1; z++) for (int y = y0; y <= y1; y++) h.setBlock(x, y, z, Blocks.AIR);
    }

    static Block block(String ns, String id) {
        Block b = BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath(ns, id));
        if (b == Blocks.AIR) throw new IllegalStateException("нет блока " + ns + ":" + id);
        return b;
    }

    /** Житель заселился. Чужие кровати рядом (дома прошлых тестов) могут дать второго — тест про первого. */
    private static GameTestSequence started(Town t) {
        return t.h.startSequence().thenWaitUntil(() -> t.h.assertTrue(!t.settle().isEmpty(), "никто не заселился"));
    }

    /** Хозяин: на втором этаже, смотрит на калитку, репутация на отметку дома. */
    private static ServerPlayer owner(Town t) {
        ServerPlayer p = t.guest(UPSTAIRS);
        Reputation.add(p, 60 - Reputation.get(p), "тест");
        p.lookAt(EntityAnchorArgument.Anchor.EYES, Vec3.atCenterOf(t.h.absolutePos(GATE)));
        return p;
    }

    /** Для разбора редкого сбоя: чья кровать, жилец ли ещё, сколько домов, изгнан ли сегодня. */
    private static String clue(Town t, String who) {
        ResidentData d = ResidentData.get(t.level.getServer());
        ResidentData.Entry e = d.entry(who);
        return " [кровать " + (e.bed == null ? null : t.h.relativePos(e.bed)) + ", дом " + e.lodge + ", домов " + PlayerHomes.homes(t.level.getServer()).walled().size()
                + ", изгнан " + r(t, who).life().exiled(t.level) + ", терялся " + r(t, who).life().lostTimes + ", тревога " + Population.alarm(t.level)
                + ", дома до " + e.home + ", сейчас " + t.level.getDayTime() + "]";
    }

    /** Внутри стен дома-ловушки (по плану, а не по отметке). */
    private static boolean house(Town t, BlockPos at) {
        BlockPos a = t.h.absolutePos(new BlockPos(5, 0, 5)), b = t.h.absolutePos(new BlockPos(15, 0, 15));
        return at.getX() >= Math.min(a.getX(), b.getX()) && at.getX() <= Math.max(a.getX(), b.getX()) && at.getZ() >= Math.min(a.getZ(), b.getZ()) && at.getZ() <= Math.max(a.getZ(), b.getZ());
    }

    private static PlayerHomes.Home lodge(Town t) {
        return PlayerHomes.homes(t.level.getServer()).walled().getFirst().walls();
    }

    private static Resident r(Town t, String who) {
        t.h.assertTrue(who != null, "житель не выбран: начало теста не прошло");
        Resident r = Population.find(t.level, who);
        t.h.assertTrue(r != null, "жителя нет");
        return r;
    }

    /** Самая большая нагрузка жителей за тест, мс на тик (сглаженная, как в отчёте). */
    private static double peak;

    /** Каждый тик: ближе запаса к пиле или колесу — запомнить; потом — сама проверка. */
    /** Сколько ночных мобов убрали у дома за тест: калитку однажды нашли воздухом — похоже на крипера (спавн мобов в тестовом мире включён). */
    private static int monsters;

    private static void watch(Town t, String who, String[] bad, Runnable check) {
        if (t.level.getGameTime() % 20 == 0) { // ночью у дома-ловушки появляются мобы, а дом игрока от взрывов деревня не бережёт
            for (var m : t.level.getEntitiesOfClass(net.minecraft.world.entity.Mob.class, new net.minecraft.world.phys.AABB(t.h.absolutePos(new BlockPos(8, 1, 8))).inflate(48),
                    x -> x instanceof net.minecraft.world.entity.monster.Enemy)) {
                m.discard();
                monsters++;
            }
        }
        Resident r = r(t, who);
        BlockPos at = r.blockPosition();
        peak = Math.max(peak, Population.load());
        if (bad[0] == null && (cheb(at, t.h.absolutePos(SAW)) <= 1 || cheb(at, t.h.absolutePos(WHEEL)) <= 1))
            bad[0] = "подошёл к механизму: " + at + " " + r.life().doing();
        check.run();
    }

    private static int cheb(BlockPos a, BlockPos b) {
        return Math.max(Math.abs(a.getX() - b.getX()), Math.max(Math.abs(a.getY() - b.getY()), Math.abs(a.getZ() - b.getZ())));
    }

    private static int days() {
        try {
            return Math.max(1, Integer.parseInt(System.getenv().getOrDefault("VIVA_LODGE_DAYS", "1")));
        } catch (NumberFormatException e) {
            return 1;
        }
    }
}
