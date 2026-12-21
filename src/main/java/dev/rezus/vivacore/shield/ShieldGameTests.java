package dev.rezus.vivacore.shield;

import com.simibubi.create.content.kinetics.motor.CreativeMotorBlockEntity;
import dev.rezus.vivacore.VivaConfig;
import dev.rezus.vivacore.VivaCore;
import dev.rezus.vivacore.army.ArmyEntities;
import dev.rezus.vivacore.army.MachineType;
import dev.rezus.vivacore.army.OrionMachine;
import dev.rezus.vivacore.stage.ServerStage;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Skeleton;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Блоки-щиты (задача 19, п. 4). Номера в «09 Тесты» нет. По тесту на каждый уровень (настоящее вращение от
 * творческого мотора Create: щит поднимается, зона — квадрат чанков из конфига на всю высоту, вражеская стрела гаснет,
 * летающая машина получает урон) и взрыв у края зоны. Каждый тест — в своей пачке: щиты общие на измерение.
 */
@GameTestHolder(VivaCore.MOD_ID)
@PrefixGameTestTemplate(false)
public final class ShieldGameTests {
    private ShieldGameTests() {}

    /** Строка над хотбаром — только при входе под щит и выходе, а не каждые notifyInterval тиков вне щита. */
    @GameTest(template = "empty")
    public static void shieldNotifyOnlyOnCrossing(GameTestHelper h) {
        java.util.Set<java.util.UUID> inside = new java.util.HashSet<>();
        java.util.UUID id = java.util.UUID.randomUUID();
        h.assertTrue(!Shields.crossed(inside, id, false), "вне щита с самого начала — без строки");
        h.assertTrue(!Shields.crossed(inside, id, false), "вне щита и дальше — без строки");
        h.assertTrue(Shields.crossed(inside, id, true), "вошёл под щит — строка");
        h.assertTrue(!Shields.crossed(inside, id, true), "стоит под щитом — без строки");
        h.assertTrue(Shields.crossed(inside, id, false), "вышел — строка");
        h.assertTrue(!Shields.crossed(inside, id, false), "после выхода — больше без строки");
        h.succeed();
    }

    @GameTest(template = "wheels", batch = "shield_small", timeoutTicks = 200)
    public static void shieldSmall(GameTestHelper h) {
        tier(h, ShieldTier.SMALL);
    }

    @GameTest(template = "wheels", batch = "shield_medium", timeoutTicks = 200)
    public static void shieldMedium(GameTestHelper h) {
        tier(h, ShieldTier.MEDIUM);
    }

    @GameTest(template = "wheels", batch = "shield_large", timeoutTicks = 200)
    public static void shieldLarge(GameTestHelper h) {
        tier(h, ShieldTier.LARGE);
    }

    private static void tier(GameTestHelper h, ShieldTier tier) {
        ServerLevel level = h.getLevel();
        MinecraftServer server = level.getServer();
        int stageBefore = ServerStage.get(server);
        ServerStage.set(server, tier.stage());
        BlockPos motorRel = new BlockPos(6, 1, 7), shieldRel = new BlockPos(6, 2, 7);
        var motor = BuiltInRegistries.BLOCK.get(ResourceLocation.parse("create:creative_motor"));
        h.setBlock(motorRel, motor.defaultBlockState().setValue(BlockStateProperties.FACING, Direction.UP));
        h.setBlock(shieldRel, ShieldRegistry.BLOCKS.get(tier).get().defaultBlockState());
        if (h.getBlockEntity(motorRel) instanceof CreativeMotorBlockEntity m) m.generatedSpeed.setValue(64);
        else h.fail("нет творческого мотора Create");
        BlockPos center = h.absolutePos(shieldRel);
        Vec3 c = Vec3.atCenterOf(center);
        int r = tier.chunkRadius();
        double edge = Shields.minX(center, r) + Shields.width(r);
        Skeleton archer = h.spawn(EntityType.SKELETON, new BlockPos(2, 1, 2));
        archer.setNoAi(true);
        OrionMachine drone = (OrionMachine) h.spawn(ArmyEntities.type(MachineType.SCOUT_DRONE), new BlockPos(9, 4, 10));
        drone.setNoAi(true);
        float droneHealth = drone.getHealth();
        Arrow[] arrow = new Arrow[1];
        h.succeedWhen(() -> {
            ShieldBlockEntity be = (ShieldBlockEntity) h.getBlockEntity(shieldRel);
            h.assertTrue(be.active(), "щит " + tier + " поднят (скорость " + be.getSpeed() + ")");
            h.assertTrue(Shields.covers(level, new Vec3(edge - 0.5, c.y, c.z)), "точка у края внутри зоны");
            h.assertFalse(Shields.covers(level, new Vec3(edge + 0.5, c.y, c.z)), "точка за краем вне зоны: щит " + center.toShortString() + ", край x " + edge
                    + ", все щиты: " + Shields.describe(level));
            h.assertTrue(Shields.covers(level, c.add(0, 150, 0)) && Shields.covers(level, c.add(0, -40, 0)),
                    "зона на всю высоту — и небо, и под землёй");
            h.assertTrue(be.changedAt() > 0, "время включения записано (анимация)");
            if (arrow[0] == null) {
                arrow[0] = new Arrow(EntityType.ARROW, level);
                arrow[0].setOwner(archer);
                arrow[0].setNoGravity(true);
                arrow[0].setPos(c.add(2, 2, 0));
                level.addFreshEntity(arrow[0]);
            }
            h.assertTrue(arrow[0].isRemoved(), "вражеская стрела погасла");
            h.assertTrue(drone.getHealth() < droneHealth, "летающая машина получила урон");
            // успех — убираем за собой
            drone.discard();
            archer.discard();
            takeDown(h, motorRel, shieldRel, center);
            ServerStage.set(server, stageBefore);
        });
    }

    @GameTest(template = "wheels", batch = "shield_heat_small", timeoutTicks = 200)
    public static void shieldOverheatSmall(GameTestHelper h) {
        overheat(h, ShieldTier.SMALL);
    }

    @GameTest(template = "wheels", batch = "shield_heat_medium", timeoutTicks = 200)
    public static void shieldOverheatMedium(GameTestHelper h) {
        overheat(h, ShieldTier.MEDIUM);
    }

    @GameTest(template = "wheels", batch = "shield_heat_large", timeoutTicks = 200)
    public static void shieldOverheatLarge(GameTestHelper h) {
        overheat(h, ShieldTier.LARGE);
    }

    /**
     * Перегрев (задача 20): столько погашенных снарядов, сколько нужно малому щиту до порога (+1). Малый отключается,
     * зона без защиты, после остывания включается сам с нулевым нагревом; средний (× 0,25) от того же числа держится;
     * большой не греется вовсе.
     */
    private static void overheat(GameTestHelper h, ShieldTier tier) {
        ServerLevel level = h.getLevel();
        MinecraftServer server = level.getServer();
        int stageBefore = ServerStage.get(server);
        ServerStage.set(server, tier.stage());
        BlockPos motorRel = new BlockPos(6, 1, 7), shieldRel = new BlockPos(6, 2, 7);
        var motor = BuiltInRegistries.BLOCK.get(ResourceLocation.parse("create:creative_motor"));
        h.setBlock(motorRel, motor.defaultBlockState().setValue(BlockStateProperties.FACING, Direction.UP));
        h.setBlock(shieldRel, ShieldRegistry.BLOCKS.get(tier).get().defaultBlockState());
        if (h.getBlockEntity(motorRel) instanceof CreativeMotorBlockEntity m) m.generatedSpeed.setValue(64);
        else h.fail("нет творческого мотора Create");
        BlockPos center = h.absolutePos(shieldRel);
        int shots = (int) Math.ceil(VivaConfig.shieldHeatMax() / VivaConfig.shieldHeatProjectile()) + 1;
        int[] phase = {0};
        h.succeedWhen(() -> {
            ShieldBlockEntity be = (ShieldBlockEntity) h.getBlockEntity(shieldRel);
            if (phase[0] == 0) {
                h.assertTrue(be.active(), "щит " + tier + " поднят");
                for (int i = 0; i < shots; i++) be.addHeat(VivaConfig.shieldHeatProjectile());
                phase[0] = 1;
                h.fail("ждём тик щита");
            }
            if (phase[0] == 1) {
                if (tier == ShieldTier.SMALL) {
                    h.assertTrue(be.overheated(), "малый перегрелся от " + shots + " снарядов (нагрев " + be.heat() + ")");
                    h.assertFalse(Shields.covers(level, center), "при перегреве зона без защиты");
                    be.finishOverheatForTests();
                    phase[0] = 2;
                    h.fail("ждём включения");
                }
                h.assertFalse(be.overheated(), tier + " не перегрелся от " + shots + " снарядов");
                h.assertTrue(be.active() && Shields.covers(level, center), tier + " держит зону");
                if (tier == ShieldTier.MEDIUM) h.assertTrue(be.heat() > 0 && be.heat() < VivaConfig.shieldHeatMax() / 2,
                        "средний нагрелся слабо: " + be.heat());
                if (tier == ShieldTier.LARGE) h.assertTrue(be.heat() == 0, "большой не греется: " + be.heat());
            }
            if (phase[0] == 2) {
                h.assertTrue(be.active(), "после остывания щит включился сам");
                h.assertTrue(be.heat() == 0, "нагрев сброшен: " + be.heat());
                h.assertTrue(Shields.covers(level, center), "зона снова под защитой");
            }
            takeDown(h, motorRel, shieldRel, center);
            ServerStage.set(server, stageBefore);
        });
    }

    /**
     * Убрать за собой щит и мотор. Одного {@link Shields#clear} мало: мотор крутит дальше, и на следующем тике щит снова
     * включает зону. Площадка теста остаётся в мире, пока идут другие пачки, — оставленный щит накрывал соседние тесты
     * (shieldMedium: «точка за краем вне зоны», bigMachineLeavesBlocks: вертолёт ранен молнией щита).
     */
    private static void takeDown(GameTestHelper h, BlockPos motorRel, BlockPos shieldRel, BlockPos center) {
        h.setBlock(shieldRel, Blocks.AIR);
        h.setBlock(motorRel, Blocks.AIR);
        Shields.clear(h.getLevel(), center);
    }

    /** Правило включения: стадия, перегрузка, скорость. */
    @GameTest(template = "empty", batch = "shield_rules")
    public static void shieldStatusRule(GameTestHelper h) {
        h.assertTrue(ShieldBlockEntity.statusFor(64, false, 2, 3, 32) == ShieldBlockEntity.Status.STAGE, "стадия ниже нужной");
        h.assertTrue(ShieldBlockEntity.statusFor(64, true, 3, 3, 32) == ShieldBlockEntity.Status.OVERSTRESSED, "перегрузка");
        h.assertTrue(ShieldBlockEntity.statusFor(16, false, 3, 3, 32) == ShieldBlockEntity.Status.SLOW, "мало оборотов");
        h.assertTrue(ShieldBlockEntity.statusFor(-32, false, 3, 3, 32) == ShieldBlockEntity.Status.ACTIVE, "обратное вращение тоже годится");
        // пуля снаружи обрезается о стену зоны (свой чанк щита), изнутри — нет, мимо зоны — нет
        Level level = h.getLevel();
        BlockPos center = h.absolutePos(BlockPos.ZERO).above(40);
        Vec3 c = Vec3.atCenterOf(center);
        Shields.set(level, center, 0);
        int x0 = Shields.minX(center, 0);
        try {
            Vec3 cut = Shields.clipShot(level, c.add(-40, 0, 0), c.add(40, 0, 0));
            h.assertTrue(Math.abs(cut.x - x0) < 1e-6, "пуля гаснет о стену зоны: " + cut);
            Vec3 down = Shields.clipShot(level, c.add(-40, 60, 0), c.add(40, -60, 0));
            h.assertTrue(Math.abs(down.x - x0) < 1e-6, "и сверху наискось — та же стена: " + down);
            Vec3 free = Shields.clipShot(level, c, c.add(40, 0, 0));
            h.assertTrue(free.x == c.x + 40, "выстрел изнутри не режется");
            Vec3 past = Shields.clipShot(level, c.add(-40, 0, 40), c.add(40, 0, 40));
            h.assertTrue(past.x == c.x + 40, "выстрел мимо зоны не режется");
            h.assertTrue(Shields.width(0) == 16 && Shields.width(1) == 48 && Shields.width(3) == 112, "ширина зоны в блоках");
        } finally {
            Shields.clear(level, center);
        }
        h.succeed();
    }

    /** Взрыв на краю зоны: блоки внутри целы, за краем ломаются; моб и Spore внутри не ломают блоки. */
    @GameTest(template = "empty", batch = "shield_edge")
    public static void shieldExplosionAtEdge(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos center = h.absolutePos(BlockPos.ZERO).above(20);
        Shields.set(level, center, 0);
        int edge = Shields.minX(center, 0) + Shields.width(0); // первый X за зоной
        BlockPos inside = new BlockPos(edge - 1, center.getY(), center.getZ());
        BlockPos outside = new BlockPos(edge + 1, center.getY(), center.getZ());
        try {
            level.setBlock(inside, Blocks.DIRT.defaultBlockState(), 3);
            level.setBlock(outside, Blocks.DIRT.defaultBlockState(), 3);
            Vec3 at = Vec3.atCenterOf(new BlockPos(edge, center.getY(), center.getZ()));
            level.explode(null, at.x, at.y, at.z, 3f, Level.ExplosionInteraction.TNT);
            h.assertTrue(level.getBlockState(inside).is(Blocks.DIRT), "блок внутри купола цел");
            h.assertTrue(level.getBlockState(outside).isAir(), "блок за краем купола разрушен");
            h.assertTrue(Shields.takeHeat(level, center) == VivaConfig.shieldHeatExplosion(), "уберегли блоки — щит греется");
            Zombie in = EntityType.ZOMBIE.create(level), out = EntityType.ZOMBIE.create(level);
            in.setPos(Vec3.atCenterOf(center));
            out.setPos(Vec3.atCenterOf(outside.east(2)));
            boolean rule = level.getGameRules().getBoolean(net.minecraft.world.level.GameRules.RULE_MOBGRIEFING);
            h.assertFalse(EventHooks.canEntityGrief(level, in), "моб внутри купола не ломает блоки");
            h.assertTrue(EventHooks.canEntityGrief(level, out) == rule, "за куполом — как велит правило mobGriefing");
            h.assertTrue(VivaConfig.shieldChunkRadius(2) > VivaConfig.shieldChunkRadius(0), "большой щит шире малого");
            boolean[] spore = new boolean[2];
            dev.rezus.vivacore.protection.SporeGuard.runAsSpore(() -> {
                spore[0] = dev.rezus.vivacore.protection.SporeGuard.denies(level, inside);
                spore[1] = dev.rezus.vivacore.protection.SporeGuard.denies(level, outside.east(20));
            });
            h.assertTrue(spore[0] && !spore[1], "Spore не меняет блоки в зоне щита, за зоной — может");
        } finally {
            level.setBlock(inside, Blocks.AIR.defaultBlockState(), 3);
            level.setBlock(outside, Blocks.AIR.defaultBlockState(), 3);
            Shields.clear(level, center);
        }
        h.succeed();
    }
}
