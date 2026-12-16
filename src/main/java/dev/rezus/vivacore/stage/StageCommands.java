package dev.rezus.vivacore.stage;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.ArgumentBuilder;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import dev.rezus.vivacore.VivaConfig;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;

/** /viva admin stage — текущая стадия сервера; /viva admin stage n и /viva admin stage set n — сменить. */
public final class StageCommands {
    private StageCommands() {}

    public static final String EN = "stage";

    public static LiteralArgumentBuilder<CommandSourceStack> build(String word) {
        return Commands.literal(word)
                .requires(src -> src.hasPermission(VivaConfig.homeCommandPermission()))
                .executes(ctx -> {
                    int s = ServerStage.get(ctx.getSource().getServer());
                    ctx.getSource().sendSuccess(() -> Component.translatable("vivacore.stage.command.current", s, Stages.title(s)), false);
                    return s;
                })
                .then(number())
                .then(Commands.literal("set").then(number()));
    }

    private static ArgumentBuilder<CommandSourceStack, ?> number() {
        return Commands.argument("n", IntegerArgumentType.integer(ServerStage.MIN, ServerStage.MAX)).executes(ctx -> {
            int n = IntegerArgumentType.getInteger(ctx, "n");
            ServerStage.set(ctx.getSource().getServer(), n);
            ctx.getSource().sendSuccess(() -> Component.translatable("vivacore.stage.command.set", n, Stages.title(n)), true);
            return n;
        });
    }
}
