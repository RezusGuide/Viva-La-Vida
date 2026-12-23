package dev.rezus.vivacore.orders;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

/** Заказы на сегодня (одни на весь сервер) и точки доставки, поставленные оператором. */
public final class OrdersData extends SavedData {
    public static final String ID = "vivacore_orders";
    private static final SavedData.Factory<OrdersData> FACTORY = new SavedData.Factory<>(OrdersData::new, OrdersData::load, null);

    long day = -1;
    /** Растёт с каждым новым набором: прогресс игрока относится к одному набору. */
    int roll;
    List<String> today = List.of();
    final Map<String, BlockPos> points = new HashMap<>();
    /** Общая доска: кто сдал заказ сегодняшнего набора (id → игрок, имя для «сдал <ник>»). Новый набор — пусто. */
    final Map<String, java.util.UUID> doneBy = new HashMap<>();
    final Map<String, String> doneName = new HashMap<>();
    /** Дальние посылки, которые уже взяли: живут несколько дней и переживают новый набор (id → посылка). */
    final Map<String, Far> far = new LinkedHashMap<>();

    /** Кто и в какой день отнёс дальнюю посылку. */
    record Done(String name, long day) {}

    /** Дальняя посылка в пути. Отнесённая остаётся в списке до срока: второй, кто её несёт, узнает, кто успел раньше. */
    static final class Far {
        /** Первый день, когда её уже не ждут. */
        long until;
        /** Набор, в котором её взяли: по нему узнаём свои посылки. */
        final int roll;
        final Set<UUID> taken = new HashSet<>();
        final Map<UUID, Done> done = new LinkedHashMap<>();

        Far(long until, int roll) {
            this.until = until;
            this.roll = roll;
        }

        /** Чем закончилось для этого игрока: на общей доске — первый, кто отнёс, иначе — только он сам. null — ещё ждут. */
        @Nullable
        Done closed(@Nullable UUID who, boolean shared) {
            return shared ? done.values().stream().findFirst().orElse(null) : who == null ? null : done.get(who);
        }

        /** На доске: ещё ждут или отнесли сегодня. */
        boolean shown(@Nullable UUID who, boolean shared, long day) {
            Done d = closed(who, shared);
            return d == null || d.day() == day;
        }
    }

    public static OrdersData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(FACTORY, ID);
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putLong("day", day);
        tag.putInt("roll", roll);
        ListTag list = new ListTag();
        today.forEach(s -> list.add(StringTag.valueOf(s)));
        tag.put("today", list);
        CompoundTag p = new CompoundTag();
        points.forEach((name, pos) -> p.putLong(name, pos.asLong()));
        tag.put("points", p);
        ListTag done = new ListTag();
        doneBy.forEach((id, who) -> {
            CompoundTag t = new CompoundTag();
            t.putString("id", id);
            t.putUUID("by", who);
            t.putString("name", doneName.getOrDefault(id, ""));
            done.add(t);
        });
        tag.put("doneBy", done);
        ListTag far = new ListTag();
        this.far.forEach((id, f) -> {
            CompoundTag t = new CompoundTag();
            t.putString("id", id);
            t.putLong("until", f.until);
            t.putInt("roll", f.roll);
            ListTag taken = new ListTag();
            f.taken.forEach(u -> taken.add(NbtUtils.createUUID(u)));
            t.put("taken", taken);
            ListTag by = new ListTag();
            f.done.forEach((who, x) -> {
                CompoundTag c = new CompoundTag();
                c.putUUID("by", who);
                c.putString("name", x.name());
                c.putLong("day", x.day());
                by.add(c);
            });
            t.put("done", by);
            far.add(t);
        });
        tag.put("far", far);
        return tag;
    }

    static OrdersData load(CompoundTag tag, HolderLookup.Provider registries) {
        OrdersData d = new OrdersData();
        d.day = tag.getLong("day");
        d.roll = tag.getInt("roll");
        List<String> list = new ArrayList<>();
        for (Tag t : tag.getList("today", Tag.TAG_STRING)) list.add(t.getAsString());
        d.today = List.copyOf(list);
        CompoundTag p = tag.getCompound("points");
        for (String k : p.getAllKeys()) d.points.put(k, BlockPos.of(p.getLong(k)));
        for (Tag t : tag.getList("doneBy", Tag.TAG_COMPOUND)) {
            CompoundTag c = (CompoundTag) t;
            if (!c.hasUUID("by")) continue;
            d.doneBy.put(c.getString("id"), c.getUUID("by"));
            d.doneName.put(c.getString("id"), c.getString("name"));
        }
        for (Tag t : tag.getList("far", Tag.TAG_COMPOUND)) {
            CompoundTag c = (CompoundTag) t;
            Far f = new Far(c.getLong("until"), c.getInt("roll"));
            for (Tag u : c.getList("taken", Tag.TAG_INT_ARRAY)) f.taken.add(NbtUtils.loadUUID(u));
            for (Tag x : c.getList("done", Tag.TAG_COMPOUND)) {
                CompoundTag b = (CompoundTag) x;
                if (b.hasUUID("by")) f.done.put(b.getUUID("by"), new Done(b.getString("name"), b.getLong("day")));
            }
            d.far.put(c.getString("id"), f);
        }
        return d;
    }
}
