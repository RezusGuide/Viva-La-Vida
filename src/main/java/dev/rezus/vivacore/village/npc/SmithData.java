package dev.rezus.vivacore.village.npc;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

/** Кузнец в мире: где его стоянка, кто с ним знаком, листы игроков с идеей оружия и переключатели оператора. */
final class SmithData extends SavedData {
    static final String ID = "vivacore_smith";
    /** Вопросов в листе. */
    static final int QUESTIONS = 7;
    private static final SavedData.Factory<SmithData> FACTORY = new SavedData.Factory<>(SmithData::new, SmithData::load, null);

    /** Лист игрока. Ключ — UUID: сам предмет можно потерять, ответы останутся. */
    static final class Sheet {
        String name = "";
        /** Ровно {@link #QUESTIONS} строк, пустая — ещё не ответил. */
        final List<String> answers = new ArrayList<>(java.util.Collections.nCopies(QUESTIONS, ""));
        /** Отдан кузнецу; когда в последний раз (часы сервера, мс) и сколько раз исправлен после этого. */
        boolean given;
        long at;
        int edits;
        /** «Ещё не готово»: какая строка звучала последней (0 — ни одной) и в какой игровой день. */
        int told;
        long day = Long.MIN_VALUE;
        /** Сколько раз напомнил про пустой лист. */
        int reminded;

        /** Номера вопросов без ответа, с 1. */
        List<Integer> empty() {
            List<Integer> out = new ArrayList<>();
            for (int i = 0; i < QUESTIONS; i++) if (answers.get(i).isBlank()) out.add(i + 1);
            return out;
        }
    }

    /** Стоянка за деревней; null — ещё не выбрана. */
    @Nullable
    BlockPos camp;
    /** Перебрался в деревню; leaving — уже договорил, но со стоянки ещё не ушёл. */
    boolean joined, leaving;
    /** Кто с ним уже говорил. */
    final Set<UUID> met = new HashSet<>();
    /** Кто выслушал просьбу об идее и получил лист: у них есть запись в {@link #sheets}. */
    final Map<UUID, Sheet> sheets = new TreeMap<>();
    /** Приём листов закрыт: ни новых, ни правок. */
    boolean closed;
    /** Оружие готово. Сейчас включить нельзя: выдавать ещё нечего ({@link Smith#ready}). */
    boolean ready;

    static SmithData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(FACTORY, ID);
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        if (camp != null) tag.putLong("camp", camp.asLong());
        tag.putBoolean("joined", joined);
        tag.putBoolean("leaving", leaving);
        ListTag m = new ListTag();
        met.forEach(id -> m.add(NbtUtils.createUUID(id)));
        tag.put("met", m);
        tag.putBoolean("closed", closed);
        tag.putBoolean("ready", ready);
        CompoundTag all = new CompoundTag();
        sheets.forEach((id, s) -> {
            CompoundTag t = new CompoundTag();
            t.putString("name", s.name);
            ListTag a = new ListTag();
            s.answers.forEach(x -> a.add(StringTag.valueOf(x)));
            t.put("answers", a);
            t.putBoolean("given", s.given);
            t.putLong("at", s.at);
            t.putInt("edits", s.edits);
            t.putInt("told", s.told);
            t.putLong("day", s.day);
            t.putInt("reminded", s.reminded);
            all.put(id.toString(), t);
        });
        tag.put("sheets", all);
        return tag;
    }

    static SmithData load(CompoundTag tag, HolderLookup.Provider registries) {
        SmithData d = new SmithData();
        if (tag.contains("camp")) d.camp = BlockPos.of(tag.getLong("camp"));
        d.joined = tag.getBoolean("joined");
        d.leaving = tag.getBoolean("leaving");
        for (Tag id : tag.getList("met", Tag.TAG_INT_ARRAY)) d.met.add(NbtUtils.loadUUID(id));
        d.closed = tag.getBoolean("closed");
        d.ready = tag.getBoolean("ready");
        CompoundTag all = tag.getCompound("sheets");
        for (String id : all.getAllKeys()) {
            CompoundTag t = all.getCompound(id);
            Sheet s = new Sheet();
            s.name = t.getString("name");
            ListTag a = t.getList("answers", Tag.TAG_STRING);
            for (int i = 0; i < Math.min(QUESTIONS, a.size()); i++) s.answers.set(i, a.getString(i));
            s.given = t.getBoolean("given");
            s.at = t.getLong("at");
            s.edits = t.getInt("edits");
            s.told = t.getInt("told");
            s.day = t.getLong("day");
            s.reminded = t.getInt("reminded");
            d.sheets.put(UUID.fromString(id), s);
        }
        return d;
    }
}
