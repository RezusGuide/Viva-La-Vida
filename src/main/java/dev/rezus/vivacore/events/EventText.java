package dev.rezus.vivacore.events;

import net.minecraft.network.chat.Component;

/** Игровые дни словами. Форма слова выбирается здесь (в lang множественного числа нет), сами слова — в lang. */
public final class EventText {
    private EventText() {}

    public static final int DAY = 24000;

    /** Сколько дней показать: неполный день — ещё день. */
    public static int days(int ticks) {
        return Math.max(1, (ticks + DAY - 1) / DAY);
    }

    /** «5 дней», «2 дня», «21 день». */
    public static Component daysText(int n) {
        return Component.translatable("vivacore.event.days." + form(n), n);
    }

    /** one — 1; few — 2–4, 22–24…; many_one — 21, 31… (в английском это множественное число); many — остальное. */
    static String form(int n) {
        if (n == 1) return "one";
        int d = n % 10, h = n % 100;
        if (d == 1 && h != 11) return "many_one";
        return d >= 2 && d <= 4 && (h < 12 || h > 14) ? "few" : "many";
    }

    /** Срок после «через» и «до пуска»: «3 дня», а меньше дня — реальные минуты или секунды. */
    public static Component span(int ticks) {
        if (ticks >= DAY) return daysText(days(ticks));
        if (ticks >= 1200) return Component.translatable("vivacore.event.minutes", ticks / 1200);
        return Component.translatable("vivacore.event.seconds", (ticks + 19) / 20);
    }

    /** «осталось: 3 дня» или «последний день». */
    public static Component remaining(int ticks) {
        int n = days(ticks);
        return n == 1 ? Component.translatable("vivacore.event.last_day") : Component.translatable("vivacore.event.left", daysText(n));
    }
}
