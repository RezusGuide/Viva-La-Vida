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

    /** Измерение → блок щита → радиус в чанках. */
    private static final Map<ResourceKey<Level>, Map<BlockPos, Integer>> ACTIVE = new HashMap<>();
    /** Игроки, которые сейчас под щитом (для сообщения при входе и выходе). */
    private static final Set<UUID> INSIDE = new HashSet<>();

    public static void set(Level level, BlockPos pos, int chunkRadius) {
        if (level.isClientSide()) return;
        ACTIVE.computeIfAbsent(level.dimension(), k -> new HashMap<>()).put(pos.immutable(), chunkRadius);
    }

    public static void clear(Level level, BlockPos pos) {
        if (level.isClientSide()) return;
        Map<BlockPos, Integer> m = ACTIVE.get(level.dimension());
        if (m != null) m.remove(pos);
    }

    public static void onServerStopped(ServerStoppedEvent event) {
        ACTIVE.clear();
        INSIDE.clear();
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
        Map<BlockPos, Integer> m = ACTIVE.get(level.dimension());
        if (m == null || m.isEmpty()) return false;
        int cx = Mth.floor(p.x) >> 4, cz = Mth.floor(p.z) >> 4;
        for (var e : m.entrySet()) if (inZone(e.getKey(), e.getValue(), cx, cz)) return true;
        return false;
    }

    public static boolean covers(Level level, BlockPos pos) {
        Map<BlockPos, Integer> m = ACTIVE.get(level.dimension());
        if (m == null || m.isEmpty()) return false;
        int cx = pos.getX() >> 4, cz = pos.getZ() >> 4;
        for (var e : m.entrySet()) if (inZone(e.getKey(), e.getValue(), cx, cz)) return true;
        return false;
    }

    /**
     * Мгновенный выстрел армии из {@code from} в {@code to}: если луч входит в зону снаружи — обрезать его на границе
     * (пуля гаснет о стену щита). Стрелок внутри зоны — ничего не меняем.
     */
    public static Vec3 clipShot(Level level, Vec3 from, Vec3 to) {
        Map<BlockPos, Integer> m = ACTIVE.get(level.dimension());
        if (m == null || m.isEmpty()) return to;
        Vec3 d = to.subtract(from);
        if (d.lengthSqr() < 1e-9) return to;
        double best = 1.0;
        for (var e : m.entrySet()) {
            int r = e.getValue();
            double x0 = minX(e.getKey(), r), z0 = minZ(e.getKey(), r), w = width(r);
            if (from.x >= x0 && from.x < x0 + w && from.z >= z0 && from.z < z0 + w) continue; // стрелок внутри
            double t = enter(from.x, d.x, x0, x0 + w, from.z, d.z, z0, z0 + w);
            if (t >= 0 && t < best) best = t;
        }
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
        if (owner instanceof Enemy || owner instanceof dev.rezus.vivacore.army.OrionMachine) return true;
        return VivaConfig.shieldHostileProjectiles().contains(BuiltInRegistries.ENTITY_TYPE.getKey(p.getType()).toString());
    }

    public static void onExplosion(ExplosionEvent.Detonate event) {
        Level level = event.getLevel();
        if (!ACTIVE.containsKey(level.dimension())) return;
        event.getAffectedBlocks().removeIf(pos -> covers(level, pos));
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
            boolean was = in ? !INSIDE.add(p.getUUID()) : !INSIDE.remove(p.getUUID());
            if (in != was) p.displayClientMessage(Component.translatable(in ? "vivacore.shield.enter" : "vivacore.shield.leave"), true);
        }
    }

    /** Для GameTest: забыть все щиты. */
    public static void resetForTests() {
        ACTIVE.clear();
        INSIDE.clear();
    }
}
