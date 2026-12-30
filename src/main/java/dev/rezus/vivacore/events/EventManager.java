package dev.rezus.vivacore.events;

import dev.rezus.vivacore.VivaConfig;
import dev.rezus.vivacore.VivaCore;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.event.level.SleepFinishedTimeEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** Запуск, таймер, плашки на экране игроков ({@link EventNetwork}) и сообщения ивентов. Числа — конфиг events.*. */
public final class EventManager {
    private EventManager() {}

    /** Итог запуска: ивент или причина отказа. */
    public record Started(@Nullable ActiveEvent event, @Nullable Component error) {
        static Started fail(Component error) {
            return new Started(null, error);
        }
    }

    /** Последнее, что ушло игрокам: пустой список шлётся один раз, когда ивентов не стало. */
    private static boolean hudShown;

    public static boolean isActive(MinecraftServer server, EventKind kind) {
        return EventData.get(server).first(kind) != null;
    }

    /** Можно ли запустить: null — да. Проверять до побочных действий (создания рейда). */
    @Nullable
    static Component conflict(MinecraftServer server, EventKind kind, CompoundTag data) {
        for (ActiveEvent e : EventData.get(server).events()) {
            Component error = null;
            if (e.kind() == kind) error = kind.logic.sameKindConflict(e, data);
            else if (kind.conflictsWith(e.kind())) error = Component.translatable("vivacore.event.error.conflict", e.kind().logic.title(e));
            if (error != null) return error;
        }
        return null;
    }

    /** Ивент внутри другого («Новый снег» включает снегопад): без своих слов в чат и без реакций кота и Живы. */
    static boolean quiet;

    static Started start(MinecraftServer server, EventKind kind, int ticks, CompoundTag data) {
        Component error = conflict(server, kind, data);
        if (error != null) return Started.fail(error);
        ActiveEvent e = EventData.get(server).add(kind, ticks, data);
        if (!quiet) {
            broadcast(server, kind.logic.startMessage(e).copy().withStyle(ChatFormatting.GOLD));
            dev.rezus.vivacore.companion.CatReactions.eventStarted(server, kind);
            dev.rezus.vivacore.zhiva.ZhivaCloseness.eventStarted(server, kind.id);
        }
        syncHud(server);
        VivaCore.LOGGER.info("Viva Core: ивент {} №{} начат, тиков: {}", kind.id, e.id(), ticks);
        return new Started(e, null);
    }

    /** Закончить ивент. Повторный вызов для уже снятого ничего не делает. */
    static void end(MinecraftServer server, ActiveEvent e, EventLogic.End reason) {
        if (!EventData.get(server).remove(e)) return;
        syncHud(server);
        EventRewards.ended(server, e, reason);
        e.kind().logic.onEnd(server, e, reason);
        if (quiet) {
            VivaCore.LOGGER.info("Viva Core: ивент {} №{} закончен вместе с другим", e.kind().id, e.id());
            return;
        }
        broadcast(server, e.kind().logic.endMessage(e, reason).copy()
                .withStyle(reason == EventLogic.End.WON ? ChatFormatting.GREEN : ChatFormatting.YELLOW));
        dev.rezus.vivacore.companion.CatReactions.eventEnded(server, reason);
        if (reason == EventLogic.End.WON) dev.rezus.vivacore.knowledge.Feats.eventWon(server, e, e.kind().logic.where(e));
        VivaCore.LOGGER.info("Viva Core: ивент {} №{} закончен: {}", e.kind().id, e.id(), reason);
        Defence.ended(server, e, reason);
    }

    /** Остановить все ивенты вида (null — вообще все). Сколько остановлено. */
    public static int stop(MinecraftServer server, @Nullable EventKind kind) {
        int n = 0;
        for (ActiveEvent e : EventData.get(server).events()) {
            if (kind != null && e.kind() != kind) continue;
            end(server, e, EventLogic.End.STOPPED);
            n++;
        }
        return n;
    }

    /** Сдвинуть таймеры на ticks вперёд; у кого время вышло — заканчиваются. */
    static void advance(MinecraftServer server, int ticks) {
        EventData data = EventData.get(server);
        for (ActiveEvent e : data.events()) {
            if (e.kind().logic.ownTimer(e)) continue;
            e.setRemaining(e.remaining() - ticks);
            data.setDirty();
            if (e.remaining() <= 0) end(server, e, EventLogic.End.TIME);
        }
    }

    static void broadcast(MinecraftServer server, Component message) {
        server.getPlayerList().broadcastSystemMessage(message, false);
    }

    // ---------------------------------------------------------------- плашки

    /** Что показать игрокам: вид, иконка (сущность босса), осталось и всего. */
    static EventNetwork.Hud hud(MinecraftServer server) {
        List<EventNetwork.Entry> list = new ArrayList<>();
        for (ActiveEvent e : EventData.get(server).events()) {
            list.add(new EventNetwork.Entry(e.kind().id, e.kind().logic.icon(e), e.kind().logic.hudRemaining(e), e.kind().logic.hudTotal(e)));
        }
        return new EventNetwork.Hud(list);
    }

    static void syncHud(MinecraftServer server) {
        EventNetwork.Hud hud = hud(server);
        if (hud.entries().isEmpty() && !hudShown) return;
        hudShown = !hud.entries().isEmpty();
        for (ServerPlayer p : server.getPlayerList().getPlayers()) EventNetwork.send(p, hud);
    }

    /** Вошедшему — сразу текущие плашки. */
    public static void onLogin(net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer p && !EventData.get(p.server).isEmpty()) EventNetwork.send(p, hud(p.server));
    }

    // ---------------------------------------------------------------- события

    public static void onServerTick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        EventData data = EventData.get(server);
        runPending(server, data);
        WeatherEvent.tickSnow(server);
        if (server.getTickCount() % 1200 == 0) NewYearEvent.auto(server);
        StoryEvents.tick(server);
        Defence.tick(server);
        if (data.isEmpty()) return;
        // список — копия: событие, которое только что закончило другое («Новый снег» — свой снегопад), в этом тике уже не идёт
        for (ActiveEvent e : data.events()) if (data.byId(e.id()) != null) e.kind().logic.tick(server, e);
        if (!VivaConfig.eventsPauseWhenEmpty() || dev.rezus.vivacore.builder.Builder.players(server) > 0) advance(server, 1);
        if (server.getTickCount() % VivaConfig.eventsBarInterval() == 0) syncHud(server);
    }

    /** Отложенный запуск пришёл: выполнить команду от имени сервера (ошибки — в лог). */
    private static void runPending(MinecraftServer server, EventData data) {
        if (data.pending().isEmpty()) return;
        long now = server.overworld().getGameTime();
        for (EventData.Pending p : data.pending()) {
            if (p.at() > now) continue;
            data.unschedule(p);
            dev.rezus.vivacore.VivaCore.LOGGER.info("Viva Core: отложенный ивент — {}", p.command());
            // отложено до разделения /viva на категории — старый вид «viva event …»
            String cmd = p.command().startsWith("viva event ") ? "viva admin " + p.command().substring(5) : p.command();
            server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), cmd);
        }
    }

    /** Отложить запуск: Жива заранее предупреждает близких ей игроков. @return скольких предупредила */
    public static int delay(MinecraftServer server, EventKind kind, String args, int minutes) {
        String cmd = "viva admin event start " + kind.id + (args.isBlank() ? "" : " " + args.trim());
        EventData.get(server).schedule(new EventData.Pending(server.overworld().getGameTime() + minutes * 1200L, kind.id, cmd));
        return dev.rezus.vivacore.zhiva.ZhivaCloseness.warn(server, kind.id, minutes);
    }

    /** Ночь проспали — таймеры идут вместе с солнцем: «5 дней» — это 5 рассветов. */
    public static void onSleepFinished(SleepFinishedTimeEvent event) {
        if (!VivaConfig.eventsSleepCounts() || !(event.getLevel() instanceof ServerLevel level) || level.dimension() != Level.OVERWORLD) return;
        long skipped = event.getNewTime() - level.getDayTime();
        if (skipped > 0) advance(level.getServer(), (int) Math.min(skipped, EventText.DAY));
    }

    public static void onServerStopped(ServerStoppedEvent event) {
        hudShown = false;
        WeatherEvent.onServerStopped();
        FullMoonEvent.forced = false;
        NukeEvent.onServerStopped();
        RaidEvent.onServerStopped();
    }
}
