package dev.rezus.vivacore.village;

import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.LongArrayTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * Репутация в деревне и всё, что для неё помнит мир: значения игроков, здания и дорожки деревни (разметка оператора),
 * кто какой блок поставил в деревне, подарки деревне и подарки «в переноске». Офлайн-игроки тоже здесь. См. {@link Reputation}.
 */
public final class ReputationData extends SavedData {
    public static final String ID = "vivacore_reputation";
    private static final SavedData.Factory<ReputationData> FACTORY = new SavedData.Factory<>(ReputationData::new, ReputationData::load, null);

    /** Подарок деревне: кто поставил и что. */
    public record Gift(UUID owner, String block) {}

    /** Свой подарок убран: поставить такой же блок в деревне до игрового времени deadline. */
    public record Moving(UUID owner, String block, long deadline) {}

    final Map<UUID, Integer> value = new HashMap<>();
    /** Игровой день, до которого начислен ежедневный плюс; последняя молния; первый заход в деревню; угощения старосте. */
    final Map<UUID, Long> day = new HashMap<>(), lightning = new HashMap<>(), visit = new HashMap<>(), fishDay = new HashMap<>();
    final Map<UUID, Integer> fishCount = new HashMap<>();
    /** Предел репутации за заказы (reputation.orderPerDay): день счёта и сколько уже набрано. */
    final Map<UUID, Long> orderDay = new HashMap<>();
    final Map<UUID, Integer> orderPoints = new HashMap<>();
    /** Падали до «Изгоя» и ещё не поднялись до reputation.magicRestore. */
    final Set<UUID> magicBlocked = new HashSet<>();
    /** Кража из банка: до этого дня (не включая) репутация не растёт. */
    final Map<UUID, Long> frozen = new HashMap<>();
    /** Здание → его коробки (несколько с одним именем — одно здание). */
    final Map<String, List<BoundingBox>> buildings = new LinkedHashMap<>();
    /** Здание → зачем оно и кто в нём живёт (Д1, часть 3.2, см. {@link Marks}). Нет записи — тип не задан. */
    final Map<String, Marks.Kind> kinds = new LinkedHashMap<>();
    final Map<String, List<String>> homes = new LinkedHashMap<>();
    final LongOpenHashSet paths = new LongOpenHashSet();
    final Map<Long, UUID> placed = new HashMap<>();
    final Map<Long, Gift> gifts = new HashMap<>();
    final List<Moving> moving = new ArrayList<>();

    public static ReputationData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(FACTORY, ID);
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag players = new ListTag();
        Set<UUID> all = new HashSet<>(value.keySet());
        all.addAll(day.keySet());
        for (UUID id : all) {
            CompoundTag p = new CompoundTag();
            p.putUUID("id", id);
            if (value.containsKey(id)) p.putInt("v", value.get(id));
            putLong(p, "day", day.get(id));
            putLong(p, "lightning", lightning.get(id));
            putLong(p, "visit", visit.get(id));
            putLong(p, "fishDay", fishDay.get(id));
            putLong(p, "frozen", frozen.get(id));
            p.putInt("fish", fishCount.getOrDefault(id, 0));
            putLong(p, "orderDay", orderDay.get(id));
            p.putInt("orderPts", orderPoints.getOrDefault(id, 0));
            p.putBoolean("magicBlocked", magicBlocked.contains(id));
            players.add(p);
        }
        tag.put("players", players);
        ListTag b = new ListTag();
        buildings.forEach((name, boxes) -> {
            for (BoundingBox x : boxes) {
                CompoundTag t = new CompoundTag();
                t.putString("name", name);
                t.putIntArray("box", new int[]{x.minX(), x.minY(), x.minZ(), x.maxX(), x.maxY(), x.maxZ()});
                b.add(t);
            }
        });
        tag.put("buildings", b);
        CompoundTag k = new CompoundTag(), hm = new CompoundTag();
        kinds.forEach((name, kind) -> k.putString(name, kind.id()));
        homes.forEach((name, who) -> hm.putString(name, String.join(" ", who)));
        tag.put("kinds", k);
        tag.put("homes", hm);
        tag.put("paths", new LongArrayTag(paths.toLongArray()));
        ListTag pl = new ListTag();
        placed.forEach((pos, who) -> {
            CompoundTag t = new CompoundTag();
            t.putLong("pos", pos);
            t.putUUID("who", who);
            pl.add(t);
        });
        tag.put("placed", pl);
        ListTag g = new ListTag();
        gifts.forEach((pos, gift) -> {
            CompoundTag t = new CompoundTag();
            t.putLong("pos", pos);
            t.putUUID("who", gift.owner());
            t.putString("block", gift.block());
            g.add(t);
        });
        tag.put("gifts", g);
        ListTag m = new ListTag();
        for (Moving x : moving) {
            CompoundTag t = new CompoundTag();
            t.putUUID("who", x.owner());
            t.putString("block", x.block());
            t.putLong("deadline", x.deadline());
            m.add(t);
        }
        tag.put("moving", m);
        return tag;
    }

    private static void putLong(CompoundTag t, String key, Long v) {
        if (v != null) t.putLong(key, v);
    }

    static ReputationData load(CompoundTag tag, HolderLookup.Provider registries) {
        ReputationData d = new ReputationData();
        for (Tag x : tag.getList("players", Tag.TAG_COMPOUND)) {
            CompoundTag p = (CompoundTag) x;
            if (!p.hasUUID("id")) continue;
            UUID id = p.getUUID("id");
            if (p.contains("v")) d.value.put(id, p.getInt("v"));
            if (p.contains("day")) d.day.put(id, p.getLong("day"));
            if (p.contains("lightning")) d.lightning.put(id, p.getLong("lightning"));
            if (p.contains("visit")) d.visit.put(id, p.getLong("visit"));
            if (p.contains("fishDay")) d.fishDay.put(id, p.getLong("fishDay"));
            if (p.contains("frozen")) d.frozen.put(id, p.getLong("frozen"));
            if (p.getInt("fish") > 0) d.fishCount.put(id, p.getInt("fish"));
            if (p.contains("orderDay")) d.orderDay.put(id, p.getLong("orderDay"));
            if (p.getInt("orderPts") > 0) d.orderPoints.put(id, p.getInt("orderPts"));
            if (p.getBoolean("magicBlocked")) d.magicBlocked.add(id);
        }
        for (Tag x : tag.getList("buildings", Tag.TAG_COMPOUND)) {
            CompoundTag t = (CompoundTag) x;
            int[] b = t.getIntArray("box");
            if (b.length == 6) d.buildings.computeIfAbsent(t.getString("name"), k -> new ArrayList<>()).add(new BoundingBox(b[0], b[1], b[2], b[3], b[4], b[5]));
        }
        CompoundTag k = tag.getCompound("kinds"), hm = tag.getCompound("homes");
        for (String name : k.getAllKeys()) {
            Marks.Kind kind = Marks.Kind.of(k.getString(name));
            if (kind != null) d.kinds.put(name, kind);
        }
        for (String name : hm.getAllKeys()) d.homes.put(name, new ArrayList<>(List.of(hm.getString(name).split(" "))));
        for (long pos : tag.getLongArray("paths")) d.paths.add(pos);
        for (Tag x : tag.getList("placed", Tag.TAG_COMPOUND)) {
            CompoundTag t = (CompoundTag) x;
            if (t.hasUUID("who")) d.placed.put(t.getLong("pos"), t.getUUID("who"));
        }
        for (Tag x : tag.getList("gifts", Tag.TAG_COMPOUND)) {
            CompoundTag t = (CompoundTag) x;
            if (t.hasUUID("who")) d.gifts.put(t.getLong("pos"), new Gift(t.getUUID("who"), t.getString("block")));
        }
        for (Tag x : tag.getList("moving", Tag.TAG_COMPOUND)) {
            CompoundTag t = (CompoundTag) x;
            if (t.hasUUID("who")) d.moving.add(new Moving(t.getUUID("who"), t.getString("block"), t.getLong("deadline")));
        }
        return d;
    }
}
