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
                .then(Commands.literal("report").executes(ctx -> {
                    report(ctx.getSource().getServer());
                    return 1;
                })));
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
        if (count < MAX) TICKS[count++] = ns;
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
        if (BOTS.isEmpty()) return;
        botTicks++;
        for (Bot b : BOTS) {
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
