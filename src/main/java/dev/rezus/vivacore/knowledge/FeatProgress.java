package dev.rezus.vivacore.knowledge;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

/**
 * Сделанное игроком для подвигов: числа и наборы по id знания. Статистика, заказы, импланты и журнал сюда не пишутся —
 * их хранят сами системы. Attachment игрока, переживает смерть.
 */
public final class FeatProgress {
    public static final Codec<FeatProgress> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.unboundedMap(Codec.STRING, Codec.DOUBLE).optionalFieldOf("numbers", Map.of()).forGetter(p -> p.numbers),
            Codec.unboundedMap(Codec.STRING, Codec.STRING.listOf()).optionalFieldOf("sets", Map.of()).forGetter(FeatProgress::lists)
    ).apply(i, FeatProgress::new));

    private final Map<String, Double> numbers;
    private final Map<String, Set<String>> sets = new HashMap<>();

    public FeatProgress() {
        this(Map.of(), Map.of());
    }

    private FeatProgress(Map<String, Double> numbers, Map<String, List<String>> sets) {
        this.numbers = new HashMap<>(numbers);
        sets.forEach((id, list) -> this.sets.put(id, new TreeSet<>(list)));
    }

    private Map<String, List<String>> lists() {
        Map<String, List<String>> out = new HashMap<>();
        sets.forEach((id, set) -> out.put(id, List.copyOf(set)));
        return out;
    }

    void add(String feat, double n) {
        numbers.merge(feat, n, Double::sum);
    }

    /** Лучший раз: меньшее не запоминается. */
    void best(String feat, double n) {
        numbers.merge(feat, n, Math::max);
    }

    void mark(String feat, String what) {
        sets.computeIfAbsent(feat, x -> new TreeSet<>()).add(what);
    }

    double number(String feat) {
        return numbers.getOrDefault(feat, 0.0);
    }

    Set<String> set(String feat) {
        return sets.getOrDefault(feat, Set.of());
    }
}
