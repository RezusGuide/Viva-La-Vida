package dev.rezus.vivacore.gametest;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import dev.rezus.vivacore.VivaConfig;
import dev.rezus.vivacore.VivaCore;
import dev.rezus.vivacore.army.ArmyEntities;
import dev.rezus.vivacore.army.MachineType;
import dev.rezus.vivacore.army.OrionMachine;
import dev.rezus.vivacore.events.BossType;
import dev.rezus.vivacore.stage.ServerStage;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import javax.annotation.Nullable;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * Стенд «все враги бьют» (заметка 30, Н6): живой игрок в выживании против каждой машины, каждого моба Spore из наших
 * списков и каждого босса событий. Случаи: на земле, на крыше в 6 блоков, за углом, летит; и отдельно — врага можно
 * ранить, убить и забрать добычу. На случай — 30 секунд. Итог — таблица «враг × случай» в логе (строки «СТЕНД»).
 * <p>
 * Только тестовый сервер без игроков ({@code -Dvivacore.fullPackTests=true} или среда разработки):
 * {@code execute positioned X Y Z run vivabench <часть id или all>} — X Y Z угол, площадки строятся на высоте Y.
 */
public final class EnemyBench {
    private EnemyBench() {}

    private enum Case { GROUND, ROOF, CORNER, FLY, KILL }

    private record Job(String id, Case at) {}

    private static final int ARENAS = 6, GAP = 288, HALF = 36, LIMIT = 600;

    private static final class Arena {
        final ServerLevel level;
        final BlockPos c;
        @Nullable Job job;
        @Nullable ServerPlayer bot;
        @Nullable Mob enemy;
        int ticks, hits, died;
        double angle;
        float full, hurtBy;
        @Nullable String drops;

        Arena(ServerLevel level, BlockPos c) {
            this.level = level;
            this.c = c;
        }
    }

    private static final Deque<Job> QUEUE = new ArrayDeque<>();
    private static final List<Arena> LIST = new ArrayList<>();
    private static final Map<String, Map<Case, String>> TABLE = new LinkedHashMap<>();
    private static boolean registered;

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("vivabench").requires(s -> s.hasPermission(4))
                .then(Commands.argument("what", StringArgumentType.greedyString()).executes(ctx ->
                        start(ctx.getSource().getLevel(), BlockPos.containing(ctx.getSource().getPosition()), StringArgumentType.getString(ctx, "what")))));
        if (registered) return;
        registered = true;
        NeoForge.EVENT_BUS.addListener(EnemyBench::tick);
        NeoForge.EVENT_BUS.addListener(EnemyBench::onDamage);
        NeoForge.EVENT_BUS.addListener(EnemyBench::onLeave);
        NeoForge.EVENT_BUS.addListener(net.neoforged.bus.api.EventPriority.LOWEST, EnemyBench::onDrops);
    }

    /** Все враги: вооружённые машины, боссы событий, мобы Spore из списков настроек. */
    static Set<String> enemies() {
        Set<String> out = new LinkedHashSet<>();
        for (MachineType t : MachineType.values()) out.add("vivacore:" + t.id);
        for (BossType b : BossType.all().values()) out.add(BuiltInRegistries.ENTITY_TYPE.getKey(b.entity()).toString());
        for (String s : VivaConfig.outbreakSporeMobs()) if (known(s)) out.add(s);
        return out;
    }

    private static boolean known(String id) {
        ResourceLocation rl = ResourceLocation.tryParse(id);
        return rl != null && BuiltInRegistries.ENTITY_TYPE.containsKey(rl);
    }

    /** what: all; или слова через пробел — часть id, точный id, случай (ground, roof, corner, fly, kill). */
    private static int start(ServerLevel level, BlockPos at, String what) {
        Set<Case> cases = new LinkedHashSet<>();
        Set<String> ids = new LinkedHashSet<>();
        for (String w : what.split(" ")) {
            Case c = Arrays.stream(Case.values()).filter(x -> x.name().equalsIgnoreCase(w)).findFirst().orElse(null);
            if (c != null) cases.add(c);
            else if (w.equals("all")) ids.addAll(enemies());
            else if (known(w) && w.contains(":")) ids.add(w);
            else enemies().stream().filter(x -> x.contains(w)).forEach(ids::add);
        }
        if (cases.isEmpty()) cases.addAll(List.of(Case.values()));
        for (String id : ids) for (Case c : cases) QUEUE.add(new Job(id, c));
        TABLE.clear();
        MinecraftServer server = level.getServer();
        ServerStage.set(server, 4);
        server.setDifficulty(Difficulty.NORMAL, true);
        level.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false, server);
        level.setDayTime(18000);
        if (!LIST.isEmpty() && !LIST.get(0).c.equals(at)) {
            LIST.forEach(EnemyBench::clear);
            LIST.clear();
        }
        if (LIST.isEmpty()) {
            for (int i = 0; i < ARENAS; i++) {
                Arena a = new Arena(level, at.offset(i % 3 * GAP, 0, i / 3 * GAP));
                for (int x = a.c.getX() - 80 >> 4; x <= a.c.getX() + 80 >> 4; x++) {
                    for (int z = a.c.getZ() - 80 >> 4; z <= a.c.getZ() + 80 >> 4; z++) level.setChunkForced(x, z, true);
                }
                LIST.add(a);
            }
        }
        VivaCore.LOGGER.info("СТЕНД начат: врагов {}, случаев {}", ids.size(), QUEUE.size());
        return QUEUE.size();
    }

    // ---------------------------------------------------------------- площадка

    private static void put(ServerLevel level, BlockPos p, BlockState s) {
        if (level.getBlockState(p) != s) level.setBlock(p, s, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS);
    }

    private static void build(Arena a, Case at) {
        BlockState stone = Blocks.STONE.defaultBlockState(), air = Blocks.AIR.defaultBlockState(), rim = Blocks.BARRIER.defaultBlockState();
        for (int x = -HALF; x <= HALF; x++) {
            for (int z = -HALF; z <= HALF; z++) {
                boolean edge = Math.abs(x) == HALF || Math.abs(z) == HALF;
                for (int y = -3; y < 0; y++) put(a.level, a.c.offset(x, y, z), stone);
                for (int y = 0; y < 14; y++) {
                    boolean house = at == Case.ROOF && Math.abs(x) <= 2 && Math.abs(z) <= 2 && y < 6;
                    boolean wall = at == Case.CORNER && y < 5 && (x == 3 && z >= -6 && z <= 3 || z == 3 && x >= -6 && x <= 3);
                    put(a.level, a.c.offset(x, y, z), house || wall ? stone : edge && y < 4 ? rim : air);
                }
            }
        }
    }

    private static Vec3 place(Arena a) {
        Vec3 c = Vec3.atBottomCenterOf(a.c);
        return switch (a.job.at()) {
            case ROOF -> c.add(0, 6, 0);
            case FLY -> c.add(Math.cos(a.angle) * 12, 12, Math.sin(a.angle) * 12);
            case KILL -> c.add(0, 0, 3);
            default -> c;
        };
    }

    private static void begin(Arena a, Job job) {
        clear(a);
        a.job = job;
        a.ticks = a.hits = a.died = 0;
        a.angle = 0;
        a.full = a.hurtBy = 0;
        a.drops = null;
        build(a, job.at());
        a.bot = TestPlayers.detached(a.level, place(a), "bench_" + LIST.indexOf(a));
        a.level.addNewPlayer(a.bot);
        a.bot.setGameMode(GameType.SURVIVAL);
        a.bot.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1024);
        a.bot.setHealth(1024);
        dev.rezus.vivacore.army.Doctrine.forget(a.bot.getUUID());
        if (job.at() == Case.FLY) a.bot.setItemSlot(net.minecraft.world.entity.EquipmentSlot.CHEST, new ItemStack(Items.ELYTRA));
    }

    private static void spawn(Arena a) {
        BlockPos pos = a.c.offset(a.job.at() == Case.KILL ? 0 : 13, 0, a.job.at() == Case.KILL ? 0 : 13);
        ResourceLocation id = ResourceLocation.parse(a.job.id());
        MachineType t = id.getNamespace().equals(VivaCore.MOD_ID) ? MachineType.byId(id.getPath()) : null;
        Entity e = t != null ? ArmyEntities.type(t).create(a.level) : BuiltInRegistries.ENTITY_TYPE.get(id).create(a.level);
        if (!(e instanceof Mob mob)) {
            finish(a, "НЕТ МОБА");
            return;
        }
        mob.moveTo(pos.getX() + 0.5, pos.getY() + (t != null && t.movement == MachineType.Movement.FLYING ? 4 : 0), pos.getZ() + 0.5, 135, 0);
        mob.finalizeSpawn(a.level, a.level.getCurrentDifficultyAt(pos), MobSpawnType.EVENT, null);
        mob.setPersistenceRequired();
        if (BossType.all().values().stream().anyMatch(b -> b.entity() == mob.getType())) mob.getPersistentData().putBoolean(dev.rezus.vivacore.army.Reach.TAG, true);
        dev.rezus.vivacore.protection.SporeGuard.bench = true;
        boolean added = a.level.addFreshEntity(mob);
        dev.rezus.vivacore.protection.SporeGuard.bench = false;
        if (!added) {
            finish(a, "НЕ ПУЩЕН В МИР");
            return;
        }
        a.enemy = mob;
        a.full = mob.getHealth();
        notice(a);
    }

    /** Как в игре: события и волны сразу говорят врагу, где игрок. */
    private static void notice(Arena a) {
        if (a.enemy instanceof OrionMachine m) m.mark(a.bot, LIMIT);
        else a.enemy.setTarget(a.bot);
    }

    private static void clear(Arena a) {
        if (a.bot != null) a.level.removePlayerImmediately(a.bot, Entity.RemovalReason.DISCARDED);
        a.bot = null;
        a.enemy = null;
        for (Entity e : a.level.getEntities((Entity) null, new AABB(a.c).inflate(GAP / 2.0 - 8), e -> !(e instanceof ServerPlayer))) e.discard();
    }

    // ---------------------------------------------------------------- ход

    private static void tick(ServerTickEvent.Post event) {
        if (LIST.isEmpty()) return;
        boolean busy = false;
        for (Arena a : LIST) {
            if (a.job == null) {
                Job next = QUEUE.poll();
                if (next == null) continue;
                begin(a, next);
            }
            busy = true;
            step(a);
        }
        if (!busy && !TABLE.isEmpty()) report();
    }

    private static void step(Arena a) {
        a.ticks++;
        ServerPlayer p = a.bot;
        if (a.job.at() == Case.FLY) a.angle += 0.05;
        Vec3 at = place(a);
        boolean fly = a.job.at() == Case.FLY;
        if (fly) {
            p.setKnownMovement(at.subtract(p.position()));
            p.setPos(at);
            p.setDeltaMovement(Vec3.ZERO);
            p.setOnGround(false);
        } else if (p.position().distanceToSqr(at) > 9 && (p.onGround() || p.getY() < at.y - 3 || p.distanceToSqr(at) > 400) && a.ticks % 40 == 0) {
            p.setPos(at); // оттащили или столкнули — вернуться на место
        }
        if (a.job.at() == Case.FLY && !p.isFallFlying()) p.startFallFlying();
        p.resetFallDistance();
        p.getFoodData().setFoodLevel(20);
        p.setHealth(1024);
        p.doTick();
        if (fly) p.setPos(at);
        a.level.getChunkSource().move(p);
        if (a.ticks == 70) spawn(a); // первые 60 тиков новый игрок неуязвим
        if (a.enemy == null || a.job == null) return;
        int t = a.ticks - 70;
        if (a.enemy.isRemoved() && a.job.at() != Case.KILL) { // эволюция Spore: на месте старого моба встаёт новый
            for (Mob next : a.level.getEntitiesOfClass(Mob.class, a.enemy.getBoundingBox().inflate(4), Mob::isAlive)) {
                a.enemy = next;
                notice(a);
                break;
            }
        }
        if (a.job.at() == Case.KILL) {
            kill(a, t);
            return;
        }
        if (a.enemy.isRemoved() || !a.enemy.isAlive()) {
            finish(a, "ВРАГ ПРОПАЛ (" + t / 20 + " с): " + a.enemy.getRemovalReason() + ", здоровье " + a.enemy.getHealth() + ", урон "
                    + (a.enemy.getLastDamageSource() == null ? "—" : a.enemy.getLastDamageSource().getMsgId()) + ", рядом " + a.level.getEntitiesOfClass(Mob.class, a.enemy.getBoundingBox().inflate(16)));
            return;
        }
        // цель держим только как держит событие: раз в 10 секунд напомнить
        if (t > 0 && t % 200 == 0 && a.enemy.getTarget() == null) notice(a);
        if (t >= LIMIT) finish(a, "НЕ БЬЁТ (до игрока " + Math.round(a.enemy.distanceTo(p)) + ", цель " + (a.enemy.getTarget() == null ? "нет" : a.enemy.getTarget() == p ? "игрок" : "другая") + ")");
    }

    private static void kill(Arena a, int t) {
        if (a.hurtBy == 0 && a.enemy.getHealth() < a.full) a.hurtBy = a.full - a.enemy.getHealth();
        if (!a.enemy.isAlive()) {
            if (a.died == 0) a.died = t;
            if (t - a.died < (a.enemy.isRemoved() ? 10 : 300)) return; // добыча падает и после анимации смерти
            StringBuilder b = new StringBuilder(); // Spore кладёт добычу мимо события — смотрим, что лежит
            for (var i : a.level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new AABB(a.c).inflate(40))) {
                b.append(b.isEmpty() ? "" : ", ").append(BuiltInRegistries.ITEM.getKey(i.getItem().getItem()).getPath()).append("×").append(i.getItem().getCount());
            }
            if (!b.isEmpty()) a.drops = b.toString();
            finish(a, a.hurtBy == 0 && a.hits > 1 ? "УБИТ БЕЗ РАН" : "убит, ударов " + a.hits + "; добыча: " + (a.drops == null || a.drops.isEmpty() ? "НЕТ" : a.drops));
            return;
        }
        if (t >= LIMIT * 30) { // рыцаря Bosses'Rise ранят, только пока меч застрял, — это минуты
            finish(a, "НЕ УБИТЬ: здоровье " + a.enemy.getHealth() + " из " + a.full);
            return;
        }
        if (t > LIMIT && t % LIMIT == 0) VivaCore.LOGGER.info("СТЕНД-БОЙ {} {} с: здоровье {}, цель {}, до игрока {}, игрок жив {}", a.job.id(), t / 20, a.enemy.getHealth(), a.enemy.getTarget(),
                a.enemy.distanceTo(a.bot), a.bot.isAlive());
        if (t % 200 == 0 && a.enemy.getTarget() == null) notice(a); // отбросило далеко — бой продолжается
        if (t % 11 != 0) return;
        a.hits++;
        a.enemy.hurt(a.level.damageSources().playerAttack(a.bot), a.hits <= 5 ? 10 : 100);
    }

    private static void onDamage(LivingDamageEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || event.getNewDamage() <= 0) return;
        for (Arena a : LIST) {
            if (a.bot != p || a.enemy == null || a.job == null || a.job.at() == Case.KILL) continue;
            DamageSource s = event.getSource();
            if (s.getEntity() == null && (s.is(DamageTypes.FALL) || s.is(DamageTypes.IN_WALL) || s.is(DamageTypes.CRAMMING) || s.is(DamageTypes.FLY_INTO_WALL))) return;
            Entity by = s.getDirectEntity() != null ? s.getDirectEntity() : s.getEntity();
            String name = by == null ? "" : " " + BuiltInRegistries.ENTITY_TYPE.getKey(by.getType()).getPath();
            finish(a, String.format(Locale.ROOT, "%.1f с, −%.1f, %s%s", (a.ticks - 70) / 20.0, event.getNewDamage(), s.getMsgId(), name));
            return;
        }
    }

    /** Кто убрал врага: стек в лог (эволюция, чистильщик чужого мода, наш запрет). */
    private static void onLeave(net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent event) {
        for (Arena a : LIST) {
            if (a.enemy == event.getEntity() && a.job != null && a.job.at() != Case.KILL) {
                VivaCore.LOGGER.info("СТЕНД-УХОД {} {} здоровье {} урон {}: {}", a.job.id(), a.enemy.getRemovalReason(), a.enemy.getHealth(), a.enemy.getLastDamageSource(), StackWalker.getInstance().walk(s -> s.skip(1)
                        .map(f -> f.getClassName().substring(f.getClassName().lastIndexOf('.') + 1) + "." + f.getMethodName()).limit(14).toList()));
            }
        }
    }

    private static void onDrops(LivingDropsEvent event) {
        for (Arena a : LIST) {
            if (a.enemy != event.getEntity()) continue;
            StringBuilder b = new StringBuilder();
            for (var i : event.getDrops()) b.append(b.isEmpty() ? "" : ", ").append(BuiltInRegistries.ITEM.getKey(i.getItem().getItem()).getPath()).append("×").append(i.getItem().getCount());
            a.drops = b.toString();
        }
    }

    private static void finish(Arena a, String result) {
        VivaCore.LOGGER.info("СТЕНД {} {}: {}", a.job.id(), a.job.at(), result);
        TABLE.computeIfAbsent(a.job.id(), k -> new LinkedHashMap<>()).put(a.job.at(), result);
        a.job = null;
        a.enemy = null;
    }

    private static void report() {
        for (Arena a : LIST) clear(a);
        VivaCore.LOGGER.info("СТЕНД | Враг | На земле | На крыше | За углом | Летит | Убить |");
        TABLE.forEach((id, row) -> VivaCore.LOGGER.info("СТЕНД | {} | {} | {} | {} | {} | {} |", id, row.getOrDefault(Case.GROUND, "—"), row.getOrDefault(Case.ROOF, "—"),
                row.getOrDefault(Case.CORNER, "—"), row.getOrDefault(Case.FLY, "—"), row.getOrDefault(Case.KILL, "—")));
        VivaCore.LOGGER.info("СТЕНД окончен");
        TABLE.clear();
    }
}
