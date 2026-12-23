package dev.rezus.vivacore.army;

import dev.rezus.vivacore.VivaCore;
import dev.rezus.vivacore.orion.Orion;
import dev.rezus.vivacore.orion.block.OrionBlocks;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestGenerator;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestFunction;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Поведение армии после проверки Батыра (декабрь 2026): кого атакует каждая машина, помощь своим, ответ обидчику,
 * полёт вертолёта, гибель после появления. Тесты 24, 26. Каждый тест — в своей пачке: машины стреляют далеко.
 */
@GameTestHolder(VivaCore.MOD_ID)
@PrefixGameTestTemplate(false)
public final class ArmyBehaviorGameTests {
    private static final String AREA = "wheels";

    private ArmyBehaviorGameTests() {}

    private static OrionMachine machine(GameTestHelper h, MachineType t, BlockPos rel) {
        return ArmyEntities.type(t).spawn(h.getLevel(), h.absolutePos(rel), MobSpawnType.SPAWN_EGG);
    }

    /** Мишень: без ИИ, неуязвимая, не исчезает. */
    private static <T extends Mob> T dummy(T mob) {
        mob.setNoAi(true);
        mob.setInvulnerable(true);
        mob.setPersistenceRequired();
        return mob;
    }

    private enum Enemy { INFECTED, ORION, RAIDER }

    private static Mob spawnEnemy(GameTestHelper h, Enemy e, BlockPos rel) {
        return dummy(switch (e) {
            case INFECTED -> machine(h, MachineType.INFANTRY_LIGHT_INFECTED, rel);
            case ORION -> machine(h, MachineType.INFANTRY_LIGHT, rel);
            case RAIDER -> h.spawn(EntityType.VINDICATOR, rel);
        });
    }

    /** Каждая вооружённая машина сама находит и обстреливает каждого врага своей стороны. */
    @GameTestGenerator
    public static Collection<TestFunction> everyoneFightsEveryEnemy() {
        List<TestFunction> out = new ArrayList<>();
        for (MachineType t : MachineType.values()) {
            if (t.weapon() == MachineType.Weapon.NONE || t == MachineType.MECH_TITAN) continue; // титан — TitanGameTests
            for (Enemy e : Enemy.values()) {
                if (e == (t.infected ? Enemy.INFECTED : Enemy.ORION)) continue; // свои
                String name = "army_vs_" + t.id + "_" + e.name().toLowerCase(java.util.Locale.ROOT);
                out.add(new TestFunction(name, name, VivaCore.MOD_ID + ":" + AREA, 300, 0, true, h -> {
                    Mob enemy = spawnEnemy(h, e, new BlockPos(9, 1, 7));
                    OrionMachine m = machine(h, t, new BlockPos(2, 1, 7));
                    h.succeedWhen(() -> {
                        h.assertTrue(m.getTarget() == enemy, t.id + " против " + e + ": цель " + m.getTarget());
                        h.assertTrue(m.combat().shotsFired() > 0, t.id + " против " + e + ": не стреляет");
                        m.discard();
                        enemy.discard();
                    });
                }));
            }
        }
        return out;
    }

    /**
     * Каждая вооружённая машина (и титан, и страж ядра, и вертолёт-босс) сама убивает живого врага — не просто стреляет:
     * поборник без ИИ, 30 здоровья, за 30 с должен умереть. Проверка Батыра 16.12 «никто не бездействует».
     */
    @GameTestGenerator
    public static Collection<TestFunction> everyoneKills() {
        List<TestFunction> out = new ArrayList<>();
        for (MachineType t : MachineType.values()) {
            if (t.weapon() == MachineType.Weapon.NONE) continue;
            String name = "army_kills_" + t.id;
            out.add(new TestFunction(name, name, VivaCore.MOD_ID + ":" + AREA, 600, 0, true, h -> {
                Mob enemy = h.spawn(EntityType.VINDICATOR, new BlockPos(9, 1, 7));
                enemy.setNoAi(true);
                enemy.setPersistenceRequired();
                var hp = enemy.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH);
                if (hp != null) hp.setBaseValue(30);
                enemy.setHealth(30);
                OrionMachine m = machine(h, t, new BlockPos(2, t.movement == MachineType.Movement.FLYING ? 3 : 1, 7));
                h.succeedWhen(() -> {
                    h.assertTrue(!enemy.isAlive(), t.id + ": враг жив, здоровье " + enemy.getHealth() + ", выстрелов "
                            + m.combat().shotsFired() + ", цель " + m.getTarget());
                    m.discard();
                });
            }));
        }
        return out;
    }

    /** Н6: враг, который не может достать игрока, через delaySeconds кидает снаряд; ранил — отсчёт заново. */
    @GameTest(template = AREA, batch = "army_reach", timeoutTicks = 400)
    public static void reachThrowsAtUnreachable(GameTestHelper h) {
        Zombie boss = dummy(h.spawn(EntityType.ZOMBIE, new BlockPos(3, 1, 7)));
        boss.getPersistentData().putBoolean(Reach.TAG, true);
        var p = dev.rezus.vivacore.gametest.TestPlayers.player(h, new BlockPos(10, 4, 7));
        int[] first = {-1};
        h.onEachTick(() -> {
            if (first[0] < 0 && h.getTick() % 20 == 0 && Reach.step(h.getLevel(), boss, p)) first[0] = (int) h.getTick();
        });
        h.succeedWhen(() -> {
            h.assertTrue(first[0] >= dev.rezus.vivacore.VivaConfig.reachDelay() * 20, "бросок через " + first[0] + " тиков");
            var shots = h.getLevel().getEntitiesOfClass(OrionProjectile.class, boss.getBoundingBox().inflate(24), s -> s.getOwner() == boss);
            h.assertTrue(shots.size() == 1 && shots.get(0).kind() == OrionProjectile.Kind.DEBRIS && shots.get(0).homingTarget() == p, "обломок летит в игрока: " + shots);
            shots.forEach(net.minecraft.world.entity.Entity::discard);
            boss.discard();
        });
    }

    /** Дрон видит врага, пехота за стеной — нет: дрон показывает цель, пехота её берёт. */
    @GameTest(template = AREA, batch = "army_alert", timeoutTicks = 200)
    public static void dronePointsTargetToAllies(GameTestHelper h) {
        for (int y = 0; y < 6; y++) for (int z = 0; z < 14; z++) h.setBlock(new BlockPos(5, y, z), OrionBlocks.ORION_WALL.get());
        Mob enemy = spawnEnemy(h, Enemy.INFECTED, new BlockPos(10, 1, 7));
        OrionMachine soldier = machine(h, MachineType.INFANTRY_LIGHT, new BlockPos(2, 1, 7));
        OrionMachine drone = machine(h, MachineType.SCOUT_DRONE, new BlockPos(8, 2, 4));
        h.assertTrue(!soldier.combat().canEngage(enemy), "стена не закрывает врага от пехоты");
        h.succeedWhen(() -> {
            h.assertTrue(drone.getTarget() == enemy, "дрон не заметил врага");
            h.assertTrue(soldier.getTarget() == enemy, "пехота не получила цель от дрона");
            soldier.discard();
            drone.discard();
            enemy.discard();
        });
    }

    /** Зомби в списках целей нет, но ударил — получает ответ от машины и её соседа. */
    @GameTest(template = AREA, batch = "army_grudge", timeoutTicks = 200)
    public static void machinesAnswerAttacker(GameTestHelper h) {
        Zombie zombie = dummy(h.spawn(EntityType.ZOMBIE, new BlockPos(9, 1, 7)));
        OrionMachine a = machine(h, MachineType.INFANTRY_LIGHT, new BlockPos(2, 1, 6));
        OrionMachine b = machine(h, MachineType.INFANTRY_HEAVY, new BlockPos(2, 1, 9));
        h.runAfterDelay(30, () -> {
            h.assertTrue(a.getTarget() == null && b.getTarget() == null, "мирного зомби трогать не должны");
            a.hurt(h.getLevel().damageSources().mobAttack(zombie), 1f);
        });
        h.runAfterDelay(32, () -> h.succeedWhen(() -> {
            h.assertTrue(a.getTarget() == zombie && a.combat().shotsFired() > 0, "ударенная машина не ответила");
            h.assertTrue(b.getTarget() == zombie, "сосед не помог");
            a.discard();
            b.discard();
            zombie.discard();
        }));
    }

    // ---------------------------------------------------------------- вертолёт

    /**
     * Высота над землёй. Барьеры стен площадки GameTest (~10 блоков) — не земля: карта высот их считает, и над стеной
     * вертолёт «опускался» на 10 блоков (задача 14: так тест падал при высоте 21 блок над настоящей землёй).
     */
    private static double aboveGround(GameTestHelper h, LivingEntity e) {
        var level = h.getLevel();
        var pos = new BlockPos.MutableBlockPos(e.getBlockX(), level.getHeight(Heightmap.Types.MOTION_BLOCKING, e.getBlockX(), e.getBlockZ()) - 1, e.getBlockZ());
        while (pos.getY() > level.getMinBuildHeight() && level.getBlockState(pos).is(net.minecraft.world.level.block.Blocks.BARRIER)) pos.move(0, -1, 0);
        return e.getY() - (pos.getY() + 1);
    }

    /** Вертолёт летает шире площадки: без игроков чанки вокруг не тикают, и он замер бы на границе. */
    private static void forceChunks(GameTestHelper h, boolean on) {
        var c = new net.minecraft.world.level.ChunkPos(h.absolutePos(new BlockPos(7, 1, 7)));
        for (int x = -5; x <= 5; x++) for (int z = -5; z <= 5; z++) h.getLevel().setChunkForced(c.x + x, c.z + z, on);
    }

    /**
     * Вертолёт взлетает высоко, кружит над целью, попадает по ней с воздуха и 45 секунд боя со взрывными ракетами
     * (vivaArmyGriefing включено, как в мире Батыра) проходит без единой царапины.
     */
    @GameTest(template = AREA, batch = "army_heli", timeoutTicks = 1000, skyAccess = true)
    public static void helicopterStrafesFromSky(GameTestHelper h) {
        forceChunks(h, true);
        var rule = h.getLevel().getGameRules().getRule(ArmyRules.GRIEFING);
        boolean was = rule.get();
        rule.set(true, h.getLevel().getServer());
        Mob target = h.spawn(EntityType.VINDICATOR, new BlockPos(9, 1, 7));
        target.setNoAi(true);
        target.setPersistenceRequired();
        var health = target.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH);
        health.setBaseValue(1024);
        target.setHealth(1024);
        OrionMachine heli = machine(h, MachineType.HELICOPTER, new BlockPos(4, 1, 7));
        double[] s = {0, Double.MAX_VALUE, 0, 0}; // высота: макс, мин после взлёта; путь; макс. скорость
        net.minecraft.world.phys.Vec3[] last = {heli.position()};
        int[] ticks = {0};
        h.onEachTick(() -> {
            if (!heli.isAlive()) return;
            ticks[0]++;
            double y = aboveGround(h, heli), step = heli.position().distanceTo(last[0]);
            last[0] = heli.position();
            s[0] = Math.max(s[0], y);
            s[2] += step;
            s[3] = Math.max(s[3], step);
            if (ticks[0] > 200) s[1] = Math.min(s[1], y);
        });
        h.runAfterDelay(900, () -> {
            float lost = heli.getMaxHealth() - heli.getHealth(), dealt = 1024 - target.getHealth();
            String info = String.format(java.util.Locale.ROOT, "высота %.0f–%.0f, путь %.0f блоков, скорость до %.2f, выстрелов %d, урон цели %.0f, потерял здоровья %.0f",
                    s[1], s[0], s[2], s[3], heli.combat().shotsFired(), dealt, lost);
            VivaCore.LOGGER.info("Viva Core вертолёт: {}", info);
            boolean alive = heli.isAlive();
            heli.discard();
            target.discard();
            rule.set(was, h.getLevel().getServer());
            forceChunks(h, false);
            h.assertTrue(alive && lost == 0, "вертолёт пострадал сам: " + info);
            h.assertTrue(s[0] > 20 && s[1] > 10, "летит низко: " + info);
            h.assertTrue(s[2] > 150, "стоит на месте: " + info);
            h.assertTrue(dealt > 50, "не попадает: " + info);
            h.succeed();
        });
    }

    /** Без цели вертолёт облетает точку появления на высоте, а не болтается у земли. */
    @GameTest(template = AREA, batch = "army_heli_patrol", timeoutTicks = 600, skyAccess = true)
    public static void helicopterPatrolsHigh(GameTestHelper h) {
        OrionMachine heli = machine(h, MachineType.HELICOPTER, new BlockPos(6, 1, 7));
        var start = heli.position();
        forceChunks(h, true);
        h.runAfterDelay(500, () -> {
            double y = aboveGround(h, heli), far = heli.position().multiply(1, 0, 1).distanceTo(start.multiply(1, 0, 1));
            boolean ok = heli.isAlive() && heli.getHealth() == heli.getMaxHealth();
            heli.discard();
            forceChunks(h, false);
            h.assertTrue(ok && y > 20 && far > 15, "патруль: высота " + y + ", от точки " + far + ", цел " + ok);
            h.succeed();
        });
    }

    /** Заперт стволами и навесом — выбирается наверх, а не висит на месте (канонёрка на полной сборке, 23.12). */
    @GameTest(template = AREA, batch = "army_heli_roof", timeoutTicks = 400, skyAccess = true)
    public static void helicopterEscapesRoof(GameTestHelper h) {
        for (int x = 1; x < 13; x++) for (int z = 1; z < 13; z++) {
            boolean wall = x == 1 || x == 12 || z == 1 || z == 12;
            for (int y = 1; y < 8; y++) if (wall || y == 7) h.setBlock(new BlockPos(x, y, z), Blocks.STONE);
        }
        OrionMachine heli = machine(h, MachineType.HELICOPTER, new BlockPos(6, 1, 6));
        forceChunks(h, true);
        h.runAfterDelay(250, () -> {
            double y = heli.getY() - h.absolutePos(BlockPos.ZERO).getY();
            heli.discard();
            forceChunks(h, false);
            h.assertTrue(y > 8, "вертолёт остался под навесом: высота " + y);
            h.succeed();
        });
    }

    /** Яйцо у стены: большой хитбокс не остаётся в блоках, техника не задыхается. */
    @GameTest(template = AREA, batch = "army_stuck", timeoutTicks = 200)
    public static void bigMachineLeavesBlocks(GameTestHelper h) {
        for (int x = 0; x < 4; x++) for (int y = 1; y < 7; y++) for (int z = 3; z < 11; z++) h.setBlock(new BlockPos(x, y, z), Blocks.STONE);
        OrionMachine heli = machine(h, MachineType.HELICOPTER, new BlockPos(4, 1, 7));
        OrionMachine tank = machine(h, MachineType.TANK, new BlockPos(4, 1, 5));
        h.assertTrue(h.getLevel().noCollision(heli) && h.getLevel().noCollision(tank), "машина появилась в блоках");
        h.runAfterDelay(100, () -> {
            boolean ok = heli.getHealth() == heli.getMaxHealth() && tank.getHealth() == tank.getMaxHealth();
            String why = "вертолёт " + heli.getHealth() + " " + heli.getLastDamageSource() + ", танк " + tank.getHealth() + " " + tank.getLastDamageSource();
            heli.discard();
            tank.discard();
            h.assertTrue(ok, "техника пострадала у стены: " + why);
            h.succeed();
        });
    }

    /**
     * Причина гибели вертолёта у Батыра: в его мире программа ОРИОНа отменена, и машина из яйца через несколько секунд
     * отключалась. Вызванная после отмены — живёт; стоявшая до отмены — отключается (cancelledProgramShutsDown).
     */
    @GameTest(template = AREA, batch = "army_cancel_egg", timeoutTicks = 200)
    public static void eggAfterCancelKeepsWorking(GameTestHelper h) {
        var server = h.getLevel().getServer();
        int window = dev.rezus.vivacore.VivaConfig.armyShutdownSeconds();
        dev.rezus.vivacore.VivaConfig.ARMY_SHUTDOWN_SECONDS.set(1);
        Orion.cancel(server, "test");
        OrionMachine heli = machine(h, MachineType.HELICOPTER, new BlockPos(6, 1, 7));
        OrionMachine wave = ArmyEntities.type(MachineType.INFANTRY_LIGHT).spawn(h.getLevel(), h.absolutePos(new BlockPos(2, 1, 2)), MobSpawnType.EVENT);
        h.runAfterDelay(80, () -> {
            boolean heliOk = heli.isAlive() && !heli.isShutDown(), waveOff = wave.isShutDown();
            heli.discard();
            wave.discard();
            Orion.reset(server);
            dev.rezus.vivacore.VivaConfig.ARMY_SHUTDOWN_SECONDS.set(window);
            h.assertTrue(heliOk, "вертолёт из яйца отключился");
            h.assertTrue(waveOff, "машина волны не отключилась");
            h.succeed();
        });
    }
}
