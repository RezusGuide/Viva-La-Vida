package dev.rezus.vivacore.builder;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.chat.Component;

/** Готовые записки строителя (писатель, new-texts.md, Е6). В бумаге — «#praise.1»: каждый читает на своём языке. */
public final class Notes {
    private Notes() {}

    private static final List<String> GROUPS = List.of("praise", "joke", "tip", "fix");
    private static final int PER_GROUP = 5;
    /** Только для дома: про кровать, подушку и подоконник. */
    private static final List<String> HOME_ONLY = List.of("fix.3", "joke.2", "tip.2");

    public static List<String> forKind(Paper.Kind kind) {
        List<String> out = new ArrayList<>();
        for (String g : GROUPS) for (int i = 1; i <= PER_GROUP; i++) {
            String id = g + "." + i;
            if (kind == Paper.Kind.HOME || !HOME_ONLY.contains(id)) out.add(id);
        }
        return out;
    }

    public static Component ready(String id) {
        return Component.translatable("vivacore.builder.note." + id);
    }

    /** Есть ли такая готовая записка: «#…» из пакета клиента. */
    static boolean known(String note) {
        return note.startsWith("#") && forKind(Paper.Kind.HOME).contains(note.substring(1));
    }

    public static Component text(String note) {
        return known(note) ? ready(note.substring(1)) : Component.literal(note);
    }
}
