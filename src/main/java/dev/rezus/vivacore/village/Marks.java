package dev.rezus.vivacore.village;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

/**
 * Отметки деревни для жителей (Д1, часть 3.2): зачем здание, кто в нём живёт, где дорожка. Здания и дорожки отмечает оператор
 * ({@code /viva admin village building}, {@code path}), хранит {@link ReputationData}; здесь — тип, жильцы и чтение.
 */
public final class Marks {
    private Marks() {}

    /** Зачем здание. Без типа жители сами ищут места по блокам; OTHER — здание есть, но им туда не нужно. */
    public enum Kind {
        HOUSE, TAVERN, SHOP, BANK, LIBRARY, BARN, ELDER, SIGHT, SMITHY, OTHER;

        public String id() {
            return name().toLowerCase(Locale.ROOT);
        }

        @Nullable
        public static Kind of(String id) {
            for (Kind k : values()) if (k.id().equals(id)) return k;
            return null;
        }

        /** Здесь живут: можно отметить жильцов. */
        public boolean lived() {
            return this == HOUSE || this == ELDER || this == SMITHY; // кузнец спит в кузне
        }
    }

    // ---------------------------------------------------------------- здания

    /** Поставить тип; null — снять. Нежилому жильцы не нужны. false — такого здания нет. */
    static boolean kind(MinecraftServer server, String name, @Nullable Kind kind) {
        ReputationData d = ReputationData.get(server);
        if (!d.buildings.containsKey(name)) return false;
        if (kind == null) d.kinds.remove(name);
        else d.kinds.put(name, kind);
        if (kind == null || !kind.lived()) d.homes.remove(name);
        d.setDirty();
        return true;
    }

    /** Кто живёт в доме: список заменяется целиком, из других домов эти жители выписаны. */
    static void home(MinecraftServer server, String name, List<String> who) {
        ReputationData d = ReputationData.get(server);
        d.homes.values().forEach(l -> l.removeAll(who));
        if (who.isEmpty()) d.homes.remove(name);
        else d.homes.put(name, new ArrayList<>(who));
        d.homes.values().removeIf(List::isEmpty);
        d.setDirty();
    }

    /** Здание убрали: тип и жильцы — вместе с ним. */
    static void forget(ReputationData d, String name) {
        d.kinds.remove(name);
        d.homes.remove(name);
    }

    @Nullable
    static Kind kind(ReputationData d, String name) {
        return d.kinds.get(name);
    }

    /** Здания этого типа: у каждого — его коробки. */
    public static List<List<BoundingBox>> buildings(MinecraftServer server, Kind kind) {
        ReputationData d = ReputationData.get(server);
        List<List<BoundingBox>> out = new ArrayList<>();
        d.kinds.forEach((name, k) -> {
            if (k == kind && d.buildings.containsKey(name)) out.add(d.buildings.get(name));
        });
        return out;
    }

    /** Дом жителя; пусто — не назначен. Староста без отметки живёт в здании типа ELDER. */
    public static List<BoundingBox> home(MinecraftServer server, String who) {
        ReputationData d = ReputationData.get(server);
        for (var e : d.homes.entrySet()) if (e.getValue().contains(who)) return d.buildings.getOrDefault(e.getKey(), List.of());
        List<List<BoundingBox>> elder = who.equals("elder") ? buildings(server, Kind.ELDER) : List.of();
        return elder.isEmpty() ? List.of() : elder.getFirst();
    }

    /** Место в доме, где есть жильцы: чужим кровати там не достаются. */
    public static boolean taken(MinecraftServer server, BlockPos at) {
        ReputationData d = ReputationData.get(server);
        for (String name : d.homes.keySet()) if (inside(d.buildings.getOrDefault(name, List.of()), at)) return true;
        for (List<BoundingBox> elder : buildings(server, Kind.ELDER)) if (inside(elder, at)) return true;
        return false;
    }

    public static boolean inside(List<BoundingBox> boxes, BlockPos at) {
        for (BoundingBox b : boxes) if (b.isInside(at)) return true;
        return false;
    }

    /** Блок в каком-нибудь здании деревни. */
    public static boolean village(MinecraftServer server, BlockPos at) {
        for (List<BoundingBox> boxes : ReputationData.get(server).buildings.values()) if (inside(boxes, at)) return true;
        return false;
    }

    /** Тип здания деревни, где стоит блок; null — не в здании или тип не задан. */
    @Nullable
    public static Kind kindAt(MinecraftServer server, BlockPos at) {
        ReputationData d = ReputationData.get(server);
        Kind found = null; // OTHER — в последнюю очередь: новое здание может стоять краем на старом
        for (var e : d.buildings.entrySet()) {
            Kind k = d.kinds.get(e.getKey());
            if (k == null || !inside(e.getValue(), at)) continue;
            if (k != Kind.OTHER) return k;
            found = k;
        }
        return found;
    }

    /** Блок поставил сам этот игрок и деревне его не дарил. */
    public static boolean own(MinecraftServer server, BlockPos at, UUID who) {
        ReputationData d = ReputationData.get(server);
        return who.equals(d.placed.get(at.asLong())) && !d.gifts.containsKey(at.asLong());
    }

    // ---------------------------------------------------------------- дорожки

    /** Сколько блоков дорожек отмечено: сменилось — маршруты пора считать заново. */
    public static int roads(MinecraftServer server) {
        return ReputationData.get(server).paths.size();
    }

    /** Блок — целая отмеченная дорожка. */
    public static boolean road(ServerLevel level, BlockPos at) {
        return ReputationData.get(level.getServer()).paths.contains(at.asLong()) && Reputation.pathBlock(level.getBlockState(at));
    }

    /** Дорожка здесь отмечена, но блока уже нет: взорвали. Сломал игрок — отметки нет, это обычная яма. */
    public static boolean hole(ServerLevel level, BlockPos at) {
        return ReputationData.get(level.getServer()).paths.contains(at.asLong()) && !Reputation.pathBlock(level.getBlockState(at));
    }
}
