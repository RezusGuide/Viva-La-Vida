package dev.rezus.vivacore.orders;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Заказы игрока (attachment vivacore:orders, только сервер).
 *
 * @param roll  к какому набору относится прогресс
 * @param count убито / 1 — посылка взята, по id заказа
 * @param done  сданные сегодня
 * @param day   день, за который посчитаны coins
 * @param coins шпор за заказы в этот день
 * @param total сдано за всё время (нужно старосте, задача 24)
 * @param placed сколько блоков заказа-подарка уже поставлено: не сгорает с новым днём
 * @param given  подаренное деревне: каждый подарок — раз за игру
 */
public record OrderProgress(int roll, Map<String, Integer> count, Set<String> done, long day, int coins, int total,
                            Map<String, Integer> placed, Set<String> given) {
    public static final OrderProgress EMPTY = new OrderProgress(0, Map.of(), Set.of(), -1, 0, 0, Map.of(), Set.of());
    private static final Codec<Set<String>> IDS = Codec.STRING.listOf().xmap(Set::copyOf, List::copyOf);
    public static final Codec<OrderProgress> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.INT.fieldOf("roll").forGetter(OrderProgress::roll),
            Codec.unboundedMap(Codec.STRING, Codec.INT).fieldOf("count").forGetter(OrderProgress::count),
            IDS.fieldOf("done").forGetter(OrderProgress::done),
            Codec.LONG.fieldOf("day").forGetter(OrderProgress::day),
            Codec.INT.fieldOf("coins").forGetter(OrderProgress::coins),
            Codec.INT.fieldOf("total").forGetter(OrderProgress::total),
            Codec.unboundedMap(Codec.STRING, Codec.INT).optionalFieldOf("placed", Map.of()).forGetter(OrderProgress::placed),
            IDS.optionalFieldOf("given", Set.of()).forGetter(OrderProgress::given)).apply(i, OrderProgress::new));

    /** Прогресс в текущем наборе: старый не переносится, счёт за всё время — да. */
    OrderProgress in(int currentRoll, long today) {
        OrderProgress p = roll == currentRoll ? this : new OrderProgress(currentRoll, Map.of(), Set.of(), day, coins, total, placed, given);
        return p.day == today ? p : new OrderProgress(p.roll, p.count, p.done, today, 0, p.total, placed, given);
    }

    OrderProgress withCount(String id, int value) {
        Map<String, Integer> m = new HashMap<>(count);
        m.put(id, value);
        return new OrderProgress(roll, Map.copyOf(m), done, day, coins, total, placed, given);
    }

    /** Ещё один блок подарка поставлен. */
    OrderProgress withPlaced(String id) {
        Map<String, Integer> m = new HashMap<>(placed);
        m.merge(id, 1, Integer::sum);
        return new OrderProgress(roll, count, done, day, coins, total, Map.copyOf(m), given);
    }

    /** Подарок сдан: больше этому игроку его не предложат. */
    OrderProgress gave(String id) {
        Map<String, Integer> m = new HashMap<>(placed);
        m.remove(id);
        Set<String> g = new HashSet<>(given);
        g.add(id);
        return new OrderProgress(roll, count, done, day, coins, total, Map.copyOf(m), Set.copyOf(g));
    }

    OrderProgress finish(String id, int paid) {
        Set<String> d = new HashSet<>(done);
        d.add(id);
        return new OrderProgress(roll, count, Set.copyOf(d), day, coins + paid, total + 1, placed, given);
    }

    /** Заработал не заказом (скупка в амбаре), но в том же дневном лимите. */
    OrderProgress earned(int spurs) {
        return new OrderProgress(roll, count, done, day, coins + spurs, total, placed, given);
    }

    public OrderProgress withTotal(int value) {
        return new OrderProgress(roll, count, done, day, coins, Math.max(0, value), placed, given);
    }
}
