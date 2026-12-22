package dev.rezus.vivacore.project;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.saveddata.SavedData;

/** Прогресс «Пускового комплекса»: один на сервер, терминалов может быть несколько. */
public final class ProjectData extends SavedData {
    public static final String ID = "vivacore_project";
    private static final SavedData.Factory<ProjectData> FACTORY = new SavedData.Factory<>(ProjectData::new, ProjectData::load, null);

    /** Вклад игрока: доли строк в тысячных и монеты за день. */
    static final class Person {
        String name = "";
        int permille, coins;
        long day = -1;
    }

    /** «фаза/предмет» → сдано. */
    final Map<String, Integer> have = new HashMap<>();
    final Map<UUID, Person> people = new HashMap<>();
    int automatic;
    boolean launched;
    /** Последний открытый терминал — над ним салют. */
    @Nullable
    BlockPos terminal;

    public static ProjectData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(FACTORY, ID);
    }

    private static String key(Project.Need n) {
        return n.phase() + "/" + n.item();
    }

    int have(Project.Need n) {
        return Math.min(n.count(), have.getOrDefault(key(n), 0));
    }

    void add(Project.Need n, int count) {
        have.put(key(n), have(n) + count);
        setDirty();
    }

    /** Для команды оператора: строка собрана. */
    void fill(Project.Need n) {
        have.put(key(n), n.count());
        setDirty();
    }

    Person person(ServerPlayer p) {
        Person x = people.computeIfAbsent(p.getUUID(), k -> new Person());
        x.name = p.getGameProfile().getName();
        return x;
    }

    void reset() {
        have.clear();
        people.clear();
        automatic = 0;
        launched = false;
        setDirty();
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        CompoundTag h = new CompoundTag();
        have.forEach(h::putInt);
        tag.put("have", h);
        CompoundTag ps = new CompoundTag();
        people.forEach((id, p) -> {
            CompoundTag t = new CompoundTag();
            t.putString("name", p.name);
            t.putInt("permille", p.permille);
            t.putInt("coins", p.coins);
            t.putLong("day", p.day);
            ps.put(id.toString(), t);
        });
        tag.put("people", ps);
        tag.putInt("automatic", automatic);
        tag.putBoolean("launched", launched);
        if (terminal != null) tag.putLong("terminal", terminal.asLong());
        return tag;
    }

    public static ProjectData load(CompoundTag tag, HolderLookup.Provider registries) {
        ProjectData d = new ProjectData();
        CompoundTag h = tag.getCompound("have"), ps = tag.getCompound("people");
        for (String k : h.getAllKeys()) d.have.put(k, h.getInt(k));
        for (String k : ps.getAllKeys()) {
            CompoundTag t = ps.getCompound(k);
            Person p = new Person();
            p.name = t.getString("name");
            p.permille = t.getInt("permille");
            p.coins = t.getInt("coins");
            p.day = t.getLong("day");
            d.people.put(UUID.fromString(k), p);
        }
        d.automatic = tag.getInt("automatic");
        d.launched = tag.getBoolean("launched");
        if (tag.contains("terminal")) d.terminal = BlockPos.of(tag.getLong("terminal"));
        return d;
    }
}
