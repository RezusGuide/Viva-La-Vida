package dev.rezus.vivacore.village;

import javax.annotation.Nullable;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

/**
 * Земля, которую деревня получила вместе с постройкой (Р6): участок здания, домик для соседа, дом игрока. Запись остаётся навсегда — дом
 * сломали или игрок переехал, а граница и очки прежние. Ведёт её {@link Growth}.
 */
public final class Land {
    /** Что построено — от этого очки. */
    public enum Kind { HOUSE, HOME, BUILDING }

    /** {@code plot_3} или {@code home_5} — номер участка или записи о доме. */
    String key;
    Kind kind;
    /** Стены вместе с крышей; null — места нет (дом одобрен из консоли или в другом мире): только очки. */
    @Nullable
    BoundingBox box;
    /** Здесь живут игроки: для рейдов и защиты от взрывов это не деревня. */
    boolean players;
    /** Вошла в границу деревни. Обратно не выходит. */
    boolean joined;
    /** За неё дали очки; второй участок того же дома (переехал командой) очков не даёт. */
    boolean counted;

    Land(String key, Kind kind, @Nullable BoundingBox box) {
        this.key = key;
        this.kind = kind;
        this.box = box;
    }

    /** Блок внутри дома или не дальше margin от него. */
    boolean has(int x, int y, int z, int margin) {
        return over(x, z, margin) && y >= box.minY() - margin && y <= box.maxY() + margin;
    }

    /** То же без высоты. */
    boolean over(int x, int z, int margin) {
        return box != null && x >= box.minX() - margin && x <= box.maxX() + margin && z >= box.minZ() - margin && z <= box.maxZ() + margin;
    }

    /** Дом нашли заново, он стал больше: земля растёт, но не уменьшается. true — выросла. */
    boolean grow(BoundingBox b) {
        BoundingBox all = box == null ? b : new BoundingBox(Math.min(box.minX(), b.minX()), Math.min(box.minY(), b.minY()), Math.min(box.minZ(), b.minZ()),
                Math.max(box.maxX(), b.maxX()), Math.max(box.maxY(), b.maxY()), Math.max(box.maxZ(), b.maxZ()));
        if (all.equals(box)) return false;
        box = all;
        return true;
    }

    CompoundTag save() {
        CompoundTag t = new CompoundTag();
        t.putString("key", key);
        t.putString("kind", kind.name());
        if (box != null) t.putIntArray("box", new int[]{box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ()});
        t.putBoolean("players", players);
        t.putBoolean("joined", joined);
        t.putBoolean("counted", counted);
        return t;
    }

    @Nullable
    static Land load(CompoundTag t) {
        Kind kind = null;
        for (Kind k : Kind.values()) if (k.name().equals(t.getString("kind"))) kind = k;
        if (kind == null) return null;
        int[] b = t.getIntArray("box");
        Land l = new Land(t.getString("key"), kind, b.length == 6 ? new BoundingBox(b[0], b[1], b[2], b[3], b[4], b[5]) : null);
        l.players = t.getBoolean("players");
        l.joined = t.getBoolean("joined");
        l.counted = t.getBoolean("counted");
        return l;
    }
}
