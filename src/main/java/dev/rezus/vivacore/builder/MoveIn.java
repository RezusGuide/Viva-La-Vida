package dev.rezus.vivacore.builder;

import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;

/**
 * Стык с заселением ({@code village.npc.Lodging}). Без удачной пробной прогулки печать на бумаге для соседа не ставится (заметка 29, Р7, п. 6).
 */
public final class MoveIn {
    private MoveIn() {}

    /** Итог пробной прогулки: дошёл или почему нет и где помеха. */
    public record Walk(boolean ok, Component reason, @Nullable BlockPos at) {}

    public interface Handler {
        /** Дойдёт ли житель до свободной кровати у этого места; null — проверить нечем. */
        @Nullable
        Walk walk(ServerLevel level, BlockPos at);

        /** Печать стоит: место ждёт соседа. */
        void accepted(ServerLevel level, BlockPos at, Paper paper);
    }

    public static Handler handler = new Handler() {
        @Override
        public Walk walk(ServerLevel level, BlockPos at) {
            return null;
        }

        @Override
        public void accepted(ServerLevel level, BlockPos at, Paper paper) {}
    };
}
