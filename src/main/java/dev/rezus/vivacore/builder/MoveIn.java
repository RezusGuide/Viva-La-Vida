package dev.rezus.vivacore.builder;

import java.util.function.BiConsumer;
import java.util.function.BiFunction;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;

/**
 * Стык с заселением (Р5 и Р7, агент деревни). Без удачной пробной прогулки печать на бумаге для новосёла не ставится
 * (заметка 29, Р7, п. 6), поэтому пока {@link #walk} пуст, бумагу можно только вернуть.
 */
public final class MoveIn {
    private MoveIn() {}

    /** Итог пробной прогулки: дошёл или почему нет и где помеха. */
    public record Walk(boolean ok, Component reason, @Nullable BlockPos at) {}

    /** (мир, место дома) → итог. Ставит агент деревни. */
    @Nullable
    public static BiFunction<ServerLevel, BlockPos, Walk> walk;

    /** Печать на бумаге для новосёла: место дома и бумага. Ставит агент деревни. */
    public static BiConsumer<GlobalPos, Paper> accepted = (pos, paper) -> {};
}
