package dev.rezus.vivacore.knowledge;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.TreeSet;
import javax.annotation.Nullable;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.GsonHelper;

/**
 * Что нужно сделать для подвига — поле {@code feat} файла знания с {@code kind: feat} (tools/knowledge/feats.json; смысл
 * полей — в начале tools/knowledge/feats.py). Считает {@link Feats}.
 *
 * @param goal   сколько нужно
 * @param scale  на что делить для счётчика (см → блоки)
 * @param shared счёт один на сервер
 * @param ids    сущности, биомы, измерения или записи журнала — по типу
 * @param event  ивент: победа в нём (EVENT) или пока он идёт (KILL); пусто — неважно
 * @param more   остальные числа и флаги типа: min_dragon_stage, wild, owned, max_step, land_speed, enemies_only
 */
public record Feat(Type type, int goal, int scale, Mode mode, Credit credit, boolean shared, List<String> ids,
                   List<String> namespaces, @Nullable ResourceLocation stat, String event, JsonObject more) {
    public enum Type {
        STAT, KILL, DIMENSION, BIOME, ORDERS, EVENT, IMPLANTS, JOURNAL, RIDE,
        // машины: свой замер у каждого
        SHIP_DISTANCE, SHIP_ALTITUDE, TRAIN_DISTANCE, PASSENGER_DISTANCE, DEPTH, CANNON_RANGE, STRESS
    }

    /** SUM — копится, BEST — лучший раз, SET — набор разных, ONCE — сделал или нет. */
    public enum Mode { SUM, BEST, SET, ONCE }

    /** Кому: сам игрок, все кто ранил, кто рядом с местом ивента, все на сервере, хозяин машины. */
    public enum Credit { PLAYER, DAMAGERS, NEAR, ONLINE, OWNER }

    static Feat parse(JsonObject o) {
        Type type = byName(Type.values(), o, "type", null);
        List<String> ids = strings(o, o.has("entities") ? "entities" : "ids");
        int goal = GsonHelper.getAsInt(o, "goal", 1), scale = GsonHelper.getAsInt(o, "scale", 1);
        if (goal < 1 || scale < 1) throw new JsonParseException("feat: goal и scale — от 1");
        String stat = GsonHelper.getAsString(o, "stat", "");
        if (type == Type.STAT && stat.isEmpty()) throw new JsonParseException("feat: нет stat");
        String event = GsonHelper.getAsString(o, "event", GsonHelper.getAsString(o, "during", ""));
        return new Feat(type, goal, scale, byName(Mode.values(), o, "mode", Mode.SUM), byName(Credit.values(), o, "credit", Credit.PLAYER),
                GsonHelper.getAsBoolean(o, "shared", false), ids, strings(o, "namespaces"), stat.isEmpty() ? null : ResourceLocation.parse(stat), event, o);
    }

    private static <E extends Enum<E>> E byName(E[] values, JsonObject o, String field, @Nullable E fallback) {
        if (!o.has(field) && fallback != null) return fallback;
        String name = GsonHelper.getAsString(o, field);
        for (E e : values) if (e.name().toLowerCase(Locale.ROOT).equals(name)) return e;
        throw new JsonParseException("feat: неизвестное значение " + field + " «" + name + "»");
    }

    private static List<String> strings(JsonObject o, String field) {
        List<String> out = new ArrayList<>();
        if (o.has(field)) for (JsonElement e : GsonHelper.getAsJsonArray(o, field)) out.add(GsonHelper.convertToString(e, field));
        return List.copyOf(out);
    }

    /** Моды, без которых подвиг не сделать. */
    Set<String> mods() {
        Set<String> out = new TreeSet<>(namespaces);
        for (String id : ids) if (id.contains(":")) out.add(id.substring(0, id.indexOf(':')));
        return out;
    }

    /** Подходит ли сущность (только по id: возраст дракона и ивент проверяет {@link Feats}). */
    boolean wants(ResourceLocation entity) {
        return ids.contains(entity.toString()) || namespaces.contains(entity.getNamespace());
    }

    boolean flag(String name) {
        return GsonHelper.getAsBoolean(more, name, false);
    }

    double number(String name, double fallback) {
        return GsonHelper.getAsDouble(more, name, fallback);
    }

    /** Для счётчика: сколько сделано. */
    public int shown(double value) {
        return (int) (Math.min(value, goal) / scale);
    }

    public int shownGoal() {
        return goal / scale;
    }
}
