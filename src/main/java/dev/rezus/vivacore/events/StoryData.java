package dev.rezus.vivacore.events;

import java.util.LinkedHashSet;
import java.util.Set;
import javax.annotation.Nullable;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

/** Память {@link StoryEvents}: какие «первые разы» были, что отложено, пауза. Переживает перезапуск. */
final class StoryData extends SavedData {
    static final String ID = "vivacore_story_events";
    private static final SavedData.Factory<StoryData> FACTORY = new SavedData.Factory<>(StoryData::new, StoryData::load, null);

    /** Ключи строк таблицы ({@link StoryEvents.Row#key}), чей «первый раз» состоялся. */
    final Set<String> done = new LinkedHashSet<>();
    /** Отложенное событие («boss:yeti») и игровое время старта. */
    @Nullable
    String pending;
    /** Ключ строки, если это «первый раз»; пусто — случайное. */
    String pendingKey = "";
    long pendingAt;
    long lastDay = -1, lastEventDay = -1;
    boolean paused;

    static StoryData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(FACTORY, ID);
    }

    void reset() {
        done.clear();
        pending = null;
        pendingKey = "";
        pendingAt = 0;
        lastDay = lastEventDay = -1;
        paused = false;
        setDirty();
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        for (String s : done) list.add(StringTag.valueOf(s));
        tag.put("done", list);
        if (pending != null) {
            tag.putString("pending", pending);
            tag.putString("pendingKey", pendingKey);
            tag.putLong("pendingAt", pendingAt);
        }
        tag.putLong("lastDay", lastDay);
        tag.putLong("lastEventDay", lastEventDay);
        tag.putBoolean("paused", paused);
        return tag;
    }

    static StoryData load(CompoundTag tag, HolderLookup.Provider registries) {
        StoryData d = new StoryData();
        for (Tag t : tag.getList("done", Tag.TAG_STRING)) d.done.add(t.getAsString());
        if (tag.contains("pending")) {
            d.pending = tag.getString("pending");
            d.pendingKey = tag.getString("pendingKey");
            d.pendingAt = tag.getLong("pendingAt");
        }
        d.lastDay = tag.contains("lastDay") ? tag.getLong("lastDay") : -1;
        d.lastEventDay = tag.contains("lastEventDay") ? tag.getLong("lastEventDay") : -1;
        d.paused = tag.getBoolean("paused");
        return d;
    }
}
