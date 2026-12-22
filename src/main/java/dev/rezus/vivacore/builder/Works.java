package dev.rezus.vivacore.builder;

import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;

/**
 * Стык со стройками деревни (Р1, агент деревни): что можно принять и что делать после печати. Движок строек ставит себя в
 * {@link #handler}; пока его нет, принимать нечего.
 */
public final class Works {
    private Works() {}

    /** Стройка, которую показывают строителю: id движка, название («Таверна») и место. */
    public record Work(String id, Component title, @Nullable GlobalPos pos) {}

    public interface Handler {
        /** Что ждёт приёмки, в том числе «временно открытое». */
        List<Work> pending(MinecraftServer server);

        /** Печать стоит: здание открыто, беда кончилась. Имена строивших — {@link Paper#names}. */
        void accepted(MinecraftServer server, String id, Paper paper);

        /** «Доработать». */
        void returned(MinecraftServer server, String id, Paper paper);
    }

    private static final Handler NONE = new Handler() {
        @Override
        public List<Work> pending(MinecraftServer server) {
            return List.of();
        }

        @Override
        public void accepted(MinecraftServer server, String id, Paper paper) {}

        @Override
        public void returned(MinecraftServer server, String id, Paper paper) {}
    };

    public static Handler handler = NONE;

    @Nullable
    static Work find(MinecraftServer server, String id) {
        for (Work w : handler.pending(server)) if (w.id().equals(id)) return w;
        return null;
    }
}
