package dev.rezus.vivacore.orders;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import dev.rezus.vivacore.VivaConfig;
import javax.annotation.Nullable;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.commands.arguments.coordinates.BlockPosArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;

/** /viva admin board place | remove | list | reroll | factory | point set|remove &lt;имя&gt; | total &lt;игрок&gt; &lt;число&gt;. */
public final class OrdersCommands {
    private OrdersCommands() {}

    public static LiteralArgumentBuilder<CommandSourceStack> build() {
        return Commands.literal("board")
                .requires(src -> src.hasPermission(VivaConfig.homeCommandPermission()))
                .then(Commands.literal("place").executes(OrdersCommands::place))
                .then(Commands.literal("remove").executes(OrdersCommands::remove))
                .then(Commands.literal("list").executes(OrdersCommands::list))
                .then(FactoryOrders.command())
                .then(Commands.literal("reroll").executes(ctx -> {
                    Orders.reroll(ctx.getSource().getServer());
                    return list(ctx);
                }))
                .then(Commands.literal("point")
                        .then(Commands.literal("set").then(Commands.argument("name", StringArgumentType.word())
                                .executes(ctx -> point(ctx, BlockPos.containing(ctx.getSource().getPosition())))
                                .then(Commands.argument("pos", BlockPosArgument.blockPos()).executes(ctx -> point(ctx, BlockPosArgument.getBlockPos(ctx, "pos"))))))
                        .then(Commands.literal("remove").then(Commands.argument("name", StringArgumentType.word())
                                .suggests((ctx, b) -> SharedSuggestionProvider.suggest(OrdersData.get(ctx.getSource().getServer()).points.keySet(), b))
                                .executes(ctx -> point(ctx, null)))))
                .then(Commands.literal("total").then(Commands.argument("player", EntityArgument.player())
                        .then(Commands.argument("count", IntegerArgumentType.integer(0)).executes(ctx -> {
                            ServerPlayer p = EntityArgument.getPlayer(ctx, "player");
                            int n = IntegerArgumentType.getInteger(ctx, "count");
                            p.setData(OrdersRegistry.PROGRESS, p.getData(OrdersRegistry.PROGRESS).withTotal(n));
                            ctx.getSource().sendSuccess(() -> Component.translatable("vivacore.orders.command.total", p.getDisplayName(), n), true);
                            return n;
                        }))));
    }

    private static int place(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        ServerPlayer p = ctx.getSource().getPlayerOrException();
        BlockPos at = p.blockPosition().relative(p.getDirection(), 2);
        if (!p.level().getBlockState(at).canBeReplaced()) {
            ctx.getSource().sendFailure(Component.translatable("vivacore.orders.command.busy", at.getX(), at.getY(), at.getZ()));
            return 0;
        }
        p.level().setBlockAndUpdate(at, OrdersRegistry.BOARD.get().defaultBlockState().setValue(OrderBoardBlock.FACING, p.getDirection().getOpposite()));
        ctx.getSource().sendSuccess(() -> Component.translatable("vivacore.orders.command.placed", at.getX(), at.getY(), at.getZ()), true);
        return 1;
    }

    private static int remove(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        ServerPlayer p = ctx.getSource().getPlayerOrException();
        if (!(p.pick(8, 1, false) instanceof BlockHitResult hit) || !p.level().getBlockState(hit.getBlockPos()).is(OrdersRegistry.BOARD.get())) {
            ctx.getSource().sendFailure(Component.translatable("vivacore.orders.command.look"));
            return 0;
        }
        p.level().setBlockAndUpdate(hit.getBlockPos(), Blocks.AIR.defaultBlockState());
        ctx.getSource().sendSuccess(() -> Component.translatable("vivacore.orders.command.removed"), true);
        return 1;
    }

    private static int list(CommandContext<CommandSourceStack> ctx) {
        var server = ctx.getSource().getServer();
        var today = Orders.today(server);
        for (Order o : today) {
            ctx.getSource().sendSuccess(() -> Component.translatable("vivacore.orders.command.row", Component.translatable("vivacore.orders." + o.id()),
                    o.target(), o.count(), o.spurs()), false);
        }
        OrdersData.get(server).points.forEach((name, pos) -> ctx.getSource().sendSuccess(
                () -> Component.translatable("vivacore.orders.command.point", name, pos.getX(), pos.getY(), pos.getZ()), false));
        return today.size();
    }

    /** pos = null — убрать точку. */
    private static int point(CommandContext<CommandSourceStack> ctx, @Nullable BlockPos pos) {
        OrdersData d = OrdersData.get(ctx.getSource().getServer());
        String name = StringArgumentType.getString(ctx, "name");
        if (pos == null) {
            if (d.points.remove(name) == null) return 0;
            ctx.getSource().sendSuccess(() -> Component.translatable("vivacore.orders.command.point.removed", name), true);
        } else {
            d.points.put(name, pos.immutable());
            ctx.getSource().sendSuccess(() -> Component.translatable("vivacore.orders.command.point", name, pos.getX(), pos.getY(), pos.getZ()), true);
        }
        d.setDirty();
        return 1;
    }
}
