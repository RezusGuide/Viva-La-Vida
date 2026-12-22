package dev.rezus.vivacore.village.npc;

import dev.rezus.vivacore.home.HomeData;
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
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

/** Кто из жителей живёт в мире: сущность, кровать и до какого времени он дома. Двойников не бывает: чужой uuid мир не пустит. */
final class ResidentData extends SavedData {
    static final String ID = "vivacore_residents";
    /** Дома игроков лежали здесь до Р2 (теперь — {@link HomeData}): у жителя такого id не бывает. */
    private static final String HOMES = "@homes", AVOID = "@avoid", INVITE = "@invite";
    private static final SavedData.Factory<ResidentData> FACTORY = new SavedData.Factory<>(ResidentData::new, ResidentData::load, null);

    static final class Entry {
        @Nullable
        UUID uuid;
        @Nullable
        BlockPos bed;
        /** Время мира, до которого он сидит дома (сильно досталось); 0 — не сидит. */
        long home;
        /** Р7: живёт в этом доме ({@link HomeData.Home#id}, кровать — там); 0 — в деревне. */
        int lodge;
        /** То же из записей до Р2: у какого игрока. */
        @Nullable
        private UUID host;
    }

    /** Р7: здесь житель попал в механизм — сюда больше не ходят. */
    final LongOpenHashSet avoid = new LongOpenHashSet();

    final Map<String, Entry> all = new TreeMap<>();
    /** Р5: новые жители, которые уже пришли. */
    final java.util.Set<String> came = new java.util.TreeSet<>();
    /** Р5: день последнего утра, когда смотрели, не прийти ли новичку; -1 — ещё ни разу. */
    long morning = -1;
    /** Р5: переезды к игрокам и обратно, назначенные на вечер. */
    final Map<String, Moves.Move> moves = new TreeMap<>();
    /** Р5: в какой день игрок последний раз кого-то переселял (один переезд на игрока за день). */
    final Map<UUID, Long> movedOn = new LinkedHashMap<>();
    /** Р5: хоть один игрок побывал в Незере — могут приходить гости из красной земли. */
    boolean nether;
    /** Отметки домов, записанные до Р2: чей — дом. Переезжают в {@link HomeData} при первом обращении. */
    private final Map<UUID, PlayerHomes.Home> old = new LinkedHashMap<>();
    private boolean moved = true;

    static ResidentData get(MinecraftServer server) {
        ResidentData d = server.overworld().getDataStorage().computeIfAbsent(FACTORY, ID);
        if (!d.moved) d.move(HomeData.get(server));
        return d;
    }

    /** Старые отметки — в общую запись; жилец остаётся в том же доме. */
    void move(HomeData homes) {
        moved = true;
        Map<UUID, Integer> ids = new LinkedHashMap<>();
        old.forEach((owner, walls) -> ids.put(owner, homes.adopt(owner, walls)));
        for (Entry e : all.values()) {
            if (e.host != null) e.lodge = ids.getOrDefault(e.host, 0);
            e.host = null;
        }
        dev.rezus.vivacore.VivaCore.LOGGER.info("Viva Core: отметок домов перенесено в общую запись: {}", old.size());
        old.clear();
        setDirty();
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
            if (e.host != null) t.putUUID("lodge", e.host);
            else if (e.lodge != 0) t.putInt("lodge", e.lodge);
            tag.put(who, t);
        });
        if (!old.isEmpty()) {
            CompoundTag hs = new CompoundTag();
            old.forEach((owner, h) -> hs.put(owner.toString(), h.save()));
            tag.put(HOMES, hs);
        }
        if (!avoid.isEmpty()) tag.put(AVOID, new LongArrayTag(avoid.toLongArray()));
        CompoundTag inv = new CompoundTag();
        inv.putLong("morning", morning);
        CompoundTag mv = new CompoundTag();
        moves.forEach((who, m) -> {
            CompoundTag t = new CompoundTag();
            t.putInt("home", m.home());
            if (m.bed() != null) t.putLong("bed", m.bed().asLong());
            t.putUUID("by", m.by());
            t.putLong("day", m.day());
            mv.put(who, t);
        });
        inv.put("moves", mv);
        CompoundTag days = new CompoundTag();
        movedOn.forEach((p, day) -> days.putLong(p.toString(), day));
        inv.put("moved", days);
        net.minecraft.nbt.ListTag came = new net.minecraft.nbt.ListTag();
        for (String w : this.came) came.add(net.minecraft.nbt.StringTag.valueOf(w));
        inv.put("came", came);
        inv.putBoolean("nether", nether);
        tag.put(INVITE, inv);
        return tag;
    }

    static ResidentData load(CompoundTag tag, HolderLookup.Provider registries) {
        ResidentData d = new ResidentData();
        d.avoid.addAll(it.unimi.dsi.fastutil.longs.LongArrayList.wrap(tag.getLongArray(AVOID)));
        CompoundTag hs = tag.getCompound(HOMES);
        for (String owner : hs.getAllKeys()) d.old.put(UUID.fromString(owner), PlayerHomes.Home.load(hs.getCompound(owner)));
        d.moved = d.old.isEmpty();
        if (tag.contains(INVITE)) {
            CompoundTag inv = tag.getCompound(INVITE);
            d.morning = inv.contains("morning") ? inv.getLong("morning") : -1;
            CompoundTag mv = inv.getCompound("moves");
            for (String who : mv.getAllKeys()) {
                CompoundTag t = mv.getCompound(who);
                d.moves.put(who, new Moves.Move(t.getInt("home"), t.contains("bed") ? BlockPos.of(t.getLong("bed")) : null, t.getUUID("by"), t.getLong("day")));
            }
            CompoundTag days = inv.getCompound("moved");
            for (String p : days.getAllKeys()) d.movedOn.put(UUID.fromString(p), days.getLong(p));
            d.nether = inv.getBoolean("nether");
            for (net.minecraft.nbt.Tag w : inv.getList("came", Tag.TAG_STRING)) d.came.add(w.getAsString());
        }
        for (String who : tag.getAllKeys()) {
            if (who.equals(HOMES) || who.equals(AVOID) || who.equals(INVITE)) continue;
            CompoundTag t = tag.getCompound(who);
            Entry e = d.entry(who);
            if (t.hasUUID("uuid")) e.uuid = t.getUUID("uuid");
            if (t.contains("bed")) e.bed = BlockPos.of(t.getLong("bed"));
            e.home = t.getLong("home");
            if (t.contains("lodge", Tag.TAG_INT)) e.lodge = t.getInt("lodge");
            else if (t.hasUUID("lodge")) {
                e.host = t.getUUID("lodge");
                d.moved = false;
            }
        }
        return d;
    }
}
