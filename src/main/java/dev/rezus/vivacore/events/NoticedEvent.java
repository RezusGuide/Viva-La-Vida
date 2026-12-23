package dev.rezus.vivacore.events;

import dev.rezus.vivacore.VivaConfig;
import dev.rezus.vivacore.army.Alarm;
import dev.rezus.vivacore.army.Army;
import dev.rezus.vivacore.army.Waves;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

/**
 * «Фабрика вас заметила» (задача 22, п. 6): тревога лаборатории ОРИОНа на участке игрока держится на уровне
 * events.noticed.alarm, сразу приходит волна (Waves), дальше волны идут сами по тревоге. Только если армия активна
 * (включена и программа не отменена). Номера в «09 Тесты» нет — EventGameTests22.noticed*.
 */
public final class NoticedEvent extends EventLogic {
    static final String WHO = "who", NAME = "name", WAKE = "wake";

    /** Идёт «Фабрика заметила», начатое без оператора: армия действует, даже если выключена. */
    public static boolean wakesArmy(MinecraftServer server) {
        for (ActiveEvent e : EventData.get(server).events()) if (e.kind() == EventKind.NOTICED && e.data().getBoolean(WAKE)) return true;
        return false;
    }

    /** Номер события на машине его волн: кончилось — фабрика потеряла след, машины уходят. */
    static final String TAG = "vivacore:event_noticed";

    public static void mark(MinecraftServer server, net.minecraft.world.entity.Entity machine) {
        ActiveEvent e = EventData.get(server).first(EventKind.NOTICED);
        if (e != null) machine.getPersistentData().putInt(TAG, e.id());
    }

    /** Машина из выгруженного чанка, чьё событие уже кончилось. */
    static boolean staleOnLoad(MinecraftServer server, net.minecraft.world.entity.Entity e) {
        return e.getPersistentData().contains(TAG) && EventData.get(server).byId(e.getPersistentData().getInt(TAG)) == null;
    }

    @Override
    void onEnd(MinecraftServer server, ActiveEvent e, End reason) {
        for (var level : server.getAllLevels()) for (var m : com.google.common.collect.Lists.newArrayList(level.getAllEntities())) {
            if (m != null && m.isAlive() && m.getPersistentData().getInt(TAG) == e.id()) ZombieEvent.vanish(level, m);
        }
    }

    @Nullable
    static Component refuse(MinecraftServer server) {
        return Army.isActive(server) ? null : Component.translatable("vivacore.event.noticed.error.army");
    }

    static EventManager.Started start(MinecraftServer server, ServerPlayer target, int minutes) {
        return start(server, target, minutes, false);
    }

    /** @param wake армия может быть выключена (порог «Фабрика заметила» раньше порога армии) — на время события она активна */
    static EventManager.Started start(MinecraftServer server, ServerPlayer target, int minutes, boolean wake) {
        Component no = wake ? null : refuse(server);
        if (no != null) return EventManager.Started.fail(no);
        CompoundTag data = new CompoundTag();
        data.putUUID(WHO, target.getUUID());
        data.putString(NAME, target.getGameProfile().getName());
        if (wake) data.putBoolean(WAKE, true);
        EventManager.Started s = EventManager.start(server, EventKind.NOTICED, minutes * 1200, data);
        if (s.event() != null) {
            Alarm.set(target.serverLevel(), target.blockPosition(), VivaConfig.noticedAlarm());
            Waves.spawnWave(target, VivaConfig.noticedAlarm());
        }
        return s;
    }

    @Nullable
    static ServerPlayer target(MinecraftServer server, ActiveEvent e) {
        UUID id = e.data().hasUUID(WHO) ? e.data().getUUID(WHO) : null;
        return id == null ? null : server.getPlayerList().getPlayer(id);
    }

    @Override
    Component sameKindConflict(ActiveEvent other, CompoundTag data) {
        return other.data().hasUUID(WHO) && data.hasUUID(WHO) && other.data().getUUID(WHO).equals(data.getUUID(WHO))
                ? super.sameKindConflict(other, data) : null;
    }

    @Override
    void tick(MinecraftServer server, ActiveEvent e) {
        if (server.getTickCount() % 20 != 0) return;
        if (!Army.isActive(server)) {
            EventManager.end(server, e, End.FAILED);
            return;
        }
        ServerPlayer p = target(server, e);
        if (p != null && !p.isSpectator() && Alarm.get(p.serverLevel(), p.blockPosition()) < VivaConfig.noticedAlarm()) {
            Alarm.set(p.serverLevel(), p.blockPosition(), VivaConfig.noticedAlarm());
        }
    }

    @Override
    public Component title(ActiveEvent e) {
        return Component.translatable("vivacore.event.noticed", e.data().getString(NAME));
    }

    @Override
    Component startMessage(ActiveEvent e) {
        return Component.translatable("vivacore.event.noticed.start", e.data().getString(NAME));
    }

    @Override
    Component endMessage(ActiveEvent e, End reason) {
        return Component.translatable(reason == End.FAILED ? "vivacore.event.noticed.end.army" : "vivacore.event.noticed.end",
                e.data().getString(NAME));
    }
}
