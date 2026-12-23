package dev.rezus.vivacore.events;

import com.simibubi.create.content.kinetics.motor.CreativeMotorBlockEntity;
import dev.rezus.vivacore.VivaConfig;
import dev.rezus.vivacore.VivaCore;
import dev.rezus.vivacore.missile.BallisticMissile;
import dev.rezus.vivacore.missile.MissileRegistry;
import dev.rezus.vivacore.orion.Orion;
import dev.rezus.vivacore.shield.ShieldBlockEntity;
import dev.rezus.vivacore.shield.ShieldRegistry;
import dev.rezus.vivacore.shield.ShieldTier;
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
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Ракета ОРИОНа (задача 22, продолжение, п. A; номера в «09 Тесты» нет): направление, обычный снаряд, перехватчик,
 * боеголовка, щиты у цели в незагруженных чанках. Часть проверок ({@link #radar}) работает только в полной сборке —
 * там нужны Create: Radars и Create Big Cannons.
 */
@GameTestHolder(VivaCore.MOD_ID)
@PrefixGameTestTemplate(false)
public final class MissileGameTests {
    private MissileGameTests() {}

    private static MinecraftServer clean(GameTestHelper h) {
        MinecraftServer server = h.getLevel().getServer();
        EventManager.stop(server, null);
        Orion.reset(server);
        return server;
    }

    private static void config(boolean quick) {
        if (quick) VivaConfig.missileForTests(240, 60, 1.5);
        else VivaConfig.missileForTests(900, 90, 1.5);
    }

    /** Сделать, когда условие станет верным: тестовый сервер крутит тики быстрее, чем грузятся чанки. */
    private static void when(GameTestHelper h, java.util.function.BooleanSupplier ready, Runnable then) {
        if (ready.getAsBoolean()) then.run();
        else h.runAfterDelay(1, () -> when(h, ready, then));
    }

    /** Держать чанки пути загруженными и пустить ракету, когда они готовы. */
    private static void launchWhenLoaded(GameTestHelper h, ActiveEvent e, Runnable then) {
        ServerLevel level = h.getLevel();
        NukeEvent.Path path = NukeEvent.path(e);
        java.util.Set<net.minecraft.world.level.ChunkPos> chunks = new java.util.HashSet<>();
        for (int t = 0; t <= path.ticks(); t++) chunks.add(new net.minecraft.world.level.ChunkPos(BlockPos.containing(path.at(t))));
        chunks.forEach(c -> level.setChunkForced(c.x, c.z, true));
        when(h, () -> chunks.stream().allMatch(c -> level.areEntitiesLoaded(c.toLong()) && level.isPositionEntityTicking(c.getWorldPosition())), () -> {
            NukeEvent.launch(level.getServer(), e);
            then.run();
            h.runAfterDelay(300, () -> chunks.forEach(c -> level.setChunkForced(c.x, c.z, false)));
        });
    }

    /** Направление: азимут 90 — с востока; путь начинается там и кончается у цели, радару отдаётся скорость. */
    @GameTest(template = "empty", batch = "missile_path", timeoutTicks = 20000)
    public static void missileComesFromAnnouncedSide(GameTestHelper h) {
        MinecraftServer server = clean(h);
        ServerLevel level = h.getLevel();
        config(true);
        BlockPos target = h.absolutePos(BlockPos.ZERO).offset(6000, 0, 0);
        ActiveEvent e = NukeEvent.start(server, "viva_test", target, 1, 90).event();
        h.assertTrue(NukeEvent.side(e).toString().contains("event.from.e"), "азимут 90 — «с востока»");
        NukeEvent.Path path = NukeEvent.path(e);
        h.assertTrue(path.start().x > target.getX() + 200 && Math.abs(path.start().z - target.getZ()) < 2, "взлёт с востока: " + path.start());
        h.assertTrue(path.at(path.ticks()).distanceTo(path.end()) < 0.01, "конец пути — цель");
        launchWhenLoaded(h, e, () -> h.runAfterDelay(60, () -> {
            BallisticMissile m = NukeEvent.missileOf(e);
            h.assertTrue(m != null, "ракета в мире");
            h.assertTrue(m.getX() > target.getX() + 60 && m.getDeltaMovement().x < -1, "летит с востока на запад: " + m.position() + " " + m.getDeltaMovement());
            h.assertTrue(level.isPositionEntityTicking(m.blockPosition()), "чанк под ракетой тикает");
            h.assertTrue(m.getType().is(net.minecraft.tags.TagKey.create(net.minecraft.core.registries.Registries.ENTITY_TYPE,
                    ResourceLocation.parse("create_radar:radar_missile"))), "радары видят её как ракету");
            // обычный снаряд не сбивает
            AbstractArrow arrow = EntityType.ARROW.create(level);
            arrow.setPos(m.position());
            m.hurt(level.damageSources().arrow(arrow, null), 1000);
            m.hurt(level.damageSources().explosion(null, null), 1000);
            h.assertTrue(!m.isRemoved() && m.takeHits() == 0, "обычные попадания не останавливают");
            h.runAfterDelay(3, () -> {
                h.assertTrue(NukeEvent.phase(e) == NukeEvent.FLIGHT, "и полёт идёт дальше");
                config(false);
                clean(h);
                h.assertTrue(m.isRemoved(), "остановка события убирает ракету");
                h.succeed();
            });
        }));
    }

    /** Перехватчик сбивает → боеголовка в земле → редстоун → взрыв и радиация. */
    @GameTest(template = "empty", batch = "missile_down", timeoutTicks = 20000)
    public static void interceptorLeavesWarhead(GameTestHelper h) {
        MinecraftServer server = clean(h);
        ServerLevel level = h.getLevel();
        config(true);
        BlockPos target = h.absolutePos(BlockPos.ZERO).offset(0, 0, 6000);
        ActiveEvent e = NukeEvent.start(server, "viva_test", target, 1, 0).event();
        launchWhenLoaded(h, e, () -> h.runAfterDelay(60, () -> {
            BallisticMissile m = NukeEvent.missileOf(e);
            h.assertTrue(m != null, "ракета в мире");
            Projectile shot = shot(level);
            shot.setPos(m.getBoundingBox().getCenter().add(0, -8, 0));
            shot.setDeltaMovement(0, 12, 0);
            level.addFreshEntity(shot);
            h.runAfterDelay(3, () -> h.assertTrue(NukeEvent.phase(e) == NukeEvent.FALLING && m.downed(), "перехватчик сбил: фаза " + NukeEvent.phase(e)));
        }));
        when(h, () -> NukeEvent.phase(e) == NukeEvent.FALLING && !EventManager.isActive(server, EventKind.NUKE), () -> {
            CompoundPos at = new CompoundPos(e);
            h.assertTrue(level.getBlockState(at.pos).is(MissileRegistry.WARHEAD.get()), "боеголовка стоит: " + at.pos);
            h.assertTrue(!level.getBlockState(at.pos.below()).isAir(), "и воткнута в землю");
            var player = dev.rezus.vivacore.gametest.TestPlayers.player(h, new BlockPos(0, 1, 0));
            h.assertTrue(level.getBlockState(at.pos).getDestroyProgress(player, level, at.pos) == 0, "руками не ломается");
            level.setBlock(at.pos.north(), Blocks.REDSTONE_BLOCK.defaultBlockState(), 3);
            h.assertTrue(level.getBlockState(at.pos).isAir(), "сигнал — боеголовка сработала");
            ActiveEvent boom = EventData.get(server).first(EventKind.NUKE);
            h.assertTrue(boom != null && NukeEvent.phase(boom) == NukeEvent.DETONATING, "идёт взрыв");
            h.runAfterDelay(10, () -> {
                h.assertTrue(level.getBlockState(at.pos.below()).isAir() || !level.getFluidState(at.pos.below()).isEmpty(), "взрыв не выбил грунт под боеголовкой: " + at.pos + " " + level.getBlockState(at.pos.below()));
                h.assertTrue(NukeEvent.phase(boom) == NukeEvent.FALLOUT, "и осталась радиация");
                config(false);
                clean(h);
                h.succeed();
            });
        });
    }

    /**
     * Перезапуск сервера во время полёта: событие — туда и обратно через NBT, сущность пропала (не сохраняется), карта ракет
     * пуста. Ракета продолжает с того же места, она одна, удар один.
     */
    @GameTest(template = "empty", batch = "missile_restart", timeoutTicks = 20000)
    public static void restartKeepsFlight(GameTestHelper h) {
        MinecraftServer server = clean(h);
        ServerLevel level = h.getLevel();
        config(true);
        BlockPos target = h.absolutePos(BlockPos.ZERO).offset(-6000, 0, 0);
        ActiveEvent e = NukeEvent.start(server, "viva_test", target, 1, 270).event();
        launchWhenLoaded(h, e, () -> h.runAfterDelay(60, () -> {
            BallisticMissile m = NukeEvent.missileOf(e);
            h.assertTrue(m != null, "ракета в мире");
            h.assertTrue(!m.getType().canSerialize(), "сущность в чанк не пишется — после загрузки не будет двойника");
            int flown = e.data().getInt(NukeEvent.FLOWN);
            EventData loaded = EventData.load(EventData.get(server).save(new net.minecraft.nbt.CompoundTag(), level.registryAccess()), level.registryAccess());
            ActiveEvent same = loaded.byId(e.id());
            h.assertTrue(same != null && NukeEvent.phase(same) == NukeEvent.FLIGHT && same.data().getInt(NukeEvent.FLOWN) == flown
                    && NukeEvent.path(same).equals(NukeEvent.path(e)), "событие, фаза, пройденный путь и маршрут сохранены");
            m.discard();
            NukeEvent.onServerStopped();
            h.runAfterDelay(3, () -> {
                var near = level.getEntitiesOfClass(BallisticMissile.class, m.getBoundingBox().inflate(40));
                h.assertTrue(near.size() == 1 && near.getFirst() != m, "после запуска одна новая ракета: " + near.size());
                h.assertTrue(near.getFirst().position().distanceTo(NukeEvent.path(e).at(e.data().getInt(NukeEvent.FLOWN))) < 3, "на своём месте пути");
                when(h, () -> NukeEvent.phase(e) == NukeEvent.FALLOUT, () -> {
                    h.assertTrue(near.getFirst().isRemoved() && EventData.get(server).events().size() == 1, "удар один, ракеты нет, событие одно");
                    config(false);
                    clean(h);
                    h.succeed();
                });
            });
        }));
    }

    private record CompoundPos(BlockPos pos) {
        CompoundPos(ActiveEvent e) {
            this(new BlockPos(e.data().getInt(NukeEvent.X), e.data().getInt(NukeEvent.Y), e.data().getInt(NukeEvent.Z)));
        }
    }

    /** С CBC — настоящий снаряд из патрона, без него — стрела с меткой перехватчика. */
    private static Projectile shot(ServerLevel level) {
        if (ModList.get().isLoaded("createbigcannons")) {
            Projectile p = dev.rezus.vivacore.compat.CbcCompat.projectileForTests(new ItemStack(MissileRegistry.INTERCEPTOR_ROUND.get()), level);
            VivaCore.LOGGER.info("Viva Core GameTest: перехватчик — снаряд CBC {}", p);
            return p;
        }
        AbstractArrow arrow = EntityType.ARROW.create(level);
        arrow.addTag(BallisticMissile.INTERCEPTOR_TAG);
        return arrow;
    }

    /** Не сбили, чанки цели были выгружены: малый щит пропускает взрыв, большой держит. */
    @GameTest(template = "empty", batch = "missile_shield_small", timeoutTicks = 900)
    public static void unloadedSmallShieldLetsThrough(GameTestHelper h) {
        unloadedTarget(h, ShieldTier.SMALL, 9000, false);
    }

    @GameTest(template = "empty", batch = "missile_shield_large", timeoutTicks = 900)
    public static void unloadedLargeShieldHolds(GameTestHelper h) {
        unloadedTarget(h, ShieldTier.LARGE, 12000, true);
    }

    private static void unloadedTarget(GameTestHelper h, ShieldTier tier, int far, boolean holds) {
        MinecraftServer server = clean(h);
        ServerLevel level = h.getLevel();
        config(true);
        int stage = ServerStage.get(server);
        ServerStage.set(server, 5);
        BlockPos base = h.absolutePos(BlockPos.ZERO).offset(far, 0, 0);
        BlockPos target = new BlockPos((base.getX() >> 4 << 4) + 8, 0, (base.getZ() >> 4 << 4) + 8);
        level.getChunk(target);
        int y = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, target.getX(), target.getZ()) + 6;
        // блок в точке удара — в воздухе: в полной сборке тут бывает океан, а вода гасит взрыв
        BlockPos house = new BlockPos(target.getX(), y - 1, target.getZ());
        BlockPos motor = new BlockPos(target.getX() + 3, y, target.getZ() + 3);
        level.setBlock(motor, BuiltInRegistries.BLOCK.get(ResourceLocation.parse("create:creative_motor")).defaultBlockState()
                .setValue(BlockStateProperties.FACING, Direction.UP), 3);
        level.setBlock(motor.above(), ShieldRegistry.BLOCKS.get(tier).get().defaultBlockState(), 3);
        level.setBlock(house, Blocks.DIRT.defaultBlockState(), 3);
        if (level.getBlockEntity(motor) instanceof CreativeMotorBlockEntity m) m.generatedSpeed.setValue(256);
        ChunkHold hold = new ChunkHold(level, target, true);
        h.runAfterDelay(60, () -> {
            h.assertTrue(level.getBlockEntity(motor.above()) instanceof ShieldBlockEntity be && be.active(), tier + ": щит включён до выгрузки");
            hold.release();
        });
        h.runAfterDelay(260, () -> {
            h.assertTrue(!level.isLoaded(target), "чанк цели выгружен");
            ActiveEvent e = NukeEvent.start(server, "viva_test", target, 1, 180).event();
            NukeEvent.launch(server, e);
            int ticks = NukeEvent.path(e).ticks();
            h.runAfterDelay(ticks + 15, () -> {
                h.assertTrue(NukeEvent.phase(e) == NukeEvent.FALLOUT, "взрыв был: фаза " + NukeEvent.phase(e));
                boolean whole = !level.getBlockState(house).isAir();
                // выгрузка чанка щит не гасит (так и задумано), поэтому убираем сами: иначе он накрывает соседние тесты
                level.setBlock(motor.above(), Blocks.AIR.defaultBlockState(), 3);
                level.setBlock(motor, Blocks.AIR.defaultBlockState(), 3);
                h.assertFalse(dev.rezus.vivacore.shield.Shields.covers(level, target), tier + ": щит убран за собой");
                ServerStage.set(server, stage);
                config(false);
                clean(h);
                h.assertTrue(whole == holds, tier + ": " + (holds ? "щит держит — земля цела" : "щит пропускает — воронка") + ", цела: " + whole);
                h.succeed();
            });
        });
    }

    private record ChunkHold(ServerLevel level, BlockPos pos, boolean on) {
        ChunkHold {
            for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) level.setChunkForced((pos.getX() >> 4) + dx, (pos.getZ() >> 4) + dz, true);
        }

        void release() {
            for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) level.setChunkForced((pos.getX() >> 4) + dx, (pos.getZ() >> 4) + dz, false);
        }
    }

    /**
     * Только в полной сборке: Create: Radars относит ракету к категории MISSILE, её берёт автонаведение при включённом
     * фильтре «снаряды», а без него — нет. Код мода зовём отражением: в dev его нет.
     */
    @GameTest(template = "empty", batch = "missile_radar", timeoutTicks = 100)
    public static void radar(GameTestHelper h) {
        if (!ModList.get().isLoaded("create_radar")) {
            h.succeed();
            return;
        }
        ServerLevel level = h.getLevel();
        BallisticMissile m = new BallisticMissile(MissileRegistry.MISSILE.get(), level);
        Vec3 radar = h.absoluteVec(Vec3.ZERO);
        m.fly(radar.add(100, 40, 0), new Vec3(-1.5, 0, 0));
        try {
            Class<?> trackType = Class.forName("com.happysg.radar.block.radar.track.RadarTrack");
            Object track = trackType.getConstructor(net.minecraft.world.entity.Entity.class).newInstance(m);
            Object category = trackType.getMethod("trackCategory").invoke(track);
            h.assertTrue(category.toString().equals("MISSILE"), "категория радара: " + category);
            Class<?> targeting = Class.forName("com.happysg.radar.block.behavior.networks.config.TargetingConfig");
            Class<?> ident = Class.forName("com.happysg.radar.block.behavior.networks.config.IdentificationConfig");
            var pick = Class.forName("com.happysg.radar.block.behavior.networks.config.AutoTargetingHelper").getMethod("pickAutoTarget",
                    targeting, Vec3.class, java.util.Collection.class, java.util.List.class, ident, ServerLevel.class);
            var make = targeting.getConstructors()[0];
            Object on = make.newInstance(false, false, false, false, true, true, true, false, false);
            Object off = make.newInstance(false, false, true, true, false, true, true, false, false);
            h.assertTrue(pick.invoke(null, on, radar, java.util.List.of(track), java.util.List.of(), null, level) == track, "фильтр «снаряды» включён — цель выбрана");
            h.assertTrue(pick.invoke(null, off, radar, java.util.List.of(track), java.util.List.of(), null, level) == null, "без фильтра «снаряды» турель ракету не берёт");
            VivaCore.LOGGER.info("Viva Core GameTest: Create: Radars видит ракету как {} и берёт в автонаведение", category);
        } catch (ReflectiveOperationException ex) {
            h.fail("Create: Radars изменился: " + ex);
        }
        h.succeed();
    }
}
