package dev.rezus.vivacore.events;

import javax.annotation.Nullable;
import net.minecraft.nbt.CompoundTag;

/** Один идущий ивент: вид, таймер в тиках и свои данные вида (место босса, номер рейда, остаток ночей). */
public final class ActiveEvent {
    private final int id;
    private final EventKind kind;
    private int total;
    private int remaining;
    private final CompoundTag data;

    ActiveEvent(int id, EventKind kind, int total, int remaining, CompoundTag data) {
        this.id = id;
        this.kind = kind;
        this.total = Math.max(1, total);
        this.remaining = remaining;
        this.data = data;
    }

    public int id() { return id; }
    public EventKind kind() { return kind; }
    /** Полная длительность, тики. */
    public int total() { return total; }
    /** Осталось, тики. */
    public int remaining() { return remaining; }
    /** Данные вида; после изменения — EventData.setDirty(). */
    public CompoundTag data() { return data; }

    /** Новая полная длительность (ядерный удар: после взрыва полоса — время радиации). */
    void setTotal(int ticks) {
        total = Math.max(1, ticks);
    }

    void setRemaining(int ticks) {
        remaining = Math.max(0, ticks);
    }

    CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        tag.putInt("id", id);
        tag.putString("kind", kind.id);
        tag.putInt("total", total);
        tag.putInt("remaining", remaining);
        tag.put("data", data.copy());
        return tag;
    }

    /** null — вид неизвестен (сохранение из другой версии мода): такой ивент пропускается. */
    @Nullable
    static ActiveEvent load(CompoundTag tag) {
        EventKind kind = EventKind.byId(tag.getString("kind"));
        if (kind == null) return null;
        return new ActiveEvent(tag.getInt("id"), kind, tag.getInt("total"), tag.getInt("remaining"), tag.getCompound("data"));
    }
}
