package dev.rezus.vivacore.events;

import dev.rezus.vivacore.VivaConfig;
import dev.rezus.vivacore.VivaCore;
import dev.rezus.vivacore.compat.HostileSkiesCompat;
import dev.rezus.vivacore.compat.SnowRealMagicCompat;
import dev.rezus.vivacore.protection.AirRaidGate;
import dev.rezus.vivacore.shield.Shields;
import dev.rezus.vivacore.stage.ServerStage;
import java.util.HashMap;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Pillager;
import net.minecraft.world.entity.raid.Raid;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * «Мародёры» и оттепель после «Вечного снега» (задача 22, продолжение, п. B и 2; номера в «09 Тесты» нет).
 * Корабли и Snow Real Magic по-настоящему проверяются только в полной сборке ({@code gametest/FullPackTests}).
 */
@GameTestHolder(VivaCore.MOD_ID)
@PrefixGameTestTemplate(false)
public final class MarauderGameTests {
    private MarauderGameTests() {}

    private static MinecraftServer clean(GameTestHelper h) {
        MinecraftServer server = h.getLevel().getServer();
        EventManager.stop(server, null);
        return server;
    }

    /** Запуск: ванильный рейд, набор кораблей по стадии, команды, повтор в том же месте — отказ. */
    @GameTest(template = "empty", batch = "marauders_start")
    public static void maraudersStart(GameTestHelper h) {
        MinecraftServer server = clean(h);
        h.assertTrue(MarauderEvent.fleet(1).size() == VivaConfig.marauderShipCount() && MarauderEvent.fleet(1).contains("hostile_skies:karve_t1"), "стадия 1: " + MarauderEvent.fleet(1));
        h.assertTrue(MarauderEvent.fleet(2).equals(MarauderEvent.fleet(1)) && MarauderEvent.fleet(4).contains("hostile_skies:graf_t2")
                && MarauderEvent.fleet(5).contains("hostile_skies:sky_reaver_t3"), "старшие стадии — корабли больше");
        GlobalPos at = GlobalPos.of(h.getLevel().dimension(), h.absolutePos(BlockPos.ZERO));
        ActiveEvent e = MarauderEvent.start(server, "Steve", at, 2, EventText.DAY).event();
        h.assertTrue(e != null, "событие запущено");
        Raid raid = RaidEvent.raid(server, e);
        h.assertTrue(raid != null && RaidEvent.countsAsVillage(raid, at.pos()), "по земле — ванильный рейд, база считается деревней");
        h.assertTrue(RaidEvent.start(server, "Alex", at, 1, 100).error() != null, "набег туда же — отказ");
        h.assertTrue(EventManager.hud(server).entries().get(0).kind().equals("marauders"), "плашка");
        var src = server.createCommandSourceStack().withSuppressedOutput();
        var dispatcher = server.getCommands().getDispatcher();
        h.assertTrue(dispatcher.parse("viva admin event start marauders Steve 3", src).getExceptions().isEmpty()
                && dispatcher.parse("viva admin event start marauders here", src).getExceptions().isEmpty(), "команды разбираются");
        clean(h);
        h.assertTrue(raid.isStopped(), "остановили — рейд снят");
        h.succeed();
    }

    /** Под щитом сундук не трогают, без щита — мародёр сам доходит, забирает и роняет при смерти. */
    @GameTest(template = "empty", batch = "marauders_loot", timeoutTicks = 1200)
    public static void lootOnlyOutsideShield(GameTestHelper h) {
        MinecraftServer server = clean(h);
        ServerLevel level = h.getLevel();
        BlockPos chest = h.absolutePos(new BlockPos(5, 1, 1)), from = h.absolutePos(new BlockPos(0, 1, 1)), shield = h.absolutePos(new BlockPos(2, 1, 4));
        for (int x = -1; x <= 6; x++) level.setBlock(h.absolutePos(new BlockPos(x, 0, 1)), Blocks.STONE.defaultBlockState(), 3);
        level.setBlock(chest, Blocks.CHEST.defaultBlockState(), 3);
        Container box = (Container) level.getBlockEntity(chest);
        box.setItem(0, new ItemStack(Items.DIAMOND, 7));
        box.setItem(5, new ItemStack(Items.COD, 3));
        Pillager thief = EntityType.PILLAGER.create(level);
        thief.moveTo(from.getX() + 0.5, from.getY(), from.getZ() + 0.5);
        thief.targetSelector.removeAllGoals(g -> true); // не отвлекаться на тестовых игроков соседних тестов

        Shields.set(level, shield, 1);
        h.assertTrue(MarauderLootGoal.find(level, from, 16, new HashMap<>()) == null && MarauderLootGoal.steal(level, chest, thief) == 0, "под щитом не грабят");
        Shields.clear(level, shield);
        h.assertTrue(chest.equals(MarauderLootGoal.find(level, from, 16, new HashMap<>())), "без щита сундук — цель");

        // путь к сундуку пересекает границу чанка, а соседний чанк тест сам не тикает — моб замер бы на ней
        List<net.minecraft.world.level.ChunkPos> chunks = net.minecraft.world.level.ChunkPos.rangeClosed(
                new net.minecraft.world.level.ChunkPos(from.offset(-4, 0, -4)), new net.minecraft.world.level.ChunkPos(chest.offset(4, 0, 4))).toList();
        chunks.forEach(c -> level.setChunkForced(c.x, c.z, true));
        ActiveEvent e = MarauderEvent.start(server, "Steve", GlobalPos.of(level.dimension(), from), 1, EventText.DAY).event();
        MarauderLootGoal.give(thief, e.id());
        boolean[] killed = {false};
        h.succeedWhen(() -> {
            if (!thief.isAddedToLevel()) {
                h.assertTrue(chunks.stream().allMatch(c -> level.isPositionEntityTicking(c.getWorldPosition())), "чанки ещё не тикают");
                level.addFreshEntity(thief);
            }
            if (!killed[0]) {
                h.assertTrue(box.isEmpty(), "мародёр ещё не дошёл: " + thief.position() + " из " + from + ", сундук " + chest + ", жив " + thief.isAlive()
                        + ", цель " + thief.getTarget() + ", цели " + thief.goalSelector.getAvailableGoals().stream().filter(g -> g.isRunning()
                        || g.getGoal() instanceof MarauderLootGoal).map(g -> g.isRunning() + " " + g.getGoal()).toList());
                h.assertTrue(e.data().getInt(MarauderEvent.STOLEN) == 10, "посчитано украденное: " + e.data().getInt(MarauderEvent.STOLEN));
                thief.hurt(level.damageSources().genericKill(), 1000);
                killed[0] = true;
            }
            int back = level.getEntitiesOfClass(ItemEntity.class, new AABB(thief.blockPosition()).inflate(4), i -> i.getItem().is(Items.DIAMOND)
                    || i.getItem().is(Items.COD)).stream().mapToInt(i -> i.getItem().getCount()).sum();
            h.assertTrue(back == 10, "с убитого выпало награбленное: " + back);
            level.getEntitiesOfClass(ItemEntity.class, new AABB(thief.blockPosition()).inflate(4)).forEach(ItemEntity::discard);
            chunks.forEach(c -> level.setChunkForced(c.x, c.z, false));
            clean(h);
        });
    }

    /** Полная сборка: три корабля на стадии 1 (рейды мода закрыты), остановка события их убирает. Без мода — только рейд. */
    @GameTest(template = "empty", batch = "marauders_ships", timeoutTicks = 400)
    public static void shipsIgnoreRaidStage(GameTestHelper h) {
        MinecraftServer server = clean(h);
        ServerLevel level = h.getLevel();
        int stage = ServerStage.get(server);
        ServerStage.set(server, 1);
        h.assertTrue(AirRaidGate.locked(server), "на стадии 1 рейды самого мода закрыты");
        ActiveEvent e = MarauderEvent.start(server, "Steve", GlobalPos.of(level.dimension(), h.absolutePos(BlockPos.ZERO)), 1, EventText.DAY).event();
        var fleet = MarauderEvent.fleet(1);
        for (int i = 0; i < fleet.size(); i++) {
            UUID ship = MarauderEvent.sendShip(level, e, fleet.get(i), i, fleet.size());
            h.assertTrue((ship != null) == HostileSkiesCompat.loaded(), "корабль " + fleet.get(i) + ": " + ship);
        }
        ServerStage.set(server, stage);
        if (!HostileSkiesCompat.loaded()) {
            clean(h);
            h.succeed();
            return;
        }
        h.runAfterDelay(100, () -> {
            for (UUID ship : MarauderEvent.ships(e)) h.assertTrue(HostileSkiesCompat.flying(ship), "корабль летит: " + ship);
            var ships = MarauderEvent.ships(e);
            h.assertTrue(ships.size() == 3, "кораблей три");
            clean(h);
            h.runAfterDelay(40, () -> {
                for (UUID ship : ships) h.assertTrue(!HostileSkiesCompat.flying(ship), "остановили — корабль убран");
                VivaCore.LOGGER.info("Viva Core GameTest: мародёры — 3 корабля прилетели на стадии 1 и убраны");
                h.succeed();
            });
        });
    }

    /** Полная сборка: время вышло — корабль не исчезает под ногами, его уводит сам мод. Без мода проверять нечего. */
    @GameTest(template = "empty", batch = "marauders_ships", timeoutTicks = 400)
    public static void shipsLeaveWhenTimeIsUp(GameTestHelper h) {
        if (!HostileSkiesCompat.loaded()) {
            h.succeed();
            return;
        }
        MinecraftServer server = clean(h);
        ServerLevel level = h.getLevel();
        ActiveEvent e = MarauderEvent.start(server, "Steve", GlobalPos.of(level.dimension(), h.absolutePos(BlockPos.ZERO)), 1, EventText.DAY).event();
        UUID ship = MarauderEvent.sendShip(level, e, MarauderEvent.fleet(1).get(0), 0, 1);
        h.assertTrue(ship != null, "корабль прилетел");
        h.runAfterDelay(100, () -> {
            EventManager.end(server, e, EventLogic.End.TIME);
            h.runAfterDelay(40, () -> {
                h.assertTrue(HostileSkiesCompat.flying(ship), "время вышло — корабль ещё в небе");
                HostileSkiesCompat.remove(ship);
                clean(h);
                h.succeed();
            });
        });
    }

    /**
     * Задача 22, продолжение, п. 3, только полная сборка: раздатчик на летящем корабле Sable выпускает подожжённый TNT и
     * бомбу Supplementaries в мир под кораблём, а не в участок корабля.
     */
    @GameTest(template = "empty", batch = "ship_dispenser", timeoutTicks = 600)
    public static void dispenserOnFlyingShip(GameTestHelper h) {
        MinecraftServer server = clean(h);
        ServerLevel level = h.getLevel();
        if (!HostileSkiesCompat.loaded()) {
            h.succeed();
            return;
        }
        ActiveEvent e = MarauderEvent.start(server, "Steve", GlobalPos.of(level.dimension(), h.absolutePos(BlockPos.ZERO)), 1, EventText.DAY).event();
        UUID ship = MarauderEvent.sendShip(level, e, "hostile_skies:karve_t1", 0, 1);
        h.runAfterDelay(160, () -> {
            BlockPos plot = HostileSkiesCompat.plot(ship);
            h.assertTrue(plot != null, "корабль на месте");
            String[] ammo = {"minecraft:tnt", "supplementaries:bomb"};
            for (int i = 0; i < ammo.length; i++) {
                BlockPos at = plot.offset(4 + i * 4, -1, 3);
                level.setBlock(at, Blocks.DISPENSER.defaultBlockState().setValue(net.minecraft.world.level.block.DispenserBlock.FACING,
                        net.minecraft.core.Direction.DOWN), 3);
                ((Container) level.getBlockEntity(at)).setItem(0, new ItemStack(net.minecraft.core.registries.BuiltInRegistries.ITEM.get(
                        net.minecraft.resources.ResourceLocation.parse(ammo[i]))));
                level.setBlock(at.north(), Blocks.REDSTONE_BLOCK.defaultBlockState(), 3);
            }
            for (int t = 0; t <= 70; t += t < 12 ? 2 : 6) {
                int tick = t;
                h.runAfterDelay(t, () -> {
                    StringBuilder out = new StringBuilder();
                    for (var entity : level.getAllEntities()) {
                        String id = net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()).toString();
                        if (id.equals("minecraft:tnt") || id.equals("supplementaries:bomb")) {
                            out.append(id).append(' ').append(entity.position()).append(" скорость ").append(entity.getDeltaMovement()).append("; ");
                        }
                    }
                    VivaCore.LOGGER.info("Viva Core GameTest: раздатчик на корабле, тик {}: {}", tick, out);
                    if (tick == 6) h.assertTrue(out.toString().contains("minecraft:tnt (") && out.toString().contains("supplementaries:bomb (")
                            && level.getAllEntities().iterator().hasNext(), "TNT и бомба вылетели: " + out);
                });
            }
            h.runAfterDelay(100, () -> {
                clean(h);
                h.succeed();
            });
        });
    }

    /** Оттепель: срок в сохранении; после «перезапуска» (флаг SRM сброшен) таяние включается снова, в конце — конфиг мода. */
    @GameTest(template = "empty", batch = "weather_thaw")
    public static void thawSurvivesRestart(GameTestHelper h) {
        MinecraftServer server = clean(h);
        EventData data = EventData.get(server);
        data.setThawUntil(-1);
        SnowRealMagicCompat.restore();
        Boolean config = SnowRealMagicCompat.read("snowAndIceMeltInWarmBiomes");
        WeatherEvent.start(server, true, 1);
        clean(h);
        long until = data.thawUntil();
        h.assertTrue(until == server.overworld().getGameTime() + (long) VivaConfig.weatherThawDays() * EventText.DAY, "снег кончился — идёт оттепель");
        EventData loaded = EventData.load(data.save(new CompoundTag(), server.registryAccess()), server.registryAccess());
        h.assertTrue(loaded.thawUntil() == until, "срок оттепели в сохранении");
        WeatherEvent.onServerStopped();
        h.assertTrue(java.util.Objects.equals(SnowRealMagicCompat.read("snowAndIceMeltInWarmBiomes"), config), "остановка сервера вернула конфиг SRM");
        WeatherEvent.tickThaw(server);
        h.assertTrue(data.thawUntil() == until && (config == null || SnowRealMagicCompat.read("snowAndIceMeltInWarmBiomes")), "первый тик после запуска — снова тает");
        data.setThawUntil(0);
        WeatherEvent.tickThaw(server);
        h.assertTrue(data.thawUntil() == -1 && java.util.Objects.equals(SnowRealMagicCompat.read("snowAndIceMeltInWarmBiomes"), config), "срок вышел — конфиг как был");
        if (config != null) VivaCore.LOGGER.info("Viva Core GameTest: оттепель переживает перезапуск — Snow Real Magic проверен");
        h.succeed();
    }
}
