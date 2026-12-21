package dev.rezus.vivacore.village.npc;

import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

/** Кто из жителей живёт в мире: сущность, кровать и до какого времени он дома. Двойников не бывает: чужой uuid мир не пустит. */
final class ResidentData extends SavedData {
    static final String ID = "vivacore_residents";
    private static final SavedData.Factory<ResidentData> FACTORY = new SavedData.Factory<>(ResidentData::new, ResidentData::load, null);

    static final class Entry {
        @Nullable
        UUID uuid;
        @Nullable
        BlockPos bed;
        /** Время мира, до которого он сидит дома (сильно досталось); 0 — не сидит. */
        long home;
    }

    final Map<String, Entry> all = new TreeMap<>();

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
            tag.put(who, t);
        });
        return tag;
    }

    static ResidentData load(CompoundTag tag, HolderLookup.Provider registries) {
        ResidentData d = new ResidentData();
        for (String who : tag.getAllKeys()) {
            CompoundTag t = tag.getCompound(who);
            Entry e = d.entry(who);
            if (t.hasUUID("uuid")) e.uuid = t.getUUID("uuid");
            if (t.contains("bed")) e.bed = BlockPos.of(t.getLong("bed"));
            e.home = t.getLong("home");
        }
        return d;
    }
}
