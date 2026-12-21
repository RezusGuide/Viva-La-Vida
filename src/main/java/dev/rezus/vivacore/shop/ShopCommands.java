package dev.rezus.vivacore.shop;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import dev.rezus.vivacore.VivaConfig;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/**
 * /viva admin shop place | remove | list. С 21.12 place ставит лавку одним блоком (перед оператором, лицом к нему);
 * remove убирает и лавку, и старые творческие автоматы ряда.
 */
public final class ShopCommands {
    private ShopCommands() {}

    public static LiteralArgumentBuilder<CommandSourceStack> build() {
        return Commands.literal("shop")
                .requires(src -> src.hasPermission(VivaConfig.homeCommandPermission()))
                .then(Commands.literal("place").executes(ShopCommands::place)
                        .then(Commands.argument("pos", net.minecraft.commands.arguments.coordinates.BlockPosArgument.blockPos())
                                .then(Commands.argument("facing", com.mojang.brigadier.arguments.StringArgumentType.word())
                                        .suggests((c, b) -> net.minecraft.commands.SharedSuggestionProvider.suggest(
                                                java.util.List.of("north", "south", "east", "west"), b))
                                        .executes(ShopCommands::placeAt))))
                .then(Commands.literal("remove").executes(ctx -> {
                    int n = Shop.remove(ctx.getSource().getServer().overworld());
                    if (Stall.remove(ctx.getSource().getServer().overworld())) ctx.getSource().sendSuccess(() -> Component.translatable("vivacore.stall.removed"), true);
                    ctx.getSource().sendSuccess(() -> Component.translatable("vivacore.shop.removed", n), true);
                    return n;
                }))
                .then(Commands.literal("list").executes(ShopCommands::list));
    }

    private static int place(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        ServerPlayer p = ctx.getSource().getPlayerOrException();
        if (p.level() != p.server.overworld()) {
            ctx.getSource().sendFailure(Component.translatable("vivacore.shop.error.dimension"));
            return 0;
        }
        // лавка — в блоке перед игроком, лицом к нему
        BlockPos at = p.blockPosition().relative(p.getDirection(), 2);
        Stall.place(p.serverLevel(), at, p.getDirection().getOpposite());
        ctx.getSource().sendSuccess(() -> Component.translatable("vivacore.stall.placed", at.getX(), at.getY(), at.getZ()), true);
        return 1;
    }

    /** Из консоли: /viva admin shop place &lt;x y z&gt; &lt;куда смотрят автоматы&gt;. */
    private static int placeAt(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        BlockPos at = net.minecraft.commands.arguments.coordinates.BlockPosArgument.getBlockPos(ctx, "pos");
        net.minecraft.core.Direction facing = net.minecraft.core.Direction.byName(
                com.mojang.brigadier.arguments.StringArgumentType.getString(ctx, "facing"));
        if (facing == null || facing.getAxis().isVertical()) {
            ctx.getSource().sendFailure(Component.translatable("vivacore.shop.error.facing"));
            return 0;
        }
        Stall.place(ctx.getSource().getServer().overworld(), at, facing);
        ctx.getSource().sendSuccess(() -> Component.translatable("vivacore.stall.placed", at.getX(), at.getY(), at.getZ()), true);
        return 1;
    }

    private static int list(CommandContext<CommandSourceStack> ctx) {
        var server = ctx.getSource().getServer();
        var list = Shop.entries();
        for (int i = 0; i < list.size(); i++) {
            ShopEntry e = list.get(i);
            if (e == null) continue;
            var item = net.minecraft.core.registries.BuiltInRegistries.ITEM.getOptional(e.item());
            boolean open = item.isPresent() && Shop.open(server, item.get());
            Component name = item.map(it -> it.getDefaultInstance().getHoverName()).orElse(Component.literal(e.item().toString()));
            ctx.getSource().sendSuccess(() -> Component.translatable(e.sell() ? "vivacore.shop.entry.sell" : "vivacore.shop.entry.buy",
                    e.count(), name, e.spurs(), e.dailyLimit(),
                    Component.translatable(open ? "vivacore.shop.entry.open" : "vivacore.shop.entry.closed")), false);
        }
        return list.size();
    }
}
