package dev.rezus.vivacore.army;

import dev.rezus.vivacore.VivaConfig;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;

/**
 * Адаптация ОРИОНа к игроку (army.tactics.doctrine): армия запоминает, чем игрок бьёт её машины, — вблизи, издалека
 * или взрывами, — и меняет манеру боя против него. Память общая для всех машин, затухает (halfLifeSeconds) и живёт
 * до перезапуска сервера. Когда стиль определился или сменился, игрок видит сообщение над хотбаром.
 * <ul>
 *   <li>MELEE — бьёт вблизи: машины держат дистанцию и отходят, если он подошёл;</li>
 *   <li>RANGED — стреляет издалека: машины уходят с линии огня шагами в сторону;</li>
 *   <li>EXPLOSIVE — взрывает: машины рассредоточиваются, фланги шире.</li>
 * </ul>
 * Номера в «09 Тесты» нет — TacticsGameTests.doctrine*.
 */
public final class Doctrine {
    private Doctrine() {}

    public enum Style { NONE, MELEE, RANGED, EXPLOSIVE }

    static final class Profile {
        double melee, ranged, explosive;
        long lastTick;
        Style announced = Style.NONE;
    }

    private static final Map<UUID, Profile> PROFILES = new HashMap<>();

    /** Игрок попал по машине ОРИОНа: запомнить, каким способом. */
    public static void record(ServerPlayer player, Entity machine, DamageSource source) {
        if (!VivaConfig.tacticsDoctrine()) return;
        long now = player.level().getGameTime();
        Profile p = PROFILES.computeIfAbsent(player.getUUID(), id -> new Profile());
        decay(p, now);
        if (source.is(DamageTypeTags.IS_EXPLOSION)) {
            p.explosive += 1;
        } else if (player.distanceTo(machine) <= VivaConfig.tacticsMeleeDistance()) {
            p.melee += 1;
        } else {
            p.ranged += 1;
        }
        Style s = classify(p.melee, p.ranged, p.explosive);
        if (s != Style.NONE && s != p.announced) {
            p.announced = s;
            player.displayClientMessage(Component.translatable("vivacore.army.doctrine." + s.name().toLowerCase(java.util.Locale.ROOT)), true);
        }
    }

    /** Стиль игрока сейчас (NONE — мало данных или смешанный бой). */
    public static Style style(Entity target) {
        if (!VivaConfig.tacticsDoctrine() || !(target instanceof ServerPlayer player)) return Style.NONE;
        Profile p = PROFILES.get(player.getUUID());
        if (p == null) return Style.NONE;
        decay(p, player.level().getGameTime());
        return classify(p.melee, p.ranged, p.explosive);
    }

    /** Чистая функция классификации: доля стиля ≥ share при minHits попаданиях. */
    static Style classify(double melee, double ranged, double explosive) {
        double total = melee + ranged + explosive;
        if (total < VivaConfig.tacticsDoctrineMinHits()) return Style.NONE;
        double share = VivaConfig.tacticsDoctrineShare();
        if (melee / total >= share) return Style.MELEE;
        if (ranged / total >= share) return Style.RANGED;
        if (explosive / total >= share) return Style.EXPLOSIVE;
        return Style.NONE;
    }

    private static void decay(Profile p, long now) {
        if (p.lastTick > 0 && now > p.lastTick) {
            double k = Math.pow(0.5, (now - p.lastTick) / (20.0 * VivaConfig.tacticsDoctrineHalfLife()));
            p.melee *= k;
            p.ranged *= k;
            p.explosive *= k;
        }
        p.lastTick = now;
    }

    /** Для тестов и команд: забыть игрока. */
    public static void forget(UUID player) {
        PROFILES.remove(player);
    }

    public static void onServerStopped() {
        PROFILES.clear();
    }
}
