package dev.rezus.vivacore.events;

import dev.rezus.vivacore.VivaConfig;
import dev.rezus.vivacore.zones.Nexus;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;

/**
 * Предел урона боссов: босс теряет здоровье не быстрее, чем велит строка {@code bosses.minMinutes}, — вдвоём не быстрее
 * одного срока, впятером другого. Предел общий на всех игроков и любое оружие. Запас копится {@code burstSeconds} секунд,
 * поэтому сильный удар после паузы проходит целиком. Числа — docs/knowledge/launch-numbers.md, «Сила боссов». Номера в
 * «09 Тесты» нет — BossPaceGameTests, FrontBench.
 */
public final class BossPace {
    private BossPace() {}

    private static final class Pool {
        double left;
        long at;
    }

    /** Запас по боссам; после перезапуска он просто полный. */
    private static final Map<UUID, Pool> POOLS = new HashMap<>();

    /** Срок боя в минутах: вдвоём и впятером. null — предела нет. */
    @Nullable
    static double[] minutes(LivingEntity e) {
        ResourceLocation id = BuiltInRegistries.ENTITY_TYPE.getKey(e.getType());
        // ванильный разоритель — босс только в событии, в рейдах он обычный
        if (id.getNamespace().equals("minecraft") && !e.getPersistentData().contains(BossHuntEvent.TAG)) return null;
        for (String line : VivaConfig.bossMinMinutes()) {
            String[] s = line.split("\\|");
            if (s.length == 3 && s[0].trim().equals(id.toString())) return new double[] {Double.parseDouble(s[1].trim()), Double.parseDouble(s[2].trim())};
        }
        return null;
    }

    /** Сколько здоровья босс может терять в секунду. */
    static double rate(double health, double two, double five, int players) {
        double a = 1 / two, b = 1 / five;
        return health * Math.max(a / 4, a + (Math.max(1, Math.min(8, players)) - 2) * (b - a) / 3) / 60;
    }

    private static int players(LivingEntity e) {
        double r = VivaConfig.bossPlayerRadius();
        int n = 0;
        for (ServerPlayer p : ((ServerLevel) e.level()).players()) if (p.isAlive() && !p.isSpectator() && p.distanceToSqr(e) < r * r) n++;
        return n;
    }

    /** Сколько из урона пройдёт; остаток пропадает. */
    static double take(LivingEntity e, double damage, double rate, long now) {
        double max = rate * VivaConfig.bossBurstSeconds();
        Pool pool = POOLS.computeIfAbsent(e.getUUID(), u -> {
            Pool n = new Pool();
            n.left = max;
            n.at = now;
            return n;
        });
        pool.left = Math.min(max, pool.left + rate * Math.max(0, now - pool.at) / 20);
        pool.at = now;
        double part = Math.min(damage, pool.left);
        pool.left -= part;
        return part;
    }

    public static void onDamage(LivingDamageEvent.Pre event) {
        LivingEntity e = event.getEntity();
        if (!(e.level() instanceof ServerLevel level) || event.getNewDamage() <= 0) return;
        if (Nexus.isOurs(e)) Nexus.wounded(level);
        if (event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return;
        double[] t = minutes(e);
        if (t == null) return;
        // Прото-разум сам лечится на 1 в секунду
        double rate = rate(e.getMaxHealth(), t[0], t[1], players(e)) + (dev.rezus.vivacore.orion.Early.isProto(e) ? 1 : 0);
        event.setNewDamage((float) take(e, event.getNewDamage(), rate, level.getGameTime()));
    }

    public static void forget(LivingEntity e) {
        POOLS.remove(e.getUUID());
    }

    public static void reset() {
        POOLS.clear();
    }
}
