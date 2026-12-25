package dev.rezus.vivacore.village;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

/**
 * Участок деревни (Р1): стройка на нём и что из неё вышло. Хранится в {@link VillageData} рядом с коробкой деревни: принятые участки — это
 * то, из чего Р6 сложит растущую границу (здания, домики жителей, дома игроков), поэтому здесь только место, состояние и даты.
 */
public final class Plot {
    /** Стройка → временно открыто (готово, ждёт печати) → принято. RETURNED — стройку отменили, старое здание вернули. */
    public enum State {
        BUILDING, OPEN, ACCEPTED, RETURNED;

        String id() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    public final int id;
    /** id из {@link Building}; у будущих участков Р6 (домик, дом игрока) — свои слова. */
    public final String building;
    public final BoundingBox box;
    public State state = State.BUILDING;
    /** Игровые дни: начало стройки, открытие (−1 — ещё нет), приёмка. */
    public long start, open = -1, accepted = -1;
    /** Какой срочный заказ шёл, когда открыли: его можно сдать ещё день (последняя поставка). 0 — ни одного. */
    public int last;
    /** Сколько срочных заказов сдано за стройку (все игроки вместе). */
    public int given;
    @Nullable
    public UUID by;
    /** Отметка здания деревни, которую стройка заменяет; null — старого здания этого типа не было. */
    @Nullable
    public String mark;
    /** Старое здание рядом, которое участок не накрывает целиком: при открытии его отметка становится {@code other}, при отмене — прежней. */
    @Nullable
    public String old;
    /** Последний игровой день, когда на участке что-то поставили (сначала — день начала), и сказали ли операторам, что стройка стоит. */
    public long moved;
    public boolean told;
    /** Перестройка уже принятого здания: ни беды, ни срочных заказов, ни новых очков роста. */
    public boolean again;
    /** Чьими руками: имена из бумаги строителя или команды. */
    public final List<String> names = new ArrayList<>();
    /** Строитель вернул бумагу «почти»: её галочки и записка, чтобы староста пересказал. -1 — не возвращали (или уже приняли). */
    public int almostMarks = -1;
    public String almostNote = "";

    Plot(int id, String building, BoundingBox box) {
        this.id = id;
        this.building = building;
        this.box = box;
    }

    /** Стройка ещё идёт или ждёт печати: участок свободен от штрафов. */
    public boolean active() {
        return state == State.BUILDING || state == State.OPEN;
    }

    public String key() {
        return "plot_" + id;
    }

    CompoundTag save() {
        CompoundTag t = new CompoundTag();
        t.putInt("id", id);
        t.putString("building", building);
        t.putIntArray("box", new int[]{box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ()});
        t.putString("state", state.id());
        t.putLong("start", start);
        t.putLong("open", open);
        t.putLong("accepted", accepted);
        t.putInt("last", last);
        t.putInt("given", given);
        if (by != null) t.putUUID("by", by);
        if (mark != null) t.putString("mark", mark);
        if (old != null) t.putString("old", old);
        t.putLong("moved", moved);
        t.putBoolean("told", told);
        t.putBoolean("again", again);
        ListTag n = new ListTag();
        names.forEach(s -> n.add(StringTag.valueOf(s)));
        t.put("names", n);
        if (almostMarks >= 0) {
            t.putInt("almostMarks", almostMarks);
            t.putString("almostNote", almostNote);
        }
        return t;
    }

    @Nullable
    static Plot load(CompoundTag t) {
        int[] b = t.getIntArray("box");
        if (b.length != 6) return null;
        Plot p = new Plot(t.getInt("id"), t.getString("building"), new BoundingBox(b[0], b[1], b[2], b[3], b[4], b[5]));
        for (State s : State.values()) if (s.id().equals(t.getString("state"))) p.state = s;
        p.start = t.getLong("start");
        p.open = t.getLong("open");
        p.accepted = t.getLong("accepted");
        p.last = t.getInt("last");
        p.given = t.getInt("given");
        if (t.hasUUID("by")) p.by = t.getUUID("by");
        if (t.contains("mark")) p.mark = t.getString("mark");
        if (t.contains("old")) p.old = t.getString("old");
        p.moved = Math.max(p.start, t.getLong("moved"));
        p.told = t.getBoolean("told");
        p.again = t.getBoolean("again");
        for (Tag n : t.getList("names", Tag.TAG_STRING)) p.names.add(n.getAsString());
        if (t.contains("almostMarks")) {
            p.almostMarks = t.getInt("almostMarks");
            p.almostNote = t.getString("almostNote");
        }
        return p;
    }
}
