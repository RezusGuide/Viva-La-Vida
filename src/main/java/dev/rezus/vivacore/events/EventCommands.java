package dev.rezus.vivacore.events;

import com.mojang.authlib.GameProfile;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import dev.rezus.vivacore.VivaConfig;
import java.util.Collection;
import javax.annotation.Nullable;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.GameProfileArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;

/** /viva admin event start &lt;тип&gt; [параметры] | stop &lt;тип|all&gt; | list. */
public final class EventCommands {
    private EventCommands() {}

    public static final String EN = "event";
    private static final int MAX_DAYS = 365;

    public static LiteralArgumentBuilder<CommandSourceStack> build(String word) {
        LiteralArgumentBuilder<CommandSourceStack> stop = Commands.literal("stop");
        for (EventKind k : EventKind.values()) stop.then(Commands.literal(k.id).executes(ctx -> stop(ctx, k)));
        stop.then(Commands.literal("all").executes(ctx -> stop(ctx, null)));
        return Commands.literal(word)
                .requires(src -> src.hasPermission(VivaConfig.eventsCommandPermission()))
                .then(Commands.literal("start")
                        .then(Commands.literal(EventKind.ZOMBIE.id)
                                .executes(ctx -> timed(ctx, EventKind.ZOMBIE, VivaConfig.zombieDays()))
                                .then(days().executes(ctx -> timed(ctx, EventKind.ZOMBIE, daysArg(ctx)))))
                        .then(Commands.literal(EventKind.SPRING.id)
                                .executes(ctx -> timed(ctx, EventKind.SPRING, VivaConfig.springDays()))
                                .then(days().executes(ctx -> timed(ctx, EventKind.SPRING, daysArg(ctx)))))
                        .then(Commands.literal(EventKind.BLOODMOON.id)
                                .executes(ctx -> bloodMoon(ctx, 1))
                                .then(Commands.argument("nights", IntegerArgumentType.integer(1, MAX_DAYS))
                                        .executes(ctx -> bloodMoon(ctx, IntegerArgumentType.getInteger(ctx, "nights")))))
                        .then(Commands.literal(EventKind.RAID.id)
                                .then(Commands.argument("player", GameProfileArgument.gameProfile())
                                        .executes(ctx -> raid(ctx, VivaConfig.raidLevel(), EventKind.RAID))
                                        .then(Commands.argument("level", IntegerArgumentType.integer(1, 5))
                                                .executes(ctx -> raid(ctx, IntegerArgumentType.getInteger(ctx, "level"), EventKind.RAID)))))
                        .then(Commands.literal(EventKind.MARAUDERS.id)
                                .then(Commands.literal("here").executes(ctx -> maraudersHere(ctx, VivaConfig.marauderLevel()))
                                        .then(Commands.argument("level", IntegerArgumentType.integer(1, 5))
                                                .executes(ctx -> maraudersHere(ctx, IntegerArgumentType.getInteger(ctx, "level")))))
                                .then(Commands.argument("player", GameProfileArgument.gameProfile())
                                        .executes(ctx -> raid(ctx, VivaConfig.marauderLevel(), EventKind.MARAUDERS))
                                        .then(Commands.argument("level", IntegerArgumentType.integer(1, 5))
                                                .executes(ctx -> raid(ctx, IntegerArgumentType.getInteger(ctx, "level"), EventKind.MARAUDERS)))))
                        .then(Commands.literal(EventKind.NUKE.id)
                                .then(Commands.literal("here").executes(ctx -> nukeHere(ctx, VivaConfig.nukeCountdownDays(), -1))
                                        .then(Commands.literal("now").executes(ctx -> nukeHere(ctx, 0, -1))
                                                .then(azimuth().executes(ctx -> nukeHere(ctx, 0, azimuthArg(ctx)))))
                                        .then(days().executes(ctx -> nukeHere(ctx, daysArg(ctx), -1))
                                                .then(azimuth().executes(ctx -> nukeHere(ctx, daysArg(ctx), azimuthArg(ctx))))))
                                .then(Commands.argument("player", GameProfileArgument.gameProfile())
                                        .executes(ctx -> nuke(ctx, VivaConfig.nukeCountdownDays(), -1))
                                        .then(days().executes(ctx -> nuke(ctx, daysArg(ctx), -1))
                                                .then(azimuth().executes(ctx -> nuke(ctx, daysArg(ctx), azimuthArg(ctx)))))))
                        .then(Commands.literal(EventKind.OUTBREAK.id)
                                .executes(ctx -> timed(ctx, EventKind.OUTBREAK, VivaConfig.outbreakDays()))
                                .then(days().executes(ctx -> timed(ctx, EventKind.OUTBREAK, daysArg(ctx)))))
                        .then(Commands.literal(EventKind.METEOR.id)
                                .executes(ctx -> timed(ctx, EventKind.METEOR, VivaConfig.meteorDays()))
                                .then(days().executes(ctx -> timed(ctx, EventKind.METEOR, daysArg(ctx)))))
                        .then(Commands.literal(EventKind.FULLMOON.id)
                                .executes(ctx -> timed(ctx, EventKind.FULLMOON, VivaConfig.fullMoonNights()))
                                .then(Commands.argument("nights", IntegerArgumentType.integer(1, MAX_DAYS))
                                        .executes(ctx -> timed(ctx, EventKind.FULLMOON, IntegerArgumentType.getInteger(ctx, "nights")))))
                        .then(Commands.literal(EventKind.WEATHER.id)
                                .then(Commands.literal("rain").executes(ctx -> weather(ctx, false, VivaConfig.weatherDays()))
                                        .then(days().executes(ctx -> weather(ctx, false, daysArg(ctx)))))
                                .then(Commands.literal("snow").executes(ctx -> weather(ctx, true, VivaConfig.weatherDays()))
                                        .then(days().executes(ctx -> weather(ctx, true, daysArg(ctx))))))
                        .then(Commands.literal(EventKind.NEWYEAR.id)
                                .executes(ctx -> report(ctx, NewYearEvent.manual(ctx.getSource().getServer(), 3)))
                                .then(days().executes(ctx -> report(ctx, NewYearEvent.manual(ctx.getSource().getServer(), daysArg(ctx))))))
                        .then(Commands.literal(EventKind.NOTICED.id)
                                .then(Commands.argument("target", net.minecraft.commands.arguments.EntityArgument.player())
                                        .executes(ctx -> noticed(ctx, VivaConfig.noticedMinutes()))
                                        .then(Commands.argument("minutes", IntegerArgumentType.integer(1, MAX_DAYS * 20))
                                                .executes(ctx -> noticed(ctx, IntegerArgumentType.getInteger(ctx, "minutes"))))))
                        .then(Commands.literal(EventKind.BOSS.id)
                                .then(Commands.argument("type", StringArgumentType.word())
                                        .suggests((ctx, b) -> SharedSuggestionProvider.suggest(BossType.all().keySet(), b))
                                        .executes(ctx -> boss(ctx, VivaConfig.bossDays(), false))
                                        .then(days().executes(ctx -> boss(ctx, daysArg(ctx), false))
                                                .then(Commands.literal("here").executes(ctx -> boss(ctx, daysArg(ctx), true)))))))
                .then(Commands.literal("delay")
                        .then(Commands.argument("minutes", IntegerArgumentType.integer(1, MAX_DAYS * 20))
                                .then(Commands.argument("kind", StringArgumentType.word())
                                        .suggests((ctx, b) -> SharedSuggestionProvider.suggest(java.util.Arrays.stream(EventKind.values()).map(k -> k.id), b))
                                        .executes(ctx -> delay(ctx, ""))
                                        .then(Commands.argument("args", StringArgumentType.greedyString())
                                                .executes(ctx -> delay(ctx, StringArgumentType.getString(ctx, "args")))))))
                .then(stop)
                .then(Commands.literal("pause").executes(ctx -> pause(ctx, true)))
                .then(Commands.literal("resume").executes(ctx -> pause(ctx, false)))
                .then(Commands.literal("story").executes(EventCommands::story))
                .then(Commands.literal(EventKind.DEFENCE.id).executes(EventCommands::defence)
                        .then(Commands.literal("next").executes(ctx -> {
                            if (!Defence.skip(ctx.getSource().getServer())) {
                                ctx.getSource().sendFailure(Defence.status(ctx.getSource().getServer()));
                                return 0;
                            }
                            return defence(ctx);
                        })))
                .then(Commands.literal("list").executes(EventCommands::list));
    }

    private static RequiredArgumentBuilder<CommandSourceStack, Integer> days() {
        return Commands.argument("days", IntegerArgumentType.integer(1, MAX_DAYS));
    }

    /** Откуда прилетит ракета: градусы по часовой от севера. */
    private static RequiredArgumentBuilder<CommandSourceStack, Integer> azimuth() {
        return Commands.argument("azimuth", IntegerArgumentType.integer(0, 359));
    }

    private static int azimuthArg(CommandContext<CommandSourceStack> ctx) {
        return IntegerArgumentType.getInteger(ctx, "azimuth");
    }

    private static int daysArg(CommandContext<CommandSourceStack> ctx) {
        return IntegerArgumentType.getInteger(ctx, "days");
    }

    /** Итог запуска оператору; всем ивент уже объявил {@link EventManager}. */
    private static int report(CommandContext<CommandSourceStack> ctx, EventManager.Started started) {
        if (started.error() != null) {
            ctx.getSource().sendFailure(started.error());
            return 0;
        }
        ctx.getSource().sendSuccess(() -> Component.translatable("vivacore.event.command.started", started.event().kind().logic.title(started.event())), true);
        return 1;
    }

    private static int timed(CommandContext<CommandSourceStack> ctx, EventKind kind, int days) {
        return report(ctx, EventManager.start(ctx.getSource().getServer(), kind, days * EventText.DAY, new CompoundTag()));
    }

    private static int bloodMoon(CommandContext<CommandSourceStack> ctx, int nights) {
        return report(ctx, BloodMoonEvent.start(ctx.getSource().getServer(), nights));
    }

    private static int raid(CommandContext<CommandSourceStack> ctx, int level, EventKind kind) throws CommandSyntaxException {
        MinecraftServer server = ctx.getSource().getServer();
        Collection<GameProfile> found = GameProfileArgument.getGameProfiles(ctx, "player");
        if (found.size() != 1) {
            ctx.getSource().sendFailure(Component.translatable("vivacore.home.error.not_single", found.size()));
            return 0;
        }
        GameProfile profile = found.iterator().next();
        GlobalPos target = RaidEvent.target(server, profile);
        if (target == null) {
            ctx.getSource().sendFailure(noPlace(server, profile, target, "vivacore.event.raid.error.no_place"));
            return 0;
        }
        return report(ctx, kind == EventKind.MARAUDERS
                ? MarauderEvent.start(server, profile.getName(), target, level, VivaConfig.marauderDays() * EventText.DAY)
                : RaidEvent.start(server, profile.getName(), target, level, VivaConfig.raidDays() * EventText.DAY));
    }

    /** Цели нет: игрок в сети — значит, всё его место в деревне; не в сети — дом неизвестен. */
    private static Component noPlace(MinecraftServer server, GameProfile profile, @javax.annotation.Nullable GlobalPos target, String offline) {
        return target == null && server.getPlayerList().getPlayer(profile.getId()) != null ? Component.translatable("vivacore.event.error.village")
                : Component.translatable(offline, profile.getName());
    }

    private static int maraudersHere(CommandContext<CommandSourceStack> ctx, int level) {
        CommandSourceStack src = ctx.getSource();
        return report(ctx, MarauderEvent.start(src.getServer(), src.getTextName(),
                GlobalPos.of(src.getLevel().dimension(), BlockPos.containing(src.getPosition())), level, VivaConfig.marauderDays() * EventText.DAY));
    }

    private static int nuke(CommandContext<CommandSourceStack> ctx, int days, int azimuth) throws CommandSyntaxException {
        MinecraftServer server = ctx.getSource().getServer();
        Collection<GameProfile> found = GameProfileArgument.getGameProfiles(ctx, "player");
        if (found.size() != 1) {
            ctx.getSource().sendFailure(Component.translatable("vivacore.home.error.not_single", found.size()));
            return 0;
        }
        GameProfile profile = found.iterator().next();
        GlobalPos target = RaidEvent.target(server, profile);
        if (target == null || target.dimension() != net.minecraft.world.level.Level.OVERWORLD) {
            ctx.getSource().sendFailure(noPlace(server, profile, target, "vivacore.event.nuke.error.no_place"));
            return 0;
        }
        return report(ctx, NukeEvent.start(server, profile.getName(), target.pos(), days, azimuth));
    }

    private static int nukeHere(CommandContext<CommandSourceStack> ctx, int days, int azimuth) {
        CommandSourceStack src = ctx.getSource();
        if (src.getLevel() != src.getServer().overworld()) {
            src.sendFailure(Component.translatable("vivacore.event.boss.error.dimension"));
            return 0;
        }
        return report(ctx, NukeEvent.start(src.getServer(), src.getTextName(), BlockPos.containing(src.getPosition()), days, azimuth));
    }

    private static int weather(CommandContext<CommandSourceStack> ctx, boolean snow, int days) {
        return report(ctx, WeatherEvent.start(ctx.getSource().getServer(), snow, days));
    }

    private static int noticed(CommandContext<CommandSourceStack> ctx, int minutes) throws CommandSyntaxException {
        var p = net.minecraft.commands.arguments.EntityArgument.getPlayer(ctx, "target");
        return report(ctx, NoticedEvent.start(ctx.getSource().getServer(), p, minutes));
    }

    private static int boss(CommandContext<CommandSourceStack> ctx, int days, boolean here) {
        CommandSourceStack src = ctx.getSource();
        String id = StringArgumentType.getString(ctx, "type");
        BossType type = BossType.byId(id);
        if (type == null) {
            src.sendFailure(Component.translatable("vivacore.event.boss.error.type", id, String.join(", ", BossType.all().keySet())));
            return 0;
        }
        if (here && src.getLevel() != src.getServer().overworld()) {
            src.sendFailure(Component.translatable("vivacore.event.boss.error.dimension"));
            return 0;
        }
        return report(ctx, BossHuntEvent.start(src.getServer(), type, days * EventText.DAY, here ? BlockPos.containing(src.getPosition()) : null));
    }

    /** /viva admin event delay &lt;минуты&gt; &lt;тип&gt; [параметры start] — запуск позже, Жива предупреждает заранее. */
    private static int delay(CommandContext<CommandSourceStack> ctx, String args) {
        String id = StringArgumentType.getString(ctx, "kind");
        EventKind kind = EventKind.byId(id);
        if (kind == null) {
            ctx.getSource().sendFailure(Component.translatable("vivacore.event.command.unknown", id));
            return 0;
        }
        int minutes = IntegerArgumentType.getInteger(ctx, "minutes");
        int warned = EventManager.delay(ctx.getSource().getServer(), kind, args, minutes);
        ctx.getSource().sendSuccess(() -> Component.translatable("vivacore.event.command.delayed", id, minutes, warned), true);
        return 1;
    }

    private static int stop(CommandContext<CommandSourceStack> ctx, @Nullable EventKind kind) {
        int n = EventManager.stop(ctx.getSource().getServer(), kind);
        if (n == 0) ctx.getSource().sendFailure(Component.translatable("vivacore.event.command.none"));
        else ctx.getSource().sendSuccess(() -> Component.translatable("vivacore.event.command.stopped", n), true);
        return n;
    }

    /** События по порогам и случайные: пауза (уже идущие и ручной запуск не трогает). */
    private static int pause(CommandContext<CommandSourceStack> ctx, boolean on) {
        boolean changed = StoryEvents.pause(ctx.getSource().getServer(), on);
        String key = "vivacore.event.command." + (on ? "paused" : "resumed") + (changed ? "" : ".already");
        ctx.getSource().sendSuccess(() -> Component.translatable(key), changed);
        return changed ? 1 : 0;
    }

    /** Финал обороны: какой шаг. */
    private static int defence(CommandContext<CommandSourceStack> ctx) {
        ctx.getSource().sendSuccess(() -> Defence.status(ctx.getSource().getServer()), false);
        return 1;
    }

    /** Таблица порогов: что было, сколько до следующего, что отложено. */
    private static int story(CommandContext<CommandSourceStack> ctx) {
        MinecraftServer server = ctx.getSource().getServer();
        StoryData d = StoryData.get(server);
        ctx.getSource().sendSuccess(() -> Component.translatable(!VivaConfig.storyEnabled() ? "vivacore.event.command.story.off"
                : d.paused ? "vivacore.event.command.story.paused" : "vivacore.event.command.story.on"), false);
        var rows = StoryEvents.table();
        for (StoryEvents.Row r : rows) {
            int now = dev.rezus.vivacore.knowledge.StageTrial.percent(server, r.stage());
            ctx.getSource().sendSuccess(() -> Component.translatable(d.done.contains(r.key()) ? "vivacore.event.command.story.done"
                    : "vivacore.event.command.story.row", r.stage(), r.percent(), r.first().id(), now), false);
        }
        if (d.pending != null) {
            long left = Math.max(0, d.pendingAt - server.overworld().getGameTime()) / 1200;
            ctx.getSource().sendSuccess(() -> Component.translatable("vivacore.event.command.story.pending", d.pending, left), false);
        }
        return rows.size();
    }

    private static int list(CommandContext<CommandSourceStack> ctx) {
        var events = EventData.get(ctx.getSource().getServer()).events();
        if (events.isEmpty()) ctx.getSource().sendSuccess(() -> Component.translatable("vivacore.event.command.none"), false);
        for (ActiveEvent e : events) {
            ctx.getSource().sendSuccess(() -> Component.translatable("vivacore.event.command.entry", e.kind().id,
                    e.kind().logic.title(e), e.kind().logic.remainingText(e)), false);
        }
        return events.size();
    }
}
