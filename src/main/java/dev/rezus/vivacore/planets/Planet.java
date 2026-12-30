package dev.rezus.vivacore.planets;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.rezus.vivacore.VivaConfig;
import dev.rezus.vivacore.VivaCore;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import javax.annotation.Nullable;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.GsonHelper;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;

/**
 * Планета — запись в данных {@code data/<мод>/planets/<имя>.json}: новую добавляют без кода. Общее для всех (сколько очков за
 * кого, расстояния, минуты) — в конфиге {@code planets}. Имя для игроков — {@code vivacore.planets.<имя>}.
 *
 * @param goal     сколько очков от 100 % до 0 %; 0 — планета не заражена, её видно только на карте
 * @param strength множитель здоровья и удара заражённых
 * @param pools    кого ставить: вес в очках → типы мобов
 * @param mix      доли весов по четвертям заражения, от полного к чистому; столбцы — веса pools по возрастанию
 * @param perPlayer сколько мобов на игрока по тем же четвертям
 * @param calamities порог заражения в процентах → Бедствие
 * @param hearthCore курган очага; пусто — очагов нет
 * @param hearthGrowth что растёт рядом с курганом
 * @param hearthStructure постройка, в которой стоят очаги; null — только очаг у посадки
 * @param deeds    чем заняты на планете, кроме войны: {@code air}, {@code beacon} — что делают с выжженной постройкой, {@code garden} — теплица на ожившей
 * @param rewards  порог → предметы «мод:предмет количество» тем, кто заработал здесь хоть очко
 */
public record Planet(String id, ResourceKey<Level> dimension, int order, double goal, double strength, TreeMap<Integer, List<String>> pools,
                     List<int[]> mix, int[] perPlayer, int mobsMax, TreeMap<Integer, String> calamities, String hearthCore, List<String> hearthGrowth,
                     String hearthGround, List<String> hearthPlants, @Nullable ResourceLocation hearthStructure, Map<String, Deed> deeds, TreeMap<Integer, List<String>> rewards) {
    static final String AIR = "air", GARDEN = "garden", BEACON = "beacon";

    /**
     * Дело планеты. Меньше нуля — брать из конфига (числа воздуха, planets.air*).
     *
     * @param points  очки за раз
     * @param max     сколько раз дают очки
     * @param seconds сколько секунд подряд держать воздух или маяк
     * @param need    сколько растений вырастить
     * @param wave    сколько заражённых приходит к маяку за раз, every — раз в сколько секунд
     * @param blocks  блоки дела: растения теплицы или сам маяк
     */
    record Deed(double points, int max, int seconds, int need, int wave, int every, Set<Block> blocks) {
        double score() {
            return points < 0 ? VivaConfig.planetsAirPoints() : points;
        }

        int times() {
            return max < 0 ? VivaConfig.planetsAirMax() : max;
        }

        int hold() {
            return seconds < 0 ? VivaConfig.planetsAirSeconds() : seconds;
        }
    }

    /** Что делают с выжженной постройкой: air или beacon; null — ничего. */
    @Nullable
    String site() {
        return deeds.containsKey(BEACON) ? BEACON : deeds.containsKey(AIR) ? AIR : null;
    }

    public Component title() {
        return Component.translatable("vivacore.planets." + id);
    }

    /** Четверть шкалы: 0 — 100–75 %, 3 — последняя. */
    public static int quarter(double infection) {
        return infection > 75 ? 0 : infection > 50 ? 1 : infection > 25 ? 2 : 3;
    }

    public int mobsPerPlayer(double infection) {
        return perPlayer.length == 0 ? 0 : perPlayer[Math.min(perPlayer.length - 1, quarter(infection))];
    }

    static Planet parse(String id, JsonObject o) {
        TreeMap<Integer, List<String>> pools = new TreeMap<>(), rewards = new TreeMap<>(Comparator.reverseOrder());
        TreeMap<Integer, String> calamities = new TreeMap<>(Comparator.reverseOrder());
        JsonObject none = new JsonObject();
        GsonHelper.getAsJsonObject(o, "mobs", none).entrySet().forEach(e -> pools.put(Integer.parseInt(e.getKey()), strings(e.getValue())));
        GsonHelper.getAsJsonObject(o, "rewards", none).entrySet().forEach(e -> rewards.put(Integer.parseInt(e.getKey()), strings(e.getValue())));
        GsonHelper.getAsJsonObject(o, "calamities", none).entrySet().forEach(e -> calamities.put(Integer.parseInt(e.getKey()), e.getValue().getAsString()));
        List<int[]> mix = new ArrayList<>();
        for (JsonElement row : GsonHelper.getAsJsonArray(o, "mix", new JsonArray())) mix.add(ints(row));
        JsonObject hearth = GsonHelper.getAsJsonObject(o, "hearth", none);
        String structure = GsonHelper.getAsString(hearth, "structure", "");
        Map<String, Deed> deeds = new HashMap<>();
        if (!o.has("deeds")) deeds.put(AIR, deed(AIR, none));
        else GsonHelper.getAsJsonObject(o, "deeds").entrySet().forEach(e -> deeds.put(e.getKey(), deed(e.getKey(), e.getValue().getAsJsonObject())));
        if (deeds.containsKey(AIR) && deeds.containsKey(BEACON)) throw new IllegalArgumentException("air и beacon вместе: у постройки одно дело");
        return new Planet(id, ResourceKey.create(Registries.DIMENSION, ResourceLocation.parse(GsonHelper.getAsString(o, "dimension"))),
                GsonHelper.getAsInt(o, "order", 0), GsonHelper.getAsDouble(o, "goal", 0), GsonHelper.getAsDouble(o, "strength", 1), pools, mix,
                o.has("mobs_per_player") ? ints(o.get("mobs_per_player")) : new int[0], GsonHelper.getAsInt(o, "mobs_max", 60), calamities,
                GsonHelper.getAsString(hearth, "core", ""), hearth.has("growth") ? strings(hearth.get("growth")) : List.of(),
                GsonHelper.getAsString(hearth, "ground", ""), hearth.has("plants") ? strings(hearth.get("plants")) : List.of(),
                structure.isEmpty() ? null : ResourceLocation.parse(structure), Map.copyOf(deeds), rewards);
    }

    private static Deed deed(String type, JsonObject o) {
        if (!List.of(AIR, GARDEN, BEACON).contains(type)) throw new IllegalArgumentException("дело " + type + " неизвестно");
        boolean air = type.equals(AIR);
        // блока в сборке нет — мимо: иначе им станет воздух
        Set<Block> blocks = new HashSet<>();
        if (o.has("blocks")) for (String b : strings(o.get("blocks"))) BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse(b)).ifPresent(blocks::add);
        return new Deed(GsonHelper.getAsDouble(o, "points", air ? -1 : 100), GsonHelper.getAsInt(o, "max", air ? -1 : 10), GsonHelper.getAsInt(o, "seconds", air ? -1 : 300),
                GsonHelper.getAsInt(o, "need", 16), GsonHelper.getAsInt(o, "wave", 3), Math.max(1, GsonHelper.getAsInt(o, "every", 20)), Set.copyOf(blocks));
    }

    private static List<String> strings(JsonElement array) {
        List<String> out = new ArrayList<>();
        for (JsonElement e : array.getAsJsonArray()) out.add(e.getAsString());
        return List.copyOf(out);
    }

    private static int[] ints(JsonElement array) {
        JsonArray a = array.getAsJsonArray();
        int[] out = new int[a.size()];
        for (int i = 0; i < out.length; i++) out[i] = a.get(i).getAsInt();
        return out;
    }

    /** Чтение {@code data/<мод>/planets}. Измерения без мода планеты нет — запись молчит ({@link Planets#level}). */
    static final class Loader extends SimpleJsonResourceReloadListener {
        Loader() {
            super(new Gson(), "planets");
        }

        @Override
        protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager manager, ProfilerFiller profiler) {
            List<Planet> out = new ArrayList<>();
            files.forEach((id, json) -> {
                try {
                    out.add(parse(id.getPath(), json.getAsJsonObject()));
                } catch (RuntimeException e) {
                    VivaCore.LOGGER.error("Viva Core: планета {} не прочитана: {}", id, e.toString());
                }
            });
            out.sort(Comparator.comparingInt(Planet::order).thenComparing(Planet::id));
            Planets.setAll(out);
            VivaCore.LOGGER.info("Viva Core: планет — {}", out.size());
        }
    }
}
