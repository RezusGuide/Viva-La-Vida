package dev.rezus.vivacore.village;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import dev.rezus.vivacore.VivaConfig;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.commands.arguments.coordinates.BlockPosArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

/** Игрок: /viva village. Оператор: /viva admin village set|protect|unprotect|info|forget и /viva admin elder place|remove. */
public final class VillageCommands {
    private VillageCommands() {}

    public static LiteralArgumentBuilder<CommandSourceStack> player() {
        return Commands.literal("village").executes(ctx -> Village.ask(ctx.getSource().getPlayerOrException()));
    }

    public static LiteralArgumentBuilder<CommandSourceStack> admin() {
        return Commands.literal("village")
                .requires(src -> src.hasPermission(VivaConfig.homeCommandPermission()))
                .then(Commands.literal("set").executes(ctx -> set(ctx, BlockPos.containing(ctx.getSource().getPosition())))
                        .then(Commands.argument("pos", BlockPosArgument.blockPos()).executes(ctx -> set(ctx, BlockPosArgument.getBlockPos(ctx, "pos")))))
                .then(Commands.literal("protect").then(Commands.argument("from", BlockPosArgument.blockPos())
                        .then(Commands.argument("to", BlockPosArgument.blockPos()).executes(ctx ->
                                protect(ctx, BoundingBox.fromCorners(BlockPosArgument.getBlockPos(ctx, "from"), BlockPosArgument.getBlockPos(ctx, "to")))))))
                .then(Commands.literal("unprotect").executes(ctx -> protect(ctx, null)))
                .then(Commands.literal("info").executes(VillageCommands::info))
                .then(Commands.literal("forget").then(Commands.argument("players", EntityArgument.players()).executes(ctx -> {
                    // как будто игрок в деревне ещё не был: для проверки дороги и знакомства
                    VillageData d = VillageData.get(ctx.getSource().getServer());
                    var players = EntityArgument.getPlayers(ctx, "players");
                    for (ServerPlayer p : players) Village.forget(p);
                    d.setDirty();
                    ctx.getSource().sendSuccess(() -> Component.translatable("vivacore.village.command.forgotten", players.size()), true);
                    return players.size();
                })));
    }

    public static LiteralArgumentBuilder<CommandSourceStack> elder() {
        return Commands.literal("elder")
                .requires(src -> src.hasPermission(VivaConfig.homeCommandPermission()))
                .then(Commands.literal("place").executes(ctx -> {
                    ServerPlayer p = ctx.getSource().getPlayerOrException();
                    Elder.place(p.serverLevel(), p.position(), p.getYRot());
                    ctx.getSource().sendSuccess(() -> Component.translatable("vivacore.elder.command.placed", p.getBlockX(), p.getBlockY(), p.getBlockZ()), true);
                    return 1;
                }))
                .then(Commands.literal("remove").executes(ctx -> {
                    if (!Elder.remove(ctx.getSource().getLevel())) {
                        ctx.getSource().sendFailure(Component.translatable("vivacore.elder.command.none"));
                        return 0;
                    }
                    ctx.getSource().sendSuccess(() -> Component.translatable("vivacore.elder.command.removed"), true);
                    return 1;
                }));
    }

    private static boolean overworld(CommandContext<CommandSourceStack> ctx) {
        if (ctx.getSource().getLevel().dimension() == Level.OVERWORLD) return true;
        ctx.getSource().sendFailure(Component.translatable("vivacore.village.command.world"));
        return false;
    }

    private static int set(CommandContext<CommandSourceStack> ctx, BlockPos pos) throws CommandSyntaxException {
        if (!overworld(ctx)) return 0;
        Village.setPoint(ctx.getSource().getServer(), pos, ctx.getSource().getRotation().y);
        ctx.getSource().sendSuccess(() -> Component.translatable("vivacore.village.command.set", pos.getX(), pos.getY(), pos.getZ()), true);
        return 1;
    }

    private static int protect(CommandContext<CommandSourceStack> ctx, BoundingBox box) {
        if (!overworld(ctx)) return 0;
        VillageData d = VillageData.get(ctx.getSource().getServer());
        d.box = box;
        d.setDirty();
        return info(ctx);
    }

    private static int info(CommandContext<CommandSourceStack> ctx) {
        MinecraftServer server = ctx.getSource().getServer();
        VillageData d = VillageData.get(server);
        ctx.getSource().sendSuccess(() -> d.point == null ? Component.translatable("vivacore.village.command.no_point")
                : Component.translatable("vivacore.village.command.set", d.point.getX(), d.point.getY(), d.point.getZ()), false);
        ctx.getSource().sendSuccess(() -> d.box == null ? Component.translatable("vivacore.village.command.no_box")
                : Component.translatable(VivaConfig.villageProtect() && VivaConfig.protectionEnabled() ? "vivacore.village.command.box" : "vivacore.village.command.box_off",
                d.box.minX(), d.box.minY(), d.box.minZ(), d.box.maxX(), d.box.maxY(), d.box.maxZ()), false);
        ctx.getSource().sendSuccess(() -> Component.translatable(d.elder == null ? "vivacore.elder.command.none" : "vivacore.elder.command.here"), false);
        return 1;
    }
}
