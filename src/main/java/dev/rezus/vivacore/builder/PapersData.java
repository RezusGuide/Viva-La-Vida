package dev.rezus.vivacore.builder;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.rezus.vivacore.VivaCore;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.UUIDUtil;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

/** Выданные бумаги, заявки строителю и когда кого видели в игре. Сами дома — в {@code home.HomeData}. */
public final class PapersData extends SavedData {
    public static final String ID = "vivacore_papers";
    static final SavedData.Factory<PapersData> FACTORY = new SavedData.Factory<>(PapersData::new, PapersData::load, null);

    /** Выданная бумага: по ней делают копию потерянной. unread — кому ещё не сказали. */
    record Entry(Paper paper, List<UUID> members, String target, Optional<GlobalPos> pos, List<UUID> unread) {
        static final Codec<Entry> CODEC = RecordCodecBuilder.create(i -> i.group(
                Paper.CODEC.fieldOf("paper").forGetter(Entry::paper),
                UUIDUtil.CODEC.listOf().optionalFieldOf("members", List.of()).forGetter(Entry::members),
                Codec.STRING.optionalFieldOf("target", "").forGetter(Entry::target),
                GlobalPos.CODEC.optionalFieldOf("pos").forGetter(Entry::pos),
                UUIDUtil.CODEC.listOf().optionalFieldOf("unread", List.of()).forGetter(Entry::unread)).apply(i, Entry::new));

        Entry read(UUID who) {
            return new Entry(paper, members, target, pos, unread.stream().filter(u -> !u.equals(who)).toList());
        }
    }

    /** Заявка: кто зовёт, что проверить, где. */
    record Request(int id, Paper.Kind kind, String target, UUID by, String name, Component title, GlobalPos pos, long time) {
        static final Codec<Request> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.INT.fieldOf("id").forGetter(Request::id),
                Paper.Kind.CODEC.fieldOf("kind").forGetter(Request::kind),
                Codec.STRING.optionalFieldOf("target", "").forGetter(Request::target),
                UUIDUtil.CODEC.fieldOf("by").forGetter(Request::by),
                Codec.STRING.fieldOf("name").forGetter(Request::name),
                ComponentSerialization.FLAT_CODEC.fieldOf("title").forGetter(Request::title),
                GlobalPos.CODEC.fieldOf("pos").forGetter(Request::pos),
                Codec.LONG.fieldOf("time").forGetter(Request::time)).apply(i, Request::new));
    }

    final List<Entry> papers = new ArrayList<>();
    final List<Request> requests = new ArrayList<>();
    /** Игрок → когда был в игре, мс. */
    final Map<UUID, Long> seen = new HashMap<>();
    /** Время входов до обновления мода уже взято из файлов игроков. */
    boolean imported;
    int nextId = 1;

    public static PapersData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(FACTORY, ID);
    }

    /** Только для dev-сцены: эти ники будто заходили сегодня; старые заявки убираем. */
    public void devSeen(List<String> nicks) {
        requests.clear();
        for (String n : nicks) seen.put(UUID.nameUUIDFromBytes(n.getBytes()), System.currentTimeMillis());
    }

    /** Сколько заявок ждёт строителя. */
    public int open() {
        return requests.size();
    }

    /** Бумага с печатью на эту стройку; null — нет. */
    @Nullable
    public Paper paper(String target) {
        for (Entry e : papers) if (e.paper().kind() == Paper.Kind.BUILDING && e.paper().stamped() && e.target().equals(target)) return e.paper();
        return null;
    }

    @Nullable
    Request request(int id) {
        for (Request r : requests) if (r.id() == id) return r;
        return null;
    }

    /** Новая бумага вместо прежних о том же: печать заменяет все, «почти» — только прошлое «почти». */
    void put(Entry e) {
        for (int i = papers.size() - 1; i >= 0; i--) {
            Entry x = papers.get(i);
            if (x.paper().kind() != e.paper().kind() || x.paper().stamped() && !e.paper().stamped()) continue;
            boolean same = switch (e.paper().kind()) {
                case HOME -> {
                    // сосед, который не переехал, остаётся при своей бумаге
                    List<UUID> rest = x.members().stream().filter(u -> !e.members().contains(u)).toList();
                    if (!rest.isEmpty()) papers.set(i, new Entry(x.paper(), rest, x.target(), x.pos(), x.unread()));
                    yield rest.isEmpty();
                }
                case BUILDING -> x.target().equals(e.target());
                case MOVE_IN -> x.pos().equals(e.pos());
            };
            if (same) papers.remove(i);
        }
        papers.add(e);
        setDirty();
    }

    /** Самая новая бумага на дом этого игрока; null — нет. */
    @Nullable
    Entry home(UUID who) {
        for (int i = papers.size() - 1; i >= 0; i--) {
            Entry e = papers.get(i);
            if (e.paper().kind() == Paper.Kind.HOME && e.members().contains(who)) return e;
        }
        return null;
    }

    private static final Codec<List<Entry>> ENTRIES = Entry.CODEC.listOf();
    private static final Codec<List<Request>> REQUESTS = Request.CODEC.listOf();

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider r) {
        tag.putInt("nextId", nextId);
        tag.putBoolean("imported", imported);
        ENTRIES.encodeStart(NbtOps.INSTANCE, papers).resultOrPartial(PapersData::bad).ifPresent(t -> tag.put("papers", t));
        REQUESTS.encodeStart(NbtOps.INSTANCE, requests).resultOrPartial(PapersData::bad).ifPresent(t -> tag.put("requests", t));
        CompoundTag when = new CompoundTag();
        seen.forEach((id, at) -> when.putLong(id.toString(), at));
        tag.put("seen", when);
        return tag;
    }

    static PapersData load(CompoundTag tag, HolderLookup.Provider r) {
        PapersData d = new PapersData();
        d.nextId = Math.max(1, tag.getInt("nextId"));
        d.imported = tag.getBoolean("imported");
        if (tag.contains("papers")) ENTRIES.parse(NbtOps.INSTANCE, tag.get("papers")).resultOrPartial(PapersData::bad).ifPresent(d.papers::addAll);
        if (tag.contains("requests")) REQUESTS.parse(NbtOps.INSTANCE, tag.get("requests")).resultOrPartial(PapersData::bad).ifPresent(d.requests::addAll);
        CompoundTag when = tag.getCompound("seen");
        for (String id : when.getAllKeys()) d.seen.put(UUID.fromString(id), when.getLong(id));
        return d;
    }

    private static void bad(String error) {
        VivaCore.LOGGER.error("Viva Core: бумаги строителя записаны не полностью: {}", error);
    }
}
