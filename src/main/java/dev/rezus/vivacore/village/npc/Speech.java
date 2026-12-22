package dev.rezus.vivacore.village.npc;

import dev.rezus.vivacore.village.Marks;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.AABB;

/**
 * Облачко над головой жителя (Р3): ключ реплики уходит всем рядом через данные жителя ({@link Resident#say}), каждый видит свой язык. Не чат:
 * восемь болтунов его забьют.
 * <ul>
 *   <li>У отмеченного места: игрок ближе {@code bubbleRadius} к зданию, житель ближе столько же к игроку — фраза к месту ({@code place.<тип>}).
 *   Говорит один. Пауза: это место для этого игрока — {@code bubblePlacePause}, житель — {@code bubbleResidentPause}.</li>
 *   <li>К чувству: увидел кражу, тревога, ударили, в гостях не открыли, обед ({@code feel.*}) — тот, кого это касается.</li>
 * </ul>
 * Раз в секунду, на каждого игрока — обход отмеченных зданий (их десятки) и жителей рядом: почти даром.
 */
final class Speech {
    private Speech() {}

    /** здание|игрок → когда звучало. */
    private static final Map<String, Long> PLACES = new HashMap<>();
    /** житель → когда говорил. */
    private static final Map<String, Long> SPOKE = new HashMap<>();

    static void reset() {
        PLACES.clear();
        SPOKE.clear();
    }

    /** Раз в секунду: фразы у мест. */
    static void tick(ServerLevel level) {
        if (level.players().isEmpty()) return;
        int radius = ResidentConfig.get(ResidentConfig.BUBBLE_RADIUS);
        long now = level.getGameTime();
        for (ServerPlayer p : level.players()) {
            if (p.isSpectator() || Talks.silent(p)) continue; // чужаку не рассказывают
            BlockPos at = p.blockPosition();
            search:
            for (Marks.Kind kind : Marks.Kind.values()) {
                if (kind == Marks.Kind.OTHER) continue;
                for (List<BoundingBox> boxes : Marks.buildings(level.getServer(), kind)) {
                    if (boxes.isEmpty() || !near(boxes, at, radius)) continue;
                    String key = kind.id() + boxes.getFirst() + "|" + p.getUUID();
                    Long last = PLACES.get(key);
                    if (last != null && now - last < ResidentConfig.get(ResidentConfig.BUBBLE_PLACE_PAUSE) * 20L) continue;
                    Resident who = speaker(level, p, radius, "place." + kind.id());
                    if (who == null) continue;
                    bubble(who, "place." + kind.id());
                    PLACES.put(key, now);
                    break search; // за секунду — одна фраза на игрока
                }
            }
        }
    }

    private static boolean near(List<BoundingBox> boxes, BlockPos at, int radius) {
        for (BoundingBox b : boxes) if (b.inflatedBy(radius).isInside(at)) return true;
        return false;
    }

    /** Ближайший к игроку житель, у которого есть слова, который не спит и давно молчал. */
    @Nullable
    private static Resident speaker(ServerLevel level, ServerPlayer p, int radius, String what) {
        Resident best = null;
        double bestD = Double.MAX_VALUE;
        for (Resident r : level.getEntitiesOfClass(Resident.class, new AABB(p.blockPosition()).inflate(radius))) {
            if (!Population.owns(r) || r.isSleeping() || !rested(level, r) || key(r.who(), what) == null) continue;
            double dd = r.distanceToSqr(p);
            if (dd < bestD) {
                bestD = dd;
                best = r;
            }
        }
        return best;
    }

    private static boolean rested(ServerLevel level, Resident r) {
        Long last = SPOKE.get(r.who());
        return last == null || level.getGameTime() - last >= ResidentConfig.get(ResidentConfig.BUBBLE_RESIDENT_PAUSE) * 20L;
    }

    /** Сказать облачком {@code vivacore.resident.<кто>.<what>} (вариант — случайный). false — слов нет или он только что говорил. */
    static boolean bubble(Resident r, String what) {
        if (!(r.level() instanceof ServerLevel level) || r.isSleeping() || !rested(level, r) && !what.startsWith("feel.")) return false;
        String key = key(r.who(), what);
        if (key == null) return false;
        if (Talks.known(key + ".1")) key = key + "." + (1 + r.getRandom().nextInt(count(key)));
        r.say(key);
        SPOKE.put(r.who(), level.getGameTime());
        return true;
    }

    /** Чувство у места: скажет один — ближайший к месту, кто не спит. */
    static void one(ServerLevel level, BlockPos at, int radius, String what) {
        Resident best = null;
        double bestD = Double.MAX_VALUE;
        for (Resident r : level.getEntitiesOfClass(Resident.class, new AABB(at).inflate(radius))) {
            if (!Population.owns(r) || r.isSleeping() || key(r.who(), what) == null) continue;
            double dd = r.distanceToSqr(at.getX() + 0.5, at.getY(), at.getZ() + 0.5);
            if (dd < bestD) {
                bestD = dd;
                best = r;
            }
        }
        if (best != null) bubble(best, what);
    }

    /** Свои слова жителя {@code vivacore.resident.<кто>.<what>} со случайным вариантом; null — своих нет (тогда — общие). */
    @Nullable
    static String own(String who, String what, net.minecraft.util.RandomSource random) {
        String key = key(who, what);
        if (key == null) return null;
        return Talks.known(key + ".1") ? key + "." + (1 + random.nextInt(count(key))) : key;
    }

    /** Ключ без номера варианта; null — у жителя таких слов нет. */
    @Nullable
    private static String key(String who, String what) {
        String base = "vivacore.resident." + who + "." + what;
        return Talks.known(base) || Talks.known(base + ".1") ? base : null;
    }

    private static int count(String base) {
        int n = 0;
        while (n < 9 && Talks.known(base + "." + (n + 1))) n++;
        return Math.max(1, n);
    }
}
