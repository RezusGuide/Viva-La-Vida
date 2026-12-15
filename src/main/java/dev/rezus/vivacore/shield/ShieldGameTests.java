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
 * творческого мотора Create: купол поднимается, радиус из конфига, вражеская стрела гаснет, летающая машина получает
 * урон) и взрыв у края купола. Каждый тест — в своей пачке: щиты общие на измерение.
 */
@GameTestHolder(VivaCore.MOD_ID)
@PrefixGameTestTemplate(false)
public final class ShieldGameTests {
    private ShieldGameTests() {}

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
        int radius = tier.radius();
        Skeleton archer = h.spawn(EntityType.SKELETON, new BlockPos(2, 1, 2));
        archer.setNoAi(true);
        OrionMachine drone = (OrionMachine) h.spawn(ArmyEntities.type(MachineType.SCOUT_DRONE), new BlockPos(9, 4, 10));
        drone.setNoAi(true);
        float droneHealth = drone.getHealth();
        Arrow[] arrow = new Arrow[1];
        h.succeedWhen(() -> {
            ShieldBlockEntity be = (ShieldBlockEntity) h.getBlockEntity(shieldRel);
            h.assertTrue(be.active(), "щит " + tier + " поднят (скорость " + be.getSpeed() + ")");
            h.assertTrue(Shields.covers(level, c.add(radius - 1, 0, 0)), "точка у края внутри купола");
            h.assertFalse(Shields.covers(level, c.add(radius + 1, 0, 0)), "точка за краем вне купола");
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
            Shields.clear(level, center);
            ServerStage.set(server, stageBefore);
        });
    }

    /** Правило включения: стадия, перегрузка, скорость. */
    @GameTest(template = "empty", batch = "shield_rules")
    public static void shieldStatusRule(GameTestHelper h) {
        h.assertTrue(ShieldBlockEntity.statusFor(64, false, 2, 3, 32) == ShieldBlockEntity.Status.STAGE, "стадия ниже нужной");
        h.assertTrue(ShieldBlockEntity.statusFor(64, true, 3, 3, 32) == ShieldBlockEntity.Status.OVERSTRESSED, "перегрузка");
        h.assertTrue(ShieldBlockEntity.statusFor(16, false, 3, 3, 32) == ShieldBlockEntity.Status.SLOW, "мало оборотов");
        h.assertTrue(ShieldBlockEntity.statusFor(-32, false, 3, 3, 32) == ShieldBlockEntity.Status.ACTIVE, "обратное вращение тоже годится");
        // пуля снаружи обрезается на куполе, изнутри — нет
        Level level = h.getLevel();
        BlockPos center = h.absolutePos(BlockPos.ZERO).above(40);
        Vec3 c = Vec3.atCenterOf(center);
        Shields.set(level, center, 10);
        try {
            Vec3 cut = Shields.clipShot(level, c.add(-30, 0, 0), c.add(30, 0, 0));
            h.assertTrue(Math.abs(cut.x - (c.x - 10)) < 1e-6, "пуля гаснет о край купола: " + cut);
            Vec3 free = Shields.clipShot(level, c.add(-3, 0, 0), c.add(30, 0, 0));
            h.assertTrue(free.x == c.x + 30, "выстрел изнутри не режется");
        } finally {
            Shields.clear(level, center);
        }
        h.succeed();
    }

    /** Взрыв у края купола: блоки внутри целы, за краем ломаются; моб внутри не ломает блоки. */
    @GameTest(template = "empty", batch = "shield_edge")
    public static void shieldExplosionAtEdge(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos center = h.absolutePos(BlockPos.ZERO).above(20);
        int r = 6;
        Shields.set(level, center, r);
        BlockPos inside = center.east(r - 1), outside = center.east(r + 1);
        try {
            level.setBlock(inside, Blocks.DIRT.defaultBlockState(), 3);
            level.setBlock(outside, Blocks.DIRT.defaultBlockState(), 3);
            Vec3 at = Vec3.atCenterOf(center.east(r));
            level.explode(null, at.x, at.y, at.z, 3f, Level.ExplosionInteraction.TNT);
            h.assertTrue(level.getBlockState(inside).is(Blocks.DIRT), "блок внутри купола цел");
            h.assertTrue(level.getBlockState(outside).isAir(), "блок за краем купола разрушен");
            Zombie in = EntityType.ZOMBIE.create(level), out = EntityType.ZOMBIE.create(level);
            in.setPos(Vec3.atCenterOf(center));
            out.setPos(Vec3.atCenterOf(center.east(r + 3)));
            boolean rule = level.getGameRules().getBoolean(net.minecraft.world.level.GameRules.RULE_MOBGRIEFING);
            h.assertFalse(EventHooks.canEntityGrief(level, in), "моб внутри купола не ломает блоки");
            h.assertTrue(EventHooks.canEntityGrief(level, out) == rule, "за куполом — как велит правило mobGriefing");
            h.assertTrue(VivaConfig.shieldRadius(0) > 0, "радиус в конфиге");
        } finally {
            level.setBlock(inside, Blocks.AIR.defaultBlockState(), 3);
            level.setBlock(outside, Blocks.AIR.defaultBlockState(), 3);
            Shields.clear(level, center);
        }
        h.succeed();
    }
}
