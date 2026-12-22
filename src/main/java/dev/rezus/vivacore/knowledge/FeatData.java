package dev.rezus.vivacore.knowledge;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

/** Общие подвиги ({@code shared}): один счёт на сервер и кто в нём участвовал — подвиг получат все они, даже войдя позже. */
final class FeatData extends SavedData {
    static final String ID = "vivacore_feats";
    private static final SavedData.Factory<FeatData> FACTORY = new SavedData.Factory<>(FeatData::new, FeatData::load, null);

    private final Map<String, Integer> count = new HashMap<>();
    private final Map<String, Set<UUID>> who = new HashMap<>();

    static FeatData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(FACTORY, ID);
    }

    void add(String feat, Set<UUID> players) {
        count.merge(feat, 1, Integer::sum);
        who.computeIfAbsent(feat, x -> new HashSet<>()).addAll(players);
        setDirty();
    }

    int count(String feat) {
        return count.getOrDefault(feat, 0);
    }

    boolean took(String feat, UUID player) {
        return who.getOrDefault(feat, Set.of()).contains(player);
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        count.forEach((id, n) -> {
            CompoundTag t = new CompoundTag();
            t.putInt("count", n);
            ListTag list = new ListTag();
            for (UUID u : who.getOrDefault(id, Set.of())) list.add(NbtUtils.createUUID(u));
            t.put("who", list);
            tag.put(id, t);
        });
        return tag;
    }

    static FeatData load(CompoundTag tag, HolderLookup.Provider registries) {
        FeatData d = new FeatData();
        for (String id : tag.getAllKeys()) {
            CompoundTag t = tag.getCompound(id);
            d.count.put(id, t.getInt("count"));
            Set<UUID> set = new HashSet<>();
            for (Tag u : t.getList("who", Tag.TAG_INT_ARRAY)) set.add(NbtUtils.loadUUID(u));
            d.who.put(id, set);
        }
        return d;
    }
}
