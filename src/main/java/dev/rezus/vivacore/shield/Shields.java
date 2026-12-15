package dev.rezus.vivacore.shield;

import dev.rezus.vivacore.VivaConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.EntityMobGriefingEvent;
import net.neoforged.neoforge.event.entity.living.LivingDestroyBlockEvent;
import net.neoforged.neoforge.event.level.ExplosionEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

import java.util.HashMap;
import java.util.Map;

/**
 * Включённые щиты по измерениям (только сервер) и правила купола. Щитов на сервере единицы — перебор дешёвый.
 * Задача 19, п. 4; номера в «09 Тесты» нет — {@code ShieldGameTests}.
 */
public final class Shields {
    private Shields() {}

    /** Измерение → центр щита → радиус. */
    private static final Map<ResourceKey<Level>, Map<BlockPos, Integer>> ACTIVE = new HashMap<>();

    public static void set(Level level, BlockPos pos, int radius) {
        if (level.isClientSide()) return;
        ACTIVE.computeIfAbsent(level.dimension(), k -> new HashMap<>()).put(pos.immutable(), radius);
    }

    public static void clear(Level level, BlockPos pos) {
        if (level.isClientSide()) return;
        Map<BlockPos, Integer> m = ACTIVE.get(level.dimension());
        if (m != null) m.remove(pos);
    }

    public static void onServerStopped(ServerStoppedEvent event) {
        ACTIVE.clear();
    }

    /** Точка внутри купола хотя бы одного включённого щита. */
    public static boolean covers(Level level, Vec3 p) {
        Map<BlockPos, Integer> m = ACTIVE.get(level.dimension());
        if (m == null || m.isEmpty()) return false;
        for (var e : m.entrySet()) {
            double r = e.getValue();
            if (p.distanceToSqr(Vec3.atCenterOf(e.getKey())) <= r * r) return true;
        }
        return false;
    }

    public static boolean covers(Level level, BlockPos pos) {
        return covers(level, Vec3.atCenterOf(pos));
    }

    /**
     * Мгновенный выстрел армии из {@code from} в {@code to}: если луч входит в купол снаружи — обрезать его на границе
     * (пуля гаснет о купол). Стрелок внутри купола — ничего не меняем.
     */
    public static Vec3 clipShot(Level level, Vec3 from, Vec3 to) {
        Map<BlockPos, Integer> m = ACTIVE.get(level.dimension());
        if (m == null || m.isEmpty()) return to;
        Vec3 d = to.subtract(from);
        double len2 = d.lengthSqr();
        if (len2 < 1e-9) return to;
        double best = 1.0;
        for (var e : m.entrySet()) {
            Vec3 c = Vec3.atCenterOf(e.getKey());
            double r = e.getValue();
            Vec3 f = from.subtract(c);
            double cc = f.lengthSqr() - r * r;
            if (cc <= 0) continue; // стрелок внутри
            double b = f.dot(d);
            double disc = b * b - len2 * cc;
            if (disc < 0) continue;
            double t = (-b - Math.sqrt(disc)) / len2;
            if (t >= 0 && t < best) best = t;
        }
        return best < 1.0 ? from.add(d.scale(best)) : to;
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

    /** Для GameTest: забыть все щиты. */
    public static void resetForTests() {
        ACTIVE.clear();
    }
}
