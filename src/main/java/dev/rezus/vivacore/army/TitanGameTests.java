package dev.rezus.vivacore.army;

import dev.rezus.vivacore.VivaConfig;
import dev.rezus.vivacore.VivaCore;
import dev.rezus.vivacore.gametest.TestPlayers;
import dev.rezus.vivacore.orion.OrionItems;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Vindicator;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Мех-титан «Джауза» (номера в «09 Тесты» нет). В GameTest титан маленький ({@link MechTitan#compact()}), каждый
 * тест — в своей пачке: луч и ракеты бьют далеко.
 */
@GameTestHolder(VivaCore.MOD_ID)
@PrefixGameTestTemplate(false)
public final class TitanGameTests {
    private static final String AREA = "wheels";

    private TitanGameTests() {}

    private static MechTitan titan(GameTestHelper h, BlockPos rel, boolean ai) {
        MechTitan t = (MechTitan) ArmyEntities.type(MachineType.MECH_TITAN).spawn(h.getLevel(), h.absolutePos(rel), MobSpawnType.SPAWN_EGG);
        h.assertTrue(t != null, "титан появился");
        t.setNoAi(!ai);
        return t;
    }

    /** Мишень-разбойник: без ИИ, не исчезает (урон получает). */
    private static Vindicator dummy(GameTestHelper h, BlockPos rel) {
        Vindicator v = h.spawn(EntityType.VINDICATOR, rel);
        v.setNoAi(true);
        v.setPersistenceRequired();
        return v;
    }

    private static void cleanup(GameTestHelper h, Mob... mobs) {
        for (Mob m : mobs) m.discard();
        for (var e : h.getLevel().getEntitiesOfClass(OrionProjectile.class, new AABB(h.absolutePos(BlockPos.ZERO)).inflate(64))) e.discard();
    }

    /** Урон издалека: обидчик сразу в цели, луч готов — титан начинает зарядку и целится в место игрока. */
    @GameTest(template = AREA, batch = "titan_attacker")
    public static void titanTurnsOnFarAttacker(GameTestHelper h) {
        MechTitan t = titan(h, new BlockPos(6, 1, 7), true);
        ServerPlayer p = TestPlayers.player(h, new BlockPos(2, 1, 2));
        p.setGameMode(GameType.SURVIVAL);
        p.setPos(t.position().add(70, 20, 0)); // далеко и высоко — вне дальности обнаружения
        boolean hurt = t.hurt(t.damageSources().playerAttack(p), 4f);
        h.assertTrue(hurt, "урон прошёл");
        h.assertTrue(t.getTarget() == p, "обидчик в цели: " + t.getTarget());
        h.assertTrue(t.phase() == MechTitan.Phase.CHARGING, "началась зарядка луча: " + t.phase());
        h.assertTrue(t.lastSeen != null && t.lastSeen.distanceTo(p.getBoundingBox().getCenter()) < 0.01, "прицел — место игрока");
        h.assertTrue(t.laserTarget() == p.getId(), "луч-прицел на игроке");
        h.assertFalse(t.hurt(t.damageSources().fall(), 50f), "падение не ранит титана");
        cleanup(h, t);
        h.succeed();
    }

    /** Луч бьёт в последнее место, где была цель, сквозь блоки; ушедшую цель не задевает. */
    @GameTest(template = AREA, batch = "titan_beam")
    public static void beamHitsLastSeenSpot(GameTestHelper h) {
        MechTitan t = titan(h, new BlockPos(2, 1, 7), false);
        Vindicator moved = dummy(h, new BlockPos(10, 1, 7));
        t.lastSeen = moved.getBoundingBox().getCenter();
        moved.teleportTo(moved.getX(), moved.getY(), moved.getZ() + 5); // z 12 — ещё в площадке // цель ушла после прицела
        Vindicator stayed = dummy(h, new BlockPos(10, 1, 7));          // на старом месте — другой
        h.setBlock(new BlockPos(6, 1, 7), Blocks.STONE);
        h.setBlock(new BlockPos(6, 2, 7), Blocks.STONE);
        t.fireBeam();
        h.assertTrue(t.phase() == MechTitan.Phase.FIRING, "луч горит");
        int n = t.beamHit(t.combat.muzzle(0), t.beamEnd);
        h.assertTrue(stayed.getHealth() < stayed.getMaxHealth(), "в точке прицела задет (сквозь камень), здоровье " + stayed.getHealth());
        h.assertTrue(moved.getHealth() == moved.getMaxHealth(), "ушедший не задет");
        h.assertTrue(n >= 1, "задето " + n);
        cleanup(h, t, moved, stayed);
        h.succeed();
    }

    /** Секунда под лучом снимает треть полного здоровья и в незерите, без паузы после удара; не игроку — прежний урон. */
    @GameTest(template = AREA, batch = "titan_beam")
    public static void beamIgnoresArmor(GameTestHelper h) throws ReflectiveOperationException {
        MechTitan t = titan(h, new BlockPos(2, 1, 7), false);
        ServerPlayer p = TestPlayers.player(h, new BlockPos(10, 1, 7));
        p.setGameMode(GameType.SURVIVAL);
        var fresh = ServerPlayer.class.getDeclaredField("spawnInvulnerableTime"); // новичка первые три секунды не ранить
        fresh.setAccessible(true);
        fresh.setInt(p, 0);
        p.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.ARMOR).setBaseValue(20);
        p.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.ARMOR_TOUGHNESS).setBaseValue(12);
        p.setItemSlot(net.minecraft.world.entity.EquipmentSlot.CHEST, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.NETHERITE_CHESTPLATE));
        p.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(30);
        p.setHealth(30);
        for (int i = 0; i < 20 / VivaConfig.titanBeamHitInterval(); i++) t.beamHurt(p);
        h.assertTrue(Math.abs(p.getHealth() - 20) < 0.1, "после секунды из 30: " + p.getHealth());
        Vindicator v = dummy(h, new BlockPos(10, 1, 7));
        float before = v.getHealth();
        t.beamHurt(v);
        h.assertTrue(v.getHealth() < before && (v.getHealth() == 0 || Math.abs(before - v.getHealth() - VivaConfig.titanBeamDamage()) < 0.1), "поборнику прежний урон: " + v.getHealth());
        cleanup(h, t, v);
        h.succeed();
    }

    /** Цикл: зарядка chargeTicks → луч fireTicks → перезарядка cooldownTicks. */
    @GameTest(template = AREA, batch = "titan_cycle", timeoutTicks = 400)
    public static void beamCycle(GameTestHelper h) {
        MechTitan t = titan(h, new BlockPos(3, 1, 7), false);
        Vindicator v = dummy(h, new BlockPos(10, 1, 7));
        v.setInvulnerable(true);
        t.setTarget(v);
        t.missileCooldown = 100_000;
        t.stompCooldown = 100_000;
        t.startCharge(v);
        for (int i = 0; i < VivaConfig.titanBeamChargeTicks() - 1; i++) t.titanTick();
        h.assertTrue(t.phase() == MechTitan.Phase.CHARGING, "ещё заряжается за тик до конца");
        t.titanTick();
        h.assertTrue(t.phase() == MechTitan.Phase.FIRING, "через chargeTicks — луч");
        for (int i = 0; i < VivaConfig.titanBeamFireTicks(); i++) t.titanTick();
        h.assertTrue(t.phase() == MechTitan.Phase.IDLE, "через fireTicks луч погас: " + t.phase());
        h.assertTrue(t.beamCooldown == VivaConfig.titanBeamCooldown(), "перезарядка " + t.beamCooldown);
        t.titanTick();
        h.assertTrue(t.phase() == MechTitan.Phase.IDLE, "на перезарядке луч не заряжается");
        cleanup(h, t, v);
        h.succeed();
    }

    /** Залп: count самонаводящихся ракет на цель; наведение поворачивает скорость не больше turnDegrees. */
    @GameTest(template = AREA, batch = "titan_missiles", skyAccess = true)
    public static void missileSalvo(GameTestHelper h) {
        Vec3 turned = OrionProjectile.steer(new Vec3(1, 0, 0), new Vec3(0, 0, 1), 10);
        h.assertTrue(Math.abs(turned.length() - 1) < 1e-6, "скорость сохранена");
        h.assertTrue(Math.abs(Math.toDegrees(Math.acos(turned.x)) - 10) < 1e-3, "поворот 10°: " + turned);
        Vec3 exact = OrionProjectile.steer(new Vec3(2, 0, 0), new Vec3(1, 0, 0.05), 10);
        h.assertTrue(exact.subtract(new Vec3(1, 0, 0.05).normalize().scale(2)).length() < 1e-6, "малый угол — точно на цель");

        MechTitan t = titan(h, new BlockPos(3, 1, 7), false);
        Vindicator v = dummy(h, new BlockPos(10, 1, 7));
        v.setInvulnerable(true);
        t.setTarget(v);
        t.beamCooldown = 100_000;
        t.stompCooldown = 100_000;
        int ticks = VivaConfig.titanMissileCount() * VivaConfig.titanMissileInterval() + 2;
        // ракеты могут долететь и взорваться раньше конца залпа — считаем каждую сразу после пуска
        java.util.Set<OrionProjectile> missiles = new java.util.HashSet<>();
        for (int i = 0; i < ticks; i++) {
            t.titanTick();
            missiles.addAll(h.getLevel().getEntitiesOfClass(OrionProjectile.class, t.getBoundingBox().inflate(40),
                    p -> p.kind() == OrionProjectile.Kind.MISSILE && p.homingTarget() == v));
        }
        h.assertTrue(missiles.size() == VivaConfig.titanMissileCount(), "ракет в залпе " + missiles.size() + " (осталось " + t.missilesLeft + ", перезарядка " + t.missileCooldown
                + ", выстрелов " + t.combat.shotsFired + ", цель " + Factions.isTarget(t, v) + ", видит " + t.hasLineOfSight(v) + ")");
        h.assertTrue(t.missilesLeft == 0 && t.missileCooldown > 0, "залп кончился, перезарядка " + t.missileCooldown);
        cleanup(h, t, v);
        h.succeed();
    }

    /** Топот бьёт и отбрасывает тех, кто рядом с ногой, дальних не трогает. */
    @GameTest(template = AREA, batch = "titan_stomp")
    public static void stompHitsNearOnly(GameTestHelper h) {
        MechTitan t = titan(h, new BlockPos(7, 1, 7), false);
        Vindicator near = dummy(h, new BlockPos(8, 1, 7));
        Vindicator far = dummy(h, new BlockPos(7, 1, 1));
        h.assertTrue(t.canStomp(near), "рядом — топот");
        h.assertFalse(t.canStomp(far), "далеко — не топот");
        int n = t.stomp();
        h.assertTrue(near.getHealth() < near.getMaxHealth(), "ближний ранен");
        h.assertTrue(near.getDeltaMovement().y > 0.1, "ближний подброшен: " + near.getDeltaMovement());
        h.assertTrue(far.getHealth() == far.getMaxHealth(), "дальний цел");
        h.assertTrue(n == 1, "задето " + n);
        cleanup(h, t, near, far);
        h.succeed();
    }

    /** Пулемёт — только по летящим: на земле нет, высоко в воздухе и в полёте игрока — да. */
    @GameTest(template = AREA, batch = "titan_air", skyAccess = true)
    public static void airborneOnlyInAir(GameTestHelper h) {
        Vindicator ground = dummy(h, new BlockPos(4, 1, 4));
        Vindicator air = dummy(h, new BlockPos(9, 1, 9));
        air.setNoGravity(true);
        air.teleportTo(air.getX(), air.getY() + 12, air.getZ());
        air.setOnGround(false);
        ServerPlayer p = TestPlayers.player(h, new BlockPos(2, 1, 2));
        p.setOnGround(true);
        h.assertFalse(MechTitan.airborne(ground, VivaConfig.titanFlyingHeight()), "на земле — не летит");
        h.assertTrue(MechTitan.airborne(air, VivaConfig.titanFlyingHeight()), "высоко в воздухе — летит: y " + air.getY() + ", на земле " + air.onGround()
                + ", блок под " + h.getLevel().getBlockState(air.blockPosition().below(2)));
        h.assertFalse(MechTitan.airborne(p, VivaConfig.titanFlyingHeight()), "игрок на земле");
        p.getAbilities().flying = true;
        h.assertTrue(MechTitan.airborne(p, VivaConfig.titanFlyingHeight()), "игрок в полёте");
        ground.discard();
        air.discard();
        h.succeed();
    }

    /** Смерть: сперва рассыпается (лута нет), в конце анимации — лут с ядром ОРИОНа. */
    @GameTest(template = AREA, batch = "titan_death", timeoutTicks = 300)
    public static void crumblesThenDrops(GameTestHelper h) {
        MechTitan t = titan(h, new BlockPos(7, 1, 7), false);
        AABB area = t.getBoundingBox().inflate(8);
        Item core = OrionItems.ORION_CORE.get();
        t.kill();
        h.startSequence()
                .thenExecuteAfter(2, () -> // только ядро: рядом могут лежать предметы соседних тестов
                        h.assertTrue(h.getLevel().getEntitiesOfClass(ItemEntity.class, area, i -> i.getItem().is(core)).isEmpty(), "лута ещё нет"))
                .thenExecuteAfter(t.machine().deathTicks / 2, () -> h.assertFalse(t.isRemoved(), "ещё рассыпается"))
                .thenExecuteAfter(t.machine().deathTicks / 2 + 5, () -> {
                    h.assertTrue(t.isRemoved(), "удалён после анимации");
                    var items = h.getLevel().getEntitiesOfClass(ItemEntity.class, area);
                    h.assertTrue(items.stream().anyMatch(e -> e.getItem().is(core)), "в луте ядро ОРИОНа: " + items.size());
                    items.forEach(ItemEntity::discard);
                    h.getLevel().getEntitiesOfClass(net.minecraft.world.entity.ExperienceOrb.class, area).forEach(e -> e.discard());
                })
                .thenSucceed();
    }

    /** Полоса здоровья видна игрокам в радиусе bossBarRange. */
    @GameTest(template = AREA, batch = "titan_bar")
    public static void bossBarNearPlayers(GameTestHelper h) {
        MechTitan t = titan(h, new BlockPos(7, 1, 7), false);
        ServerPlayer near = TestPlayers.player(h, new BlockPos(2, 1, 2));
        ServerPlayer far = TestPlayers.player(h, new BlockPos(2, 1, 2));
        far.setPos(t.position().add(VivaConfig.titanBossBarRange() + 20, 0, 0));
        t.updateBossBar(List.of(near, far));
        h.assertTrue(t.bossBarShows(near), "рядом — полоса видна");
        h.assertFalse(t.bossBarShows(far), "далеко — не видна");
        cleanup(h, t);
        h.succeed();
    }

    /** Шаг титана: лес и листву перед собой ломает всегда, камень — только упёршись (hard), и только при vivaArmyGriefing. */
    @GameTest(template = AREA, batch = "titan_crush")
    public static void titanCrushesForest(GameTestHelper h) {
        var rules = h.getLevel().getGameRules();
        boolean was = rules.getBoolean(ArmyRules.GRIEFING);
        rules.getRule(ArmyRules.GRIEFING).set(true, h.getLevel().getServer());
        MechTitan t = (MechTitan) ArmyEntities.type(MachineType.MECH_TITAN).spawn(h.getLevel(), h.absolutePos(new BlockPos(2, 1, 7)), MobSpawnType.SPAWN_EGG);
        t.setNoAi(true);
        BlockPos log = new BlockPos(5, 5, 7), leaves = new BlockPos(5, 6, 7), stone = new BlockPos(5, 4, 7);
        h.setBlock(log, net.minecraft.world.level.block.Blocks.OAK_LOG);
        h.setBlock(leaves, net.minecraft.world.level.block.Blocks.OAK_LEAVES);
        h.setBlock(stone, net.minecraft.world.level.block.Blocks.STONE);
        net.minecraft.world.phys.Vec3 dir = new net.minecraft.world.phys.Vec3(1, 0, 0);
        int soft = t.crushAhead(dir, false);
        boolean logGone = h.getBlockState(log).isAir() && h.getBlockState(leaves).isAir(), stoneStays = h.getBlockState(stone).is(net.minecraft.world.level.block.Blocks.STONE);
        int hard = t.crushAhead(dir, true);
        boolean stoneGone = h.getBlockState(stone).isAir();
        h.setBlock(stone, net.minecraft.world.level.block.Blocks.STONE);
        rules.getRule(ArmyRules.GRIEFING).set(false, h.getLevel().getServer());
        int off = t.crushAhead(dir, true);
        rules.getRule(ArmyRules.GRIEFING).set(was, h.getLevel().getServer());
        t.discard();
        h.assertTrue(soft >= 2 && logGone, "бревно и листва сломаны: " + soft);
        h.assertTrue(stoneStays, "камень на ходу не ломает");
        h.assertTrue(hard >= 1 && stoneGone, "упёршись — ломает камень: " + hard);
        h.assertTrue(off == 0, "без vivaArmyGriefing ничего не ломает");
        h.succeed();
    }
}
