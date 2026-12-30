package dev.rezus.vivacore.village;

import dev.rezus.vivacore.orders.Order;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.network.chat.Component;

/**
 * Здание, которое деревня просит построить (Р1): строка конфига {@code buildings} — «id|тип|стадия|заказ;заказ;заказ|жители».
 * Тексты — по id: просьба {@code vivacore.build.<id>.ask}, открытие {@code .open}, название {@code vivacore.build.<id>}, заказы
 * {@code vivacore.orders.urgent_<id>_1..3}, фразы {@code vivacore.resident.<кто>.build.<id>}. Новое здание — новая строка и тексты, без кода.
 *
 * @param kind  зачем здание жителям ({@link Marks.Kind}); пока его строят, этого типа в деревне нет
 * @param orders срочный заказ на каждый день беды: запасы есть, кончаются, кончились (последний — дальше, пока стройка не кончится)
 * @param voices кто из жителей говорит о беде
 * @param needs  без чего здание не открыть ({@link #NEEDS})
 */
public record Building(String id, Marks.Kind kind, int stage, List<Order> orders, List<String> voices, List<String> needs) {
    /** Что староста ищет в здании перед открытием (шестое поле строки): seat, cook, bed, chest, books, stall, hay, light, anvil, furnace. */
    public static final List<String> NEEDS = List.of("seat", "cook", "bed", "graybed", "chest", "books", "stall", "hay", "light", "anvil", "furnace", "water");

    @Nullable
    public static Building parse(String line) {
        String[] p = line.split("\\|", -1);
        if (p.length < 4 || !p[0].trim().matches("[a-z0-9_]+")) return null;
        String id = p[0].trim();
        Marks.Kind kind = Marks.Kind.of(p[1].trim());
        if (kind == null) return null;
        int stage;
        try {
            stage = Integer.parseInt(p[2].trim());
        } catch (NumberFormatException e) {
            return null;
        }
        if (stage < 1 || stage > 5) return null;
        List<Order> orders = new ArrayList<>();
        for (String o : p[3].split(";")) {
            if (o.isBlank()) continue;
            Order order = Order.parse("urgent_" + id + "_" + (orders.size() + 1) + "|bring|" + stage + "|" + o.trim().replace('*', '|'));
            if (order == null) return null;
            orders.add(order);
        }
        List<String> voices = new ArrayList<>();
        if (p.length > 4) for (String w : p[4].split(",")) if (!w.isBlank()) voices.add(w.trim());
        List<String> needs = new ArrayList<>();
        if (p.length > 5) for (String n : p[5].split(",")) {
            if (n.isBlank()) continue;
            if (!NEEDS.contains(n.trim())) return null;
            needs.add(n.trim());
        }
        return new Building(id, kind, stage, List.copyOf(orders), List.copyOf(voices), List.copyOf(needs));
    }

    public Component title() {
        return Component.translatable("vivacore.build." + id);
    }
}
