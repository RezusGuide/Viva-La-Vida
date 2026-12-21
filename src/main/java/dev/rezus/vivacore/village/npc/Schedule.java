package dev.rezus.vivacore.village.npc;

import java.util.List;
import java.util.Locale;
import javax.annotation.Nullable;

/** Распорядок дня. Время считается по часам мира, ничего не хранится: загрузилась деревня — место известно сразу. */
final class Schedule {
    private Schedule() {}

    enum Slot { EXERCISE, MEAL, PERSONAL, SHOP, WALK, EVENING, SLEEP }

    record Entry(double hour, Slot slot) {}

    /**
     * Что делать сейчас.
     *
     * @param key  номер дела: меняется, когда пора за новое
     * @param late сколько тиков прошло с его начала
     */
    record Now(Slot slot, long key, long day, double hour, int part, long late) {}

    @Nullable
    static Entry parse(String line) {
        String[] p = line.trim().split("\\s+");
        try {
            double h = Double.parseDouble(p[0]);
            return p.length == 2 && h >= 0 && h < 24 ? new Entry(h, Slot.valueOf(p[1].toUpperCase(Locale.ROOT))) : null;
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    /** Час по часам Minecraft: 0 тиков суток — 6 утра. shift — сдвиг жителя в минутах: −20 — на 20 минут раньше всех. */
    static Now now(long dayTime, int shift, List<? extends String> lines, int personalMinutes) {
        long t = dayTime + 6000 - Math.round(shift * 1000 / 60.0);
        long day = Math.floorDiv(t, 24000L);
        double hour = Math.floorMod(t, 24000L) / 1000.0;
        List<Entry> all = lines.stream().map(Schedule::parse).filter(java.util.Objects::nonNull).sorted(java.util.Comparator.comparingDouble(Entry::hour)).toList();
        if (all.isEmpty()) return new Now(Slot.WALK, day * 10000, day, hour, 0, 0);
        int i = all.size() - 1;
        while (i >= 0 && all.get(i).hour > hour) i--;
        long from = day;
        if (i < 0) { // после полуночи идёт последнее дело вчерашнего дня
            i = all.size() - 1;
            from--;
        }
        double since = hour - all.get(i).hour + (day - from) * 24;
        Slot slot = all.get(i).slot;
        double length = personalMinutes / 60.0;
        int part = slot == Slot.PERSONAL || slot == Slot.WALK ? (int) (since / length) : 0;
        return new Now(slot, from * 10000 + i * 100 + part, from, hour, part, Math.round((since - part * length) * 1000));
    }
}
