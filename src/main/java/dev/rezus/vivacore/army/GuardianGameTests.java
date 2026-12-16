package dev.rezus.vivacore.army;

import dev.rezus.vivacore.VivaConfig;
import dev.rezus.vivacore.VivaCore;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.monster.Vindicator;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Страж ядра «Бетельгейзе»: удар об землю, фазы, перенос старого конфига (номера в «09 Тесты» нет). */
@GameTestHolder(VivaCore.MOD_ID)
@PrefixGameTestTemplate(false)
public final class GuardianGameTests {
    private static final String AREA = "wheels";

    private GuardianGameTests() {}

    private static CoreGuardian guardian(GameTestHelper h) {
        CoreGuardian g = (CoreGuardian) ArmyEntities.type(MachineType.CORE_GUARDIAN).spawn(h.getLevel(),
                h.absolutePos(new BlockPos(5, 1, 7)), MobSpawnType.SPAWN_EGG);
        h.assertTrue(g != null, "страж появился");
        g.setNoAi(true);
        return g;
    }

    /** Удар об землю бьёт врага рядом и не задевает дальнего; машины ОРИОНа не задевает. */
    @GameTest(template = AREA, batch = "guardian_slam")
    public static void slamHitsNear(GameTestHelper h) {
        CoreGuardian g = guardian(h);
        Vindicator near = h.spawn(EntityType.VINDICATOR, new BlockPos(8, 1, 7));
        Vindicator far = h.spawn(EntityType.VINDICATOR, new BlockPos(0, 1, 0));
        for (Vindicator v : new Vindicator[] {near, far}) {
            v.setNoAi(true);
            v.setPersistenceRequired();
        }
        OrionMachine ally = ArmyEntities.type(MachineType.INFANTRY_LIGHT).spawn(h.getLevel(), h.absolutePos(new BlockPos(3, 1, 7)), MobSpawnType.SPAWN_EGG);
        h.assertTrue(g.canSlam(near) && !g.canSlam(far), "удар — только по ближнему");
        float nearHp = near.getHealth(), farHp = far.getHealth(), allyHp = ally.getHealth();
        h.assertTrue(g.slam() >= 1, "удар попал");
        h.assertTrue(near.getHealth() < nearHp, "ближний ранен");
        h.assertTrue(far.getHealth() == farHp, "дальний цел");
        h.assertTrue(ally.getHealth() == allyHp, "свой цел");
        g.discard();
        near.discard();
        far.discard();
        ally.discard();
        h.succeed();
    }

    /** Фазы по здоровью: 2 ниже phase2, 3 ниже phase3; назад не откатываются. */
    @GameTest(template = AREA, batch = "guardian_phase")
    public static void phasesByHealth(GameTestHelper h) {
        CoreGuardian g = guardian(h);
        h.assertTrue(g.phase() == 1, "сначала фаза 1");
        g.setHealth((float) (g.getMaxHealth() * (VivaConfig.guardianPhase2() - 0.01)));
        g.updatePhase();
        h.assertTrue(g.phase() == 2, "фаза 2: " + g.phase());
        g.setHealth((float) (g.getMaxHealth() * (VivaConfig.guardianPhase3() - 0.01)));
        g.updatePhase();
        h.assertTrue(g.phase() == 3, "фаза 3: " + g.phase());
        g.setHealth(g.getMaxHealth());
        g.updatePhase();
        h.assertTrue(g.phase() == 3, "назад не откатывается");
        g.discard();
        h.succeed();
    }

    /** Старый конфиг (страж без оружия: дальность и урон 0) переносится на новые значения. */
    @GameTest(template = AREA, batch = "guardian_config")
    public static void oldConfigMigrated(GameTestHelper h) {
        VivaConfig.machineFireRangeValue(MachineType.CORE_GUARDIAN).set(0.0);
        VivaConfig.machineDamageValue(MachineType.CORE_GUARDIAN).set(0.0);
        h.assertTrue(VivaConfig.migrate(), "перенос сработал");
        h.assertFalse(VivaConfig.migrate(), "второй раз — ничего");
        h.assertTrue(VivaConfig.machineFireRange(MachineType.CORE_GUARDIAN) > 0, "у стража есть дальность");
        h.assertTrue(VivaConfig.machineDamage(MachineType.CORE_GUARDIAN) > 0, "у стража есть урон");
        h.succeed();
    }
}
