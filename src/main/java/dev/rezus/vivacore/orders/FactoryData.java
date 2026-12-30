package dev.rezus.vivacore.orders;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

/** Заводской заказ деревни: какой идёт, сколько сдано, кто сколько внёс и кому ещё не заплачено. Один на сервер. */
final class FactoryData extends SavedData {
    static final String ID = "vivacore_factory";
    private static final SavedData.Factory<FactoryData> FACTORY = new SavedData.Factory<>(FactoryData::new, FactoryData::load, null);

    /** Вклад игрока. */
    static final class Giver {
        String name;
        int amount;

        Giver(String name, int amount) {
            this.name = name;
            this.amount = amount;
        }
    }

    /** Плата за закрытый заказ, которую игрок ещё не забрал: его не было на сервере. Вклад 0 — делили поровну. {@code deed} — вклад заметный, это ещё и доброе дело. */
    record Debt(String order, int amount, int coins, boolean deed, boolean full) {}

    /** Идущий заказ; пусто — доска отдыхает. */
    String id = "";
    /** Условия на день начала: файл поменяли посреди сбора — этот заказ доживает на прежних. */
    @Nullable
    FactoryOrder order;
    int have;
    /** Тиков до срока и до следующего заказа: идут, только пока на сервере кто-то есть. */
    long left, rest;
    /** Прошлый заказ: два раза подряд один и тот же не просим. */
    String last = "";
    /** Оператор остановил. */
    boolean off;
    final Map<UUID, Giver> givers = new LinkedHashMap<>();
    /** Сдали машины, а чьи — неизвестно. */
    int machines;
    /** Кто играл, пока идёт этот заказ: если вкладчиков нет, плата за сданное машинами — им, поровну. */
    final Set<UUID> played = new LinkedHashSet<>();
    final Map<UUID, List<Debt>> debts = new HashMap<>();

    static FactoryData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(FACTORY, ID);
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        if (order != null) {
            tag.putString("id", id);
            FactoryOrder.CODEC.encodeStart(NbtOps.INSTANCE, order).ifSuccess(t -> tag.put("order", t));
        }
        tag.putInt("have", have);
        tag.putLong("left", left);
        tag.putLong("rest", rest);
        tag.putString("last", last);
        tag.putBoolean("off", off);
        tag.putInt("machines", machines);
        ListTag here = new ListTag();
        played.forEach(who -> here.add(NbtUtils.createUUID(who)));
        tag.put("played", here);
        ListTag g = new ListTag();
        givers.forEach((who, x) -> {
            CompoundTag t = new CompoundTag();
            t.putUUID("who", who);
            t.putString("name", x.name);
            t.putInt("amount", x.amount);
            g.add(t);
        });
        tag.put("givers", g);
        ListTag d = new ListTag();
        debts.forEach((who, list) -> list.forEach(x -> {
            CompoundTag t = new CompoundTag();
            t.putUUID("who", who);
            t.putString("order", x.order());
            t.putInt("amount", x.amount());
            t.putInt("coins", x.coins());
            t.putBoolean("deed", x.deed());
            t.putBoolean("full", x.full());
            d.add(t);
        }));
        tag.put("debts", d);
        return tag;
    }

    static FactoryData load(CompoundTag tag, HolderLookup.Provider registries) {
        FactoryData d = new FactoryData();
        if (tag.contains("order")) FactoryOrder.CODEC.parse(NbtOps.INSTANCE, tag.get("order")).ifSuccess(o -> {
            d.order = o;
            d.id = tag.getString("id");
        });
        d.have = tag.getInt("have");
        d.left = tag.getLong("left");
        d.rest = tag.getLong("rest");
        d.last = tag.getString("last");
        d.off = tag.getBoolean("off");
        d.machines = tag.getInt("machines");
        for (Tag x : tag.getList("played", Tag.TAG_INT_ARRAY)) d.played.add(NbtUtils.loadUUID(x));
        for (Tag x : tag.getList("givers", Tag.TAG_COMPOUND)) {
            CompoundTag t = (CompoundTag) x;
            if (t.hasUUID("who")) d.givers.put(t.getUUID("who"), new Giver(t.getString("name"), t.getInt("amount")));
        }
        for (Tag x : tag.getList("debts", Tag.TAG_COMPOUND)) {
            CompoundTag t = (CompoundTag) x;
            if (t.hasUUID("who")) d.debts.computeIfAbsent(t.getUUID("who"), k -> new ArrayList<>())
                    .add(new Debt(t.getString("order"), t.getInt("amount"), t.getInt("coins"), t.getBoolean("deed"), t.getBoolean("full")));
        }
        return d;
    }
}
