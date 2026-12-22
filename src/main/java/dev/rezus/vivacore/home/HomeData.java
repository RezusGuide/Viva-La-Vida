package dev.rezus.vivacore.home;

import dev.rezus.vivacore.village.npc.PlayerHomes;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * Дома игроков — одна запись и для печати, и для жителей деревни (Р2, шаг 5). Хранится в overworld, игроки — по UUID.
 * <p>
 * Дом одобрен (печать строителя или команда) — он идёт в стадию 3, к нему идут рейд и босс. У дома есть стены ({@link Home#walls}) — в него
 * ходят гости и подселяются жители. Стены одобренного дома находятся сами, неодобренный дом игрок отмечает у двери.
 * <p>
 * Правила: в одобренном доме от 1 до maxMembers игроков (конфиг home.maxMembers); у игрока один одобренный дом и, пока он переезжает, ещё
 * один отмеченный. Дом без игроков — построен для соседа.
 */
public final class HomeData extends SavedData {
    public static final String ID = "vivacore_homes";

    private static final SavedData.Factory<HomeData> FACTORY =
            new SavedData.Factory<>(HomeData::new, HomeData::load, null);

    /** Дома по id, в порядке одобрения. */
    private final Map<Integer, Home> homes = new LinkedHashMap<>();
    /** Последние известные ники игроков: для списка и для оффлайн-игроков. */
    private final Map<UUID, String> knownNames = new LinkedHashMap<>();
    private int nextId = 1;
    @Nullable
    private LongOpenHashSet cells;

    public static HomeData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(FACTORY, ID);
    }

    // ---------------------------------------------------------------- логика

    public enum Result { OK, EMPTY, TOO_MANY, DUPLICATE, ALREADY_HOUSED, TARGET_NOT_HOUSED, FULL }

    /**
     * @param result      итог
     * @param conflicting игрок, из-за которого отказ (для ALREADY_HOUSED / DUPLICATE)
     * @param home        созданный дом (для OK)
     */
    public record ApproveOutcome(Result result, @Nullable UUID conflicting, @Nullable Home home) {}

    /**
     * Одобрить новый дом для игроков.
     *
     * @param pos позиция дома (позиция одобряющего игрока-оператора или null, если одобрили из консоли) —
     *            заготовка: по этим координатам позже пойдут набеги жителей
     */
    public ApproveOutcome approve(List<UUID> members, int maxMembers, @Nullable GlobalPos pos) {
        if (members.isEmpty()) {
            return new ApproveOutcome(Result.EMPTY, null, null);
        }
        if (members.size() > maxMembers) {
            return new ApproveOutcome(Result.TOO_MANY, null, null);
        }
        Set<UUID> seen = new HashSet<>();
        for (UUID member : members) {
            if (!seen.add(member)) {
                return new ApproveOutcome(Result.DUPLICATE, member, null);
            }
            if (homeOf(member).isPresent()) {
                return new ApproveOutcome(Result.ALREADY_HOUSED, member, null);
            }
        }
        return new ApproveOutcome(Result.OK, null, stamp(members, pos, null));
    }

    /**
     * Дом одобрен: эти игроки живут здесь. Тот же дом (стены те же) остаётся той же записью — и с жильцами из деревни; сосед, у которого своя
     * печать на этот дом, остаётся. Прежние дома этих игроков больше не их.
     *
     * @param walls стены, если нашлись; нет — их поищут позже ({@link PlayerHomes#refresh})
     */
    public Home stamp(List<UUID> members, @Nullable GlobalPos pos, @Nullable PlayerHomes.Home walls) {
        Home at = walls == null ? around(pos) : overlapping(walls);
        for (UUID who : members) {
            for (Home h : List.copyOf(homes.values())) if (h != at && h.members.remove(who) && h.members.isEmpty()) homes.remove(h.id);
        }
        if (at == null) {
            at = new Home(nextId++, new ArrayList<>(), pos);
            homes.put(at.id, at);
        } else if (!at.approved) {
            at.members.clear(); // кто здесь живёт, решил строитель
        }
        for (UUID who : members) if (!at.members.contains(who)) at.members.add(who);
        at.approved = true;
        at.closed = false;
        if (pos != null) at.pos = pos;
        if (walls != null) at.walls(walls);
        touch();
        return at;
    }

    // ---------------------------------------------------------------- стены

    /** Дом, чьи стены пересекаются с этими; одобренный — первым. null — место свободно. */
    @Nullable
    public Home overlapping(PlayerHomes.Home walls) {
        Home found = null;
        for (Home h : homes.values()) {
            if (h.walls == null || found != null && !h.approved || !h.walls.overlaps(walls)) continue;
            if (h.approved) return h;
            found = h;
        }
        return found;
    }

    /** Дом, внутри которого это место или у чьей стены оно. */
    @Nullable
    public Home around(@Nullable GlobalPos pos) {
        if (pos == null || pos.dimension() != net.minecraft.world.level.Level.OVERWORLD) return null;
        for (Home h : homes.values()) if (h.walls != null && h.walls.near(pos.pos(), 2)) return h;
        return null;
    }

    /** Дом с такой записью; null — его нет. */
    @Nullable
    public Home byId(int id) {
        return homes.get(id);
    }

    /** Все дома со стенами: сюда ходят гости, здесь живут подселённые. */
    public List<Home> walled() {
        return homes.values().stream().filter(h -> h.walls != null).toList();
    }

    /** Все дома, одобренные и нет. */
    public Collection<Home> all() {
        return Collections.unmodifiableCollection(homes.values());
    }

    /** Все клетки внутри всех домов: чужие маршруты и места жителей их обходят. */
    public LongOpenHashSet cells() {
        if (cells == null) {
            cells = new LongOpenHashSet();
            for (Home h : homes.values()) if (h.walls != null) cells.addAll(h.walls.cells());
        }
        return cells;
    }

    /** Стены или жильцы сменились. */
    public void touch() {
        cells = null;
        setDirty();
    }

    /** Дом, который игрок отметил сам и у которого печати нет. */
    @Nullable
    public Home marked(UUID player) {
        for (Home h : homes.values()) if (!h.approved && h.members.contains(player)) return h;
        return null;
    }

    /** Игрок отметил свой дом у двери: свой прежний, свой одобренный без стен рядом или новый. */
    public Home mark(UUID player, PlayerHomes.Home walls) {
        Home at = overlapping(walls);
        if (at == null || !at.members.contains(player)) at = null;
        Home stamped = homeOf(player).orElse(null);
        if (at == null && stamped != null && stamped.walls == null && (stamped.pos == null
                || stamped.pos.dimension() == net.minecraft.world.level.Level.OVERWORLD && walls.near(stamped.pos.pos(), 24))) at = stamped;
        if (at == null) at = marked(player);
        if (at == null) {
            at = new Home(nextId++, new ArrayList<>(List.of(player)), null);
            at.approved = false;
            homes.put(at.id, at);
        }
        at.closed = false;
        at.walls(walls);
        touch();
        return at;
    }

    /** Больше не звать в этот дом гостей: отмеченный забыть, у одобренного убрать стены. false — нечего. */
    public boolean unmark(UUID player) {
        Home h = marked(player);
        if (h != null) {
            h.members.remove(player);
            if (h.members.isEmpty()) homes.remove(h.id);
        } else {
            h = homeOf(player).orElse(null);
            if (h == null || h.walls == null) return false;
            h.walls = null;
            h.closed = true;
        }
        touch();
        return true;
    }

    /** У одобренного дома нашлись стены. Там уже отмечен дом тех же игроков или одобрен другой жилец — это один дом. false — место чужое. */
    public boolean attach(Home home, PlayerHomes.Home walls) {
        Home there = overlapping(walls);
        if (there == null || there == home) {
            home.walls(walls);
        } else if (there.approved || home.members.containsAll(there.members)) {
            for (UUID who : home.members) if (!there.members.contains(who)) there.members.add(who);
            if (!there.approved) there.pos = home.pos;
            there.approved = true;
            homes.remove(home.id);
        } else {
            return false;
        }
        touch();
        return true;
    }

    /** Дом для соседа: стены есть, игроков нет. */
    public Home house(PlayerHomes.Home walls) {
        Home at = overlapping(walls);
        if (at == null) {
            at = new Home(nextId++, new ArrayList<>(), null);
            at.approved = false;
            at.walls(walls);
            homes.put(at.id, at);
            touch();
        }
        return at;
    }

    /** Отметка из записей жителей до Р2: отдельный дом игрока или стены его одобренного дома. @return id дома */
    public int adopt(UUID owner, PlayerHomes.Home walls) {
        Home there = overlapping(walls);
        if (there != null) return there.id; // уже перенесён
        Home stamped = homeOf(owner).orElse(null);
        if (stamped != null && stamped.walls == null && stamped.pos != null && stamped.pos.dimension() == net.minecraft.world.level.Level.OVERWORLD
                && walls.near(stamped.pos.pos(), 6)) {
            stamped.walls(walls);
            touch();
            return stamped.id;
        }
        Home h = new Home(nextId++, new ArrayList<>(List.of(owner)), null);
        h.approved = false;
        h.walls(walls);
        homes.put(h.id, h);
        touch();
        return h.id;
    }

    /**
     * Добавить игрока в дом другого игрока (второй жилец).
     *
     * @param player   кого добавить — у него не должно быть дома
     * @param toPlayer в чей дом
     */
    public Result addMember(UUID player, UUID toPlayer, int maxMembers) {
        if (player.equals(toPlayer)) {
            return Result.DUPLICATE;
        }
        if (homeOf(player).isPresent()) {
            return Result.ALREADY_HOUSED;
        }
        Optional<Home> target = homeOf(toPlayer);
        if (target.isEmpty()) {
            return Result.TARGET_NOT_HOUSED;
        }
        Home home = target.get();
        if (home.members.size() >= maxMembers) {
            return Result.FULL;
        }
        home.members.add(player);
        touch();
        return Result.OK;
    }

    /** Задать место дома игрока. @return false, если у игрока нет дома */
    public boolean setPos(UUID player, @Nullable GlobalPos pos) {
        Optional<Home> found = homeOf(player);
        if (found.isEmpty()) {
            return false;
        }
        Home home = found.get();
        home.pos = pos;
        if (home.walls != null && pos != null && !home.walls.near(pos.pos(), 24)) { // дом теперь в другом месте
            home.walls = null;
            home.rooms.clear();
        }
        touch();
        return true;
    }

    /** Снять игрока с дома. Пустой дом удаляется. @return false, если игрок был без дома */
    public boolean remove(UUID player) {
        Optional<Home> found = homeOf(player);
        if (found.isEmpty()) {
            return false;
        }
        Home home = found.get();
        home.members.remove(player);
        if (home.members.isEmpty()) {
            homes.remove(home.id());
        }
        touch();
        return true;
    }

    /** Одобренный дом игрока. */
    public Optional<Home> homeOf(UUID player) {
        for (Home home : homes.values()) {
            if (home.approved && home.members.contains(player)) {
                return Optional.of(home);
            }
        }
        return Optional.empty();
    }

    /** Одобренные дома. */
    public Collection<Home> homes() {
        return homes.values().stream().filter(h -> h.approved).toList();
    }

    public void rememberName(UUID player, String name) {
        if (!name.equals(knownNames.get(player))) {
            knownNames.put(player, name);
            setDirty();
        }
    }

    public Map<UUID, String> knownNames() {
        return Collections.unmodifiableMap(knownNames);
    }

    // ---------------------------------------------------------------- сохранение

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putInt("nextId", nextId);
        ListTag homeList = new ListTag();
        for (Home home : homes.values()) {
            CompoundTag homeTag = new CompoundTag();
            homeTag.putInt("id", home.id());
            ListTag members = new ListTag();
            for (UUID member : home.members) {
                members.add(NbtUtils.createUUID(member));
            }
            homeTag.put("members", members);
            if (home.pos() != null) {
                GlobalPos.CODEC.encodeStart(NbtOps.INSTANCE, home.pos())
                        .ifSuccess(posTag -> homeTag.put("pos", posTag));
            }
            if (!home.approved) homeTag.putBoolean("marked", true); // записи до Р2 — все одобренные
            if (home.closed) homeTag.putBoolean("closed", true);
            if (home.walls != null) homeTag.put("walls", home.walls.save());
            if (!home.rooms.isEmpty()) homeTag.putLongArray("rooms", home.rooms.stream().mapToLong(BlockPos::asLong).toArray());
            homeList.add(homeTag);
        }
        tag.put("homes", homeList);

        ListTag names = new ListTag();
        knownNames.forEach((uuid, name) -> {
            CompoundTag entry = new CompoundTag();
            entry.putUUID("uuid", uuid);
            entry.putString("name", name);
            names.add(entry);
        });
        tag.put("knownNames", names);
        return tag;
    }

    public static HomeData load(CompoundTag tag, HolderLookup.Provider registries) {
        HomeData data = new HomeData();
        data.nextId = Math.max(1, tag.getInt("nextId"));
        for (Tag t : tag.getList("homes", Tag.TAG_COMPOUND)) {
            CompoundTag homeTag = (CompoundTag) t;
            List<UUID> members = new ArrayList<>();
            for (Tag m : homeTag.getList("members", Tag.TAG_INT_ARRAY)) {
                members.add(NbtUtils.loadUUID(m));
            }
            GlobalPos pos = null;
            if (homeTag.contains("pos")) {
                pos = GlobalPos.CODEC.parse(NbtOps.INSTANCE, homeTag.get("pos")).result().orElse(null);
            }
            Home home = new Home(homeTag.getInt("id"), members, pos);
            home.approved = !homeTag.getBoolean("marked");
            home.closed = homeTag.getBoolean("closed");
            if (homeTag.contains("walls")) home.walls(PlayerHomes.Home.load(homeTag.getCompound("walls")));
            for (long room : homeTag.getLongArray("rooms")) home.rooms.add(BlockPos.of(room));
            data.homes.put(home.id(), home);
            data.nextId = Math.max(data.nextId, home.id() + 1);
        }
        for (Tag t : tag.getList("knownNames", Tag.TAG_COMPOUND)) {
            CompoundTag entry = (CompoundTag) t;
            data.knownNames.put(entry.getUUID("uuid"), entry.getString("name"));
        }
        return data;
    }

    /** Для тестов: полное совпадение содержимого. */
    public boolean sameContent(HomeData other) {
        return nextId == other.nextId
                && List.copyOf(homes.values()).equals(List.copyOf(other.homes.values()))
                && knownNames.equals(other.knownNames);
    }

    // ---------------------------------------------------------------- дом

    public static final class Home {
        private final int id;
        private final List<UUID> members;
        @Nullable
        private GlobalPos pos;
        private boolean approved = true;
        /** Хозяин попросил гостей не звать: стены сами не ищем. */
        private boolean closed;
        @Nullable
        private PlayerHomes.Home walls;
        /** Кровати, на которые строитель поставил печать «для соседа»: ещё никем не заняты. */
        private final List<BlockPos> rooms = new ArrayList<>();

        Home(int id, List<UUID> members, @Nullable GlobalPos pos) {
            this.id = id;
            this.members = members;
            this.pos = pos;
        }

        public int id() {
            return id;
        }

        public List<UUID> members() {
            return Collections.unmodifiableList(members);
        }

        /** Есть печать или одобрение командой; нет — игрок отметил дом сам или дом построен для соседа. */
        public boolean approved() {
            return approved;
        }

        public boolean closed() {
            return closed;
        }

        /** Дверь и клетки внутри; null — ещё не нашлись (дом не закрыт) или гостей не звать. */
        @Nullable
        public PlayerHomes.Home walls() {
            return walls;
        }

        private void walls(PlayerHomes.Home w) {
            if (walls != null && w != walls) w.visited(walls);
            w.home = this;
            walls = w;
        }

        /** Свободные кровати для соседа; после правки — {@link HomeData#touch}. */
        public List<BlockPos> rooms() {
            return rooms;
        }

        /** Место дома (позиция одобрившего игрока или из «/viva admin home setpos»); null — не задано. Для набегов. */
        @Nullable
        public GlobalPos pos() {
            return pos;
        }

        @Override
        public boolean equals(Object o) {
            return o instanceof Home h && id == h.id && members.equals(h.members) && Objects.equals(pos, h.pos) && approved == h.approved
                    && closed == h.closed && rooms.equals(h.rooms) && Objects.equals(walls, h.walls);
        }

        @Override
        public int hashCode() {
            return Objects.hash(id, members, pos);
        }
    }
}
