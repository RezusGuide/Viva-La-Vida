package dev.rezus.vivacore.zones;

import dev.rezus.vivacore.VivaConfig;
import dev.rezus.vivacore.VivaCore;
import dev.rezus.vivacore.compat.FtbChunksCompat;
import dev.rezus.vivacore.home.HomeData;
import dev.rezus.vivacore.protection.SiteProtection;
import dev.rezus.vivacore.protection.SporeGuard;
import dev.rezus.vivacore.shield.Shields;
import dev.rezus.vivacore.structures.Structures;
import dev.rezus.vivacore.village.Marks;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Обитатели построек Spore и Spore Inquisition (жалоба игроков 30.12: лаборатории пустые).
 * <p>
 * Пусто по двум причинам. До стадии {@code protection.sporeOpenStage} {@link SporeGuard} не пускает в мир никого из Spore, и
 * постройки, созданные раньше, остались без жителей навсегда. А список мобов лабораторий в настройке самой Spore у нас пуст.
 * <p>
 * Что делаем, когда заражение открыто, Нексус цел и игрок подошёл: один раз на постройку ставим её обитателей (отметка — в
 * данных мира; кому не хватило места, встанет позже), а в лабораториях (тег {@code spore:laboratories}) заражённые понемногу
 * появляются снова, пока игрок рядом. Блоков не меняем. Где живут игроки — дом, кровать, приват, деревня, щит — не заселяем.
 * <p>
 * Цена: раз в 2 секунды на игрока — ссылки на постройки в 81 загруженном чанке; чанки ради этого не грузятся. Номера в
 * «09 Тесты» нет — DwellersGameTests.
 */
public final class Dwellers {
    private Dwellers() {}

    private static final TagKey<Structure> LABS = TagKey.create(Registries.STRUCTURE, ResourceLocation.fromNamespaceAndPath("spore", "laboratories"));
    private static final int EVERY = 40, TRIES = 30, HOME_MARGIN = 8;

    /** Постройка: ключ в данных мира, коробка целиком, коробки частей, кто в ней живёт («тип|вес»). */
    record Site(String key, boolean lab, BoundingBox box, List<BoundingBox> rooms, List<String> pool) {}

    static final class Data extends SavedData {
        static final String ID = "vivacore_dwellers";
        private static final Factory<Data> FACTORY = new Factory<>(Data::new, Data::load, null);
        /** Постройка → сколько обитателей ещё не встало; 0 — заселена. */
        final Map<String, Integer> left = new HashMap<>();
        /** Кровати игроков: хозяин может быть не в сети. */
        final Map<UUID, BlockPos> beds = new HashMap<>();

        static Data get(MinecraftServer server) {
            return server.overworld().getDataStorage().computeIfAbsent(FACTORY, ID);
        }

        static Data load(CompoundTag tag, HolderLookup.Provider registries) {
            Data d = new Data();
            CompoundTag sites = tag.getCompound("sites"), beds = tag.getCompound("beds");
            for (String k : sites.getAllKeys()) d.left.put(k, sites.getInt(k));
            for (String k : beds.getAllKeys()) d.beds.put(UUID.fromString(k), BlockPos.of(beds.getLong(k)));
            return d;
        }

        @Override
        public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
            CompoundTag sites = new CompoundTag(), owners = new CompoundTag();
            left.forEach(sites::putInt);
            beds.forEach((id, pos) -> owners.putLong(id.toString(), pos.asLong()));
            tag.put("sites", sites);
            tag.put("beds", owners);
            return tag;
        }
    }

    /** Когда лаборатория пополнялась в последний раз (время мира). */
    private static final Map<String, Long> REFILLED = new HashMap<>();

    static void reset() {
        REFILLED.clear();
    }

    /** Из {@link Front#onServerTick}: фронт есть, стадия открыта. */
    static void tick(MinecraftServer server, List<ServerPlayer> players) {
        if (!VivaConfig.dwellersEnabled() || server.getTickCount() % EVERY >= 20) return;
        for (ServerPlayer p : server.getPlayerList().getPlayers()) rememberBed(p);
        Map<String, Site> near = new HashMap<>();
        for (ServerPlayer p : players) collect(p.serverLevel(), p.blockPosition(), near);
        for (Site s : near.values()) visit(server.overworld(), s);
    }

    private static void rememberBed(ServerPlayer p) {
        Data d = Data.get(p.server);
        BlockPos bed = p.getRespawnDimension() == ServerLevel.OVERWORLD ? p.getRespawnPosition() : null;
        BlockPos was = bed == null ? d.beds.remove(p.getUUID()) : d.beds.put(p.getUUID(), bed.immutable());
        if (!java.util.Objects.equals(was, bed)) d.setDirty();
    }

    // ---------------------------------------------------------------- какие постройки рядом

    private static void collect(ServerLevel level, BlockPos at, Map<String, Site> out) {
        int reach = VivaConfig.dwellersReach();
        ChunkPos c = new ChunkPos(at);
        int r = (reach >> 4) + 1;
        var registry = level.registryAccess().registryOrThrow(Registries.STRUCTURE);
        for (int x = c.x - r; x <= c.x + r; x++) {
            for (int z = c.z - r; z <= c.z + r; z++) {
                LevelChunk chunk = level.getChunkSource().getChunkNow(x, z);
                if (chunk == null) continue;
                for (var e : chunk.getAllReferences().entrySet()) {
                    ResourceLocation id = registry.getKey(e.getKey());
                    if (id == null || !ours(id.toString())) continue;
                    for (long start : e.getValue()) {
                        String key = id + "@" + ChunkPos.getX(start) + "," + ChunkPos.getZ(start);
                        if (out.containsKey(key)) continue;
                        LevelChunk home = level.getChunkSource().getChunkNow(ChunkPos.getX(start), ChunkPos.getZ(start));
                        StructureStart s = home == null ? null : home.getStartForStructure(e.getKey());
                        if (s == null || !s.isValid() || distance(s.getBoundingBox(), at) > reach) continue;
                        boolean lab = registry.wrapAsHolder(e.getKey()).is(LABS);
                        out.put(key, new Site(key, lab, s.getBoundingBox(), s.getPieces().stream().map(p -> p.getBoundingBox()).toList(),
                                lab ? List.copyOf(VivaConfig.dwellersLabMobs()) : natives(e.getKey())));
                    }
                }
            }
        }
    }

    /** Постройка заражения, но не арена и не финал Inquisition. */
    static boolean ours(String id) {
        return VivaConfig.protectionSporeNamespaces().contains(id.substring(0, id.indexOf(':'))) && !VivaConfig.dwellersExcept().contains(id);
    }

    /** Кого сама постройка называет своими; пусто — мобы фронта. Растущее (вервы) не берём. */
    private static List<String> natives(Structure s) {
        List<String> out = new ArrayList<>();
        s.spawnOverrides().values().forEach(o -> o.spawns().unwrap().forEach(d -> {
            if (SporeGuard.isSporeType(d.type) && !Front.grows(d.type)) out.add(BuiltInRegistries.ENTITY_TYPE.getKey(d.type) + "|" + d.getWeight().asInt());
        }));
        return out;
    }

    private static double distance(BoundingBox b, BlockPos p) {
        double x = Math.max(0, Math.max(b.minX() - p.getX(), p.getX() - b.maxX())), y = Math.max(0, Math.max(b.minY() - p.getY(), p.getY() - b.maxY())),
                z = Math.max(0, Math.max(b.minZ() - p.getZ(), p.getZ() - b.maxZ()));
        return Math.sqrt(x * x + y * y + z * z);
    }

    // ---------------------------------------------------------------- заселение

    /** Сколько обитателей положено по площади. */
    static int due(BoundingBox b) {
        return Mth.clamp(b.getXSpan() * b.getZSpan() / Math.max(1, VivaConfig.dwellersArea()), VivaConfig.dwellersMin(), Math.max(VivaConfig.dwellersMin(), VivaConfig.dwellersMax()));
    }

    /** Игрок рядом с постройкой. @return сколько обитателей встало сейчас */
    static int visit(ServerLevel level, Site s) {
        MinecraftServer server = level.getServer();
        if (SporeGuard.locked(server) || Structures.nexusDestroyed(server) || !Front.covers(level, s.box().getCenter()) || lived(level, s.box())) return 0;
        Data d = Data.get(server);
        Integer left = d.left.get(s.key());
        if (left == null) { // первый раз: кто уже есть, тот считается
            left = Math.max(0, due(s.box()) - inside(level, s.box()));
            d.left.put(s.key(), left);
            d.setDirty();
            VivaCore.LOGGER.info("Viva Core: постройка {}: заселяем, обитателей {}", s.key(), left);
        }
        int n = 0;
        if (left > 0) {
            while (n < left && place(level, s, true)) n++;
            if (n > 0) {
                d.left.put(s.key(), left - n);
                d.setDirty();
            }
            REFILLED.put(s.key(), level.getGameTime());
        } else if (s.lab()) {
            n = refill(level, s, level.getGameTime());
        }
        return n;
    }

    /** Лаборатория пополняется: раз в срок, по нескольку и не больше, чем положено постройке. */
    static int refill(ServerLevel level, Site s, long now) {
        long was = REFILLED.computeIfAbsent(s.key(), k -> now);
        if (VivaConfig.dwellersRefill() <= 0 || now >= was && now - was < VivaConfig.dwellersRefillSeconds() * 20L) return 0;
        REFILLED.put(s.key(), now);
        int n = 0, room = Math.min(VivaConfig.dwellersRefill(), due(s.box()) - inside(level, s.box()));
        while (n < room && place(level, s, false)) n++;
        return n;
    }

    private static int inside(ServerLevel level, BoundingBox box) {
        return level.getEntitiesOfClass(Mob.class, AABB.of(box), m -> m.isAlive() && SporeGuard.isSporeType(m.getType()) && !Front.grows(m.getType())).size();
    }

    /** Живут ли тут игроки или жители: дом, кровать, приват, здание деревни, щит, наша постройка. */
    static boolean lived(ServerLevel level, BoundingBox box) {
        MinecraftServer server = level.getServer();
        BoundingBox b = box.inflatedBy(HOME_MARGIN);
        for (BlockPos bed : Data.get(server).beds.values()) if (b.isInside(bed)) return true;
        for (HomeData.Home h : HomeData.get(server).all()) {
            if (h.pos() != null && h.pos().dimension() == level.dimension() && b.isInside(h.pos().pos())) return true;
        }
        for (int x = b.minX() >> 4; x <= b.maxX() >> 4; x++) {
            for (int z = b.minZ() >> 4; z <= b.maxZ() >> 4; z++) {
                if (FtbChunksCompat.claimed(level, new ChunkPos(x, z)) || Shields.covers(level, new BlockPos(x << 4, b.minY(), z << 4))) return true;
            }
        }
        BlockPos c = b.getCenter();
        return SiteProtection.isProtected(level, c) || Marks.village(server, c);
    }

    /** Один моб на свободный пол. keep — останется жить тут и без игроков рядом. */
    private static boolean place(ServerLevel level, Site s, boolean keep) {
        String type = pick(s.pool(), level.random);
        if (type == null) type = LabZone.pick(VivaConfig.frontMobs(), Front.distance(level.getServer(), s.box().getCenter().getX(), s.box().getCenter().getZ()), level.random);
        if (type == null) return false;
        for (int i = 0; i < TRIES; i++) {
            BlockPos at = floor(level, s.rooms().get(level.random.nextInt(s.rooms().size())), level.random, i < TRIES * 2 / 3);
            if (at == null || seen(level, at)) continue;
            Mob m = Front.spawn(level, type, at, MobSpawnType.STRUCTURE);
            if (m == null) continue;
            Front.dweller(m); // сколько их, решает постройка, а не предел у игрока: иначе в лаборатории пусто, когда снаружи тесно
            if (keep) {
                m.removeTag(Front.TAG);
                m.setPersistenceRequired();
            }
            return true;
        }
        return false;
    }

    @Nullable
    static String pick(List<String> pool, RandomSource random) {
        int sum = 0;
        for (String s : pool) sum += weight(s);
        if (sum <= 0) return null;
        int at = random.nextInt(sum);
        for (String s : pool) if ((at -= weight(s)) < 0) return s.substring(0, s.indexOf('|')).trim();
        return null;
    }

    private static int weight(String s) {
        return Integer.parseInt(s.substring(s.indexOf('|') + 1).trim());
    }

    /** Случайное место на полу в коробке: вниз от случайной высоты до опоры. */
    @Nullable
    private static BlockPos floor(ServerLevel level, BoundingBox b, RandomSource random, boolean roofed) {
        int x = b.minX() + random.nextInt(b.getXSpan()), z = b.minZ() + random.nextInt(b.getZSpan());
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos(x, b.minY() + random.nextInt(b.getYSpan()), z);
        if (!level.isPositionEntityTicking(at) || !level.getBlockState(at).getCollisionShape(level, at).isEmpty()) return null;
        while (at.getY() >= b.minY()) {
            BlockPos under = at.below();
            var state = level.getBlockState(under);
            if (!state.getCollisionShape(level, under).isEmpty()) {
                return state.isFaceSturdy(level, under, Direction.UP) && level.getFluidState(at).isEmpty() && !(roofed && level.canSeeSky(at)) ? at.immutable() : null;
            }
            at.move(Direction.DOWN);
        }
        return null;
    }

    /** На глазах у игрока или вплотную к нему никто не встаёт. */
    private static boolean seen(ServerLevel level, BlockPos at) {
        Vec3 head = Vec3.atBottomCenterOf(at).add(0, 1.5, 0);
        for (ServerPlayer p : level.players()) {
            double d = p.distanceToSqr(head);
            if (d < Mth.square(VivaConfig.dwellersAway())) return true;
            if (d < 64 * 64 && level.clip(new ClipContext(p.getEyePosition(), head, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, p)).getType() == HitResult.Type.MISS) return true;
        }
        return false;
    }
}
