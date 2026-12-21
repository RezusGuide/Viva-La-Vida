package dev.rezus.vivacore.village;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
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

/**
 * Игрок: /viva village. Оператор: /viva admin village set|protect|unprotect|info|forget|building|path|resident|reputation
 * и /viva admin elder place|remove.
 */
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
                // здания деревни для репутации: несколько коробок с одним именем — одно здание
                .then(Commands.literal("building")
                        .then(Commands.literal("list").executes(VillageCommands::buildings))
                        .then(Commands.literal("remove").then(Commands.argument("name", StringArgumentType.word()).executes(ctx -> {
                            String name = StringArgumentType.getString(ctx, "name");
                            ReputationData d = ReputationData.get(ctx.getSource().getServer());
                            boolean had = d.buildings.remove(name) != null;
                            d.setDirty();
                            ctx.getSource().sendSuccess(() -> Component.translatable(had ? "vivacore.village.command.building_removed" : "vivacore.village.command.building_none", name), true);
                            return had ? 1 : 0;
                        })))
                        .then(Commands.argument("from", BlockPosArgument.blockPos()).then(Commands.argument("to", BlockPosArgument.blockPos())
                                .executes(ctx -> building(ctx, null))
                                .then(Commands.argument("name", StringArgumentType.word()).executes(ctx -> building(ctx, StringArgumentType.getString(ctx, "name")))))))
                // дорожка: связанные блоки того же вида от блока под прицелом
                .then(Commands.literal("path").executes(ctx -> {
                    ServerPlayer p = ctx.getSource().getPlayerOrException();
                    if (!overworld(ctx)) return 0;
                    var hit = p.pick(8, 0, false);
                    if (!(hit instanceof net.minecraft.world.phys.BlockHitResult b) || hit.getType() != net.minecraft.world.phys.HitResult.Type.BLOCK) {
                        ctx.getSource().sendFailure(Component.translatable("vivacore.village.command.path_look"));
                        return 0;
                    }
                    int n = Reputation.path(p.serverLevel(), b.getBlockPos());
                    ctx.getSource().sendSuccess(() -> Component.translatable("vivacore.village.command.path", n), true);
                    return n;
                }).then(Commands.literal("clear").executes(ctx -> {
                    ReputationData d = ReputationData.get(ctx.getSource().getServer());
                    int n = d.paths.size();
                    d.paths.clear();
                    d.setDirty();
                    ctx.getSource().sendSuccess(() -> Component.translatable("vivacore.village.command.path_cleared", n), true);
                    return n;
                })))
                // житель деревни: ближайший кот становится бессмертным, дом — где он стоит
                .then(Commands.literal("resident").executes(ctx -> resident(ctx, true))
                        .then(Commands.literal("remove").executes(ctx -> resident(ctx, false))))
                .then(Commands.literal("reputation").then(Commands.argument("player", EntityArgument.player())
                        .executes(ctx -> {
                            ServerPlayer p = EntityArgument.getPlayer(ctx, "player");
                            int v = Reputation.get(p);
                            ctx.getSource().sendSuccess(() -> Component.translatable("vivacore.village.command.reputation", p.getDisplayName(), v,
                                    Component.translatable("vivacore.reputation.name." + Reputation.level(v).key())), false);
                            return v;
                        })
                        .then(Commands.argument("value", IntegerArgumentType.integer(0, 100)).executes(ctx -> {
                            ServerPlayer p = EntityArgument.getPlayer(ctx, "player");
                            int want = IntegerArgumentType.getInteger(ctx, "value");
                            Reputation.add(p, want - Reputation.get(p), "команда");
                            int v = Reputation.get(p);
                            ctx.getSource().sendSuccess(() -> Component.translatable("vivacore.village.command.reputation", p.getDisplayName(), v,
                                    Component.translatable("vivacore.reputation.name." + Reputation.level(v).key())), true);
                            return v;
                        }))))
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

    private static int building(CommandContext<CommandSourceStack> ctx, String name) throws CommandSyntaxException {
        if (!overworld(ctx)) return 0;
        BoundingBox box = BoundingBox.fromCorners(BlockPosArgument.getBlockPos(ctx, "from"), BlockPosArgument.getBlockPos(ctx, "to"));
        ReputationData d = ReputationData.get(ctx.getSource().getServer());
        String n = name != null ? name : "building_" + (d.buildings.size() + 1);
        Reputation.building(ctx.getSource().getServer(), n, box);
        ctx.getSource().sendSuccess(() -> Component.translatable("vivacore.village.command.building", n, d.buildings.get(n).size()), true);
        return 1;
    }

    private static int buildings(CommandContext<CommandSourceStack> ctx) {
        ReputationData d = ReputationData.get(ctx.getSource().getServer());
        if (d.buildings.isEmpty()) ctx.getSource().sendSuccess(() -> Component.translatable("vivacore.village.command.buildings_none"), false);
        d.buildings.forEach((name, boxes) -> ctx.getSource().sendSuccess(() -> Component.translatable("vivacore.village.command.building_line", name, boxes.size(),
                boxes.getFirst().minX(), boxes.getFirst().minY(), boxes.getFirst().minZ()), false));
        ctx.getSource().sendSuccess(() -> Component.translatable("vivacore.village.command.path_count", d.paths.size()), false);
        return d.buildings.size();
    }

    private static int resident(CommandContext<CommandSourceStack> ctx, boolean add) throws CommandSyntaxException {
        ServerPlayer p = ctx.getSource().getPlayerOrException();
        var cats = p.serverLevel().getEntitiesOfClass(net.minecraft.world.entity.animal.Cat.class, p.getBoundingBox().inflate(6),
                c -> !Elder.isElder(c) && VillageCats.isVillageCat(c) != add);
        var cat = cats.stream().min(java.util.Comparator.comparingDouble(c -> c.distanceToSqr(p))).orElse(null);
        if (cat == null) {
            ctx.getSource().sendFailure(Component.translatable("vivacore.village.command.resident_none"));
            return 0;
        }
        if (add) VillageCats.resident(cat);
        else cat.removeTag(VillageCats.RESIDENT);
        ctx.getSource().sendSuccess(() -> Component.translatable(add ? "vivacore.village.command.resident" : "vivacore.village.command.resident_removed",
                cat.getBlockX(), cat.getBlockY(), cat.getBlockZ()), true);
        return 1;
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
