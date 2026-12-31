package dev.rezus.vivacore.planets;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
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
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

/** Что стало с планетами: очки, пройденные пороги, очаги, долги по наградам. Одно хранилище на сервер. */
public final class PlanetData extends SavedData {
    static final String ID = "vivacore_planets";
    private static final Factory<PlanetData> FACTORY = new Factory<>(PlanetData::new, PlanetData::load, null);

    /** NONE — постройки тут не оказалось; SEEN — место есть, очага ещё нет; ALIVE — растёт; BURNT — выжжен, ждёт дела планеты (воздуха, маяка); DONE — всё. */
    public enum Phase { NONE, SEEN, ALIVE, BURNT, DONE }

    public static final class Hearth {
        /** Чанк начала постройки; у очага на поверхности — его собственный. */
        final long key;
        final boolean base;
        BlockPos pos;
        Phase phase = Phase.SEEN;
        /** Живое растущее этого очага. */
        final Set<UUID> alive = new HashSet<>();
        /** Сколько секунд подряд тут держится воздух; не сохраняется. */
        int air;
        /** Сколько секунд подряд никого из alive не нашлось, хотя место загружено; не сохраняется. */
        int missing;
        /** Теплица этой станции уже выросла. */
        boolean garden;
        /** Где стоит маяк; не сохраняется, находим заново. */
        @Nullable
        BlockPos beacon;

        Hearth(long key, boolean base, BlockPos pos) {
            this.key = key;
            this.base = base;
            this.pos = pos;
        }

        public BlockPos pos() {
            return pos;
        }

        public Phase phase() {
            return phase;
        }
    }

    public static final class State {
        double points;
        boolean clean;
        /** Самое низкое заражение, о котором уже сказали; рост считается от него. */
        double told = 100;
        /** Пройденные пороги: награда и слова — один раз. */
        final Set<Integer> passed = new HashSet<>();
        /** Кто заработал здесь хоть очко. */
        final Set<UUID> earned = new HashSet<>();
        /** Кому какие пороги ещё не выданы (не в сети). */
        final Map<UUID, List<Integer>> owed = new HashMap<>();
        final List<Hearth> hearths = new ArrayList<>();
        /** Сколько построек ожило: вернули воздух или удержали маяк. */
        int stations;
        /** Сколько теплиц выросло. */
        int gardens;
        /** Запущенный уничтожитель: где, сколько секунд осталось, кто запустил. Нет — null. */
        @Nullable
        BlockPos breaker;
        int breakerLeft;
        @Nullable
        UUID breakerBy;
        /** Сколько ударов уничтожителя планета уже получила. */
        int strikes;
        /** Пороги Бедствий, которые ещё не убиты. */
        final List<Integer> calamities = new ArrayList<>();

        public double points() {
            return points;
        }

        @Nullable
        Hearth hearth(long key, boolean base) {
            for (Hearth h : hearths) if (h.key == key && h.base == base) return h;
            return null;
        }
    }

    private final Map<String, State> states = new HashMap<>();
    /** О сигнале с неба уже сказали (последняя стадия открыта). */
    boolean signal;
    private static final String SIGNAL = "#signal", ROCKETS = "#rockets";
    /** Где ракеты, из которых кто-то вышел из игры, а другие летят дальше ({@link RocketRiders}). */
    final Map<UUID, CompoundTag> rockets = new HashMap<>();

    static PlanetData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(FACTORY, ID);
    }

    State state(String planet) {
        return states.computeIfAbsent(planet, k -> new State());
    }

    void forget(String planet) {
        states.remove(planet);
        setDirty();
    }

    static PlanetData load(CompoundTag tag, HolderLookup.Provider registries) {
        PlanetData d = new PlanetData();
        d.signal = tag.getBoolean(SIGNAL);
        CompoundTag rockets = tag.getCompound(ROCKETS);
        for (String u : rockets.getAllKeys()) d.rockets.put(UUID.fromString(u), rockets.getCompound(u));
        for (String id : tag.getAllKeys()) {
            if (id.equals(SIGNAL) || id.equals(ROCKETS)) continue;
            CompoundTag t = tag.getCompound(id);
            State s = d.state(id);
            s.points = t.getDouble("points");
            s.clean = t.getBoolean("clean");
            s.told = t.contains("told") ? t.getDouble("told") : 100;
            for (int i : t.getIntArray("passed")) s.passed.add(i);
            for (int i : t.getIntArray("calamities")) s.calamities.add(i);
            s.stations = t.getInt("stations");
            s.gardens = t.getInt("gardens");
            s.strikes = t.getInt("strikes");
            if (t.contains("breaker")) {
                s.breaker = BlockPos.of(t.getLong("breaker"));
                s.breakerLeft = t.getInt("breakerLeft");
                if (t.hasUUID("breakerBy")) s.breakerBy = t.getUUID("breakerBy");
            }
            for (Tag u : t.getList("earned", Tag.TAG_INT_ARRAY)) s.earned.add(NbtUtils.loadUUID(u));
            CompoundTag owed = t.getCompound("owed");
            for (String u : owed.getAllKeys()) {
                List<Integer> list = new ArrayList<>();
                for (int i : owed.getIntArray(u)) list.add(i);
                s.owed.put(UUID.fromString(u), list);
            }
            for (Tag x : t.getList("hearths", Tag.TAG_COMPOUND)) {
                CompoundTag h = (CompoundTag) x;
                Hearth hearth = new Hearth(h.getLong("key"), h.getBoolean("base"), BlockPos.of(h.getLong("pos")));
                hearth.garden = h.getBoolean("garden");
                hearth.phase = Phase.values()[Math.floorMod(h.getInt("phase"), Phase.values().length)];
                for (Tag u : h.getList("alive", Tag.TAG_INT_ARRAY)) hearth.alive.add(NbtUtils.loadUUID(u));
                s.hearths.add(hearth);
            }
        }
        return d;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putBoolean(SIGNAL, signal);
        CompoundTag flown = new CompoundTag();
        rockets.forEach((u, t) -> flown.put(u.toString(), t.copy()));
        tag.put(ROCKETS, flown);
        states.forEach((id, s) -> {
            CompoundTag t = new CompoundTag();
            t.putDouble("points", s.points);
            t.putBoolean("clean", s.clean);
            t.putDouble("told", s.told);
            t.putIntArray("passed", List.copyOf(s.passed));
            t.putIntArray("calamities", List.copyOf(s.calamities));
            t.putInt("stations", s.stations);
            t.putInt("gardens", s.gardens);
            t.putInt("strikes", s.strikes);
            if (s.breaker != null) {
                t.putLong("breaker", s.breaker.asLong());
                t.putInt("breakerLeft", s.breakerLeft);
                if (s.breakerBy != null) t.putUUID("breakerBy", s.breakerBy);
            }
            t.put("earned", uuids(s.earned));
            CompoundTag owed = new CompoundTag();
            s.owed.forEach((u, list) -> owed.putIntArray(u.toString(), list));
            t.put("owed", owed);
            ListTag hearths = new ListTag();
            for (Hearth h : s.hearths) {
                CompoundTag x = new CompoundTag();
                x.putLong("key", h.key);
                x.putBoolean("base", h.base);
                x.putLong("pos", h.pos.asLong());
                x.putInt("phase", h.phase.ordinal());
                x.putBoolean("garden", h.garden);
                x.put("alive", uuids(h.alive));
                hearths.add(x);
            }
            t.put("hearths", hearths);
            tag.put(id, t);
        });
        return tag;
    }

    private static ListTag uuids(Set<UUID> set) {
        ListTag out = new ListTag();
        for (UUID u : set) out.add(NbtUtils.createUUID(u));
        return out;
    }
}
