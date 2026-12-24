package dev.rezus.vivacore.zhiva;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import dev.rezus.vivacore.VivaConfig;
import dev.rezus.vivacore.compat.ChromewareCompat;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/**
 * Команды оператора для Живы (тест 36): статус, смена состояния, ручной вызов «кушетки»
 * (заменяет кушетку Chromeware, если его нет в сборке). Игрок должен быть онлайн: состояние — attachment на игроке.
 */
public final class ZhivaCommands {
    private ZhivaCommands() {}

    public record Words(String zhiva, String status, String state, String couch, String player) {}

    public static final Words EN = new Words("zhiva", "status", "state", "couch", "player");

    /** Вся ветка (старый вид); в /viva — разделена: {@link #build(Words, boolean)}. */
    public static LiteralArgumentBuilder<CommandSourceStack> build(Words w) {
        return build(w, true).then(Commands.literal("look")
                .then(Commands.literal("old").executes(ctx -> look(ctx, true)))
                .then(Commands.literal("new").executes(ctx -> look(ctx, false))));
    }

    /**
     * admin = true — команды оператора (/viva admin zhiva status|state|couch|bond), false — команда игрока
     * (/viva zhiva look old|new). Номера в «09 Тесты» нет — ZhivaGameTests.
     */
    public static LiteralArgumentBuilder<CommandSourceStack> build(Words w, boolean admin) {
        if (!admin) {
            return Commands.literal(w.zhiva())
                    .then(Commands.literal("look")
                            .then(Commands.literal("old").executes(ctx -> look(ctx, true)))
                            .then(Commands.literal("new").executes(ctx -> look(ctx, false))));
        }
        var stateNode = Commands.argument(w.player(), EntityArgument.player());
        for (ZhivaState s : ZhivaState.values()) {
            stateNode.then(Commands.literal(s.getSerializedName()).executes(ctx -> setState(ctx, w, s)));
        }
        // права оператора — те же, что у команд домов (конфиг home.commandPermissionLevel); look — любому игроку
        java.util.function.Predicate<CommandSourceStack> op = src -> src.hasPermission(VivaConfig.homeCommandPermission());
        return Commands.literal(w.zhiva())
                .then(Commands.literal(w.status()).requires(op)
                        .then(Commands.argument(w.player(), EntityArgument.player()).executes(ctx -> status(ctx, w))))
                .then(Commands.literal(w.state()).requires(op).then(stateNode))
                .then(Commands.literal(w.couch()).requires(op)
                        .then(Commands.argument(w.player(), EntityArgument.player()).executes(ctx -> couch(ctx, w))))
                .then(Commands.literal("bond").requires(op)
                        .then(Commands.argument(w.player(), EntityArgument.player()).executes(ctx -> bond(ctx, w))
                                .then(Commands.literal("set").then(Commands.argument("points", IntegerArgumentType.integer(0))
                                        .executes(ctx -> bondSet(ctx, w))))
                                .then(Commands.literal("gift").executes(ctx -> bondGift(ctx, w)))));
    }

    /** Близость игрока (задача 19, п. 11). */
    private static int bond(CommandContext<CommandSourceStack> ctx, Words w) throws CommandSyntaxException {
        ServerPlayer player = EntityArgument.getPlayer(ctx, w.player());
        ZhivaBond b = ZhivaCloseness.bond(player);
        long left = b.giftTime() < 0 ? VivaConfig.bondGiftPlayMinutes()
                : Math.max(0, VivaConfig.bondGiftPlayMinutes() - (ZhivaCloseness.played(player) - b.giftTime()) / 1200);
        ctx.getSource().sendSuccess(() -> Component.translatable("vivacore.zhiva.command.bond", player.getGameProfile().getName(),
                b.points(), ZhivaCloseness.level(b.points()), ZhivaCloseness.coinsThisHour(player), ZhivaCloseness.coinCap(player.server),
                b.deeds(), VivaConfig.bondGiftDeeds(), left, yesNo(b.oldLook())), false);
        return ZhivaCloseness.level(b.points());
    }

    private static int bondSet(CommandContext<CommandSourceStack> ctx, Words w) throws CommandSyntaxException {
        ServerPlayer player = EntityArgument.getPlayer(ctx, w.player());
        int points = IntegerArgumentType.getInteger(ctx, "points");
        player.setData(dev.rezus.vivacore.VivaRegistries.ZHIVA_BOND, ZhivaCloseness.bond(player).withPoints(points));
        return bond(ctx, w);
    }

    /** Подарок сейчас, без счёта дел и времени: проверить таблицы добычи. */
    private static int bondGift(CommandContext<CommandSourceStack> ctx, Words w) throws CommandSyntaxException {
        ServerPlayer player = EntityArgument.getPlayer(ctx, w.player());
        boolean given = ZhivaCloseness.giveNow(player);
        ctx.getSource().sendSuccess(() -> Component.translatable(given ? "vivacore.zhiva.command.gift_given"
                : "vivacore.zhiva.command.gift_none", player.getGameProfile().getName()), true);
        return given ? 1 : 0;
    }

    /** Облик Живы в окне реплик: старый (до правды) или новый (задача 19, п. 12). */
    private static int look(CommandContext<CommandSourceStack> ctx, boolean old) throws CommandSyntaxException {
        ServerPlayer player = ctx.getSource().getPlayerOrException();
        ZhivaCloseness.setOldLook(player, old);
        ctx.getSource().sendSuccess(() -> Component.translatable(old ? "vivacore.zhiva.command.look_old" : "vivacore.zhiva.command.look_new"), false);
        return 1;
    }

    private static int status(CommandContext<CommandSourceStack> ctx, Words w) throws CommandSyntaxException {
        ServerPlayer player = EntityArgument.getPlayer(ctx, w.player());
        ZhivaData data = Zhiva.data(player);
        ctx.getSource().sendSuccess(() -> Component.translatable("vivacore.zhiva.command.status",
                player.getGameProfile().getName(),
                data.state().getSerializedName(),
                yesNo(data.foreignImplant()),
                yesNo(ChromewareCompat.isLoaded()),
                yesNo(ChromewareCompat.hasCyberOptics(player))), false);
        return data.state().ordinal();
    }

    private static int setState(CommandContext<CommandSourceStack> ctx, Words w, ZhivaState state)
            throws CommandSyntaxException {
        ServerPlayer player = EntityArgument.getPlayer(ctx, w.player());
        Zhiva.setState(player, state);
        ctx.getSource().sendSuccess(() -> Component.translatable("vivacore.zhiva.command.state_set",
                player.getGameProfile().getName(), state.getSerializedName()), true);
        return 1;
    }

    private static int couch(CommandContext<CommandSourceStack> ctx, Words w) throws CommandSyntaxException {
        ServerPlayer player = EntityArgument.getPlayer(ctx, w.player());
        boolean first = Zhiva.onCouch(player);
        ctx.getSource().sendSuccess(() -> Component.translatable(first
                ? "vivacore.zhiva.command.couch_done" : "vivacore.zhiva.command.couch_already",
                player.getGameProfile().getName()), true);
        return first ? 1 : 0;
    }

    private static Component yesNo(boolean value) {
        return Component.translatable(value ? "vivacore.common.yes" : "vivacore.common.no");
    }
}
