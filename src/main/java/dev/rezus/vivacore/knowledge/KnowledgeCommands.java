package dev.rezus.vivacore.knowledge;

import com.mojang.authlib.GameProfile;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.DynamicCommandExceptionType;
import dev.rezus.vivacore.VivaConfig;
import dev.rezus.vivacore.VivaRegistries;
import dev.rezus.vivacore.compat.AStagesBridge;
import dev.rezus.vivacore.knowledge.item.KnowledgePageItem;
import dev.rezus.vivacore.knowledge.item.MemoryCrystalItem;
import dev.rezus.vivacore.stage.ServerStage;
import dev.rezus.vivacore.stage.Stages;
import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.commands.arguments.GameProfileArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentUtils;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/**
 * /viva knowledge … Всем игрокам: open, info, crystal. Операторам: status, list, grant, revoke, page.
 * grant и revoke тихие, стадию не проверяют и работают с игроками не в сети.
 */
public final class KnowledgeCommands {
    private KnowledgeCommands() {}

    public static final String EN = "knowledge";
    private static final String ALL = "all";
    private static final DynamicCommandExceptionType NO_KNOWLEDGE =
            new DynamicCommandExceptionType(id -> Component.translatable("vivacore.knowledge.missing", id));
    private static final DynamicCommandExceptionType NO_STAGE =
            new DynamicCommandExceptionType(s -> Component.translatable("vivacore.knowledge.command.no_stage", s));

    private static KnowledgeIndex index(CommandContext<CommandSourceStack> ctx) {
        return KnowledgeManager.index(ctx.getSource().getServer());
    }

    private static RequiredArgumentBuilder<CommandSourceStack, String> idArg(boolean withAll) {
        // greedyString: id может содержать «/» (вложенные папки)
        return Commands.argument("id", StringArgumentType.greedyString()).suggests((ctx, b) -> {
            if (withAll) b.suggest(ALL);
            return SharedSuggestionProvider.suggest(index(ctx).all().stream().map(Knowledge::id), b);
        });
    }

    private static Knowledge id(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        String id = StringArgumentType.getString(ctx, "id");
        Knowledge k = index(ctx).get(id);
        if (k == null) throw NO_KNOWLEDGE.create(id);
        return k;
    }

    /** Вся ветка (старый вид); в /viva — разделена: {@link #build(String, boolean)}. */
    public static LiteralArgumentBuilder<CommandSourceStack> build(String word) {
        return build(word, true)
                .then(Commands.literal("info").then(idArg(false).executes(KnowledgeCommands::info)))
                .then(Commands.literal("open").then(idArg(false).executes(KnowledgeCommands::open)))
                .then(Commands.literal("crystal").then(idArg(false).executes(KnowledgeCommands::crystal)));
    }

    /**
     * admin = false — команды игрока (/viva knowledge info|open|crystal), true — оператора
     * (/viva admin knowledge status|list|grant|revoke|page|dump|audit). Номера в «09 Тесты» нет — KnowledgeGameTests.
     */
    public static LiteralArgumentBuilder<CommandSourceStack> build(String word, boolean admin) {
        if (!admin) {
            return Commands.literal(word)
                    .then(Commands.literal("info").then(idArg(false).executes(KnowledgeCommands::info)))
                    .then(Commands.literal("open").then(idArg(false).executes(KnowledgeCommands::open)))
                    .then(Commands.literal("crystal").then(idArg(false).executes(KnowledgeCommands::crystal)));
        }
        return Commands.literal(word)
                .requires(src -> src.hasPermission(VivaConfig.knowledgeCommandPermission()))
                .then(op("status").executes(ctx -> status(ctx, ServerStage.get(ctx.getSource().getServer())))
                        .then(Commands.argument("stage", StringArgumentType.word())
                                .suggests((ctx, b) -> SharedSuggestionProvider.suggest(Stages.NAMES, b))
                                .executes(ctx -> {
                                    String s = StringArgumentType.getString(ctx, "stage");
                                    int stage = Stages.parse(s);
                                    if (stage == 0) throw NO_STAGE.create(s);
                                    return status(ctx, stage);
                                })))
                .then(op("list").then(Commands.argument("player", GameProfileArgument.gameProfile()).executes(KnowledgeCommands::list)))
                .then(op("grant").then(Commands.argument("player", GameProfileArgument.gameProfile())
                        .then(idArg(true).executes(ctx -> change(ctx, true)))))
                .then(op("revoke").then(Commands.argument("player", GameProfileArgument.gameProfile())
                        .then(idArg(true).executes(ctx -> change(ctx, false)))))
                .then(op("page").then(Commands.argument("target", EntityArgument.player())
                        .then(idArg(false).executes(KnowledgeCommands::page))))
                .then(op("dump").executes(KnowledgeCommands::dump))
                .then(op("paths").executes(KnowledgeCommands::paths))
                .then(op("audit").executes(ctx -> audit(ctx, ServerStage.get(ctx.getSource().getServer())))
                        .then(Commands.argument("stage", StringArgumentType.word())
                                .suggests((c, b) -> SharedSuggestionProvider.suggest(Stages.NAMES, b))
                                .executes(ctx -> {
                                    String s = StringArgumentType.getString(ctx, "stage");
                                    int stage = Stages.parse(s);
                                    if (stage == 0) throw NO_STAGE.create(s);
                                    return audit(ctx, stage);
                                })));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> op(String word) {
        return Commands.literal(word).requires(src -> src.hasPermission(VivaConfig.knowledgeCommandPermission()));
    }

    /** Неизученное знание игроку не раскрываем: «???», подсказка и прогресс. */
    private static int info(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        Knowledge k = id(ctx);
        ServerPlayer p = ctx.getSource().getPlayer();
        boolean known = p == null || KnowledgeManager.knows(p.getUUID(), k);
        MutableComponent out = Component.empty();
        if (known) {
            out.append(k.title().copy().withStyle(ChatFormatting.AQUA));
            if (!k.text().isEmpty()) out.append("\n").append(k.description());
        } else if (k.stage() > ServerStage.get(ctx.getSource().getServer())) {
            out.append(Knowledge.HIDDEN).append("\n").append(Component.translatable("vivacore.knowledge.too_early"));
        } else if (k.feat() != null) { // подвиг и его счёт видны заранее
            out.append(k.title()).append("\n").append(k.hintText()).append("\n").append(Component.translatable("vivacore.knowledge.feat.progress",
                    k.feat().shown(Feats.value(p, k)), k.feat().shownGoal()).withStyle(ChatFormatting.GRAY));
        } else {
            out.append(Knowledge.HIDDEN);
            if (!k.hint().isEmpty()) out.append("\n").append(k.hintText());
            KnowledgeRecipes.Progress pr = Learning.progress(p, k);
            if (k.hasRule(LearnRule.Type.INGREDIENTS) && pr.total() > 0) {
                out.append("\n").append(Component.translatable("vivacore.knowledge.progress", pr.found(), pr.total()).withStyle(ChatFormatting.GRAY));
            }
            if (p.getData(VivaRegistries.KNOWLEDGE_QUEUE).has(k.id())) {
                out.append("\n").append(Component.translatable("vivacore.knowledge.waiting").withStyle(ChatFormatting.GRAY));
            }
        }
        ctx.getSource().sendSuccess(() -> out, false);
        return known ? 1 : 0;
    }

    /** Клик по названию в чате: планшет на этом знании. Нет экрана (консоль, чужой клиент) — ответ текстом. */
    private static int open(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        Knowledge k = id(ctx);
        ServerPlayer p = ctx.getSource().getPlayer();
        return p != null && Tablet.open(p, k.id()) ? 1 : info(ctx);
    }

    private static int crystal(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        ServerPlayer p = ctx.getSource().getPlayerOrException();
        Knowledge k = id(ctx);
        ItemStack held = p.getMainHandItem();
        String error = !held.is(VivaRegistries.MEMORY_CRYSTAL.get()) ? "vivacore.knowledge.crystal.no_crystal"
                : switch (MemoryCrystalItem.write(p, held, k)) {
                    case OK -> null;
                    case NOT_EMPTY -> "vivacore.knowledge.crystal.not_empty";
                    case UNKNOWN -> "vivacore.knowledge.crystal.unknown";
                    case ELDER_ONLY -> "vivacore.knowledge.elder_only";
                    case FEAT -> "vivacore.knowledge.feat.own";
                };
        if (error == null) return 1;
        ctx.getSource().sendFailure(Component.translatable(error));
        return 0;
    }

    private static int status(CommandContext<CommandSourceStack> ctx, int stage) {
        var server = ctx.getSource().getServer();
        int total = index(ctx).skillsOf(stage).size();
        List<Knowledge> missing = StageTrial.missing(server, stage);
        int required = StageTrial.requiredFor(total, stage);
        ctx.getSource().sendSuccess(() -> Component.translatable("vivacore.knowledge.command.status",
                Stages.title(stage), total - missing.size(), total, required), false);
        if (total == 0) return 0;
        if (StageTrial.isReady(server, stage)) {
            ctx.getSource().sendSuccess(() -> Component.translatable("vivacore.knowledge.command.status_ready"), false);
        }
        if (!missing.isEmpty()) {
            ctx.getSource().sendSuccess(() -> Component.translatable("vivacore.knowledge.command.status_missing", links(missing)), false);
        }
        return missing.size();
    }

    private static Component links(Collection<Knowledge> list) {
        return ComponentUtils.formatList(list, Component.literal(", "), Knowledge::link);
    }

    private static int list(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        int n = 0;
        for (GameProfile g : GameProfileArgument.getGameProfiles(ctx, "player")) {
            List<Knowledge> known = index(ctx).all().stream().filter(k -> KnowledgeManager.knows(g.getId(), k)).toList();
            n += known.size();
            ctx.getSource().sendSuccess(() -> Component.translatable("vivacore.knowledge.command.list",
                    g.getName(), known.size(), index(ctx).all().size(), links(known)), false);
        }
        return n;
    }

    private static int change(CommandContext<CommandSourceStack> ctx, boolean grant) throws CommandSyntaxException {
        boolean all = StringArgumentType.getString(ctx, "id").equals(ALL);
        Collection<Knowledge> what = all ? index(ctx).all() : List.of(id(ctx));
        int n = 0;
        for (GameProfile g : GameProfileArgument.getGameProfiles(ctx, "player")) {
            int changed = change(g.getId(), what, grant);
            n += changed;
            ctx.getSource().sendSuccess(() -> Component.translatable(
                    grant ? "vivacore.knowledge.command.granted" : "vivacore.knowledge.command.revoked", g.getName(), changed), true);
        }
        // выданные командой знания тоже считаются к порогу стадии 1 (Батыр 16.12: после grant стадия 2 не открывалась)
        if (grant) StageTrial.advanceIfReady(ctx.getSource().getServer());
        return n;
    }

    /** Выдать или отозвать тихо, в том числе игроку не в сети; вернёт, сколько знаний изменилось. */
    static int change(UUID player, Collection<Knowledge> what, boolean grant) {
        Set<String> stages = what.stream().filter(k -> KnowledgeManager.knows(player, k) != grant)
                .map(Knowledge::stageKey).collect(Collectors.toSet());
        if (grant) AStagesBridge.addPlayerStages(player, stages);
        else AStagesBridge.removePlayerStages(player, stages);
        return stages.size();
    }

    /**
     * Задача 18, п. 5: CSV «предмет;стадия;откуда;знания;название» всех предметов — проверить стадию по рецепту.
     * Файл в папке сервера: vivacore-knowledge-dump.csv.
     */
    private static int dump(CommandContext<CommandSourceStack> ctx) {
        var server = ctx.getSource().getServer();
        KnowledgeIndex index = index(ctx);
        StringBuilder sb = new StringBuilder("item;stage;source;knowledge;name\n");
        int n = 0;
        for (var item : net.minecraft.core.registries.BuiltInRegistries.ITEM) {
            List<Knowledge> ks = index.of(item);
            int stage = ks.isEmpty() ? ItemStages.stageOf(item) : ks.stream().mapToInt(Knowledge::stage).min().orElse(1);
            String source = ks.isEmpty() ? ItemStages.sourceOf(item) : "knowledge";
            sb.append(net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(item)).append(';').append(stage).append(';')
                    .append(source).append(';').append(ks.stream().map(Knowledge::id).collect(Collectors.joining(" "))).append(';')
                    .append(new ItemStack(item).getHoverName().getString().replace(';', ',')).append('\n');
            n++;
        }
        java.nio.file.Path file = server.getServerDirectory().resolve("vivacore-knowledge-dump.csv");
        try {
            java.nio.file.Files.writeString(file, sb.toString());
        } catch (java.io.IOException e) {
            ctx.getSource().sendFailure(Component.literal(e.toString()));
            return 0;
        }
        int count = n;
        ctx.getSource().sendSuccess(() -> Component.translatable("vivacore.knowledge.command.dump", count, file.toAbsolutePath().toString()), false);
        return n;
    }

    /** Задача 18, п. 6: тупики стадии — знания, которые на ней не изучить. Отчёт: vivacore-knowledge-audit-<стадия>.txt. */
    private static int audit(CommandContext<CommandSourceStack> ctx, int stage) {
        var server = ctx.getSource().getServer();
        KnowledgeAudit.Result r = KnowledgeAudit.run(index(ctx), server.getRecipeManager(), server.registryAccess(), KnowledgeManager.natural(server), stage);
        java.nio.file.Path file = server.getServerDirectory().resolve("vivacore-knowledge-audit-" + stage + ".txt");
        try {
            java.nio.file.Files.writeString(file, KnowledgeAudit.report(r));
        } catch (java.io.IOException e) {
            ctx.getSource().sendFailure(Component.literal(e.toString()));
            return 0;
        }
        ctx.getSource().sendSuccess(() -> Component.translatable("vivacore.knowledge.command.audit", Stages.title(stage),
                r.checked().size(), r.deadEnds().size(), r.orphans().size(), file.toAbsolutePath().toString()), false);
        if (!r.deadEnds().isEmpty()) {
            ctx.getSource().sendSuccess(() -> Component.translatable("vivacore.knowledge.command.audit_dead",
                    links(r.deadEnds().stream().map(KnowledgeAudit.DeadEnd::knowledge).toList())), false);
        }
        return r.deadEnds().size();
    }

    /** Н7: всё ли, что просят, можно добыть. Отчёт: vivacore-paths.txt. */
    private static int paths(CommandContext<CommandSourceStack> ctx) {
        var server = ctx.getSource().getServer();
        PathAudit.Result r = PathAudit.run(server);
        java.nio.file.Path file = server.getServerDirectory().resolve("vivacore-paths.txt");
        try {
            java.nio.file.Files.writeString(file, r.report());
        } catch (java.io.IOException e) {
            ctx.getSource().sendFailure(Component.literal(e.toString()));
            return 0;
        }
        ctx.getSource().sendSuccess(() -> Component.translatable("vivacore.knowledge.command.paths", r.checked(), r.stuck().size(), file.toAbsolutePath().toString()), false);
        return r.stuck().size();
    }

    private static int page(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        ServerPlayer p = EntityArgument.getPlayer(ctx, "target");
        Knowledge k = id(ctx);
        p.getInventory().placeItemBackInInventory(KnowledgePageItem.of(k.id()));
        ctx.getSource().sendSuccess(() -> Component.translatable("vivacore.knowledge.command.page", p.getGameProfile().getName(), k.title()), true);
        return 1;
    }
}
