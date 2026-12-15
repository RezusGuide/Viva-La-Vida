package dev.rezus.vivacore.events;

import dev.rezus.vivacore.VivaConfig;
import dev.rezus.vivacore.VivaCore;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.event.level.SleepFinishedTimeEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** Запуск, таймер, полосы босса и сообщения ивентов. Числа — конфиг events.*. */
public final class EventManager {
    private EventManager() {}

    /** Итог запуска: ивент или причина отказа. */
    public record Started(@Nullable ActiveEvent event, @Nullable Component error) {
        static Started fail(Component error) {
            return new Started(null, error);
        }
    }

    /** Полосы по id ивента. Не сохраняются: после перезапуска строятся заново. */
    private static final Map<Integer, ServerBossEvent> BARS = new HashMap<>();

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

    static Started start(MinecraftServer server, EventKind kind, int ticks, CompoundTag data) {
        Component error = conflict(server, kind, data);
        if (error != null) return Started.fail(error);
        ActiveEvent e = EventData.get(server).add(kind, ticks, data);
        broadcast(server, kind.logic.startMessage(e).copy().withStyle(ChatFormatting.GOLD));
        syncBar(server, e);
        VivaCore.LOGGER.info("Viva Core: ивент {} №{} начат, тиков: {}", kind.id, e.id(), ticks);
        return new Started(e, null);
    }

    /** Закончить ивент. Повторный вызов для уже снятого ничего не делает. */
    static void end(MinecraftServer server, ActiveEvent e, EventLogic.End reason) {
        if (!EventData.get(server).remove(e)) return;
        ServerBossEvent bar = BARS.remove(e.id());
        if (bar != null) bar.removeAllPlayers();
        e.kind().logic.onEnd(server, e, reason);
        broadcast(server, e.kind().logic.endMessage(e, reason).copy()
                .withStyle(reason == EventLogic.End.WON ? ChatFormatting.GREEN : ChatFormatting.YELLOW));
        VivaCore.LOGGER.info("Viva Core: ивент {} №{} закончен: {}", e.kind().id, e.id(), reason);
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
            if (e.kind().logic.ownTimer()) continue;
            e.setRemaining(e.remaining() - ticks);
            data.setDirty();
            if (e.remaining() <= 0) end(server, e, EventLogic.End.TIME);
        }
    }

    static void broadcast(MinecraftServer server, Component message) {
        server.getPlayerList().broadcastSystemMessage(message, false);
    }

    // ---------------------------------------------------------------- полосы

    static Component barName(ActiveEvent e) {
        return Component.translatable("vivacore.event.bar", e.kind().logic.title(e), e.kind().logic.remainingText(e));
    }

    /** Полоса ивента у всех, кто на сервере. После смерти игрок — новый объект, поэтому состав сверяется по объектам. */
    private static void syncBar(MinecraftServer server, ActiveEvent e) {
        ServerBossEvent bar = BARS.computeIfAbsent(e.id(), id ->
                new ServerBossEvent(barName(e), e.kind().color, BossEvent.BossBarOverlay.PROGRESS));
        bar.setName(barName(e));
        bar.setProgress(Mth.clamp((float) e.remaining() / e.total(), 0f, 1f));
        List<ServerPlayer> online = server.getPlayerList().getPlayers();
        for (ServerPlayer p : List.copyOf(bar.getPlayers())) if (!online.contains(p)) bar.removePlayer(p);
        for (ServerPlayer p : online) if (!bar.getPlayers().contains(p)) bar.addPlayer(p);
    }

    /** Для тестов. */
    @Nullable
    static ServerBossEvent bar(ActiveEvent e) {
        return BARS.get(e.id());
    }

    // ---------------------------------------------------------------- события

    public static void onServerTick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        EventData data = EventData.get(server);
        if (data.isEmpty()) return;
        for (ActiveEvent e : data.events()) e.kind().logic.tick(server, e);
        if (!VivaConfig.eventsPauseWhenEmpty() || server.getPlayerCount() > 0) advance(server, 1);
        if (server.getTickCount() % VivaConfig.eventsBarInterval() == 0) {
            for (ActiveEvent e : data.events()) syncBar(server, e);
        }
    }

    /** Ночь проспали — таймеры идут вместе с солнцем: «5 дней» — это 5 рассветов. */
    public static void onSleepFinished(SleepFinishedTimeEvent event) {
        if (!VivaConfig.eventsSleepCounts() || !(event.getLevel() instanceof ServerLevel level) || level.dimension() != Level.OVERWORLD) return;
        long skipped = event.getNewTime() - level.getDayTime();
        if (skipped > 0) advance(level.getServer(), (int) Math.min(skipped, EventText.DAY));
    }

    public static void onServerStopped(ServerStoppedEvent event) {
        BARS.clear();
    }
}
