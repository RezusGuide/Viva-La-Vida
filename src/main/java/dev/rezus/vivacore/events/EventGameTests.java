package dev.rezus.vivacore.events;

import dev.rezus.vivacore.VivaConfig;
import dev.rezus.vivacore.VivaCore;
import dev.rezus.vivacore.army.ArmyEntities;
import dev.rezus.vivacore.army.MachineType;
import dev.rezus.vivacore.gametest.TestPlayers;
import dev.rezus.vivacore.home.HomeData;
import dev.rezus.vivacore.mixin.RaidAccessor;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.raid.Raid;
import net.minecraft.world.entity.raid.Raider;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.event.entity.player.CanPlayerSleepEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Ивенты по командам (задача 14; номера в «09 Тесты» нет). Ивенты общие на весь сервер, поэтому каждый тест — в своей
 * пачке и в конце всё останавливает. Игроков на GameTestServer нет: таймеры стоят (pauseWhenEmpty), время двигает
 * {@link EventManager#advance}.
 */
@GameTestHolder(VivaCore.MOD_ID)
@PrefixGameTestTemplate(false)
public final class EventGameTests {
    private EventGameTests() {}

    private static MinecraftServer clean(GameTestHelper h) {
        MinecraftServer server = h.getLevel().getServer();
        EventManager.stop(server, null);
        return server;
    }

    private static ActiveEvent start(GameTestHelper h, EventKind kind, int days) {
        EventManager.Started s = EventManager.start(h.getLevel().getServer(), kind, days * EventText.DAY, new CompoundTag());
        h.assertTrue(s.event() != null, kind + " запускается: " + s.error());
        return s.event();
    }

    private static BossType boss(String id) {
        return BossType.byId(id);
    }

    // ---------------------------------------------------------------- движок

    @GameTest(template = "empty", batch = "events_timer")
    public static void timerStopAndConflicts(GameTestHelper h) {
        MinecraftServer server = clean(h);
        ActiveEvent z = start(h, EventKind.ZOMBIE, 3);
        h.assertTrue(EventManager.hud(server).entries().size() == 1 && EventManager.hud(server).entries().get(0).kind().equals("zombie"), "плашка есть");
        EventManager.advance(server, 2 * EventText.DAY);
        h.assertTrue(z.remaining() == EventText.DAY && EventText.days(z.remaining()) == 1, "остался день: " + z.remaining());
        h.assertTrue(EventManager.start(server, EventKind.ZOMBIE, 100, new CompoundTag()).error() != null, "второй такой же — отказ");
        h.assertTrue(EventManager.start(server, EventKind.SPRING, 100, new CompoundTag()).error() != null, "весна и зомби — конфликт");
        h.assertTrue(BloodMoonEvent.start(server, 1).event() != null, "луна и зомби — можно вместе");
        EventManager.advance(server, EventText.DAY - 1);
        h.assertTrue(EventManager.isActive(server, EventKind.ZOMBIE), "за тик до конца ещё идёт");
        EventManager.advance(server, 1);
        h.assertTrue(!EventManager.isActive(server, EventKind.ZOMBIE) && EventManager.hud(server).entries().stream().noneMatch(x -> x.kind().equals("zombie")), "время вышло — ивента и плашки нет");
        h.assertTrue(EventManager.isActive(server, EventKind.BLOODMOON), "второй ивент не задет");
        h.assertTrue(EventManager.stop(server, null) == 1 && EventData.get(server).isEmpty(), "stop all");
        h.assertTrue(EventText.form(1).equals("one") && EventText.form(21).equals("many_one") && EventText.form(3).equals("few")
                && EventText.form(5).equals("many") && EventText.form(11).equals("many") && EventText.form(12).equals("many"), "день / дня / дней");
        // пустой сервер: таймер стоит
        ActiveEvent paused = start(h, EventKind.ZOMBIE, 1);
        h.runAfterDelay(10, () -> {
            h.assertTrue(paused.remaining() == EventText.DAY, "без игроков таймер стоит: " + paused.remaining());
            clean(h);
            h.succeed();
        });
    }

    @GameTest(template = "empty", batch = "events_save")
    public static void survivesRestart(GameTestHelper h) {
        MinecraftServer server = clean(h);
        ActiveEvent z = start(h, EventKind.ZOMBIE, 5);
        EventManager.advance(server, 30000);
        BlockPos far = h.absolutePos(BlockPos.ZERO).offset(5000, 0, 5000);
        ActiveEvent b = BossHuntEvent.start(server, boss("ravager"), 2 * EventText.DAY, far).event();
        BloodMoonEvent.start(server, 2);
        CompoundTag tag = EventData.get(server).save(new CompoundTag(), server.registryAccess());
        EventData loaded = EventData.load(tag, server.registryAccess());
        h.assertTrue(loaded.events().size() == 3, "все три на месте: " + tag);
        ActiveEvent z2 = loaded.byId(z.id()), b2 = loaded.byId(b.id());
        h.assertTrue(z2 != null && z2.kind() == EventKind.ZOMBIE && z2.remaining() == 5 * EventText.DAY - 30000 && z2.total() == z.total(), "таймер сохранён");
        h.assertTrue(b2 != null && b2.data().equals(b.data()), "место босса сохранено");
        h.assertTrue(EventManager.hud(server).entries().stream().anyMatch(x -> x.kind().equals("boss") && x.icon().equals("minecraft:ravager")), "у босса на плашке — его яйцо");
        h.assertTrue(loaded.add(EventKind.ZOMBIE, 1, new CompoundTag()).id() > b.id(), "номера не повторяются");
        tag.getList("events", 10).getCompound(0).putString("kind", "из_будущего");
        h.assertTrue(EventData.load(tag, server.registryAccess()).events().size() == 2, "неизвестный вид пропущен, остальные целы");
        clean(h);
        h.succeed();
    }

    @GameTest(template = "empty", batch = "events_commands")
    public static void commands(GameTestHelper h) {
        MinecraftServer server = clean(h);
        var src = server.createCommandSourceStack().withSuppressedOutput();
        var dispatcher = server.getCommands().getDispatcher();
        try {
            h.assertTrue(dispatcher.execute("viva admin event start zombie", src) == 1, "zombie");
            ActiveEvent z = EventData.get(server).first(EventKind.ZOMBIE);
            h.assertTrue(z.total() == VivaConfig.zombieDays() * EventText.DAY, "длительность из конфига");
            h.assertTrue(dispatcher.execute("viva admin event start zombie 2", src) == 0, "повтор — отказ");
            h.assertTrue(dispatcher.execute("viva admin event start boss ravager 3", src) == 1 && dispatcher.execute("viva admin event start boss core_guardian", src) == 1, "два разных босса");
            h.assertTrue(dispatcher.execute("viva admin event start boss ravager", src) == 0, "тот же босс — отказ");
            h.assertTrue(dispatcher.execute("viva admin event start boss nobody", src) == 0, "неизвестный босс — отказ");
            h.assertTrue(dispatcher.execute("viva admin event start bloodmoon 2", src) == 1 && dispatcher.execute("viva admin event list", src) == 4, "список из четырёх");
            h.assertTrue(dispatcher.execute("viva admin event stop boss", src) == 2 && dispatcher.execute("viva admin event stop all", src) == 2, "остановка по типу и всех");
            h.assertTrue(dispatcher.execute("viva admin event start spring", src) == 1 && dispatcher.execute("viva admin event stop spring", src) == 1, "весна");
            h.assertTrue(dispatcher.execute("viva admin event stop all", src) == 0, "останавливать нечего");
        } catch (com.mojang.brigadier.exceptions.CommandSyntaxException e) {
            h.fail("команда не разобрана: " + e.getMessage());
        }
        h.assertTrue(dispatcher.parse("viva admin event start raid Steve 3", src).getExceptions().isEmpty(), "raid разбирается");
        h.assertFalse(dispatcher.parse("viva admin event list", src.withPermission(0)).getContext().getNodes().size() > 1, "без прав команды нет");
        clean(h);
        h.succeed();
    }

    // ---------------------------------------------------------------- зомби

    private static Mob spawn(GameTestHelper h, EntityType<? extends Mob> type, MobSpawnType how) {
        ServerLevel level = h.getLevel();
        Mob mob = type.create(level);
        BlockPos pos = h.absolutePos(new BlockPos(0, 1, 0));
        mob.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, 0, 0);
        EventHooks.finalizeMobSpawn(mob, level, level.getCurrentDifficultyAt(pos), how, null);
        return mob;
    }

    private static List<Zombie> zombies(GameTestHelper h) {
        return h.getLevel().getEntitiesOfClass(Zombie.class, new AABB(h.absolutePos(BlockPos.ZERO)).inflate(6), ZombieEvent::isEventZombie);
    }

    @GameTest(template = "empty", batch = "events_zombie_spawn")
    public static void zombiesReplaceNaturalSpawn(GameTestHelper h) {
        MinecraftServer server = clean(h);
        h.setBlock(new BlockPos(0, 0, 0), Blocks.STONE);
        h.assertFalse(spawn(h, EntityType.SKELETON, MobSpawnType.NATURAL).isSpawnCancelled(), "без ивента — обычный спавн");
        start(h, EventKind.ZOMBIE, 5);
        h.assertTrue(spawn(h, EntityType.SKELETON, MobSpawnType.NATURAL).isSpawnCancelled(), "скелет отменён");
        h.assertTrue(zombies(h).size() == 1, "вместо него один зомби: " + zombies(h).size());
        h.assertTrue(spawn(h, EntityType.CREEPER, MobSpawnType.NATURAL).isSpawnCancelled() && zombies(h).size() == 2, "крипер — тоже");
        Mob own = spawn(h, EntityType.ZOMBIE, MobSpawnType.NATURAL);
        h.assertTrue(!own.isSpawnCancelled() && ZombieEvent.isEventZombie(own), "обычный зомби остаётся и помечен");
        h.assertFalse(spawn(h, EntityType.SKELETON, MobSpawnType.SPAWNER).isSpawnCancelled(), "спавнер не тронут");
        h.assertFalse(spawn(h, EntityType.SKELETON, MobSpawnType.SPAWN_EGG).isSpawnCancelled(), "яйцо не тронуто");
        h.assertFalse(spawn(h, EntityType.DROWNED, MobSpawnType.NATURAL).isSpawnCancelled(), "утопленник — в списке keep");
        h.assertFalse(spawn(h, ArmyEntities.type(MachineType.INFANTRY_LIGHT), MobSpawnType.NATURAL).isSpawnCancelled(), "машина ОРИОНа не тронута");
        h.assertFalse(spawn(h, EntityType.COW, MobSpawnType.NATURAL).isSpawnCancelled(), "корова не тронута");
        zombies(h).forEach(Entity::discard);
        clean(h);
        h.succeed();
    }

    private static boolean sunSensitive(Zombie z) {
        try {
            java.lang.reflect.Method m = Zombie.class.getDeclaredMethod("isSunSensitive");
            m.setAccessible(true);
            return (boolean) m.invoke(z);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    /**
     * Солнце: спрашиваем сам Zombie.isSunSensitive (его меняет ZombieMixin). Настоящий день в тесте не ставим — время
     * общее на весь мир и сбивает соседние тесты (так падал вертолёт).
     */
    @GameTest(template = "empty", batch = "events_zombie_sun")
    public static void zombiesDoNotBurnUntilEventEnds(GameTestHelper h) {
        MinecraftServer server = clean(h);
        Zombie marked = EntityType.ZOMBIE.create(h.getLevel()), plain = EntityType.ZOMBIE.create(h.getLevel());
        marked.getPersistentData().putBoolean(ZombieEvent.TAG, true);
        h.assertTrue(sunSensitive(marked) && sunSensitive(plain), "без ивента горят все");
        start(h, EventKind.ZOMBIE, 5);
        h.assertTrue(!sunSensitive(marked) && sunSensitive(plain), "во время ивента не горит только зомби ивента");
        Zombie husk = EntityType.HUSK.create(h.getLevel());
        h.assertFalse(sunSensitive(husk), "кадавр, как и прежде, не горит");
        EventManager.stop(server, EventKind.ZOMBIE);
        h.assertTrue(sunSensitive(marked), "после ивента горит (events.zombie.after = BURN)");
        h.succeed();
    }

    // ---------------------------------------------------------------- босс

    @GameTest(template = "empty", batch = "events_boss_time", timeoutTicks = 200)
    public static void bossLeavesOnTime(GameTestHelper h) {
        MinecraftServer server = clean(h);
        h.setBlock(new BlockPos(0, 0, 0), Blocks.STONE);
        BossType type = boss("core_guardian");
        ActiveEvent e = BossHuntEvent.start(server, type, EventText.DAY, h.absolutePos(new BlockPos(0, 1, 0))).event();
        h.runAfterDelay(45, () -> {
            h.assertTrue(BossHuntEvent.boss(server, e) instanceof LivingEntity, "босс поставлен");
            LivingEntity boss = (LivingEntity) BossHuntEvent.boss(server, e);
            double want = VivaConfig.machineHealth(MachineType.CORE_GUARDIAN) * type.health();
            h.assertTrue(Math.abs(boss.getMaxHealth() - want) < 1 && boss.getHealth() == boss.getMaxHealth(), "здоровье " + boss.getHealth() + " из " + want);
            // как после перезапуска: босс из NBT сохраняет усиление и метку
            CompoundTag saved = new CompoundTag();
            boss.saveWithoutId(saved);
            LivingEntity copy = (LivingEntity) boss.getType().create(h.getLevel());
            copy.load(saved);
            h.assertTrue(Math.abs(copy.getMaxHealth() - want) < 1 && !BossHuntEvent.staleOnLoad(server, copy), "усиление и метка переживают сохранение");
            copy.setUUID(java.util.UUID.randomUUID());
            h.assertTrue(BossHuntEvent.staleOnLoad(server, copy), "второй босс той же охоты (после вылета) лишний");
            copy.setUUID(boss.getUUID());
            e.data().remove("boss");
            h.assertTrue(!BossHuntEvent.staleOnLoad(server, copy) && BossHuntEvent.boss(server, e) == boss, "охота, забывшая босса, узнаёт его");
            EventManager.advance(server, EventText.DAY);
            h.assertTrue(boss.isRemoved() && EventData.get(server).isEmpty(), "время вышло — босса нет");
            h.assertTrue(BossHuntEvent.staleOnLoad(server, copy), "из выгруженного чанка он тоже не вернётся");
            h.succeed();
        });
    }

    @GameTest(template = "empty", batch = "events_boss_kill", timeoutTicks = 200)
    public static void bossKilledGivesReward(GameTestHelper h) {
        MinecraftServer server = clean(h);
        h.setBlock(new BlockPos(0, 0, 0), Blocks.STONE);
        ActiveEvent e = BossHuntEvent.start(server, boss("ravager"), EventText.DAY, h.absolutePos(new BlockPos(0, 1, 0))).event();
        h.runAfterDelay(45, () -> {
            LivingEntity boss = (LivingEntity) BossHuntEvent.boss(server, e);
            h.assertTrue(boss != null && boss.getMaxHealth() == 600f, "разоритель ×6: " + (boss == null ? null : boss.getMaxHealth()));
            ServerPlayer p = TestPlayers.player(h);
            boss.hurt(h.getLevel().damageSources().playerAttack(p), 100000f);
            h.assertTrue(boss.isAlive() && boss.getHealth() < 600f, "предел урона действует и на босса события: " + boss.getHealth());
            BossPace.forget(boss); // добиваем
            boss.setHealth(1);
            boss.invulnerableTime = 0;
            boss.hurt(h.getLevel().damageSources().playerAttack(p), 100000f);
            h.assertTrue(boss.isDeadOrDying() && EventData.get(server).isEmpty(), "убит — ивент закончен");
            List<ItemEntity> loot = h.getLevel().getEntitiesOfClass(ItemEntity.class, boss.getBoundingBox().inflate(4));
            h.assertTrue(loot.size() >= 4, "награда на месте: " + loot.size());
            loot.forEach(Entity::discard);
            boss.discard();
            h.succeed();
        });
    }

    /** Босс, который роняет добычу и не умирает по-настоящему (Йети из Bosses'Rise): охота всё равно кончается победой, и один раз. */
    @GameTest(template = "empty", batch = "events_boss_silent", timeoutTicks = 200)
    public static void bossSilentDeathWins(GameTestHelper h) {
        MinecraftServer server = clean(h);
        h.setBlock(new BlockPos(0, 0, 0), Blocks.STONE);
        ActiveEvent e = BossHuntEvent.start(server, boss("ravager"), EventText.DAY, h.absolutePos(new BlockPos(0, 1, 0))).event();
        h.succeedWhen(() -> {
            h.assertTrue(BossHuntEvent.boss(server, e) instanceof net.minecraft.world.entity.Mob, "босс ещё не поставлен");
            var boss = (net.minecraft.world.entity.Mob) BossHuntEvent.boss(server, e);
            var hit = h.getLevel().damageSources().playerAttack(TestPlayers.player(h, new BlockPos(1, 1, 1)));
            SilentDeath.died(boss, hit);
            boolean ended = EventData.get(server).isEmpty(), alive = boss.isAlive();
            SilentDeath.died(boss, hit); // второй раз — ничего
            boss.discard();
            h.assertTrue(ended && alive, "охота кончилась: " + ended + ", сам босс жив: " + alive);
        });
    }

    @GameTest(template = "empty", batch = "events_boss_place")
    public static void bossPlaceAndTypes(GameTestHelper h) {
        ServerLevel level = h.getLevel().getServer().overworld();
        BlockPos spawn = level.getSharedSpawnPos();
        for (int i = 0; i < 20; i++) {
            BlockPos p = BossHuntEvent.randomPlace(level, level.getRandom());
            double d = Math.hypot(p.getX() - spawn.getX(), p.getZ() - spawn.getZ());
            h.assertTrue(d >= VivaConfig.bossMinDistance() - 2 && d <= VivaConfig.bossMaxDistance() + 2, "расстояние от спавна: " + d);
        }
        BossType t = BossType.parse("giant = minecraft:iron_golem | 3 | minecraft:chests/simple_dungeon");
        h.assertTrue(t != null && t.entity() == EntityType.IRON_GOLEM && t.health() == 3 && t.loot().location().getPath().equals("chests/simple_dungeon"), "новый тип — одна строка");
        h.assertTrue(BossType.parse("x=nomod:nobody|2") == null && BossType.parse("x=minecraft:cow|много") == null && BossType.parse("мусор") == null, "ошибки не принимаются");
        String north = BossHuntEvent.place(BlockPos.ZERO, 0, -2300, BossHuntEvent.Announce.DIRECTION).toString();
        h.assertTrue(north.contains("side.n'") && north.contains("2500"), "направление: " + north);
        String southWest = BossHuntEvent.place(BlockPos.ZERO, -1500, 1500, BossHuntEvent.Announce.DIRECTION).toString();
        h.assertTrue(southWest.contains("side.sw'"), "направление: " + southWest);
        h.succeed();
    }

    // ---------------------------------------------------------------- рейд

    private static void force(GameTestHelper h, boolean on) {
        ChunkPos c = new ChunkPos(h.absolutePos(BlockPos.ZERO));
        for (int x = -7; x <= 7; x++) for (int z = -7; z <= 7; z++) h.getLevel().setChunkForced(c.x + x, c.z + z, on);
    }

    @GameTest(template = "empty", batch = "events_raid_target")
    public static void raidTarget(GameTestHelper h) {
        MinecraftServer server = h.getLevel().getServer();
        ServerPlayer p = TestPlayers.player(h);
        var profile = p.getGameProfile();
        h.assertTrue(RaidEvent.target(server, profile, null) == null, "не в сети и без дома — некуда");
        h.assertTrue(RaidEvent.target(server, profile, p).pos().equals(p.blockPosition()), "без дома и кровати — где стоит");
        BlockPos bed = p.blockPosition().offset(100, 0, 0), home = p.blockPosition().offset(200, 0, 0);
        p.setRespawnPosition(h.getLevel().dimension(), bed, 0, true, false);
        h.assertTrue(RaidEvent.target(server, profile, p).pos().equals(bed), "точка возрождения");
        HomeData homes = HomeData.get(server);
        homes.approve(List.of(p.getUUID()), 2, GlobalPos.of(h.getLevel().dimension(), home));
        h.assertTrue(RaidEvent.target(server, profile, p).pos().equals(home), "дом важнее кровати");
        h.assertTrue(RaidEvent.target(server, profile, null).pos().equals(home), "дом — и без игрока в сети");
        homes.remove(p.getUUID());
        h.succeed();
    }

    /** Деревня фелинов — никогда не цель (Батыр 20.12): кровать в микро-домике → база или игрок вне деревни; всё в деревне → пропуск. */
    @GameTest(template = "empty", batch = "events_raid_village")
    public static void villageIsNeverTarget(GameTestHelper h) {
        MinecraftServer server = clean(h);
        ServerPlayer p = TestPlayers.player(h);
        p.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
        var profile = p.getGameProfile();
        BlockPos hut = p.blockPosition(), out = hut.offset(400, 0, 0);
        dev.rezus.vivacore.village.VillageTestBox.with(server, new net.minecraft.world.level.levelgen.structure.BoundingBox(
                hut.getX() - 30, hut.getY() - 10, hut.getZ() - 30, hut.getX() + 30, hut.getY() + 20, hut.getZ() + 30), () -> {
            p.setRespawnPosition(h.getLevel().dimension(), hut, 0, true, false);
            h.assertTrue(RaidEvent.target(server, profile, p) == null, "кровать и игрок в деревне — цели нет");
            GlobalPos there = GlobalPos.of(h.getLevel().dimension(), hut);
            h.assertTrue(NukeEvent.start(server, "x", hut, 1).event() == null && RaidEvent.start(server, "x", there, 1, 1200).event() == null, "и вручную по деревне нельзя");
            h.assertTrue(RaidEvent.village(server, GlobalPos.of(h.getLevel().dimension(), hut.offset(30 + VivaConfig.eventVillageMargin(), 0, 0))), "у края защиты — тоже деревня");
            p.setPos(out.getX(), out.getY(), out.getZ());
            h.assertTrue(RaidEvent.target(server, profile, p).pos().equals(p.blockPosition()), "кровать в микро-домике — удар по игроку вне деревни");
            BlockPos bed = out.offset(50, 0, 50);
            p.setRespawnPosition(h.getLevel().dimension(), bed, 0, true, false);
            p.setPos(hut.getX(), hut.getY(), hut.getZ());
            h.assertTrue(RaidEvent.target(server, profile, p).pos().equals(bed), "игрок в деревне, база снаружи — по базе");
            HomeData homes = HomeData.get(server);
            homes.approve(List.of(p.getUUID()), 2, there);
            h.assertTrue(RaidEvent.target(server, profile, p).pos().equals(bed), "дом в деревне не считается");
            homes.remove(p.getUUID());
        });
        var c = new net.minecraft.world.level.ChunkPos(5, 5);
        h.assertTrue(dev.rezus.vivacore.compat.FtbChunksCompat.densest(List.of(new net.minecraft.world.level.ChunkPos(-90, 0), new net.minecraft.world.level.ChunkPos(4, 5), c,
                new net.minecraft.world.level.ChunkPos(7, 5), new net.minecraft.world.level.ChunkPos(8, 5))).equals(c)
                && dev.rezus.vivacore.compat.FtbChunksCompat.densest(List.of()) == null, "чанки FTB: середина базы, а не одинокий чанк");
        h.succeed();
    }

    /** Настоящий рейд вдали от деревень: волна пришла, разбойники перебиты — победа. */
    @GameTest(template = "empty", batch = "events_raid_win", timeoutTicks = 1600, skyAccess = true)
    public static void raidOnBaseWithoutVillage(GameTestHelper h) {
        MinecraftServer server = clean(h);
        ServerLevel level = h.getLevel();
        BlockPos center = h.absolutePos(BlockPos.ZERO);
        force(h, true);
        h.assertFalse(level.isVillage(center), "деревни здесь нет");
        GlobalPos target = GlobalPos.of(level.dimension(), center);
        EventManager.Started s = RaidEvent.start(server, "Steve", target, 3, 2 * EventText.DAY);
        h.assertTrue(s.event() != null, "рейд запущен: " + s.error());
        Raid waiting = RaidEvent.raid(server, s.event());
        h.assertTrue(RaidEvent.waits(waiting), "у дома никого — рейд стоит, победы без боя нет");
        s.event().data().putBoolean(RaidEvent.ALONE, true);
        h.assertFalse(RaidEvent.waits(waiting), "тест без игрока — рейд идёт");
        Raid raid = RaidEvent.raid(server, s.event());
        h.assertTrue(raid.getRaidOmenLevel() == 3 && ((RaidAccessor) raid).vivacore$numGroups() == VivaConfig.raidBaseWaves() + 3, "волны по уровню");
        h.assertTrue(RaidEvent.start(server, "Alex", target, 1, 100).error() != null, "второй рейд в том же месте — отказ");
        // для скорости — одна волна без добавочной
        ((RaidAccessor) raid).vivacore$setNumGroups(1);
        raid.setRaidOmenLevel(1);
        boolean[] wave = {false, false};
        h.onEachTick(() -> {
            if (raid.getGroupsSpawned() > 0 && raid.getTotalRaidersAlive() > 0) {
                wave[0] = true;
                for (Raider r : raid.getAllRaiders()) for (var g : r.goalSelector.getAvailableGoals()) {
                    if (g.getGoal() instanceof net.minecraft.world.entity.ai.goal.PathfindToRaidGoal<?> && g.canUse()) wave[1] = true;
                }
                for (Raider r : List.copyOf(raid.getAllRaiders())) r.kill();
            }
        });
        h.succeedWhen(() -> {
            h.assertTrue(wave[0], "волна пришла; статус: стоп=" + raid.isStopped() + " волн=" + raid.getGroupsSpawned());
            h.assertTrue(!wave[1], "«идти к рейду» у базы не держит разбойника — он может бить");
            h.assertTrue(raid.isVictory() && EventData.get(server).isEmpty(), "победа — ивент закончен");
            force(h, false);
        });
    }

    @GameTest(template = "empty", batch = "events_raid_stop", timeoutTicks = 1200, skyAccess = true)
    public static void raidStopRemovesRaiders(GameTestHelper h) {
        MinecraftServer server = clean(h);
        ServerLevel level = h.getLevel();
        force(h, true);
        ActiveEvent e = RaidEvent.start(server, "Steve", GlobalPos.of(level.dimension(), h.absolutePos(BlockPos.ZERO)), 1, EventText.DAY).event();
        e.data().putBoolean(RaidEvent.ALONE, true);
        Raid raid = RaidEvent.raid(server, e);
        boolean[] done = {false};
        h.succeedWhen(() -> {
            if (!done[0]) {
                h.assertTrue(raid.getTotalRaidersAlive() > 0, "ждём волну");
                List<Raider> raiders = List.copyOf(raid.getAllRaiders());
                EventManager.advance(server, EventText.DAY);
                h.assertTrue(raiders.stream().allMatch(Entity::isRemoved) && raid.isStopped() && EventData.get(server).isEmpty(), "время вышло — рейд ушёл");
                done[0] = true;
                force(h, false);
            }
        });
    }

    // ---------------------------------------------------------------- луна и весна

    /** Время суток подаётся прямо в {@link BloodMoonEvent#update}: менять время всего мира в тесте нельзя. */
    @GameTest(template = "empty", batch = "events_bloodmoon")
    public static void bloodMoonNight(GameTestHelper h) {
        MinecraftServer server = clean(h);
        ActiveEvent e = BloodMoonEvent.start(server, 1).event();
        BloodMoonEvent.update(server, e, 6000);
        h.assertFalse(BloodMoonEvent.risen(server), "днём луны ещё нет");
        h.assertTrue(e.remaining() == 17000, "до рассвета ближайшей ночи: " + e.remaining());
        Mob day = spawn(h, EntityType.HUSK, MobSpawnType.NATURAL);
        h.assertTrue(day.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE) == 3.0, "днём мобы обычные");
        BloodMoonEvent.update(server, e, 14000);
        h.assertTrue(BloodMoonEvent.risen(server) && e.remaining() == 9000, "ночью взошла, до рассвета " + e.remaining());
        Mob night = spawn(h, EntityType.HUSK, MobSpawnType.NATURAL);
        h.assertTrue(Math.abs(night.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE) - 3.0 * VivaConfig.bloodMoonDamage()) < 1e-6, "ночью бьют сильнее");
        h.assertTrue(night.getMaxHealth() >= 20 * VivaConfig.bloodMoonHealth() - 1e-3 && night.getHealth() == night.getMaxHealth(), "и крепче: " + night.getMaxHealth());
        ServerPlayer p = TestPlayers.player(h);
        p.moveTo(night.getX() + 20, night.getY(), night.getZ());
        night.setTarget(null);
        h.getLevel().addFreshEntity(night);
        BloodMoonEvent.hunt(p);
        h.assertTrue(night.getTarget() == p, "моб луны чует игрока за 20 блоков и без прямой видимости: " + night.getTarget());
        night.discard();
        CanPlayerSleepEvent sleep = NeoForge.EVENT_BUS.post(new CanPlayerSleepEvent(p, p.blockPosition(), null));
        h.assertTrue(sleep.getProblem() == Player.BedSleepingProblem.OTHER_PROBLEM, "не уснуть");
        BloodMoonEvent.update(server, e, 23100);
        h.assertFalse(EventManager.isActive(server, EventKind.BLOODMOON), "рассвет — ивент кончился");
        // две ночи: после первого рассвета ещё идёт
        ActiveEvent two = BloodMoonEvent.start(server, 2).event();
        BloodMoonEvent.update(server, two, 14000);
        BloodMoonEvent.update(server, two, 100);
        h.assertTrue(EventManager.isActive(server, EventKind.BLOODMOON) && two.remaining() == 22900, "вторая ночь впереди: " + two.remaining());
        clean(h);
        h.succeed();
    }

    @GameTest(template = "empty", batch = "events_spring")
    public static void springIsCalmAndGrows(GameTestHelper h) {
        clean(h);
        start(h, EventKind.SPRING, 1);
        h.assertTrue(spawn(h, EntityType.SKELETON, MobSpawnType.NATURAL).isSpawnCancelled(), "враждебный спавн отменён");
        h.assertFalse(spawn(h, EntityType.SKELETON, MobSpawnType.SPAWNER).isSpawnCancelled(), "спавнер работает");
        h.assertFalse(spawn(h, ArmyEntities.type(MachineType.INFANTRY_LIGHT), MobSpawnType.NATURAL).isSpawnCancelled(), "машины — не её забота");
        h.setBlock(new BlockPos(0, 0, 0), Blocks.FARMLAND);
        h.setBlock(new BlockPos(0, 1, 0), Blocks.WHEAT);
        int n = SpringEvent.grow(h.getLevel(), h.absolutePos(new BlockPos(0, 1, 0)), 400000);
        h.assertTrue(n > 0, "пшеница получает лишние тики: " + n);
        h.setBlock(new BlockPos(0, 1, 0), Blocks.AIR);
        clean(h);
        h.succeed();
    }
}
