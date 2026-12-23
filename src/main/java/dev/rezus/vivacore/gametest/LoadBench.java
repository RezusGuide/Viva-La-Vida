package dev.rezus.vivacore.gametest;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import dev.rezus.vivacore.VivaCore;
import java.lang.management.GarbageCollectorMXBean;
import java.lang.management.ManagementFactory;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * Нагрузочный прогон (агент деревни, 23.12, план Мыслителя) на копии полной сборки: боты-игроки, которые ходят по кругу или летят
 * по прямой (генерация чанков), и замер тиков без spark-выгрузки. Сцены (Create, корабли Sable, заражённые) строятся командами
 * из консоли; итог — строки «НАГРУЗКА» в логе: средний, 95 %, худший тик, тики дольше 50 и 200 мс, паузы сборщика, память, чанки,
 * сущности. Только с флагом {@code -Dvivacore.fullPackTests=true}.
 * <p>
 * {@code execute positioned X Y Z run vivaload bots <n> walk|fly}, {@code vivaload bots 0 stop}, {@code vivaload mark <имя>},
 * {@code vivaload report}.
 */
public final class LoadBench {
    private LoadBench() {}

    private record Bot(ServerPlayer p, Vec3 start, boolean fly, double phase) {}

    private static final List<Bot> BOTS = new ArrayList<>();
    private static final int MAX = 20 * 60 * 15;
    private static final long[] TICKS = new long[MAX];
    private static int count, botTicks;
    private static long began, gcCount, gcTime;
    private static String mark = "—";
    private static boolean registered;

    // ---- сэмплер: раз в 5 мс стек серверного потока; медленный тик (> 50 мс) — его образцы в отдельную копилку
    private static volatile Thread serverThread;
    private static final List<String> CURRENT = new ArrayList<>(), CHAINS = new ArrayList<>();
    /** Тики дольше 100 мс: длительность и самая частая цепочка кадров в нём. */
    private static final List<String> LONG = new ArrayList<>();
    private static final Map<String, Integer> ALL = new HashMap<>(), SLOW = new HashMap<>();
    private static int slowTicks;
    private static Thread sampler;

    static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        if (!registered) {
            NeoForge.EVENT_BUS.addListener((ServerTickEvent.Pre e) -> {
                began = System.nanoTime();
                serverThread = Thread.currentThread();
            });
            NeoForge.EVENT_BUS.addListener(LoadBench::tick);
            NeoForge.EVENT_BUS.addListener(LoadBench::onArrow);
            dev.rezus.vivacore.compat.LoadFixes.arrowTrace = a -> arrow("при сохранении", a, "");
        }
        registered = true;
        dispatcher.register(Commands.literal("vivaload").requires(s -> s.hasPermission(4))
                .then(Commands.literal("bots").then(Commands.argument("n", IntegerArgumentType.integer(0, 20))
                        .then(Commands.argument("mode", StringArgumentType.word()).executes(ctx -> {
                            ServerLevel level = ctx.getSource().getLevel();
                            int n = IntegerArgumentType.getInteger(ctx, "n");
                            String mode = StringArgumentType.getString(ctx, "mode");
                            String shown = mode;
                            boolean add = mode.startsWith("add");
                            if (add) mode = mode.substring(3);
                            else {
                                for (Bot b : BOTS) b.p.serverLevel().removePlayerImmediately(b.p, Entity.RemovalReason.DISCARDED);
                                BOTS.clear();
                            }
                            if (mode.equals("stop")) return 1;
                            Vec3 at = ctx.getSource().getPosition();
                            for (int i = 0; i < n; i++) {
                                Vec3 start = at.add(i * 48, 0, i * 48);
                                ServerPlayer p = TestPlayers.detached(level, start, "load_bot_" + BOTS.size());
                                level.addNewPlayer(p);
                                BOTS.add(new Bot(p, start, mode.equals("fly"), i * 1.3));
                            }
                            botTicks = 0;
                            log("боты: +" + n + " " + shown + ", всего " + BOTS.size());
                            return 1;
                        }))))
                .then(Commands.literal("mark").then(Commands.argument("name", StringArgumentType.greedyString()).executes(ctx -> {
                    reset(StringArgumentType.getString(ctx, "name"));
                    return 1;
                })))
                .then(Commands.literal("sample").then(Commands.argument("on", StringArgumentType.word()).executes(ctx -> {
                    sample(StringArgumentType.getString(ctx, "on").equals("on"));
                    return 1;
                })))
                .then(Commands.literal("ship").then(Commands.literal("clear").executes(ctx -> {
                    for (java.util.UUID s : SHIPS) dev.rezus.vivacore.compat.HostileSkiesCompat.remove(s);
                    log("корабли убраны: " + SHIPS.size());
                    SHIPS.clear();
                    return 1;
                })).then(Commands.argument("id", StringArgumentType.greedyString()).executes(ctx -> {
                    ship(ctx.getSource().getLevel(), ctx.getSource().getPosition(), StringArgumentType.getString(ctx, "id"));
                    return 1;
                })))
                .then(Commands.literal("captain").executes(ctx -> {
                    log("капитан убит, кораблей уходит: " + captains());
                    return 1;
                }))
                .then(Commands.literal("board").then(Commands.argument("on", StringArgumentType.word()).executes(ctx -> {
                    aboard = StringArgumentType.getString(ctx, "on").equals("on") && !SHIPS.isEmpty() ? SHIPS.get(SHIPS.size() - 1) : null;
                    log("бот на борту: " + (aboard != null));
                    return 1;
                })))
                .then(Commands.literal("depart").executes(ctx -> {
                    for (java.util.UUID s : SHIPS) log("корабль отпущен: " + dev.rezus.vivacore.compat.HostileSkiesCompat.depart(s));
                    return 1;
                }))
                .then(Commands.literal("cut").executes(ctx -> {
                    for (java.util.UUID s : SHIPS) cut(ctx.getSource().getLevel(), s);
                    return 1;
                }))
                .then(Commands.literal("bodies").executes(ctx -> {
                    try {
                        bodies(ctx.getSource().getServer());
                    } catch (Throwable ex) {
                        VivaCore.LOGGER.warn("НАГРУЗКА тела не сосчитаны", ex);
                    }
                    return 1;
                }))
                .then(Commands.literal("shiptest").then(Commands.argument("n", IntegerArgumentType.integer(1, 40))
                        .then(Commands.argument("id", StringArgumentType.greedyString()).executes(ctx -> {
                            flight = new Flight(ctx.getSource().getLevel(), ctx.getSource().getPosition(), StringArgumentType.getString(ctx, "id"), IntegerArgumentType.getInteger(ctx, "n"));
                            return 1;
                        }))))
                .then(Commands.literal("fix").executes(ctx -> {
                    log("правки: " + dev.rezus.vivacore.compat.LoadFixes.state());
                    return 1;
                }).then(Commands.argument("name", StringArgumentType.word()).then(Commands.argument("on", StringArgumentType.word()).executes(ctx -> {
                    boolean known = dev.rezus.vivacore.compat.LoadFixes.set(StringArgumentType.getString(ctx, "name"), StringArgumentType.getString(ctx, "on").equals("on"));
                    log(known ? "правки: " + dev.rezus.vivacore.compat.LoadFixes.state() : "нет такой правки: air, preload, arrows");
                    return 1;
                }))))
                .then(Commands.literal("report").executes(ctx -> {
                    report(ctx.getSource().getServer());
                    return 1;
                })));
    }

    private static final List<java.util.UUID> SHIPS = new ArrayList<>();
    /** Этот тик не считать: в нём стенд сам сверяет корпус. */
    private static boolean skipTick;

    /** Поставить корабль Hostile Skies, как это делают «Мародёры»: время самого вызова и отпечаток корпуса — «до» и «после» должны совпасть. */
    private static void ship(ServerLevel level, Vec3 at, String id) {
        long t = System.nanoTime();
        java.util.UUID ship = dev.rezus.vivacore.compat.HostileSkiesCompat.spawn(level, at, new Vec3(1, 0, 0), id);
        long ns = System.nanoTime() - t;
        if (ship == null) {
            log("корабль " + id + " не поставлен");
            return;
        }
        SHIPS.add(ship);
        net.minecraft.core.BlockPos plot = dev.rezus.vivacore.compat.HostileSkiesCompat.plot(ship);
        int blocks = 0, entities = 0;
        long hash = 0;
        if (plot != null) for (net.minecraft.core.BlockPos p : net.minecraft.core.BlockPos.betweenClosed(0, 0, 0, 111, 95, 63)) {
            net.minecraft.core.BlockPos w = plot.offset(p);
            var state = level.getBlockState(w);
            if (state.isAir()) continue;
            blocks++;
            boolean be = level.getBlockEntity(w) != null;
            if (be) entities++;
            hash += (p.asLong() * 31 + state.toString().hashCode()) * 0x9E3779B97F4A7C15L ^ (be ? 1 : 0);
        }
        if (plot != null) compareData(level, plot, id);
        skipTick = true;
        log("корабль " + id + ": вызов " + f(ns) + " мс | блоков " + blocks + ", с данными " + entities + ", отпечаток " + Long.toHexString(hash) + " | "
                + dev.rezus.vivacore.compat.LoadFixes.state());
    }

    /** Данные блоков прошлого корабля того же вида: место на участке → NBT. */
    private static final Map<String, Map<Long, net.minecraft.nbt.CompoundTag>> DATA = new HashMap<>();

    /** Сверить данные блоков (сундуки, таблицы добычи, механизмы) с прошлым кораблём того же вида. */
    private static void compareData(ServerLevel level, net.minecraft.core.BlockPos plot, String id) {
        Map<Long, net.minecraft.nbt.CompoundTag> now = new HashMap<>();
        int loot = 0;
        for (net.minecraft.core.BlockPos p : net.minecraft.core.BlockPos.betweenClosed(0, 0, 0, 111, 95, 63)) {
            var be = level.getBlockEntity(plot.offset(p));
            if (be == null) continue;
            net.minecraft.nbt.CompoundTag tag = be.saveWithId(level.registryAccess());
            if (tag.toString().contains("LootTable") || tag.toString().contains("loot_table")) loot++;
            now.put(p.asLong(), tag);
        }
        Map<Long, net.minecraft.nbt.CompoundTag> was = DATA.put(id, now);
        log("данные " + id + ": блоков " + now.size() + ", с таблицей добычи " + loot);
        if (was == null) return;
        Map<String, Integer> keys = new java.util.TreeMap<>();
        int differ = 0, missing = 0;
        List<String> samples = new ArrayList<>();
        for (Map.Entry<Long, net.minecraft.nbt.CompoundTag> e : was.entrySet()) {
            net.minecraft.nbt.CompoundTag a = e.getValue(), b = now.get(e.getKey());
            if (b == null) {
                missing++;
                continue;
            }
            if (a.equals(b)) continue;
            differ++;
            java.util.Set<String> all = new java.util.TreeSet<>(a.getAllKeys());
            all.addAll(b.getAllKeys());
            for (String k : all) if (!java.util.Objects.equals(a.get(k), b.get(k))) {
                keys.merge(a.getString("id") + "/" + k, 1, Integer::sum);
                if (samples.size() < 14) samples.add(a.getString("id") + " " + k + ": " + cut(a.get(k)) + " → " + cut(b.get(k)));
            }
        }
        log("данные " + id + " против прошлого: пропало " + missing + ", лишних " + (now.size() - was.size() + missing) + ", отличаются " + differ + " " + keys);
        for (String x : samples) log("  " + x);
    }

    private static String cut(Object o) {
        String t = String.valueOf(o);
        return t.length() > 130 ? t.substring(0, 130) + "…" : t;
    }

    /** Капитаны всех рейдов убиты: тем же методом, каким мод отвечает на смерть капитана. */
    private static int captains() {
        int n = 0;
        try {
            Class<?> manager = Class.forName("dev.thebluetaco.hostileskies.raid.RaidManager");
            var active = manager.getDeclaredField("activeRaids");
            active.setAccessible(true);
            for (Object raid : List.copyOf((List<?>) active.get(null))) {
                var begin = manager.getDeclaredMethod("beginEmergencyDeparture", raid.getClass());
                begin.setAccessible(true);
                begin.invoke(null, raid);
                n++;
            }
        } catch (ReflectiveOperationException | RuntimeException | LinkageError ex) {
            VivaCore.LOGGER.warn("НАГРУЗКА капитан не убит", ex);
        }
        return n;
    }

    /** Корабль перебит снарядами: два поперечных среза корпуса, дальше Sable сам делит его на части. */
    private static void cut(ServerLevel level, java.util.UUID ship) {
        var plot = dev.rezus.vivacore.compat.HostileSkiesCompat.plot(ship);
        if (plot == null) return;
        int min = Integer.MAX_VALUE, max = Integer.MIN_VALUE, n = 0;
        for (var p : net.minecraft.core.BlockPos.betweenClosed(0, 0, 0, 111, 95, 63)) if (!level.getBlockState(plot.offset(p)).isAir()) {
            min = Math.min(min, p.getX());
            max = Math.max(max, p.getX());
        }
        for (int part = 1; part <= 2 && max > min; part++) {
            int x = min + (max - min) * part / 3;
            for (var p : net.minecraft.core.BlockPos.betweenClosed(x, 0, 0, x + 1, 95, 63)) if (!level.getBlockState(plot.offset(p)).isAir()) {
                level.removeBlock(plot.offset(p), false);
                n++;
            }
        }
        log("корпус разрублен, снято блоков " + n + ", длина " + (max - min + 1));
    }

    /** Корабль, на котором держится первый бот; null — бот ходит как обычно. */
    private static java.util.UUID aboard;

    @javax.annotation.Nullable
    private static Vec3 shipAt(ServerLevel level, java.util.UUID ship) throws Throwable {
        var find = java.lang.invoke.MethodHandles.publicLookup();
        Class<?> base = Class.forName("dev.ryanhcode.sable.api.sublevel.SubLevelContainer"), cont = Class.forName("dev.ryanhcode.sable.api.sublevel.ServerSubLevelContainer");
        Class<?> sub = Class.forName("dev.ryanhcode.sable.sublevel.SubLevel"), pose3 = Class.forName("dev.ryanhcode.sable.companion.math.Pose3d");
        Object container = find.findStatic(base, "getContainer", java.lang.invoke.MethodType.methodType(cont, ServerLevel.class)).invoke(level);
        Object o = find.findVirtual(base, "getSubLevel", java.lang.invoke.MethodType.methodType(sub, java.util.UUID.class)).invoke(container, ship);
        if (o == null) return null;
        Object pose = find.findVirtual(sub, "logicalPose", java.lang.invoke.MethodType.methodType(pose3)).invoke(o);
        var p = (org.joml.Vector3dc) pose.getClass().getMethod("position").invoke(pose);
        return new Vec3(p.x(), p.y(), p.z());
    }

    /** Все загруженные тела Sable: имя, место, чьё — метка рейда Hostile Skies и живой ли рейд. */
    private static void bodies(MinecraftServer server) throws Throwable {
        var find = java.lang.invoke.MethodHandles.publicLookup();
        Class<?> base = Class.forName("dev.ryanhcode.sable.api.sublevel.SubLevelContainer"), cont = Class.forName("dev.ryanhcode.sable.api.sublevel.ServerSubLevelContainer");
        Class<?> sub = Class.forName("dev.ryanhcode.sable.sublevel.SubLevel"), own = Class.forName("dev.ryanhcode.sable.sublevel.ServerSubLevel");
        Class<?> pose3 = Class.forName("dev.ryanhcode.sable.companion.math.Pose3d");
        int n = 0, tagged = 0;
        for (ServerLevel level : server.getAllLevels()) {
            Object container = find.findStatic(base, "getContainer", java.lang.invoke.MethodType.methodType(cont, ServerLevel.class)).invoke(level);
            if (container == null) continue;
            for (Object o : (List<?>) find.findVirtual(cont, "getAllSubLevels", java.lang.invoke.MethodType.methodType(List.class)).invoke(container)) {
                java.util.UUID id = (java.util.UUID) find.findVirtual(sub, "getUniqueId", java.lang.invoke.MethodType.methodType(java.util.UUID.class)).invoke(o);
                String name = (String) find.findVirtual(sub, "getName", java.lang.invoke.MethodType.methodType(String.class)).invoke(o);
                var data = (net.minecraft.nbt.CompoundTag) find.findVirtual(own, "getUserDataTag", java.lang.invoke.MethodType.methodType(net.minecraft.nbt.CompoundTag.class)).invoke(o);
                Object pose = find.findVirtual(sub, "logicalPose", java.lang.invoke.MethodType.methodType(pose3)).invoke(o);
                var p = (org.joml.Vector3dc) pose.getClass().getMethod("position").invoke(pose);
                boolean raid = dev.rezus.vivacore.compat.HostileSkiesCompat.flying(id), piece = data != null && data.contains("hostile_skies");
                n++;
                if (piece) tagged++;
                if (n <= 25) log("тело " + id.toString().substring(0, 8) + " «" + name + "» " + (int) p.x() + " " + (int) p.y() + " " + (int) p.z() + " | " + (raid ? "корабль живого рейда"
                        : piece ? "обломок рейда " + data.getCompound("hostile_skies").getUUID("raid").toString().substring(0, 8) : "НИЧЕЙ"));
            }
        }
        log("тел всего " + n + ", обломков с меткой рейда " + tagged);
    }

    private static Flight flight;

    /**
     * Летит ли корабль одинаково без правки «воздух» и с ней: по очереди, в пустом небе (все тела Sable убираются перед каждой попыткой), 25 секунд.
     * Попытки идут парами с одним и тем же случайным числом: корабль заходит с той же стороны.
     */
    private static final class Flight {
        final ServerLevel level;
        final Vec3 at;
        final String id;
        final int n;
        int trial, t;
        double maxTilt, minY;

        Flight(ServerLevel level, Vec3 at, String id, int n) {
            this.level = level;
            this.at = at;
            this.id = id;
            this.n = n;
        }

        /** @return true — закончили */
        boolean tick() throws Throwable {
            // не getMethod: он загружает типы всех методов класса, а среди них клиентские
            var find = java.lang.invoke.MethodHandles.publicLookup();
            Class<?> base = Class.forName("dev.ryanhcode.sable.api.sublevel.SubLevelContainer"), server = Class.forName("dev.ryanhcode.sable.api.sublevel.ServerSubLevelContainer");
            Class<?> sub = Class.forName("dev.ryanhcode.sable.sublevel.SubLevel"), pose3 = Class.forName("dev.ryanhcode.sable.companion.math.Pose3d");
            Object container = find.findStatic(base, "getContainer", java.lang.invoke.MethodType.methodType(server, ServerLevel.class)).invoke(level);
            List<?> all = new ArrayList<>((List<?>) find.findVirtual(server, "getAllSubLevels", java.lang.invoke.MethodType.methodType(List.class)).invoke(container));
            if (t == 0) {
                for (java.util.UUID s : SHIPS) dev.rezus.vivacore.compat.HostileSkiesCompat.remove(s);
                SHIPS.clear();
            }
            if (t == 20) {
                Class<?> reason = Class.forName("dev.ryanhcode.sable.sublevel.storage.SubLevelRemovalReason");
                var remove = find.findVirtual(base, "removeSubLevel", java.lang.invoke.MethodType.methodType(void.class, sub, reason));
                for (Object o : all) remove.invoke(container, o, reason.getEnumConstants()[1]);
            }
            if (t == 60) {
                boolean air = (trial + trial / 2) % 2 == 1; // без, с, с, без
                dev.rezus.vivacore.compat.LoadFixes.Fix.AIR.force(air);
                level.random.setSeed(1000 + trial / 2);
                log("полёт " + id + " №" + trial + ", пара " + trial / 2 + ", воздух " + (air ? "пропущен" : "ставится") + ", чужих тел " + all.size());
                ship(level, at, id);
                maxTilt = 0;
                minY = 1e9;
            }
            if (t > 60 && t % 5 == 0 && !SHIPS.isEmpty()) {
                Object s = find.findVirtual(base, "getSubLevel", java.lang.invoke.MethodType.methodType(sub, java.util.UUID.class)).invoke(container, SHIPS.get(SHIPS.size() - 1));
                if (s != null) {
                    Object pose = find.findVirtual(sub, "logicalPose", java.lang.invoke.MethodType.methodType(pose3)).invoke(s);
                    org.joml.Quaterniondc q = (org.joml.Quaterniondc) pose.getClass().getMethod("orientation").invoke(pose);
                    org.joml.Vector3dc p = (org.joml.Vector3dc) pose.getClass().getMethod("position").invoke(pose);
                    double tilt = Math.toDegrees(Math.acos(Math.max(-1, Math.min(1, 1 - 2 * (q.x() * q.x() + q.z() * q.z())))));
                    maxTilt = Math.max(maxTilt, tilt);
                    minY = Math.min(minY, p.y());
                    if (t == 560) log("полёт " + id + " №" + trial + " итог: воздух " + (dev.rezus.vivacore.compat.LoadFixes.Fix.AIR.on() ? "пропущен" : "ставится") + " | крен сейчас "
                            + f(tilt * 1e6) + ", наибольший " + f(maxTilt * 1e6) + " | высота " + (int) p.y() + ", наименьшая " + (int) minY + " | "
                            + (int) p.x() + " " + (int) p.z() + " | тел " + all.size());
                } else if (t == 560) log("полёт " + id + " №" + trial + " итог: корабля нет");
            }
            if (++t > 560) {
                t = 0;
                trial++;
            }
            return trial >= n && t == 1;
        }
    }

    private static int arrowLines;

    /** Стрела без предмета появилась: кто её создал (первые кадры не из ванили). */
    private static void onArrow(net.neoforged.neoforge.event.entity.EntityJoinLevelEvent e) {
        if (e.getLevel().isClientSide || !(e.getEntity() instanceof net.minecraft.world.entity.projectile.AbstractArrow a) || !a.getPickupItemStackOrigin().isEmpty()) return;
        String from = Arrays.stream(new Throwable().getStackTrace()).filter(f -> !f.getClassName().startsWith("net.") && !f.getClassName().startsWith("java.")
                && !f.getClassName().startsWith("dev.rezus.vivacore.gametest")).limit(6).map(f -> f.getClassName() + "." + f.getMethodName())
                .collect(java.util.stream.Collectors.joining(" ← "));
        arrow("появилась", a, " | " + from);
    }

    private static void arrow(String when, net.minecraft.world.entity.projectile.AbstractArrow a, String more) {
        if (arrowLines++ > 60) return;
        Entity owner = a.getOwner();
        log("стрела без предмета " + when + ": " + BuiltInRegistries.ENTITY_TYPE.getKey(a.getType()) + " (" + a.getClass().getName() + "), владелец "
                + (owner == null ? "нет" : BuiltInRegistries.ENTITY_TYPE.getKey(owner.getType())) + ", " + a.blockPosition().toShortString() + ", возраст " + a.tickCount + more);
    }

    private static void reset(String name) {
        mark = name;
        count = 0;
        gcCount = gcTime = 0;
        for (GarbageCollectorMXBean gc : ManagementFactory.getGarbageCollectorMXBeans()) {
            gcCount += gc.getCollectionCount();
            gcTime += gc.getCollectionTime();
        }
        log("начало: " + name);
    }

    private static void tick(ServerTickEvent.Post e) {
        long ns = System.nanoTime() - began;
        if (skipTick) skipTick = false;
        else if (count < MAX) TICKS[count++] = ns;
        if (sampler != null) {
            synchronized (CURRENT) {
                boolean slow = ns > 50_000_000L;
                if (slow) slowTicks++;
                for (String k : CURRENT) {
                    ALL.merge(k, 1, Integer::sum);
                    if (slow) SLOW.merge(k, 1, Integer::sum);
                }
                if (ns > 100_000_000L && LONG.size() < 40) {
                    Map<String, Integer> m = new HashMap<>();
                    for (String c : CHAINS) if (!c.contains("waitLongerForTasks") && !c.contains("managedBlock")) m.merge(c, 1, Integer::sum);
                    LONG.add(java.time.LocalTime.now().withNano(0) + ", " + f(ns) + " мс, " + m.values().stream().mapToInt(Integer::intValue).sum() + " образцов:" + top(m, 3));
                }
                CURRENT.clear();
                CHAINS.clear();
            }
        }
        if (flight != null) try {
            if (flight.tick()) {
                flight = null;
                dev.rezus.vivacore.compat.LoadFixes.Fix.AIR.force(null);
                log("полёт: всё");
            }
        } catch (Throwable ex) {
            flight = null;
            VivaCore.LOGGER.warn("НАГРУЗКА полёт сорвался", ex);
        }
        if (BOTS.isEmpty()) return;
        botTicks++;
        for (Bot b : BOTS) {
            if (aboard != null && b == BOTS.get(0)) {
                try {
                    Vec3 at = shipAt(b.p.serverLevel(), aboard);
                    if (at != null) b.p.moveTo(at.x, at.y, at.z);
                } catch (Throwable ex) {
                    VivaCore.LOGGER.warn("НАГРУЗКА бот не на борту", ex);
                    aboard = null;
                }
                continue;
            }
            ServerPlayer p = b.p;
            ServerLevel level = p.serverLevel();
            double x, z;
            if (b.fly) { // 30 блоков в секунду по прямой — как корабль или элитры
                x = b.start.x + botTicks * 1.5;
                z = b.start.z + botTicks * 0.4;
            } else { // шагом по кругу в 40 блоков
                double a = b.phase + botTicks * 4.3 / 20 / 40;
                x = b.start.x + Math.cos(a) * 40;
                z = b.start.z + Math.sin(a) * 40;
            }
            double y = b.fly ? b.start.y + 60 : level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, (int) Math.floor(x), (int) Math.floor(z));
            if (!b.fly && !level.hasChunk((int) Math.floor(x) >> 4, (int) Math.floor(z) >> 4)) y = p.getY();
            p.setPos(x, y, z);
            p.setHealth(p.getMaxHealth());
            p.getFoodData().setFoodLevel(20);
            p.resetFallDistance();
            p.doTick();
            level.getChunkSource().move(p);
        }
    }

    private static void report(MinecraftServer server) {
        if (count == 0) {
            log("нет тиков");
            return;
        }
        long[] t = Arrays.copyOf(TICKS, count);
        Arrays.sort(t);
        double sum = 0;
        int over50 = 0, over200 = 0;
        for (long v : t) {
            sum += v;
            if (v > 50_000_000L) over50++;
            if (v > 200_000_000L) over200++;
        }
        long c = 0, ms = 0;
        for (GarbageCollectorMXBean gc : ManagementFactory.getGarbageCollectorMXBeans()) {
            c += gc.getCollectionCount();
            ms += gc.getCollectionTime();
        }
        Runtime rt = Runtime.getRuntime();
        int chunks = 0, entities = 0;
        Map<String, Integer> kinds = new HashMap<>();
        for (ServerLevel level : server.getAllLevels()) {
            chunks += level.getChunkSource().getLoadedChunksCount();
            for (Entity e : level.getAllEntities()) {
                entities++;
                kinds.merge(BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()).toString(), 1, Integer::sum);
            }
        }
        List<Map.Entry<String, Integer>> top = new ArrayList<>(kinds.entrySet());
        top.sort(Map.Entry.<String, Integer>comparingByValue().reversed());
        VivaCore.LOGGER.info("НАГРУЗКА {}: тиков {} ({} с) | MSPT средний {} | 95% {} | 99% {} | худший {} | >50 мс {} | >200 мс {} | сборщик {} раз, {} мс | память {} из {} МБ | чанков {} | сущностей {} | {}",
                mark, count, count / 20, f(sum / count), f(t[(int) (count * 0.95)]), f(t[Math.min(count - 1, (int) (count * 0.99))]), f(t[count - 1]), over50, over200,
                c - gcCount, ms - gcTime, (rt.totalMemory() - rt.freeMemory()) >> 20, rt.maxMemory() >> 20, chunks, entities, top.subList(0, Math.min(8, top.size())));
        if (sampler != null) synchronized (CURRENT) {
            VivaCore.LOGGER.info("НАГРУЗКА {}: все тики, по кадрам:{}", mark, top(ALL, 18));
            VivaCore.LOGGER.info("НАГРУЗКА {}: тики > 50 мс ({} шт.), по кадрам:{}", mark, slowTicks, top(SLOW, 18));
            for (String l : LONG) VivaCore.LOGGER.info("НАГРУЗКА {}: долгий тик {}", mark, l);
            LONG.clear();
            ALL.clear();
            SLOW.clear();
            slowTicks = 0;
        }
    }

    private static void sample(boolean on) {
        if (sampler != null) sampler.interrupt();
        sampler = null;
        synchronized (CURRENT) {
            CURRENT.clear();
            CHAINS.clear();
            LONG.clear();
            ALL.clear();
            SLOW.clear();
            slowTicks = 0;
        }
        if (!on) return;
        sampler = new Thread(() -> {
            while (!Thread.currentThread().isInterrupted()) {
                Thread t = serverThread;
                if (t != null) {
                    StackTraceElement[] st = t.getStackTrace();
                    String k = who(st);
                    String chain = chain(st);
                    synchronized (CURRENT) {
                        CURRENT.add(k);
                        CHAINS.add(chain);
                    }
                }
                try {
                    Thread.sleep(5);
                } catch (InterruptedException ex) {
                    return;
                }
            }
        }, "viva-load-sampler");
        sampler.setDaemon(true);
        sampler.start();
        log("сэмплер включён");
    }

    /** Цепочка: до 16 кадров сверху без java/jdk, короткие имена. */
    static String chain(StackTraceElement[] st) {
        StringBuilder b = new StringBuilder();
        int n = 0;
        boolean logging = false;
        for (StackTraceElement e : st) {
            String c = e.getClassName();
            if (c.startsWith("java.") || c.startsWith("jdk.") || c.startsWith("sun.")) continue;
            if (c.startsWith("org.apache.logging.") || c.startsWith("org.slf4j.") || c.startsWith("com.mojang.logging.")) { // пишет лог: важно, кто
                if (!logging) b.append(n == 0 ? "" : " < ").append("[запись лога]");
                logging = true;
                n = Math.max(n, 1);
                continue;
            }
            if (n++ >= 16) break;
            String[] p = c.split("\\.");
            String pkg = c.startsWith("net.minecraft.") ? "" : (p.length >= 2 ? p[p.length > 2 ? 1 : 0] + ":" : "");
            b.append(n == 1 ? "" : " < ").append(pkg).append(c.substring(c.lastIndexOf('.') + 1)).append('.').append(e.getMethodName());
        }
        return b.toString();
    }

    /** Чей это кадр: первый сверху класс мода (не java, не Minecraft, не NeoForge) или метод-вставка миксина; иначе — верхний кадр Minecraft. */
    static String who(StackTraceElement[] st) {
        String vanilla = null;
        for (StackTraceElement e : st) {
            String c = e.getClassName(), m = e.getMethodName();
            if (m.contains("$") && (m.startsWith("handler$") || m.startsWith("redirect$") || m.startsWith("modify") || m.startsWith("wrap"))) {
                String[] parts = m.split("\\$");
                return "mixin " + (parts.length > 2 ? parts[2] : m) + " в " + c.substring(c.lastIndexOf('.') + 1) + "." + m;
            }
            boolean base = c.startsWith("java.") || c.startsWith("jdk.") || c.startsWith("sun.") || c.startsWith("net.minecraft.") || c.startsWith("com.mojang.")
                    || c.startsWith("net.neoforged.") || c.startsWith("it.unimi.") || c.startsWith("com.google.") || c.startsWith("org.") || c.startsWith("io.netty.")
                    || c.startsWith("dev.rezus.vivacore.gametest.LoadBench") || c.startsWith("cpw.") || c.startsWith("com.llamalad7.");
            if (!base) {
                String[] p = c.split("\\.");
                String pkg = p.length >= 3 ? p[0] + "." + p[1] + "." + p[2] : c;
                return pkg + " " + c.substring(c.lastIndexOf('.') + 1) + "." + m;
            }
            if (vanilla == null && c.startsWith("net.minecraft.")) vanilla = "minecraft " + c.substring(c.lastIndexOf('.') + 1) + "." + m;
            if (vanilla != null && !vanilla.contains("←")) {
                String cm = c.substring(c.lastIndexOf('.') + 1) + "." + m;
                for (String stone : MILESTONES) if (cm.startsWith(stone)) {
                    vanilla += " ← " + cm;
                    break;
                }
            }
        }
        return vanilla == null ? "другое" : vanilla;
    }

    /** Вехи ванили: чем занят тик, если мода в стеке нет. */
    private static final String[] MILESTONES = {"PathNavigation.", "PathFinder.", "GoalSelector.", "Brain.", "Sensor", "ChunkMap.", "ServerChunkCache.tickChunks",
            "ServerLevel.tickChunk", "ServerLevel.tickBlock", "ServerLevel.tickFluid", "LevelChunk$BoundTickingBlockEntity", "ServerLevel.tickNonPassenger",
            "ServerLevel.tickPassenger", "NaturalSpawner.", "ChunkStatus", "ServerChunkCache.getChunk", "MinecraftServer.saveAllChunks", "MinecraftServer.tickChildren",
            "ServerLevel.tick", "MinecraftServer.tickServer"};

    private static String top(Map<String, Integer> m, int n) {
        int total = m.values().stream().mapToInt(Integer::intValue).sum();
        if (total == 0) return "—";
        List<Map.Entry<String, Integer>> l = new ArrayList<>(m.entrySet());
        l.sort(Map.Entry.<String, Integer>comparingByValue().reversed());
        StringBuilder b = new StringBuilder();
        for (Map.Entry<String, Integer> e : l.subList(0, Math.min(n, l.size()))) b.append("\n    ").append(e.getValue() * 100 / total).append("% ").append(e.getKey());
        return b.toString();
    }

    private static String f(double ns) {
        return String.format("%.1f", ns / 1e6);
    }

    private static void log(String what) {
        VivaCore.LOGGER.info("НАГРУЗКА {}", what);
    }
}
