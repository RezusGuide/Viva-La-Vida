package dev.rezus.vivacore.shield;

import dev.rezus.vivacore.VivaConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.EntityMobGriefingEvent;
import net.neoforged.neoforge.event.entity.living.LivingDestroyBlockEvent;
import net.neoforged.neoforge.event.level.ExplosionEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Включённые щиты по измерениям (только сервер) и правила защиты. Зона щита — квадрат чанков вокруг чанка щита
 * ({@code shield.<уровень>.chunkRadius}: 1 → 3×3 чанка), на всю высоту мира — «этот чанк защищён», как приват.
 * Щитов на сервере единицы — перебор дешёвый.
 * Задача 19, п. 4 (зона по чанкам — просьба Батыра 16.12); номера в «09 Тесты» нет — {@code ShieldGameTests}.
 */
public final class Shields {
    private Shields() {}

    /** Включённый щит: радиус в чанках и нагрев, который ещё не забрала блок-сущность (перегрев, задача 20). */
    static final class Zone {
        int radius;
        double pendingHeat;

        Zone(int radius) {
            this.radius = radius;
        }
    }

    /** Измерение → блок щита → зона. */
    private static final Map<ResourceKey<Level>, Map<BlockPos, Zone>> ACTIVE = new HashMap<>();
    /** Игроки, которые сейчас под щитом (для сообщения при входе и выходе). */
    private static final Set<UUID> INSIDE = new HashSet<>();

    public static void set(Level level, BlockPos pos, int chunkRadius) {
        if (level.isClientSide()) return;
        ACTIVE.computeIfAbsent(level.dimension(), k -> new HashMap<>()).computeIfAbsent(pos.immutable(), k -> new Zone(chunkRadius))
                .radius = chunkRadius;
    }

    /** Нагрев, накопленный зоной от чужих событий (пули о стену, взрывы), — забирает блок-сущность на своём тике. */
    public static double takeHeat(Level level, BlockPos pos) {
        Map<BlockPos, Zone> m = ACTIVE.get(level.dimension());
        Zone z = m == null ? null : m.get(pos);
        if (z == null) return 0;
        double h = z.pendingHeat;
        z.pendingHeat = 0;
        return h;
    }

    /**
     * Ядерный удар (задача 22): нагреть щиты, чья зона ближе range блоков к точке (по горизонтали). Нагрев забирает блок
     * щита на своём тике (× нагрев уровня) — малый и средний перегреваются и пропускают взрыв, большой держит.
     * @return сколько щитов нагрето
     */
    public static int heatNear(Level level, Vec3 at, double range, double amount) {
        Map<BlockPos, Zone> m = ACTIVE.get(level.dimension());
        if (m == null) return 0;
        int n = 0;
        for (var e : m.entrySet()) {
            double reach = range + (e.getValue().radius + 1) * 16;
            double dx = e.getKey().getX() + 0.5 - at.x, dz = e.getKey().getZ() + 0.5 - at.z;
            if (dx * dx + dz * dz <= reach * reach) {
                e.getValue().pendingHeat += amount;
                n++;
            }
        }
        return n;
    }

    public static void clear(Level level, BlockPos pos) {
        if (level.isClientSide()) return;
        Map<BlockPos, Zone> m = ACTIVE.get(level.dimension());
        if (m != null) m.remove(pos);
    }

    public static void onServerStopped(ServerStoppedEvent event) {
        ACTIVE.clear();
        INSIDE.clear();
    }

    /** Включённые щиты измерения — для сообщений тестов: «блок радиус; …». Тест — ShieldGameTests (номера в «09 Тесты» нет). */
    static String describe(Level level) {
        Map<BlockPos, Zone> m = ACTIVE.get(level.dimension());
        if (m == null || m.isEmpty()) return "нет";
        StringBuilder b = new StringBuilder();
        for (var e : m.entrySet()) b.append(e.getKey().toShortString()).append(" r").append(e.getValue().radius).append("; ");
        return b.toString();
    }

    /** Мин. X блока зоны (включительно). Зона: [minX, maxX) × [minZ, maxZ), вся высота. */
    public static int minX(BlockPos center, int chunkRadius) {
        return ((center.getX() >> 4) - chunkRadius) << 4;
    }

    public static int minZ(BlockPos center, int chunkRadius) {
        return ((center.getZ() >> 4) - chunkRadius) << 4;
    }

    /** Ширина зоны в блоках. */
    public static int width(int chunkRadius) {
        return (2 * chunkRadius + 1) * 16;
    }

    /** Коробка зоны на всю высоту мира. */
    public static AABB zone(Level level, BlockPos center, int chunkRadius) {
        int x = minX(center, chunkRadius), z = minZ(center, chunkRadius), w = width(chunkRadius);
        return new AABB(x, level.getMinBuildHeight(), z, x + w, level.getMaxBuildHeight(), z + w);
    }

    /** Чанк (cx, cz) в зоне щита. */
    public static boolean inZone(BlockPos center, int chunkRadius, int cx, int cz) {
        return Math.abs(cx - (center.getX() >> 4)) <= chunkRadius && Math.abs(cz - (center.getZ() >> 4)) <= chunkRadius;
    }

    /** Точка в зоне хотя бы одного включённого щита. */
    public static boolean covers(Level level, Vec3 p) {
        return coversChunk(level, Mth.floor(p.x) >> 4, Mth.floor(p.z) >> 4);
    }

    public static boolean covers(Level level, BlockPos pos) {
        return coversChunk(level, pos.getX() >> 4, pos.getZ() >> 4);
    }

    private static boolean coversChunk(Level level, int cx, int cz) {
        Map<BlockPos, Zone> m = ACTIVE.get(level.dimension());
        if (m == null || m.isEmpty()) return false;
        for (var e : m.entrySet()) if (inZone(e.getKey(), e.getValue().radius, cx, cz)) return true;
        return false;
    }

    /**
     * Мгновенный выстрел армии из {@code from} в {@code to}: если луч входит в зону снаружи — обрезать его на границе
     * (пуля гаснет о стену щита, щит греется на {@code shield.heat.bullet}). Стрелок внутри зоны — ничего не меняем.
     */
    public static Vec3 clipShot(Level level, Vec3 from, Vec3 to) {
        Map<BlockPos, Zone> m = ACTIVE.get(level.dimension());
        if (m == null || m.isEmpty()) return to;
        Vec3 d = to.subtract(from);
        if (d.lengthSqr() < 1e-9) return to;
        double best = 1.0;
        Zone hit = null;
        for (var e : m.entrySet()) {
            int r = e.getValue().radius;
            double x0 = minX(e.getKey(), r), z0 = minZ(e.getKey(), r), w = width(r);
            if (from.x >= x0 && from.x < x0 + w && from.z >= z0 && from.z < z0 + w) continue; // стрелок внутри
            double t = enter(from.x, d.x, x0, x0 + w, from.z, d.z, z0, z0 + w);
            if (t >= 0 && t < best) {
                best = t;
                hit = e.getValue();
            }
        }
        if (hit != null) hit.pendingHeat += VivaConfig.shieldHeatBullet();
        return best < 1.0 ? from.add(d.scale(best)) : to;
    }

    /** Параметр входа луча в прямоугольник по XZ (метод плит), −1 — не входит. */
    static double enter(double fx, double dx, double x0, double x1, double fz, double dz, double z0, double z1) {
        double tMin = Double.NEGATIVE_INFINITY, tMax = Double.POSITIVE_INFINITY;
        if (Math.abs(dx) < 1e-12) {
            if (fx < x0 || fx >= x1) return -1;
        } else {
            double a = (x0 - fx) / dx, b = (x1 - fx) / dx;
            tMin = Math.max(tMin, Math.min(a, b));
            tMax = Math.min(tMax, Math.max(a, b));
        }
        if (Math.abs(dz) < 1e-12) {
            if (fz < z0 || fz >= z1) return -1;
        } else {
            double a = (z0 - fz) / dz, b = (z1 - fz) / dz;
            tMin = Math.max(tMin, Math.min(a, b));
            tMax = Math.min(tMax, Math.max(a, b));
        }
        return tMin <= tMax && tMin >= 0 ? tMin : -1;
    }

    /** Снаряд врага: хозяин — враждебный моб (в том числе машины ОРИОНа), либо тип из {@code shield.hostileProjectiles}. */
    public static boolean hostileProjectile(Projectile p) {
        Entity owner = p.getOwner();
        if (owner instanceof Player) return false;
        // шар приручённого дракона — не враг своей базе (Ice and Fire, задача 22, п. 5)
        if (owner instanceof net.minecraft.world.entity.TamableAnimal pet && pet.isTame()) return false;
        if (owner instanceof Enemy || owner instanceof dev.rezus.vivacore.army.OrionMachine) return true;
        return VivaConfig.shieldHostileProjectiles().contains(BuiltInRegistries.ENTITY_TYPE.getKey(p.getType()).toString());
    }

    /** Взрыв не трогает блоки в зоне; каждый щит, чьи блоки уберегли, греется на {@code shield.heat.explosion}. */
    public static void onExplosion(ExplosionEvent.Detonate event) {
        Level level = event.getLevel();
        Map<BlockPos, Zone> m = ACTIVE.get(level.dimension());
        if (m == null || m.isEmpty()) return;
        java.util.Set<Zone> saved = new HashSet<>();
        event.getAffectedBlocks().removeIf(pos -> {
            boolean in = false;
            for (var e : m.entrySet()) {
                if (inZone(e.getKey(), e.getValue().radius, pos.getX() >> 4, pos.getZ() >> 4)) {
                    saved.add(e.getValue());
                    in = true;
                }
            }
            return in;
        });
        for (Zone z : saved) z.pendingHeat += VivaConfig.shieldHeatExplosion();
    }

    /** Игрокам в зоне щита — сообщение (перегрев, щит снова работает). */
    public static void tellInside(net.minecraft.server.level.ServerLevel level, BlockPos center, int chunkRadius, Component msg) {
        for (ServerPlayer p : level.players())
            if (inZone(center, chunkRadius, p.getBlockX() >> 4, p.getBlockZ() >> 4)) p.sendSystemMessage(msg);
    }

    public static void onLivingDestroyBlock(LivingDestroyBlockEvent event) {
        if (covers(event.getEntity().level(), event.getPos())) event.setCanceled(true);
    }

    public static void onMobGriefing(EntityMobGriefingEvent event) {
        Entity e = event.getEntity();
        if (e != null && !(e instanceof Player) && covers(e.level(), e.position())) event.setCanGrief(false);
    }

    /** Раз в {@code shield.notifyInterval} тиков: игроку, который вошёл под щит или вышел, — строка над хотбаром. */
    public static void onServerTick(ServerTickEvent.Post event) {
        int every = VivaConfig.shieldNotifyInterval();
        if (every <= 0 || event.getServer().getTickCount() % every != 0) return;
        for (ServerPlayer p : event.getServer().getPlayerList().getPlayers()) {
            boolean in = covers(p.level(), p.position());
            if (crossed(INSIDE, p.getUUID(), in)) {
                p.displayClientMessage(Component.translatable(in ? "vivacore.shield.enter" : "vivacore.shield.leave"), true);
            }
        }
    }

    /**
     * Игрок пересёк границу щита с прошлой проверки. Раньше «был внутри» вне щита считалось наоборот: всем, кто вне
     * щита, строка «вышел из-под щита» шла снова каждые notifyInterval тиков и висела над хотбаром (Батыр 16.12).
     * Номера теста в «09 Тесты» нет — GameTest shieldNotifyOnlyOnCrossing.
     */
    static boolean crossed(Set<UUID> inside, UUID id, boolean in) {
        return in ? inside.add(id) : inside.remove(id);
    }

    /** Для GameTest: забыть все щиты. */
    public static void resetForTests() {
        ACTIVE.clear();
        INSIDE.clear();
    }
}
