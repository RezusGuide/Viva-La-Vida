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

/** /viva admin shop place | remove | list — оператор ставит ряд автоматов там, где стоит (лицом туда, куда смотрит). */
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
        // ряд — в блоке перед игроком, лицом к нему
        BlockPos at = p.blockPosition().relative(p.getDirection(), 2);
        int n = Shop.place(p.serverLevel(), at, p.getDirection().getOpposite());
        if (n < 0) {
            ctx.getSource().sendFailure(Component.translatable("vivacore.shop.error.no_mod"));
            return 0;
        }
        ctx.getSource().sendSuccess(() -> Component.translatable("vivacore.shop.placed", n, at.getX(), at.getY(), at.getZ()), true);
        return n;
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
        int n = Shop.place(ctx.getSource().getServer().overworld(), at, facing);
        if (n < 0) {
            ctx.getSource().sendFailure(Component.translatable("vivacore.shop.error.no_mod"));
            return 0;
        }
        ctx.getSource().sendSuccess(() -> Component.translatable("vivacore.shop.placed", n, at.getX(), at.getY(), at.getZ()), true);
        return n;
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
