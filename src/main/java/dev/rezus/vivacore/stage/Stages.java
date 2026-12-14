package dev.rezus.vivacore.stage;

import java.util.List;
import net.minecraft.network.chat.Component;

/**
 * Пять стадий сервера. Имя — она же серверная стадия AStages и поле "stage" в файлах знаний.
 * Заметки «03 Этап 1 — Земля», «07 Книга знаний».
 */
public final class Stages {
    private Stages() {}

    /** Индекс + 1 = номер стадии. */
    public static final List<String> NAMES = List.of("rozhdenie", "pervye_shagi", "samosoznanie", "ponimanie", "ozarenie");

    public static String name(int stage) {
        return NAMES.get(stage - 1);
    }

    /** Номер стадии по имени или числу; 0 — такой нет. */
    public static int parse(String s) {
        int i = NAMES.indexOf(s);
        if (i >= 0) return i + 1;
        try {
            int n = Integer.parseInt(s);
            return n >= 1 && n <= NAMES.size() ? n : 0;
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    public static Component title(int stage) {
        return Component.translatable("vivacore.stage.name." + name(stage));
    }
}
