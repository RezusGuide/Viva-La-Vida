package dev.rezus.vivacore.army;

import dev.rezus.vivacore.VivaConfig;
import dev.rezus.vivacore.VivaCore;
import dev.rezus.vivacore.gametest.TestPlayers;
import dev.rezus.vivacore.orion.block.OrionBlocks;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.monster.Vindicator;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Разведка и угроза армии: дрон-наводчик, сейсмодатчик, агро на дальнего стрелка, осада подземного игрока, вертолёт-босс,
 * споры заражения против летунов, тег радаров. Номера в «09 Тесты» нет.
 */
@GameTestHolder(VivaCore.MOD_ID)
@PrefixGameTestTemplate(false)
public final class IntelGameTests {
    private static final String AREA = "wheels";
    private static final TagKey<EntityType<?>> RADAR_HOSTILE = TagKey.create(Registries.ENTITY_TYPE,
            ResourceLocation.fromNamespaceAndPath("create_radar", "radar_hostile"));

    private IntelGameTests() {}

    private static OrionMachine machine(GameTestHelper h, MachineType t, BlockPos rel, boolean ai) {
        OrionMachine m = ArmyEntities.type(t).spawn(h.getLevel(), h.absolutePos(rel), MobSpawnType.SPAWN_EGG);
        h.assertTrue(m != null, t.id + " появился");
        m.setNoAi(!ai);
        return m;
    }

    private static ServerPlayer survivor(GameTestHelper h, BlockPos rel) {
        ServerPlayer p = TestPlayers.player(h, rel);
        p.setGameMode(GameType.SURVIVAL);
        return p;
    }

    /** Радары Create видят все машины как враждебные (тег create_radar:radar_hostile) — можно наводить оружие. */
    @GameTest(template = AREA, batch = "intel_radar")
    public static void radarSeesEveryMachine(GameTestHelper h) {
        for (MachineType t : MachineType.values()) {
            h.assertTrue(ArmyEntities.type(t).is(RADAR_HOSTILE), t.id + ": нет в create_radar:radar_hostile");
        }
        h.succeed();
    }

    /** Наводчик висит выше удара мечом с прыжка с двух блоков (≥ 7,9) и сообщает машинам, где игрок. */
    @GameTest(template = AREA, batch = "intel_spotter")
    public static void spotterHoversAndMarks(GameTestHelper h) {
        ServerPlayer p = survivor(h, new BlockPos(6, 1, 7));
        Vec3 point = SpotterDrone.hoverPoint(h.getLevel(), p, 0);
        h.assertTrue(point.y - p.getY() >= 7.9, "высота над игроком: " + (point.y - p.getY()));
        // крыша над игроком — висит над крышей
        for (int x = 4; x <= 8; x++) for (int z = 5; z <= 9; z++) h.setBlock(new BlockPos(x, 4, z), Blocks.STONE);
        Vec3 roofed = SpotterDrone.hoverPoint(h.getLevel(), p, 0);
        h.assertTrue(roofed.y >= h.absolutePos(new BlockPos(6, 5, 7)).getY() + VivaConfig.spotterHover() - 0.01,
                "под крышей — над крышей: " + roofed.y);

        SpotterDrone d = (SpotterDrone) machine(h, MachineType.SPOTTER_DRONE, new BlockPos(6, 7, 7), false);
        d.watch(p);
        OrionMachine m = machine(h, MachineType.INFANTRY_LIGHT, new BlockPos(1, 1, 1), true); // NoAi-машинам не сообщают
        h.assertFalse(m.isMarked(p), "до наводки не знает");
        h.assertTrue(d.share(h.getLevel(), p) >= 1, "наводчик сообщил");
        h.assertTrue(m.isMarked(p) && m.getTarget() == p, "машина знает, где игрок: " + m.getTarget());
        d.discard();
        m.discard();
        h.succeed();
    }

    /** Сейсмодатчик: игрок под землёй в радиусе — машины знают, где он; на поверхности — нет. */
    @GameTest(template = AREA, batch = "intel_seismic")
    public static void seismicHearsUnderground(GameTestHelper h) {
        ServerPlayer p = survivor(h, new BlockPos(6, 1, 7));
        OrionMachine m = machine(h, MachineType.INFANTRY_LIGHT, new BlockPos(1, 1, 1), true);
        BlockPos sensor = h.absolutePos(new BlockPos(10, 1, 1));
        h.getLevel().setBlockAndUpdate(sensor, OrionBlocks.SEISMIC_SENSOR.get().defaultBlockState());
        h.assertTrue(Seismic.data(h.getLevel()).sensors().contains(sensor), "датчик учтён");
        boolean under = Waves.isUnderground(p);
        if (!under) {
            h.assertTrue(Seismic.listen(h.getLevel(), sensor, List.of(p)) == 0, "на поверхности не слышит");
            for (int x = 3; x <= 9; x++) for (int z = 4; z <= 10; z++) for (int y = 4; y <= 6; y++) h.setBlock(new BlockPos(x, y, z), Blocks.STONE);
        }
        h.assertTrue(Waves.isUnderground(p), "игрок под землёй");
        h.assertTrue(Seismic.listen(h.getLevel(), sensor, List.of(p)) == 1, "слышит под землёй");
        h.assertTrue(m.isMarked(p), "машина знает, где игрок");
        h.getLevel().setBlockAndUpdate(sensor, Blocks.AIR.defaultBlockState());
        h.assertFalse(Seismic.data(h.getLevel()).sensors().contains(sensor), "сломанный датчик забыт");
        m.discard();
        h.succeed();
    }

    /** Агро: машину ударили издалека и не на виду — она и союзники рядом запоминают стрелка и держат его целью. */
    @GameTest(template = AREA, batch = "intel_far_aggro")
    public static void farAttackerIsMarked(GameTestHelper h) {
        ServerPlayer p = survivor(h, new BlockPos(11, 1, 13));
        OrionMachine a = machine(h, MachineType.INFANTRY_LIGHT, new BlockPos(1, 1, 1), true);
        OrionMachine b = machine(h, MachineType.INFANTRY_HEAVY, new BlockPos(2, 1, 1), true);
        for (int y = 1; y <= 3; y++) for (int x = 0; x <= 11; x++) h.setBlock(new BlockPos(x, y, 5), Blocks.STONE);
        h.assertFalse(a.hasLineOfSight(p), "стрелок за стеной");
        a.hurt(a.damageSources().playerAttack(p), 1f);
        h.assertTrue(a.isMarked(p) && a.getTarget() == p, "раненая машина знает стрелка");
        h.assertTrue(b.isMarked(p), "союзник тоже знает");
        a.discard();
        b.discard();
        h.succeed();
    }

    /** Осада: цель под машиной в закрытой яме — заряд вниз, машина отходит; путь открыт — заряда нет. */
    @GameTest(template = AREA, batch = "intel_siege")
    public static void siegePlantsDown(GameTestHelper h) {
        var rules = h.getLevel().getGameRules();
        boolean was = rules.getBoolean(ArmyRules.GRIEFING);
        rules.getRule(ArmyRules.GRIEFING).set(true, h.getLevel().getServer());
        // плита из камня на y=4..5, цель под ней на y=1, машина сверху на y=6
        for (int x = 0; x <= 11; x++) for (int z = 0; z <= 13; z++) for (int y = 4; y <= 5; y++) h.setBlock(new BlockPos(x, y, z), Blocks.STONE);
        Vindicator v = h.spawn(EntityType.VINDICATOR, new BlockPos(6, 1, 7));
        v.setNoAi(true);
        v.setInvulnerable(true);
        OrionMachine m = machine(h, MachineType.INFANTRY_HEAVY, new BlockPos(5, 6, 7), false);
        m.setTarget(v);
        h.assertTrue(Tactics.below(m, v), "цель под машиной");
        h.assertTrue(m.getMaxFallDistance() >= VivaConfig.tacticsSiegeDrop(), "готов спрыгнуть: " + m.getMaxFallDistance());
        for (int i = 0; i <= VivaConfig.tacticsBreachDelay(); i++) Tactics.breachTick(m, h.getLevel());
        BlockPos at = m.tactics.breachAt;
        rules.getRule(ArmyRules.GRIEFING).set(was, h.getLevel().getServer());
        h.assertTrue(at != null, "заряд заложен");
        h.assertTrue(at.getY() < m.getY(), "заряд — вниз: " + at);
        h.assertTrue(new Tactics.BlastCoverGoal(m).canUse(), "отходит от заряда");
        v.discard();
        m.discard();
        h.succeed();
    }

    /** Бомба вертолёта: лежит fuseTicks после падения и взрывается; ракета в воде взрывается сразу. */
    @GameTest(template = AREA, batch = "intel_bomb", timeoutTicks = 200)
    public static void bombFuseAndMissileInWater(GameTestHelper h) {
        Gunship g = (Gunship) machine(h, MachineType.GUNSHIP, new BlockPos(6, 10, 7), false);
        OrionProjectile bomb = g.dropBomb(Vec3.atCenterOf(h.absolutePos(new BlockPos(3, 1, 3))));
        h.assertTrue(bomb != null, "бомба сброшена");
        h.setBlock(new BlockPos(9, 1, 10), Blocks.WATER);
        OrionProjectile missile = OrionProjectile.create(h.getLevel(), g, OrionProjectile.Kind.MISSILE, 1f, 0f);
        missile.setPos(Vec3.atCenterOf(h.absolutePos(new BlockPos(9, 1, 10))));
        missile.setDeltaMovement(0, -0.01, 0);
        h.getLevel().addFreshEntity(missile);
        final long[] landedAt = {-1};
        h.onEachTick(() -> {
            if (landedAt[0] < 0 && bomb.isAlive() && bomb.landed()) landedAt[0] = h.getTick();
        });
        h.succeedWhen(() -> {
            h.assertTrue(missile.isRemoved(), "ракета в воде взорвалась");
            h.assertTrue(landedAt[0] >= 0, "бомба упала");
            h.assertTrue(bomb.isRemoved(), "бомба взорвалась");
            h.assertTrue(h.getTick() - landedAt[0] >= VivaConfig.gunshipBombFuse() - 1, "взрыв не раньше запала");
            g.discard();
        });
    }

    /** Вертолёт-босс: полоса здоровья ближним игрокам, ракеты самонаводящиеся, под землёй — бомбы в одну точку. */
    @GameTest(template = AREA, batch = "intel_gunship")
    public static void gunshipAttacks(GameTestHelper h) {
        ServerPlayer p = survivor(h, new BlockPos(6, 1, 7));
        Gunship g = (Gunship) machine(h, MachineType.GUNSHIP, new BlockPos(6, 12, 7), false);
        g.updateBossBar(List.of(p));
        h.assertTrue(g.bossBarShows(p), "полоса здоровья видна");
        OrionProjectile missile = g.launchMissile(p);
        h.assertTrue(missile != null && missile.kind() == OrionProjectile.Kind.MISSILE, "ракета выпущена");
        missile.discard();
        for (int x = 4; x <= 8; x++) for (int z = 5; z <= 9; z++) h.setBlock(new BlockPos(x, 5, z), Blocks.STONE);
        h.assertTrue(Gunship.underground(p), "под крышей — подземный режим");
        g.discard();
        h.succeed();
    }

    /** Заражение против летунов: споры сбивают с элитр и глушат полёт; споровые мобы и машины заражения стреляют. */
    @GameTest(template = AREA, batch = "intel_spores")
    public static void sporesGroundGlider(GameTestHelper h) {
        OrionMachine inf = machine(h, MachineType.INFANTRY_LIGHT_INFECTED, new BlockPos(1, 1, 1), true);
        ServerPlayer p = survivor(h, new BlockPos(8, 4, 10));
        p.startFallFlying();
        h.assertTrue(p.isFallFlying(), "летит");
        h.assertTrue(Infection.antiAir(h.getLevel(), p) >= 1, "заражённые стреляют спорами");
        Infection.sporeHit(h.getLevel(), p, inf, 1f);
        h.assertFalse(p.isFallFlying(), "сбит с элитр");
        h.assertTrue(p.hasEffect(MobEffects.SLOW_FALLING), "медленное падение");
        h.assertTrue(Emp.isJammed(p), "полёт заглушён");
        inf.discard();
        h.succeed();
    }

    /** Восприятие: на летящем транспорте слышно сквозь стены; бегущего — вблизи; идущего тихо — только глазами. */
    @GameTest(template = AREA, batch = "intel_perception")
    public static void perceptionBySignature(GameTestHelper h) {
        // заражённая машина в каменной будке — прямой видимости нет
        OrionMachine inf = machine(h, MachineType.INFANTRY_LIGHT_INFECTED, new BlockPos(1, 1, 1), true);
        for (int x = 0; x <= 2; x++) for (int z = 0; z <= 2; z++) for (int y = 1; y <= 3; y++) {
            if (x != 1 || z != 1 || y == 3) h.setBlock(new BlockPos(x, y, z), Blocks.STONE);
        }
        ServerPlayer p = survivor(h, new BlockPos(10, 1, 12));
        Perception.forget(p);
        h.assertTrue(Perception.signature(p) == Perception.Signature.QUIET, "идёт — тихо: " + Perception.signature(p));
        h.assertTrue(Perception.perceive(h.getLevel(), p) == 0 && !inf.isMarked(p), "тихого за стеной не замечают");
        p.setSprinting(true);
        h.assertTrue(Perception.signature(p) == Perception.Signature.LOUD, "бежит — шумно");
        h.assertTrue(Perception.perceive(h.getLevel(), p) >= 1 && inf.isMarked(p), "бегущего слышно сквозь стену");
        p.setSprinting(false);

        ServerPlayer pilot = survivor(h, new BlockPos(8, 6, 8)); // над шаблоном — потолок из барьеров
        net.minecraft.world.entity.vehicle.Boat boat = h.spawn(EntityType.BOAT, new BlockPos(8, 6, 8));
        boat.setNoGravity(true);
        pilot.startRiding(boat, true);
        h.assertTrue(Tactics.airborne(pilot, VivaConfig.titanFlyingHeight()), "транспорт в воздухе — летит");
        h.assertTrue(Perception.signature(pilot) == Perception.Signature.VEHICLE, "на летящем транспорте: " + Perception.signature(pilot));
        h.assertTrue(Perception.perceive(h.getLevel(), pilot) >= 1 && inf.isMarked(pilot), "гул слышно без прямой видимости");
        pilot.stopRiding();
        boat.discard();

        ServerPlayer glider = survivor(h, new BlockPos(6, 6, 10));
        glider.startFallFlying();
        h.assertTrue(Perception.signature(glider) == Perception.Signature.AIR, "на элитрах — в небе");
        h.assertTrue(Perception.perceive(h.getLevel(), glider) == 0, "в будке силуэт не видно");
        OrionMachine orion = machine(h, MachineType.INFANTRY_LIGHT, new BlockPos(10, 1, 2), true);
        h.assertTrue(Perception.perceive(h.getLevel(), glider) >= 1 && orion.isMarked(glider), "ОРИОН на открытом месте видит силуэт");
        inf.discard();
        orion.discard();
        h.succeed();
    }

    /** Под включённым щитом машины сейсмодатчик не ставят. */
    @GameTest(template = AREA, batch = "intel_seismic_shield")
    public static void seismicNotInShield(GameTestHelper h) {
        BlockPos at = h.absolutePos(new BlockPos(6, 1, 7));
        dev.rezus.vivacore.shield.Shields.set(h.getLevel(), at, 1);
        BlockPos placed = Seismic.place(h.getLevel(), at);
        dev.rezus.vivacore.shield.Shields.clear(h.getLevel(), at);
        h.assertTrue(placed == null, "под щитом не поставил: " + placed);
        BlockPos free = Seismic.place(h.getLevel(), at);
        h.assertTrue(free != null, "без щита — ставит");
        h.getLevel().setBlockAndUpdate(free, Blocks.AIR.defaultBlockState());
        h.succeed();
    }
}
