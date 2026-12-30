package dev.rezus.vivacore.events;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

/** Память {@link Defence}: какой шаг, сколько до него осталось и какой ивент его ведёт. Переживает перезапуск. */
final class DefenceData extends SavedData {
    static final String ID = "vivacore_defence";
    private static final SavedData.Factory<DefenceData> FACTORY = new SavedData.Factory<>(DefenceData::new, DefenceData::load, null);

    Defence.Step step = Defence.Step.NONE;
    /** Тиков с игроками в сети до начала шага; считается, пока ивента нет. */
    int left;
    /** Номер ивента шага; 0 — ещё не начат. */
    int event;
    /** Последнюю ракету сбили, а не пережили. */
    boolean downed;

    static DefenceData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(FACTORY, ID);
    }

    void go(Defence.Step next, int ticks) {
        step = next;
        left = Math.max(0, ticks);
        event = 0;
        setDirty();
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putString("step", step.name());
        tag.putInt("left", left);
        tag.putInt("event", event);
        tag.putBoolean("downed", downed);
        return tag;
    }

    static DefenceData load(CompoundTag tag, HolderLookup.Provider registries) {
        DefenceData d = new DefenceData();
        for (Defence.Step s : Defence.Step.values()) if (s.name().equals(tag.getString("step"))) d.step = s;
        d.left = tag.getInt("left");
        d.event = tag.getInt("event");
        d.downed = tag.getBoolean("downed");
        return d;
    }
}
