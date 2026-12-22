package dev.rezus.vivacore.village;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import dev.rezus.vivacore.VivaConfig;
import dev.rezus.vivacore.village.npc.Residents;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Stream;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.commands.arguments.coordinates.BlockPosArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentUtils;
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
                            Marks.forget(d, name);
                            d.setDirty();
                            ctx.getSource().sendSuccess(() -> Component.translatable(had ? "vivacore.village.command.building_removed" : "vivacore.village.command.building_none", name), true);
                            return had ? 1 : 0;
                        })))
                        // зачем здание и кто в нём живёт — для жителей (Д1, часть 3.2)
                        .then(Commands.literal("type").then(Commands.argument("name", StringArgumentType.word()).suggests(VillageCommands::names)
                                .then(Commands.argument("type", StringArgumentType.word())
                                        .suggests((ctx, b) -> SharedSuggestionProvider.suggest(Stream.concat(Arrays.stream(Marks.Kind.values()).map(Marks.Kind::id), Stream.of("none")), b))
                                        .executes(VillageCommands::type))))
                        .then(Commands.literal("home").then(Commands.argument("name", StringArgumentType.word()).suggests(VillageCommands::names)
                                .executes(ctx -> home(ctx, ""))
                                .then(Commands.argument("residents", StringArgumentType.greedyString()).suggests((ctx, b) -> {
                                    var next = b.createOffset(b.getStart() + b.getRemaining().lastIndexOf(' ') + 1); // подсказываем последнее слово
                                    return SharedSuggestionProvider.suggest(Residents.ids(), next);
                                }).executes(ctx -> home(ctx, StringArgumentType.getString(ctx, "residents"))))))
                        .then(Commands.argument("from", BlockPosArgument.blockPos()).then(Commands.argument("to", BlockPosArgument.blockPos())
                                .executes(ctx -> building(ctx, null))
                                .then(Commands.argument("name", StringArgumentType.word()).executes(ctx -> building(ctx, StringArgumentType.getString(ctx, "name")))))))
                // дорожка: все блоки набора reputation.pathBlocks, связанные с блоком под прицелом; remove — снять с неё отметку
                .then(Commands.literal("path").executes(ctx -> {
                    ServerPlayer p = ctx.getSource().getPlayerOrException();
                    BlockPos at = looked(ctx, p);
                    if (at == null) return 0;
                    if (!Reputation.zone(p.serverLevel(), at)) {
                        ctx.getSource().sendFailure(Component.translatable("vivacore.village.command.path_outside"));
                        return 0;
                    }
                    Reputation.Path path = Reputation.path(p.serverLevel(), at);
                    if (path == null) {
                        ctx.getSource().sendFailure(Component.translatable("vivacore.village.command.path_block",
                                p.serverLevel().getBlockState(at).getBlock().getName(), Reputation.id(p.serverLevel().getBlockState(at))));
                        return 0;
                    }
                    Reputation.show(p, path);
                    ctx.getSource().sendSuccess(() -> Component.translatable("vivacore.village.command.path", path.total(), path.added()), true);
                    if (path.full()) ctx.getSource().sendFailure(Component.translatable("vivacore.village.command.path_full", path.total()));
                    return path.total();
                }).then(Commands.literal("remove").executes(ctx -> {
                    ServerPlayer p = ctx.getSource().getPlayerOrException();
                    BlockPos at = looked(ctx, p);
                    if (at == null) return 0;
                    int n = Reputation.unpath(p.server, at);
                    if (n == 0) {
                        ctx.getSource().sendFailure(Component.translatable("vivacore.village.command.path_unmarked"));
                        return 0;
                    }
                    ctx.getSource().sendSuccess(() -> Component.translatable("vivacore.village.command.path_removed", n), true);
                    return n;
                })                ).then(Commands.literal("clear").executes(ctx -> {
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
                })))
                .then(Builds.command());
    }

    /** /viva admin intro reset <игрок>: первое пробуждение заново при следующем входе (21.12). */
    public static LiteralArgumentBuilder<CommandSourceStack> intro() {
        return Commands.literal("intro")
                .requires(src -> src.hasPermission(VivaConfig.homeCommandPermission()))
                .then(Commands.literal("reset").then(Commands.argument("player", EntityArgument.player()).executes(ctx -> {
                    ServerPlayer p = EntityArgument.getPlayer(ctx, "player");
                    Village.resetIntro(p);
                    ctx.getSource().sendSuccess(() -> Component.translatable("vivacore.village.command.intro_reset", p.getDisplayName()), true);
                    return 1;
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

    /** Блок под прицелом оператора (до 8 блоков); null — ответ «посмотри на блок» уже отправлен. */
    @javax.annotation.Nullable
    private static BlockPos looked(CommandContext<CommandSourceStack> ctx, ServerPlayer p) {
        if (!overworld(ctx)) return null;
        if (p.pick(8, 0, false) instanceof net.minecraft.world.phys.BlockHitResult b && b.getType() == net.minecraft.world.phys.HitResult.Type.BLOCK) {
            return b.getBlockPos();
        }
        ctx.getSource().sendFailure(Component.translatable("vivacore.village.command.path_look"));
        return null;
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

    private static CompletableFuture<Suggestions> names(CommandContext<CommandSourceStack> ctx, SuggestionsBuilder b) {
        return SharedSuggestionProvider.suggest(ReputationData.get(ctx.getSource().getServer()).buildings.keySet(), b);
    }

    private static int type(CommandContext<CommandSourceStack> ctx) {
        String name = StringArgumentType.getString(ctx, "name"), id = StringArgumentType.getString(ctx, "type");
        Marks.Kind kind = Marks.Kind.of(id);
        if (kind == null && !id.equals("none")) {
            ctx.getSource().sendFailure(Component.translatable("vivacore.village.command.type_unknown", id));
            return 0;
        }
        if (!Marks.kind(ctx.getSource().getServer(), name, kind)) {
            ctx.getSource().sendFailure(Component.translatable("vivacore.village.command.building_none", name));
            return 0;
        }
        ctx.getSource().sendSuccess(() -> kind == null ? Component.translatable("vivacore.village.command.type_removed", name)
                : Component.translatable("vivacore.village.command.type", name, kindName(kind)), true);
        return 1;
    }

    private static int home(CommandContext<CommandSourceStack> ctx, String residents) {
        String name = StringArgumentType.getString(ctx, "name");
        MinecraftServer server = ctx.getSource().getServer();
        ReputationData d = ReputationData.get(server);
        List<String> who = residents.isBlank() ? List.of() : Arrays.stream(residents.trim().split("\\s+")).distinct().toList();
        String wrong = who.stream().filter(w -> !Residents.ids().contains(w)).findFirst().orElse(null);
        Marks.Kind kind = Marks.kind(d, name);
        Component no = !d.buildings.containsKey(name) ? Component.translatable("vivacore.village.command.building_none", name)
                : kind == null || !kind.lived() ? Component.translatable("vivacore.village.command.home_type", name)
                : wrong != null ? Component.translatable("vivacore.village.command.home_unknown", wrong, String.join(", ", Residents.ids().stream().sorted().toList())) : null;
        if (no != null) {
            ctx.getSource().sendFailure(no);
            return 0;
        }
        Marks.home(server, name, who);
        ctx.getSource().sendSuccess(() -> who.isEmpty() ? Component.translatable("vivacore.village.command.home_empty", name)
                : Component.translatable("vivacore.village.command.home", name, people(who)), true);
        return Math.max(1, who.size());
    }

    /** Хвост строки списка: тип и жильцы. */
    private static Component about(ReputationData d, String name) {
        var out = Component.empty();
        Marks.Kind kind = Marks.kind(d, name);
        if (kind != null) out.append(" · ").append(kindName(kind));
        if (d.homes.containsKey(name)) out.append(" · ").append(people(d.homes.get(name)));
        return out;
    }

    private static Component kindName(Marks.Kind kind) {
        return Component.translatable("vivacore.village.type." + kind.id());
    }

    private static Component people(List<String> who) {
        return ComponentUtils.formatList(who, w -> Component.translatable("vivacore.resident." + w + ".name"));
    }

    private static int buildings(CommandContext<CommandSourceStack> ctx) {
        ReputationData d = ReputationData.get(ctx.getSource().getServer());
        if (d.buildings.isEmpty()) ctx.getSource().sendSuccess(() -> Component.translatable("vivacore.village.command.buildings_none"), false);
        d.buildings.forEach((name, boxes) -> ctx.getSource().sendSuccess(() -> Component.translatable("vivacore.village.command.building_line", name, boxes.size(),
                boxes.getFirst().minX(), boxes.getFirst().minY(), boxes.getFirst().minZ()).append(about(d, name)), false));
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
        ctx.getSource().sendSuccess(() -> Component.translatable("vivacore.village.command.level", Growth.level(server), Growth.name(Growth.level(server)), Growth.points(server),
                Growth.limit(server), Growth.free(server), d.lands.stream().filter(l -> l.joined).count(), d.lands.size()), false);
        ctx.getSource().sendSuccess(() -> Component.translatable(d.elder == null ? "vivacore.elder.command.none" : "vivacore.elder.command.here"), false);
        return 1;
    }
}
