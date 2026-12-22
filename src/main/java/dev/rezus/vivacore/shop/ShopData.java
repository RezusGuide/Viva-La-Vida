package dev.rezus.vivacore.shop;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

/** Автоматы магазина (позиция в верхнем мире → номер строки конфига) и сделки игроков за текущий день. */
public final class ShopData extends SavedData {
    public static final String ID = "vivacore_shop";
    private static final SavedData.Factory<ShopData> FACTORY = new SavedData.Factory<>(ShopData::new, ShopData::load, null);

    final Map<BlockPos, Integer> vendors = new HashMap<>();
    /** Лавка одним блоком (21.12); null — не поставлена. */
    @javax.annotation.Nullable
    BlockPos stall;
    /** Прилавок перенесли на стройку лавки (Р4), печати ещё нет: где он стоял и куда смотрел (отменят — вернём). */
    boolean moved;
    @javax.annotation.Nullable
    BlockPos was;
    int wasFacing;
    /** Сделки за день: игрок → номер строки → сколько. */
    final Map<UUID, Map<Integer, Integer>> used = new HashMap<>();
    long day = -1;

    public static ShopData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(FACTORY, ID);
    }

    public Map<BlockPos, Integer> vendors() {
        return Map.copyOf(vendors);
    }

    void put(BlockPos pos, int entry) {
        vendors.put(pos.immutable(), entry);
        setDirty();
    }

    List<BlockPos> clear() {
        List<BlockPos> list = new ArrayList<>(vendors.keySet());
        vendors.clear();
        setDirty();
        return list;
    }

    /** Сделок игрока по строке сегодня; новый день — счёт с нуля. */
    int used(UUID player, int entry, long today) {
        if (today != day) {
            used.clear();
            day = today;
            setDirty();
        }
        return used.getOrDefault(player, Map.of()).getOrDefault(entry, 0);
    }

    void add(UUID player, int entry, int deals) {
        used.computeIfAbsent(player, k -> new HashMap<>()).merge(entry, deals, Integer::sum);
        setDirty();
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        vendors.forEach((pos, entry) -> {
            CompoundTag t = new CompoundTag();
            t.put("pos", NbtUtils.writeBlockPos(pos));
            t.putInt("entry", entry);
            list.add(t);
        });
        tag.put("vendors", list);
        tag.putLong("day", day);
        if (stall != null) tag.putLong("stall", stall.asLong());
        if (moved) {
            CompoundTag m = new CompoundTag();
            if (was != null) m.putLong("was", was.asLong());
            m.putInt("facing", wasFacing);
            tag.put("moved", m);
        }
        CompoundTag u = new CompoundTag();
        used.forEach((id, m) -> {
            CompoundTag t = new CompoundTag();
            m.forEach((k, v) -> t.putInt(Integer.toString(k), v));
            u.put(id.toString(), t);
        });
        tag.put("used", u);
        return tag;
    }

    static ShopData load(CompoundTag tag, HolderLookup.Provider registries) {
        ShopData d = new ShopData();
        for (Tag t : tag.getList("vendors", Tag.TAG_COMPOUND)) {
            CompoundTag c = (CompoundTag) t;
            NbtUtils.readBlockPos(c, "pos").ifPresent(pos -> d.vendors.put(pos, c.getInt("entry")));
        }
        d.day = tag.getLong("day");
        if (tag.contains("stall")) d.stall = BlockPos.of(tag.getLong("stall"));
        if (tag.contains("moved")) {
            CompoundTag m = tag.getCompound("moved");
            d.moved = true;
            if (m.contains("was")) d.was = BlockPos.of(m.getLong("was"));
            d.wasFacing = m.getInt("facing");
        }
        CompoundTag u = tag.getCompound("used");
        for (String id : u.getAllKeys()) {
            Map<Integer, Integer> m = new HashMap<>();
            CompoundTag t = u.getCompound(id);
            for (String k : t.getAllKeys()) m.put(Integer.parseInt(k), t.getInt(k));
            d.used.put(UUID.fromString(id), m);
        }
        return d;
    }
}
