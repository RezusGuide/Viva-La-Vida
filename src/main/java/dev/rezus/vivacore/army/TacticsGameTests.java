package dev.rezus.vivacore.army;

import dev.rezus.vivacore.VivaConfig;
import dev.rezus.vivacore.VivaCore;
import dev.rezus.vivacore.gametest.TestPlayers;
import dev.rezus.vivacore.orion.Orion;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.monster.Vindicator;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Тактика армии ОРИОНа: фланги, подавление, отход, ЭМИ, пробой, адаптация (номера в «09 Тесты» нет). */
@GameTestHolder(VivaCore.MOD_ID)
@PrefixGameTestTemplate(false)
public final class TacticsGameTests {
    private static final String AREA = "wheels";

    private TacticsGameTests() {}

    private static OrionMachine machine(GameTestHelper h, MachineType t, BlockPos rel, boolean ai) {
        OrionMachine m = ArmyEntities.type(t).spawn(h.getLevel(), h.absolutePos(rel), MobSpawnType.SPAWN_EGG);
        h.assertTrue(m != null, t.id + " появился");
        m.setNoAi(!ai);
        return m;
    }

    private static Vindicator dummy(GameTestHelper h, BlockPos rel) {
        Vindicator v = h.spawn(EntityType.VINDICATOR, rel);
        v.setNoAi(true);
        v.setInvulnerable(true);
        v.setPersistenceRequired();
        return v;
    }

    private static void discard(Mob... mobs) {
        for (Mob m : mobs) m.discard();
    }

    /** Места в отряде: 0, +1, −1, +2, −2; трое с общей целью встают веером через spacingDegrees. */
    @GameTest(template = AREA, batch = "tactics_flank")
    public static void flankSpreadsSquad(GameTestHelper h) {
        h.assertTrue(Tactics.slot(0) == 0 && Tactics.slot(1) == 1 && Tactics.slot(2) == -1 && Tactics.slot(3) == 2
                && Tactics.slot(4) == -2, "порядок мест");
        Vindicator v = dummy(h, new BlockPos(10, 1, 7));
        OrionMachine a = machine(h, MachineType.INFANTRY_LIGHT, new BlockPos(2, 1, 6), false);
        OrionMachine b = machine(h, MachineType.INFANTRY_LIGHT, new BlockPos(2, 1, 7), false);
        OrionMachine c = machine(h, MachineType.INFANTRY_LIGHT, new BlockPos(2, 1, 8), false);
        for (OrionMachine m : List.of(a, b, c)) m.setTarget(v);
        Vec3 pa = Tactics.position(a, v, a.distanceTo(v), a.fireRange());
        Vec3 pb = Tactics.position(b, v, b.distanceTo(v), b.fireRange());
        Vec3 pc = Tactics.position(c, v, c.distanceTo(v), c.fireRange());
        h.assertTrue(pa != null && pb != null && pc != null, "у каждого место во фланге");
        double min = VivaConfig.tacticsFlankSpacing() - 1;
        h.assertTrue(Tactics.angleBetween(v.position(), pa, pb) >= min && Tactics.angleBetween(v.position(), pa, pc) >= min
                && Tactics.angleBetween(v.position(), pb, pc) >= min, "места разведены по углу");
        OrionMachine tank = machine(h, MachineType.TANK, new BlockPos(5, 1, 2), false);
        tank.setTarget(v);
        h.assertTrue(Tactics.position(tank, v, tank.distanceTo(v), tank.fireRange()) == null, "тяжёлая техника идёт в лоб");
        discard(v, a, b, c, tank);
        h.succeed();
    }

    /** Цель спряталась за стеной — очереди туда, где её видели; через suppression.ticks — перестают. */
    @GameTest(template = AREA, batch = "tactics_suppress")
    public static void suppressionAtLastSeen(GameTestHelper h) {
        Vindicator v = dummy(h, new BlockPos(9, 1, 7));
        OrionMachine m = machine(h, MachineType.INFANTRY_LIGHT, new BlockPos(2, 1, 7), false);
        m.setTarget(v);
        MachineCombat c = m.combat();
        c.tick();
        h.assertTrue(c.lastSeen != null, "цель замечена");
        for (int y = 1; y <= 3; y++) for (int z = 5; z <= 9; z++) h.setBlock(new BlockPos(6, y, z), Blocks.STONE);
        h.assertFalse(m.hasLineOfSight(v), "стена закрыла цель");
        int before = c.shotsFired;
        for (int i = 0; i < 120; i++) c.tick();
        h.assertTrue(c.suppressShots > 0 && c.shotsFired > before, "подавление: очередей " + c.suppressShots + ", выстрелов " + (c.shotsFired - before));
        c.lastSeenAt = h.getLevel().getGameTime() - VivaConfig.tacticsSuppressTicks() - 1;
        h.assertTrue(c.burstAim(v) == null, "по старому месту больше не бьют");
        discard(v, m);
        h.succeed();
    }

    /** Подбитая машина отходит, вызывает подкрепление (тревога и свои) и чинится. */
    @GameTest(template = AREA, batch = "tactics_retreat", timeoutTicks = 200)
    public static void retreatCallsAndRepairs(GameTestHelper h) {
        var server = h.getLevel().getServer();
        boolean was = VivaConfig.armyEnabled();
        VivaConfig.ARMY_ENABLED.set(true);
        Orion.reset(server);
        Vindicator v = dummy(h, new BlockPos(9, 1, 7));
        OrionMachine m = machine(h, MachineType.INFANTRY_LIGHT, new BlockPos(3, 1, 7), true);
        OrionMachine ally = machine(h, MachineType.INFANTRY_LIGHT, new BlockPos(2, 1, 2), false);
        Alarm.set(h.getLevel(), v.blockPosition(), 0);
        m.setTarget(v);
        m.setHealth(m.getMaxHealth() * 0.2f);
        float start = m.getHealth();
        Tactics.tick(m);
        h.assertTrue(Tactics.retreating(m), "отходит");
        float alarm = Alarm.get(h.getLevel(), v.blockPosition());
        h.assertTrue(Math.abs(alarm - VivaConfig.tacticsCallAlarm()) < 1e-4, "вызвал подкрепление: тревога " + alarm);
        h.assertTrue(ally.getTarget() == v, "свой получил цель");
        h.runAfterDelay(45, () -> {
            h.assertTrue(m.getHealth() > start, "чинится: " + start + " → " + m.getHealth());
            Alarm.set(h.getLevel(), v.blockPosition(), 0);
            VivaConfig.ARMY_ENABLED.set(was);
            discard(v, m, ally);
            h.succeed();
        });
    }

    /** ЭМИ дрона: сбивает с элитр, не даёт раскрыть их снова, даёт медленное падение; транспорт теряет ход. */
    @GameTest(template = AREA, batch = "tactics_emp")
    public static void empGroundsGlider(GameTestHelper h) {
        ScoutDrone drone = (ScoutDrone) machine(h, MachineType.SCOUT_DRONE, new BlockPos(6, 4, 7), false);
        ServerPlayer p = TestPlayers.player(h, new BlockPos(2, 1, 2));
        p.setGameMode(GameType.SURVIVAL);
        p.startFallFlying();
        h.assertTrue(p.isFallFlying(), "летит на элитрах");
        h.assertTrue(drone.tryEmp(p), "импульс");
        h.assertFalse(p.isFallFlying(), "сбит с элитр");
        h.assertTrue(p.hasEffect(MobEffects.SLOW_FALLING), "медленное падение");
        h.assertTrue(Emp.isJammed(p), "заглушён");
        p.startFallFlying();
        Emp.apply(p);
        h.assertFalse(p.isFallFlying(), "снова раскрыть элитры нельзя");
        h.assertFalse(drone.tryEmp(p), "перезарядка дрона");

        Boat boat = h.spawn(EntityType.BOAT, new BlockPos(8, 1, 8));
        ServerPlayer pilot = TestPlayers.player(h, new BlockPos(8, 1, 8));
        pilot.startRiding(boat, true);
        boat.setDeltaMovement(1, 0.5, 0);
        drone.empCooldown = 0;
        h.assertTrue(drone.tryEmp(pilot), "импульс по транспорту");
        h.assertTrue(boat.getDeltaMovement().x < 0.31, "транспорт затормозил: " + boat.getDeltaMovement());
        Emp.apply(boat);
        h.assertTrue(boat.getDeltaMovement().y < 0, "заглушённый транспорт снижается: " + boat.getDeltaMovement());
        pilot.stopRiding();
        boat.discard();
        drone.discard();
        h.succeed();
    }

    /** Адаптация: стиль по попаданиям; против бойца ближнего боя машина отходит. */
    @GameTest(template = AREA, batch = "tactics_doctrine")
    public static void doctrineAdapts(GameTestHelper h) {
        h.assertTrue(Doctrine.classify(9, 1, 0) == Doctrine.Style.MELEE, "вблизи");
        h.assertTrue(Doctrine.classify(1, 9, 0) == Doctrine.Style.RANGED, "издалека");
        h.assertTrue(Doctrine.classify(0, 1, 9) == Doctrine.Style.EXPLOSIVE, "взрывы");
        h.assertTrue(Doctrine.classify(4, 4, 2) == Doctrine.Style.NONE, "смешанный бой — без стиля");
        h.assertTrue(Doctrine.classify(3, 0, 0) == Doctrine.Style.NONE, "мало данных");

        OrionMachine m = machine(h, MachineType.INFANTRY_LIGHT, new BlockPos(5, 1, 7), false);
        ServerPlayer p = TestPlayers.player(h, new BlockPos(7, 1, 7));
        p.setGameMode(GameType.SURVIVAL);
        Doctrine.forget(p.getUUID());
        for (int i = 0; i < VivaConfig.tacticsDoctrineMinHits(); i++) Doctrine.record(p, m, m.damageSources().playerAttack(p));
        h.assertTrue(Doctrine.style(p) == Doctrine.Style.MELEE, "запомнил ближний бой: " + Doctrine.style(p));
        Vec3 to = Tactics.position(m, p, m.distanceTo(p), m.fireRange());
        h.assertTrue(to != null && to.distanceTo(p.position()) > m.distanceTo(p) + 2, "держит дистанцию: " + to);
        Doctrine.forget(p.getUUID());
        m.discard();
        h.succeed();
    }

    /** Пробой: штурмовик не видит цель за стеной — закладывает заряд; при выключенном vivaArmyGriefing — нет. */
    @GameTest(template = AREA, batch = "tactics_breach")
    public static void breachBlowsWall(GameTestHelper h) {
        var rules = h.getLevel().getGameRules();
        boolean was = rules.getBoolean(ArmyRules.GRIEFING);
        Vindicator v = dummy(h, new BlockPos(9, 1, 7));
        OrionMachine m = machine(h, MachineType.INFANTRY_HEAVY, new BlockPos(3, 1, 7), false);
        m.setTarget(v);
        for (int y = 1; y <= 3; y++) for (int z = 5; z <= 9; z++) h.setBlock(new BlockPos(6, y, z), Blocks.COBBLESTONE);
        h.assertFalse(m.hasLineOfSight(v), "цель за стеной");

        rules.getRule(ArmyRules.GRIEFING).set(false, h.getLevel().getServer());
        for (int i = 0; i <= VivaConfig.tacticsBreachDelay(); i++) Tactics.breachTick(m, h.getLevel());
        h.assertTrue(m.tactics.breachAt == null, "без разрешения не взрывает");

        rules.getRule(ArmyRules.GRIEFING).set(true, h.getLevel().getServer());
        for (int i = 0; i <= VivaConfig.tacticsBreachDelay(); i++) Tactics.breachTick(m, h.getLevel());
        BlockPos wall = m.tactics.breachAt;
        h.assertTrue(wall != null, "заряд заложен");
        h.assertTrue(h.getLevel().getBlockState(wall).is(Blocks.COBBLESTONE), "заряд — в стену");
        for (int i = 0; i < VivaConfig.tacticsBreachFuse(); i++) Tactics.breachTick(m, h.getLevel());
        boolean blown = h.getLevel().getBlockState(wall).isAir();
        rules.getRule(ArmyRules.GRIEFING).set(was, h.getLevel().getServer());
        h.assertTrue(blown, "стена пробита");
        h.assertTrue(m.isAlive(), "свой взрыв не убил штурмовика");
        discard(v, m);
        h.succeed();
    }
}
