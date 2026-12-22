package dev.rezus.vivacore.village.npc;

import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.LongArrayTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

/** Кто из жителей живёт в мире: сущность, кровать и до какого времени он дома. Двойников не бывает: чужой uuid мир не пустит. */
final class ResidentData extends SavedData {
    static final String ID = "vivacore_residents";
    /** Ключ домов игроков среди жителей: у жителя такого id не бывает. */
    private static final String HOMES = "@homes", AVOID = "@avoid";
    private static final SavedData.Factory<ResidentData> FACTORY = new SavedData.Factory<>(ResidentData::new, ResidentData::load, null);

    static final class Entry {
        @Nullable
        UUID uuid;
        @Nullable
        BlockPos bed;
        /** Время мира, до которого он сидит дома (сильно досталось); 0 — не сидит. */
        long home;
        /** Р7: живёт в доме этого игрока (кровать — там); null — в деревне. */
        @Nullable
        UUID lodge;
    }

    /** Р7: здесь житель попал в механизм — сюда больше не ходят. */
    final LongOpenHashSet avoid = new LongOpenHashSet();

    final Map<String, Entry> all = new TreeMap<>();
    /** Дома игроков (часть 3.3): чей — дом. */
    final Map<UUID, PlayerHomes.Home> homes = new LinkedHashMap<>();
    @Nullable
    private LongOpenHashSet homeCells;

    /** Все клетки всех домов игроков: маршруты и места их обходят. */
    LongOpenHashSet homeCells() {
        if (homeCells == null) {
            homeCells = new LongOpenHashSet();
            homes.values().forEach(h -> homeCells.addAll(h.cells));
        }
        return homeCells;
    }

    void homesChanged() {
        homeCells = null;
        setDirty();
    }

    static ResidentData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(FACTORY, ID);
    }

    Entry entry(String who) {
        return all.computeIfAbsent(who, k -> new Entry());
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        all.forEach((who, e) -> {
            CompoundTag t = new CompoundTag();
            if (e.uuid != null) t.putUUID("uuid", e.uuid);
            if (e.bed != null) t.putLong("bed", e.bed.asLong());
            t.putLong("home", e.home);
            if (e.lodge != null) t.putUUID("lodge", e.lodge);
            tag.put(who, t);
        });
        CompoundTag hs = new CompoundTag();
        homes.forEach((owner, h) -> {
            CompoundTag t = new CompoundTag();
            t.putLong("door", h.door.asLong());
            t.putLong("outside", h.outside.asLong());
            t.put("cells", new LongArrayTag(h.cells.toLongArray()));
            t.putLong("visit", h.visitDay);
            hs.put(owner.toString(), t);
        });
        tag.put(HOMES, hs);
        if (!avoid.isEmpty()) tag.put(AVOID, new LongArrayTag(avoid.toLongArray()));
        return tag;
    }

    static ResidentData load(CompoundTag tag, HolderLookup.Provider registries) {
        ResidentData d = new ResidentData();
        d.avoid.addAll(it.unimi.dsi.fastutil.longs.LongArrayList.wrap(tag.getLongArray(AVOID)));
        CompoundTag hs = tag.getCompound(HOMES);
        for (String owner : hs.getAllKeys()) {
            CompoundTag t = hs.getCompound(owner);
            PlayerHomes.Home h = new PlayerHomes.Home(UUID.fromString(owner), BlockPos.of(t.getLong("door")), BlockPos.of(t.getLong("outside")),
                    new LongOpenHashSet(t.getLongArray("cells")));
            h.visitDay = t.getLong("visit");
            d.homes.put(h.owner, h);
        }
        for (String who : tag.getAllKeys()) {
            if (who.equals(HOMES) || who.equals(AVOID)) continue;
            CompoundTag t = tag.getCompound(who);
            Entry e = d.entry(who);
            if (t.hasUUID("uuid")) e.uuid = t.getUUID("uuid");
            if (t.contains("bed")) e.bed = BlockPos.of(t.getLong("bed"));
            e.home = t.getLong("home");
            if (t.hasUUID("lodge")) e.lodge = t.getUUID("lodge");
        }
        return d;
    }
}
