package dev.rezus.vivacore.orders;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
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
        return d;
    }
}
