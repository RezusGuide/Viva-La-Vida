package dev.rezus.vivacore.events;

import dev.rezus.vivacore.VivaCore;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

/** Идущие ивенты. Хранится в overworld: ивент и его таймер переживают перезапуск сервера. */
public final class EventData extends SavedData {
    public static final String ID = "vivacore_events";
    private static final SavedData.Factory<EventData> FACTORY = new SavedData.Factory<>(EventData::new, EventData::load, null);

    private final List<ActiveEvent> events = new ArrayList<>();
    private int nextId = 1;
    /** Отложенные запуски (задача 19, п. 11): игровое время запуска → команда «viva admin event start …». */
    private final List<Pending> pending = new ArrayList<>();

    /** До какого игрового тика тает снег «Вечного снега» и в тёплых биомах; −1 — не тает. Переживает перезапуск. */
    private long thawUntil = -1;
    /** «Новый снег»: год сезона, в который он уже начинался сам (30.12.2026–02.01.2027 — 2026); -1 — ни разу. */
    int newYearSeason = -1;

    long thawUntil() {
        return thawUntil;
    }

    void setThawUntil(long tick) {
        thawUntil = tick;
        setDirty();
    }

    public record Pending(long at, String kind, String command) {}

    public List<Pending> pending() {
        return List.copyOf(pending);
    }

    void schedule(Pending p) {
        pending.add(p);
        setDirty();
    }

    public void unschedule(Pending p) {
        pending.remove(p);
        setDirty();
    }

    public static EventData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(FACTORY, ID);
    }

    /** Копия списка: во время обхода ивенты могут заканчиваться. */
    public List<ActiveEvent> events() {
        return List.copyOf(events);
    }

    public boolean isEmpty() {
        return events.isEmpty();
    }

    @Nullable
    public ActiveEvent byId(int id) {
        for (ActiveEvent e : events) if (e.id() == id) return e;
        return null;
    }

    @Nullable
    public ActiveEvent first(EventKind kind) {
        for (ActiveEvent e : events) if (e.kind() == kind) return e;
        return null;
    }

    ActiveEvent add(EventKind kind, int ticks, CompoundTag data) {
        ActiveEvent e = new ActiveEvent(nextId++, kind, ticks, ticks, data);
        events.add(e);
        setDirty();
        return e;
    }

    boolean remove(ActiveEvent e) {
        setDirty();
        return events.remove(e);
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putInt("nextId", nextId);
        ListTag list = new ListTag();
        for (ActiveEvent e : events) list.add(e.save());
        tag.put("events", list);
        ListTag later = new ListTag();
        for (Pending p : pending) {
            CompoundTag t = new CompoundTag();
            t.putLong("at", p.at());
            t.putString("kind", p.kind());
            t.putString("command", p.command());
            later.add(t);
        }
        tag.put("pending", later);
        if (thawUntil >= 0) tag.putLong("thawUntil", thawUntil);
        tag.putInt("newYearSeason", newYearSeason);
        return tag;
    }

    static EventData load(CompoundTag tag, HolderLookup.Provider registries) {
        EventData d = new EventData();
        d.nextId = Math.max(1, tag.getInt("nextId"));
        for (Tag t : tag.getList("events", Tag.TAG_COMPOUND)) {
            ActiveEvent e = ActiveEvent.load((CompoundTag) t);
            if (e != null) d.events.add(e);
            else VivaCore.LOGGER.warn("Viva Core: неизвестный ивент в сохранении пропущен: {}", t);
        }
        for (Tag t : tag.getList("pending", Tag.TAG_COMPOUND)) {
            CompoundTag c = (CompoundTag) t;
            d.pending.add(new Pending(c.getLong("at"), c.getString("kind"), c.getString("command")));
        }
        if (tag.contains("thawUntil")) d.thawUntil = tag.getLong("thawUntil");
        d.newYearSeason = tag.contains("newYearSeason") ? tag.getInt("newYearSeason") : -1;
        return d;
    }
}
