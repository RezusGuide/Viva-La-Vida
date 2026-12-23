package dev.rezus.vivacore.events;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import dev.rezus.vivacore.VivaConfig;
import dev.rezus.vivacore.VivaCore;
import dev.rezus.vivacore.army.Factions;
import dev.rezus.vivacore.army.OrionMachine;
import dev.rezus.vivacore.compat.HostileSkiesCompat;
import dev.rezus.vivacore.gametest.TestPlayers;
import dev.rezus.vivacore.knowledge.Knowledge;
import dev.rezus.vivacore.knowledge.Learning;
import dev.rezus.vivacore.knowledge.StageTrial;
import dev.rezus.vivacore.stage.ServerStage;
import dev.rezus.vivacore.village.Village;
import dev.rezus.vivacore.village.npc.Resident;
import dev.rezus.vivacore.zhiva.ZhivaCloseness;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.raid.Raid;
import net.minecraft.world.entity.raid.Raider;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * Проверка событий на копии полной сборки (docs/event-bench.md): {@code vivaevent <событие>[+win][,…]} у места команды. Бот учит
 * знания стадии, пока порог строки {@code events.story.table} не запустит событие сам; ждать предупреждённые 10 минут не нужно —
 * срок подтягивается. Дальше: враги, путь до бота, раны, конец по времени или победой, остатки, деревня до и после. Строки
 * «СОБЫТИЕ» в логе. {@code vivaevent hold <событие>} бросает его идущим — для перезапуска; {@code vivaevent resume} — после него.
 * Только с флагом {@code -Dvivacore.fullPackTests=true}. Номера в «09 Тесты» нет.
 */
public final class EventBench {
    private EventBench() {}

    /** Мерить столько тиков: боссам дольше — им надо дойти. */
    private static final int MEASURE = 1800, NIGHT = 5000, BOSS = 3600, AFTER = 300;

    private static final Deque<String> QUEUE = new ArrayDeque<>();
    @Nullable
    private static ServerPlayer bot;
    private static ServerLevel level;
    private static BlockPos home;
    @Nullable
    private static BlockPos fell;
    @Nullable
    private static ActiveEvent event;
    private static String name = "";
    private static boolean win, hold;
    private static int ticks, seenAt, hurtAt, hurts, ended, most, open;
    private static double closest, damage;
    private static long began, worst, sum;
    private static final Map<String, Integer> BY = new TreeMap<>();
    private static final Map<BlockPos, BlockState> VILLAGE = new HashMap<>();
    private static long residents;
    private static boolean registered;

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        if (!registered) {
            NeoForge.EVENT_BUS.addListener((ServerTickEvent.Pre e) -> began = System.nanoTime());
            NeoForge.EVENT_BUS.addListener(EventBench::tick);
            NeoForge.EVENT_BUS.addListener(EventBench::onDamage);
        }
        registered = true;
        dispatcher.register(Commands.literal("vivaevent").requires(s -> s.hasPermission(4))
                .then(Commands.literal("resume").executes(ctx -> {
                    begin(ctx.getSource());
                    name = "после перезапуска";
                    List<ActiveEvent> all = EventData.get(level.getServer()).events();
                    log("идёт событий: " + all.size() + all.stream().map(e -> " " + e.kind().id + " осталось " + e.remaining()).toList());
                    event = all.isEmpty() ? null : all.getFirst();
                    win = hold = false;
                    clear();
                    if (event != null && event.kind() == EventKind.BOSS) place();
                    return all.size();
                }))
                .then(Commands.literal("hold").then(Commands.argument("what", StringArgumentType.greedyString()).executes(ctx -> run(ctx.getSource(), StringArgumentType.getString(ctx, "what"), true))))
                .then(Commands.literal("run").then(Commands.argument("what", StringArgumentType.greedyString()).executes(ctx -> run(ctx.getSource(), StringArgumentType.getString(ctx, "what"), false)))));
    }

    private static int run(CommandSourceStack source, String what, boolean keep) {
        begin(source);
        hold = keep;
        QUEUE.clear();
        QUEUE.addAll(List.of(what.split(",")));
        snapshot();
        next();
        return QUEUE.size() + 1;
    }

    private static void begin(CommandSourceStack source) {
        level = source.getServer().overworld();
        if (bot != null) leave();
        home = ground(BlockPos.containing(source.getPosition()));
        bot = TestPlayers.detached(level, home.getBottomCenter(), "bench_event");
        level.addNewPlayer(bot);
        TestPlayers.listed(bot, true);
        bot.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(1024);
        ZhivaCloseness.add(bot, 100_000);
    }

    private static void leave() {
        TestPlayers.listed(bot, false);
        level.removePlayerImmediately(bot, Entity.RemovalReason.DISCARDED);
        bot = null;
    }

    private static BlockPos ground(BlockPos p) {
        level.getChunk(p);
        return level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, p);
    }

    private static void clear() {
        ticks = seenAt = hurtAt = hurts = ended = most = open = 0;
        damage = 0;
        closest = 999;
        worst = sum = 0;
        BY.clear();
    }

    // ---------------------------------------------------------------- запуск порогом

    private static void next() {
        MinecraftServer server = level.getServer();
        EventManager.stop(server, null);
        event = null;
        clear();
        String what = QUEUE.poll();
        if (what == null) {
            leave();
            VivaCore.LOGGER.info("СОБЫТИЕ всё");
            return;
        }
        win = what.contains("+win");
        near = what.contains("+here"); // босса — к самой деревне: цела ли она
        name = what.trim().replace("+win", "").replace("+here", "");
        for (Entity e : level.getEntities(bot, bot.getBoundingBox().inflate(128), x -> x instanceof Enemy || x instanceof OrionMachine)) e.discard(); // чужие остатки
        bot.setPos(home.getBottomCenter());
        StoryEvents.Spec spec = StoryEvents.Spec.parse(name);
        if (spec == null) {
            log("НЕТ ТАКОГО");
            return;
        }
        if (List.of("zombie", "bloodmoon", "fullmoon").contains(spec.kind())) level.setDayTime(level.getDayTime() / 24000 * 24000 + 12900);
        else level.setDayTime(level.getDayTime() / 24000 * 24000 + 2000);
        StoryData d = StoryData.get(server);
        d.reset();
        StoryEvents.Row mine = null;
        for (StoryEvents.Row r : StoryEvents.table()) {
            if (r.first().id().equals(spec.id())) mine = r;
            else d.done.add(r.key());
        }
        if (mine == null) { // первого раза у него нет — приходит из пула случайных
            StoryEvents.Row pool = StoryEvents.table().stream().filter(r -> r.pool().stream().anyMatch(s -> s.kind().equals(spec.kind()))).findFirst().orElse(null);
            ServerStage.set(server, Math.max(4, pool == null ? 1 : pool.stage()));
            StoryEvents.schedule(server, spec, "");
            log(pool == null ? "в таблице нет, сам не придёт; запущен как случайный" : "случайное, пул строки " + pool.key());
        } else {
            ServerStage.set(server, mine.stage());
            int before = StageTrial.percent(server, mine.stage()), learned = 0;
            StoryEvents.check(server);
            boolean already = d.pending != null;
            if (!already) for (Knowledge k : List.copyOf(StageTrial.missing(server, mine.stage()))) {
                Learning.shown(bot, k);
                learned++;
                if (d.pending != null) break;
            }
            log("порог " + mine.stage() + "|" + mine.percent() + " %: было " + before + " %, выучено " + learned + ", стало " + StageTrial.percent(server, mine.stage())
                    + " % — " + (d.pending == null ? "НЕ НАЗНАЧЕНО" : already ? "назначено, порог уже был пройден" : "назначено само"));
        }
        if (d.pending != null) d.pendingAt = level.getGameTime() + 60;
    }

    // ---------------------------------------------------------------- замер

    private static void onDamage(LivingDamageEvent.Post e) {
        if (bot == null || e.getEntity() != bot || e.getNewDamage() <= 0) return;
        if (hurtAt == 0) hurtAt = ticks;
        hurts++;
        damage += e.getNewDamage();
        Entity by = e.getSource().getEntity();
        BY.merge(by == null ? e.getSource().getMsgId() : by.getType().toShortString(), 1, Integer::sum);
    }

    private static List<Entity> enemies() {
        List<Entity> out = new ArrayList<>();
        if (event == null) return out;
        MinecraftServer server = level.getServer();
        switch (event.kind()) {
            case BOSS -> {
                if (BossHuntEvent.boss(server, event) instanceof LivingEntity b && b.isAlive()) out.add(b);
            }
            case RAID, MARAUDERS -> {
                Raid raid = RaidEvent.raid(server, event);
                if (raid != null) for (Raider r : raid.getAllRaiders()) if (r.isAlive()) out.add(r);
            }
            default -> {
                for (Entity e : level.getEntities(bot, bot.getBoundingBox().inflate(96), x -> x instanceof Mob && x.isAlive())) {
                    if (switch (event.kind()) {
                        case ZOMBIE -> e.getPersistentData().getBoolean(ZombieEvent.TAG);
                        case OUTBREAK -> Factions.isSporeMob(e) || Factions.isInfected(e);
                        case NOTICED, METEOR -> e instanceof OrionMachine;
                        case NUKE, WEATHER, SPRING -> false;
                        default -> e instanceof Enemy;
                    }) out.add(e);
                }
            }
        }
        return out;
    }

    private static void tick(ServerTickEvent.Post post) {
        if (bot == null) return;
        long took = System.nanoTime() - began;
        MinecraftServer server = post.getServer();
        bot.setHealth(1024);
        bot.getFoodData().setFoodLevel(20);
        bot.resetFallDistance();
        bot.doTick();
        if (bot.position().distanceToSqr(home.getBottomCenter()) > 100 && event != null && event.kind() != EventKind.BOSS) bot.setPos(home.getBottomCenter());
        level.getChunkSource().move(bot);
        if (event == null) {
            if (++ticks > 400) {
                log("НЕ НАЧАЛОСЬ за 20 с");
                next();
                return;
            }
            List<ActiveEvent> all = EventData.get(server).events();
            if (all.isEmpty()) return;
            clear();
            event = all.getFirst();
            log("началось: " + event.kind().logic.startMessage(event).getString() + " | плашек " + EventManager.hud(server).entries().size() + ", дней " + EventText.days(event.total()));
            place();
            return;
        }
        ticks++;
        worst = Math.max(worst, took);
        sum += took;
        boolean active = EventData.get(server).byId(event.id()) != null;
        if (ticks % 20 == 0) watch();
        if (event.kind() == EventKind.METEOR && active && ticks == 200) { // шанс раз в три минуты стенду ждать долго
            BlockPos at = MeteorEvent.launch(event, level, bot);
            log("метеорит у " + (at == null ? "—" : at.toShortString() + ", до бота " + (int) Math.sqrt(at.distSqr(bot.blockPosition()))));
            fell = at;
        }
        if (fell != null && ticks == 400) {
            log("на месте падения: " + level.getBlockState(fell.below(2)).getBlock().getName().getString() + ", сверху " + level.getBlockState(fell).getBlock().getName().getString());
            fell = null;
        }
        int limit = hold ? event.kind() == EventKind.BOSS ? 1600 : 600 : event.kind() == EventKind.BOSS ? BOSS : event.kind() == EventKind.NUKE && win ? 500 : night() || List.of(EventKind.RAID, EventKind.MARAUDERS, EventKind.METEOR, EventKind.OUTBREAK).contains(event.kind()) ? NIGHT : MEASURE; // ракету сбивают в полёте
        if (ended == 0 && active && ticks == limit) {
            report();
            if (hold) {
                log("оставлено идущим — перезапускайте сервер");
                TestPlayers.listed(bot, false);
                leave();
                return;
            }
            if (win) log("победа: " + beat());
            else {
                if (event.kind() == EventKind.BLOODMOON) level.setDayTime(level.getDayTime() / 24000 * 24000 + 23400); // кончается рассветом
                else event.setRemaining(20);
                log("время события подтянуто к концу");
            }
        }
        if (ended == 0 && win && active && ticks > limit && ticks % 100 == 0) beat();
        if (ended == 0 && !active) {
            if (ticks < limit) report();
            ended = ticks;
            log("кончилось на " + ticks / 20 + " с");
        }
        if (ended > 0 && ticks > ended + AFTER || ended == 0 && ticks > limit + 2400) {
            if (ended == 0) log("НЕ КОНЧИЛОСЬ за 2 минуты после срока, осталось тиков " + event.remaining());
            log("через " + AFTER / 20 + " с осталось врагов " + enemies().size() + ships() + "; деревня: " + compare());
            unstock();
            next();
        }
    }

    private static boolean night() {
        return event != null && (event.kind() == EventKind.ZOMBIE || event.kind() == EventKind.FULLMOON || event.kind() == EventKind.BLOODMOON);
    }

    /** Подвести бота к месту события, а далёкие сроки — к началу. */
    private static boolean near;

    private static void place() {
        if (event.kind() == EventKind.BOSS && near) {
            BossHuntEvent.moveHere(event, home.offset(40, 0, 0));
            log("босс поставлен у дома бота");
        } else if (event.kind() == EventKind.BOSS) {
            BlockPos at = BossHuntEvent.announced(event);
            log("место босса " + at.toShortString() + ", до спавна " + (int) Math.sqrt(at.distSqr(level.getSharedSpawnPos().atY(at.getY()))));
            BlockPos near = ground(at.offset(48, 0, 0)); // не в воду
            for (int i = 1; i < 8 && !level.getFluidState(near.below()).isEmpty(); i++) near = ground(at.offset((int) (48 * Math.cos(i * 0.785)), 0, (int) (48 * Math.sin(i * 0.785))));
            bot.setPos(near.getBottomCenter());
        } else if (event.kind() == EventKind.MARAUDERS) {
            stock();
        } else if (event.kind() == EventKind.NUKE) {
            event.setRemaining(200);
        } else if (event.kind() == EventKind.OUTBREAK || event.kind() == EventKind.METEOR) {
            log("первые — по расписанию, " + (event.kind() == EventKind.OUTBREAK ? VivaConfig.outbreakInterval() / 2 : VivaConfig.meteorInterval()) + " с");
        }
    }

    /** Сундуки с добром в 40 блоках от дома: грабят ли. У самого дома разбойники заняты ботом. */
    private static void stock() {
        for (var d : net.minecraft.core.Direction.Plane.HORIZONTAL) {
            BlockPos p = ground(home.relative(d, 40));
            if (!level.getBlockState(p).canBeReplaced()) continue;
            level.setBlockAndUpdate(p, net.minecraft.world.level.block.Blocks.CHEST.defaultBlockState());
            if (level.getBlockEntity(p) instanceof net.minecraft.world.Container c) for (int i = 0; i < 9; i++) c.setItem(i, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.IRON_INGOT, 64));
            STOCK.add(p);
        }
        log("сундуков поставлено " + STOCK.size());
    }

    private static final List<BlockPos> STOCK = new ArrayList<>();

    private static void unstock() {
        for (BlockPos p : STOCK) {
            if (level.getBlockEntity(p) instanceof net.minecraft.world.Container c) c.clearContent();
            level.setBlockAndUpdate(p, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState());
        }
        STOCK.clear();
    }

    private static void watch() {
        List<Entity> all = enemies();
        most = Math.max(most, all.size());
        open = Math.max(open, (int) all.stream().filter(e -> level.canSeeSky(e.blockPosition().above())).count());
        for (Entity e : all) {
            if (seenAt == 0) {
                seenAt = ticks;
                log("первый враг " + e.getType().toShortString() + " на " + ticks / 20 + " с, " + e.blockPosition().toShortString() + ", до бота " + (int) e.distanceTo(bot)
                        + ", под небом " + level.canSeeSky(e.blockPosition().above()));
            }
            closest = Math.min(closest, e.distanceTo(bot));
        }
        if (event.kind().logic instanceof RaidEvent && ticks % 400 == 0 && !all.isEmpty()) {
            StringBuilder b = new StringBuilder();
            for (Entity e : all) b.append(' ').append(e.getType().toShortString()).append(' ').append((int) e.distanceTo(bot)).append(((Mob) e).getTarget() == bot ? "!" : "")
                    .append(((Mob) e).getNavigation().isDone() ? " стоит" : "").append(((Mob) e).hasLineOfSight(bot) ? " видит" : "").append(',');
            log(ticks / 20 + " с:" + b);
        }
        if (event.kind() == EventKind.BOSS && ticks % 400 == 0) for (Entity e : all) {
            log(ticks / 20 + " с: босс " + e.blockPosition().toShortString() + ", до бота " + (int) e.distanceTo(bot) + ", здоровье " + (int) ((LivingEntity) e).getHealth() + ", цель " + (((Mob) e).getTarget() == bot ? "бот" : ((Mob) e).getTarget()) + ", путь " + (((Mob) e).getNavigation().isDone() ? "нет" : "есть"));
        }
    }

    private static void report() {
        log("за " + ticks / 20 + " с: врагов до " + most + " (под небом до " + open + ")" + ", ближе всего " + (closest > 998 ? "—" : String.format("%.1f", closest)) + ", первая рана " + (hurtAt == 0 ? "НЕТ" : hurtAt / 20 + " с")
                + ", ран " + hurts + " на " + (int) damage + " " + BY + ships() + " | тик " + String.format("%.1f", sum / 1e6 / Math.max(1, ticks)) + " мс, худший " + worst / 1_000_000
                + (event.kind() == EventKind.WEATHER ? " | дождь " + level.isRaining() + ", гроза " + level.isThundering() : ""));
    }

    private static String ships() {
        if (event == null || event.kind() != EventKind.MARAUDERS) return "";
        List<UUID> all = MarauderEvent.ships(event);
        return ", кораблей прилетело " + all.size() + ", в небе " + all.stream().filter(HostileSkiesCompat::flying).count() + ", украдено " + event.data().getInt(MarauderEvent.STOLEN);
    }

    /** Победить: убить босса или всех разбойников, сбить ракету. */
    private static String beat() {
        if (event.kind() == EventKind.NUKE) {
            var m = NukeEvent.missileOf(event);
            if (m == null) return "ракета не в полёте, фаза " + NukeEvent.phase(event);
            NukeEvent.intercepted(level.getServer(), event, m.position(), m.getDeltaMovement(), VivaConfig.interceptHits());
            return "ракета сбита";
        }
        List<Entity> all = enemies();
        for (Entity e : all) {
            ((LivingEntity) e).setHealth(1);
            e.invulnerableTime = 0;
            e.hurt(level.damageSources().playerAttack(bot), 50);
            if (e.isAlive()) e.hurt(level.damageSources().genericKill(), Float.MAX_VALUE);
        }
        return "убито " + all.size();
    }

    // ---------------------------------------------------------------- деревня

    private static void snapshot() {
        VILLAGE.clear();
        MinecraftServer server = level.getServer();
        BlockPos c = Village.point(server);
        if (c == null) {
            log("деревни в мире нет");
            return;
        }
        int r = Math.min(80, Village.extent(server, 32));
        for (BlockPos p : BlockPos.betweenClosed(c.offset(-r, -4, -r), c.offset(r, 24, r))) {
            if (!Village.protects(server, p)) continue;
            BlockState s = level.getBlockState(p);
            if (!s.isAir() && !s.getCollisionShape(level, p).isEmpty()) VILLAGE.put(p.immutable(), s);
        }
        residents = count();
        log("деревня " + c.toShortString() + ", блоков " + VILLAGE.size() + ", жителей " + residents);
    }

    private static long count() {
        long n = 0;
        for (Entity e : level.getAllEntities()) if (e instanceof Resident r && r.isAlive()) n++;
        return n;
    }

    private static String compare() {
        if (VILLAGE.isEmpty()) return "нет";
        Map<String, Integer> broken = new TreeMap<>();
        VILLAGE.forEach((p, s) -> {
            BlockState now = level.getBlockState(p);
            if (now.getBlock() != s.getBlock()) broken.merge(s.getBlock().getName().getString() + "→" + now.getBlock().getName().getString(), 1, Integer::sum);
        });
        return "жителей " + count() + " из " + residents + ", сломано блоков " + broken.values().stream().mapToInt(i -> i).sum() + (broken.isEmpty() ? "" : " " + broken);
    }

    private static void log(String what) {
        VivaCore.LOGGER.info("СОБЫТИЕ {}{}: {}", name, win ? "+win" : "", what);
    }
}
