package dev.rezus.vivacore.planets;

import dev.rezus.vivacore.VivaConfig;
import dev.rezus.vivacore.VivaCore;
import dev.rezus.vivacore.planets.PlanetData.Hearth;
import dev.rezus.vivacore.planets.PlanetData.Phase;
import dev.rezus.vivacore.planets.PlanetData.State;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;

/**
 * Очаги планеты: курган Spore и растущее рядом. Стоят в постройках планеты ({@code hearth.structure}: на Луне и Марсе — станции Northstar, дальше — наши обломки) и один
 * — недалеко от первой посадки. Где стоит база, считаем по правилу генерации, не загружая чанков; очаг встаёт, когда игрок
 * подошёл. Выжгли всё растущее — очки; с постройкой потом делают дело планеты ({@link Planet.Deed}): возвращают воздух
 * или ставят маяк, — и заражённых рядом больше не бывает. На ожившей станции растят теплицу. На месте убитого новый очаг не встаёт.
 */
final class Hearths {
    private Hearths() {}

    /** Растущее очага и его охрана. */
    static final String TAG = "vivacore_planet_hearth", GUARD = "vivacore_planet_guard";
    /** Как далеко от очага заражаются блоки и может расти новое. */
    private static final int REACH = 24;
    /** С какого расстояния очаг встаёт. */
    private static final int WAKE = 64;

    /** Сетка построек измерения: где они могут быть. */
    private record Grid(Structure structure, RandomSpreadStructurePlacement placement, long seed) {}

    private static final Map<String, Optional<Grid>> GRIDS = new HashMap<>();

    static void reset() {
        GRIDS.clear();
    }

    @Nullable
    private static Grid grid(ServerLevel level, Planet planet) {
        if (planet.hearthStructure() == null || planet.hearthCore().isEmpty()) return null;
        return GRIDS.computeIfAbsent(planet.id(), k -> {
            Structure structure = level.registryAccess().registryOrThrow(Registries.STRUCTURE).get(planet.hearthStructure());
            var state = level.getChunkSource().getGeneratorState();
            if (structure != null) for (var set : state.possibleStructureSets()) {
                if (set.value().structures().stream().anyMatch(e -> e.structure().value() == structure)
                        && set.value().placement() instanceof RandomSpreadStructurePlacement placement) {
                    return Optional.of(new Grid(structure, placement, state.getLevelSeed()));
                }
            }
            VivaCore.LOGGER.warn("Viva Core: у планеты {} нет построек {} — очаги только у посадки", planet.id(), planet.hearthStructure());
            return Optional.empty();
        }).orElse(null);
    }

    /** Чанки построек в cells клетках сетки вокруг точки. */
    private static List<ChunkPos> around(Grid grid, BlockPos pos, int cells) {
        List<ChunkPos> out = new ArrayList<>();
        int step = grid.placement.spacing(), cx = Math.floorDiv(pos.getX() >> 4, step), cz = Math.floorDiv(pos.getZ() >> 4, step);
        for (int x = cx - cells; x <= cx + cells; x++) for (int z = cz - cells; z <= cz + cells; z++) {
            out.add(grid.placement.getPotentialStructureChunk(grid.seed, x * step, z * step));
        }
        return out;
    }

    // ---------------------------------------------------------------- где очаги

    /** Первая посадка на планету: один очаг на поверхности неподалёку, чтобы цель была видна сразу. */
    static void first(ServerLevel level, Planet planet, State s, BlockPos landing) {
        if (planet.hearthCore().isEmpty() || s.hearths.stream().anyMatch(h -> !h.base)) return;
        double a = level.random.nextDouble() * Mth.TWO_PI, r = VivaConfig.planetsFirstHearthMin()
                + level.random.nextDouble() * Math.max(0, VivaConfig.planetsFirstHearthMax() - VivaConfig.planetsFirstHearthMin());
        BlockPos at = landing.offset((int) Math.round(Math.cos(a) * r), 0, (int) Math.round(Math.sin(a) * r));
        s.hearths.add(new Hearth(ChunkPos.asLong(at), false, at));
        PlanetData.get(level.getServer()).setDirty();
    }

    static boolean grows(State s, BlockPos pos) {
        for (Hearth h : s.hearths) if (h.phase == Phase.ALIVE && h.pos.distSqr(pos) <= REACH * REACH) return true;
        return false;
    }

    /** У станции с воздухом заражённые не появляются. */
    static boolean quiet(State s, BlockPos pos) {
        double r = VivaConfig.planetsAirQuiet();
        for (Hearth h : s.hearths) if (h.base && h.phase == Phase.DONE && h.pos.distSqr(pos) <= r * r) return true;
        return false;
    }

    private static double flat(BlockPos a, BlockPos b) {
        return Math.sqrt(Mth.square((double) a.getX() - b.getX()) + Mth.square((double) a.getZ() - b.getZ()));
    }

    /** Ближайший живой очаг: где он; null — рядом больше нет. */
    @Nullable
    static BlockPos nearest(ServerLevel level, Planet planet, State s, BlockPos from) {
        BlockPos best = null;
        for (Hearth h : s.hearths) if ((h.phase == Phase.SEEN || h.phase == Phase.ALIVE) && (best == null || flat(h.pos, from) < flat(best, from))) best = h.pos;
        Grid grid = grid(level, planet);
        if (grid != null) for (ChunkPos c : around(grid, from, 2)) {
            BlockPos at = c.getMiddleBlockPosition(from.getY());
            if (s.hearth(c.toLong(), true) == null && (best == null || flat(at, from) < flat(best, from))) best = at;
        }
        return best;
    }

    /** «340 блоков, северо-восток» или «под тобой». Строка key берёт расстояние и сторону, key.below — глубину. */
    @Nullable
    static Component arrow(ServerPlayer p, Planet planet, String key) {
        BlockPos at = nearest(p.serverLevel(), planet, Planets.state(p.server, planet), p.blockPosition());
        return at == null ? null : point(p, at, key);
    }

    /** Ближайшая выжженная постройка, где дело ещё не сделано. */
    @Nullable
    static Component station(ServerPlayer p, Planet planet) {
        return Planets.state(p.server, planet).hearths.stream().filter(h -> h.phase == Phase.BURNT).map(h -> h.pos)
                .min(java.util.Comparator.comparingDouble(at -> flat(at, p.blockPosition()))).map(at -> point(p, at, Planet.BEACON.equals(planet.site()) ? "vivacore.planets.map.wreck" : "vivacore.planets.map.station")).orElse(null);
    }

    private static Component point(ServerPlayer p, BlockPos at, String key) {
        int far = (int) Math.round(flat(at, p.blockPosition())), down = p.getBlockY() - at.getY();
        if (far < 16 && down > 8) return Component.translatable(key + ".below", down);
        return Component.translatable(key, far, Component.translatable("vivacore.event.side." + side(at.getX() + 0.5 - p.getX(), at.getZ() + 0.5 - p.getZ())));
    }

    /** Сторона света: север — это −z. */
    static String side(double dx, double dz) {
        return new String[] {"n", "ne", "e", "se", "s", "sw", "w", "nw"}[Math.floorMod((int) Math.round(Math.toDegrees(Math.atan2(dx, -dz)) / 45), 8)];
    }

    // ---------------------------------------------------------------- раз в секунду

    static void second(ServerLevel level, Planet planet, State s, List<ServerPlayer> here) {
        discover(level, planet, s, here);
        for (Hearth h : List.copyOf(s.hearths)) {
            switch (h.phase) {
                case SEEN -> {
                    if (near(here, h.pos, WAKE)) plant(level, planet, s, h);
                }
                case ALIVE -> alive(level, h);
                case BURNT -> {
                    if (Planet.BEACON.equals(planet.site())) beacon(level, planet, s, h, here);
                    else if (Planet.AIR.equals(planet.site())) air(level, planet, s, h, here);
                }
                case DONE -> garden(level, planet, s, h, here);
                default -> { }
            }
        }
    }

    private static boolean near(List<ServerPlayer> here, BlockPos pos, double r) {
        for (ServerPlayer p : here) if (flat(p.blockPosition(), pos) <= r) return true;
        return false;
    }

    /** Чанк, где по сетке должна быть постройка, загрузился — смотрим, правда ли она там. */
    private static void discover(ServerLevel level, Planet planet, State s, List<ServerPlayer> here) {
        Grid grid = grid(level, planet);
        if (grid == null) return;
        for (ServerPlayer p : here) for (ChunkPos c : around(grid, p.blockPosition(), 1)) {
            if (s.hearth(c.toLong(), true) != null) continue;
            LevelChunk chunk = level.getChunkSource().getChunkNow(c.x, c.z);
            if (chunk == null) continue;
            StructureStart start = chunk.getStartForStructure(grid.structure);
            boolean there = start != null && start.isValid();
            Hearth h = new Hearth(c.toLong(), true, there ? start.getBoundingBox().getCenter() : c.getMiddleBlockPosition(0));
            if (!there) h.phase = Phase.NONE;
            s.hearths.add(h);
            PlanetData.get(level.getServer()).setDirty();
        }
    }

    /** Поставить очаг. Место ещё грузится — в другой раз. */
    static boolean plant(ServerLevel level, Planet planet, State s, Hearth h) {
        List<BlockPos> floors = h.base ? inside(level, planet, h) : outside(level, h);
        if (floors == null) return false;
        EntityType<?> core = EntityType.byString(planet.hearthCore()).orElse(null);
        if (core == null || floors.size() < 8) {
            VivaCore.LOGGER.warn("Viva Core: {} — очагу у {} негде встать", planet.id(), h.pos.toShortString());
            h.phase = Phase.NONE;
            PlanetData.get(level.getServer()).setDirty();
            return false;
        }
        // обломок стоит под небом: курган прячем под обшивку — там тень, и отсек можно закрыть
        List<BlockPos> under = h.base ? floors.stream().filter(p -> !level.canSeeSky(p)).toList() : floors;
        List<BlockPos> rooms = under.size() < 8 ? floors : under;
        // курган — где просторнее всего: больше всего пола рядом
        BlockPos center = null;
        int best = -1;
        for (int i = 0; i < 48; i++) {
            BlockPos p = rooms.get(level.random.nextInt(rooms.size()));
            int n = 0;
            for (BlockPos q : rooms) if (q.distSqr(p) <= 36) n++;
            if (n > best && level.noCollision(core.getDimensions().makeBoundingBox(p.getX() + 0.5, p.getY(), p.getZ() + 0.5).inflate(0.6, 0, 0.6))) {
                best = n;
                center = p;
            }
        }
        if (center == null) center = rooms.get(0);
        BlockPos middle = center;
        h.pos = center;
        h.phase = Phase.ALIVE;
        h.missing = 0;
        h.alive.clear();
        grow(level, planet, h, planet.hearthCore(), center);
        List<BlockPos> close = new ArrayList<>(floors.stream().filter(p -> p.distSqr(middle) >= 9 && p.distSqr(middle) <= 144).toList());
        int want = planet.hearthGrowth().isEmpty() ? 0 : 2 + level.random.nextInt(2);
        for (int i = 0; i < 24 && want > 0 && !close.isEmpty(); i++) {
            String id = planet.hearthGrowth().get(level.random.nextInt(planet.hearthGrowth().size()));
            if (grow(level, planet, h, id, close.remove(level.random.nextInt(close.size())))) want--;
        }
        if (h.alive.isEmpty()) {
            h.phase = Phase.SEEN;
            return false;
        }
        int guards = VivaConfig.planetsHearthGuard();
        for (int i = 0; i < 40 && guards > 0; i++) {
            BlockPos at = floors.get(level.random.nextInt(floors.size()));
            String id = PlanetMobs.pick(planet, Planets.infection(level.getServer(), planet), level.random);
            if (at.distSqr(center) > 24 * 24 || id == null) continue;
            Mob m = PlanetMobs.spawn(level, planet, id, at, MobSpawnType.STRUCTURE, PlanetMobs.TAG, GUARD);
            if (m == null) continue;
            m.setPersistenceRequired();
            guards--;
        }
        carpet(level, planet, close, center);
        PlanetData.get(level.getServer()).setDirty();
        VivaCore.LOGGER.info("Viva Core: {} — очаг у {}, растущего {}", planet.id(), center.toShortString(), h.alive.size());
        return true;
    }

    private static boolean grow(ServerLevel level, Planet planet, Hearth h, String id, BlockPos at) {
        Mob m = PlanetMobs.spawn(level, planet, id, at, MobSpawnType.EVENT, TAG);
        if (m == null) return false;
        if (id.equals("spore:mound")) {
            CompoundTag tag = m.saveWithoutId(new CompoundTag());
            tag.putInt("max_age", 2);
            m.load(tag);
        }
        m.setPersistenceRequired();
        h.alive.add(m.getUUID());
        return true;
    }

    /** Грибница на полу и поросль над ней. */
    private static void carpet(ServerLevel level, Planet planet, List<BlockPos> floors, BlockPos center) {
        Block ground = block(planet.hearthGround());
        List<Block> plants = planet.hearthPlants().stream().map(Hearths::block).filter(b -> b != Blocks.AIR).toList();
        for (BlockPos p : floors) {
            double near = 1 - Math.sqrt(p.distSqr(center)) / 13;
            BlockState under = level.getBlockState(p.below());
            if (level.random.nextDouble() > near * 1.3 || !level.getBlockState(p).isAir() || under.hasBlockEntity()
                    || !under.isCollisionShapeFullBlock(level, p.below()) || under.getDestroySpeed(level, p.below()) < 0) continue;
            if (ground != Blocks.AIR) level.setBlockAndUpdate(p.below(), ground.defaultBlockState());
            if (!plants.isEmpty() && level.random.nextInt(3) == 0) {
                BlockState plant = plants.get(level.random.nextInt(plants.size())).defaultBlockState();
                if (plant.canSurvive(level, p)) level.setBlockAndUpdate(p, plant);
            }
        }
    }

    private static Block block(String id) {
        return id.isEmpty() ? Blocks.AIR : BuiltInRegistries.BLOCK.get(ResourceLocation.parse(id));
    }

    /** Полы внутри постройки; null — ещё не всё загружено. */
    @Nullable
    private static List<BlockPos> inside(ServerLevel level, Planet planet, Hearth h) {
        Grid grid = grid(level, planet);
        LevelChunk chunk = level.getChunkSource().getChunkNow(ChunkPos.getX(h.key), ChunkPos.getZ(h.key));
        if (grid == null || chunk == null) return null;
        StructureStart start = chunk.getStartForStructure(grid.structure);
        if (start == null || !start.isValid()) return List.of();
        List<BlockPos> out = new ArrayList<>();
        for (StructurePiece piece : start.getPieces()) {
            BoundingBox b = piece.getBoundingBox();
            // дальние крылья не грузим: очаг встаёт в том, что рядом с началом
            if (flat(b.getCenter(), start.getBoundingBox().getCenter()) > 48) continue;
            for (int x = b.minX() >> 4; x <= b.maxX() >> 4; x++) for (int z = b.minZ() >> 4; z <= b.maxZ() >> 4; z++) {
                if (!level.isPositionEntityTicking(new BlockPos(x << 4, b.minY(), z << 4))) return null;
            }
            floors(level, b, out);
        }
        return out;
    }

    /**
     * Полы внутри короба, не считая стен. Обычные циклы, а не BlockPos.betweenClosed: у перегородки толщиной в блок без стен
     * остаётся ширина −1, и тот перебор не кончается — уходит через всю планету и грузит её прямо в тике (зависание, 30.12).
     */
    static void floors(ServerLevel level, BoundingBox b, List<BlockPos> out) {
        for (int x = b.minX() + 1; x < b.maxX(); x++) for (int z = b.minZ() + 1; z < b.maxZ(); z++) {
            if (!level.hasChunk(x >> 4, z >> 4)) continue;
            for (int y = b.minY() + 1; y < b.maxY(); y++) {
                BlockPos p = new BlockPos(x, y, z);
                if (PlanetMobs.floor(level, p)) out.add(p);
            }
        }
    }

    /** Полы на поверхности вокруг точки; null — ещё не загружено. */
    @Nullable
    private static List<BlockPos> outside(ServerLevel level, Hearth h) {
        if (!level.isPositionEntityTicking(h.pos)) return null;
        List<BlockPos> out = new ArrayList<>();
        for (int dx = -14; dx <= 14; dx++) for (int dz = -14; dz <= 14; dz++) {
            int x = h.pos.getX() + dx, z = h.pos.getZ() + dz;
            if (!level.hasChunk(x >> 4, z >> 4)) return null;
            BlockPos p = new BlockPos(x, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z), z);
            if (PlanetMobs.floor(level, p)) out.add(p);
        }
        return out;
    }

    /** Растущее пропало само (ушло под землю, его убрала Spore): пока цело хоть одно — ждём, иначе очаг встанет заново. */
    private static void alive(ServerLevel level, Hearth h) {
        if (!level.isPositionEntityTicking(h.pos)) return;
        List<UUID> gone = h.alive.stream().filter(u -> level.getEntity(u) == null).toList();
        if (gone.isEmpty()) {
            h.missing = 0;
            return;
        }
        if (++h.missing < 15) return;
        h.missing = 0;
        h.alive.removeAll(gone);
        if (h.alive.isEmpty()) h.phase = Phase.SEEN;
        PlanetData.get(level.getServer()).setDirty();
    }

    /** Погибло что-то растущее. near — игроки, которым это засчитано; пусто — погибло без них. */
    static void died(ServerLevel level, Planet planet, State s, Entity e, List<ServerPlayer> near) {
        if (!e.getTags().contains(TAG)) return;
        for (Hearth h : s.hearths) {
            if (!h.alive.remove(e.getUUID())) continue;
            PlanetData.get(level.getServer()).setDirty();
            if (!h.alive.isEmpty() || h.phase != Phase.ALIVE) return;
            if (near.isEmpty()) {
                h.phase = Phase.SEEN;
                return;
            }
            String site = planet.site();
            boolean station = h.base && site != null && s.stations < planet.deeds().get(site).times();
            h.phase = station ? Phase.BURNT : Phase.DONE;
            for (ServerPlayer p : near) p.sendSystemMessage(Component.translatable(!station ? "vivacore.planets.hearth.burnt" : site.equals(Planet.BEACON) ? "vivacore.planets.hearth.beacon"
                    : "vivacore.planets.hearth.station", station ? Math.max(1, planet.deeds().get(site).hold() / 60) : 0));
            Planets.score(level.getServer(), planet, VivaConfig.planetsHearthPoints(), near);
            return;
        }
    }

    // ---------------------------------------------------------------- вернуть воздух

    /** Выжженная станция: воздух держится сколько надо подряд — она снова живая. */
    static void air(ServerLevel level, Planet planet, State s, Hearth h, List<ServerPlayer> here) {
        List<ServerPlayer> near = here.stream().filter(p -> p.blockPosition().distSqr(h.pos) <= 48 * 48).toList();
        if (near.isEmpty() || !level.isPositionEntityTicking(h.pos)) return;
        if (!PlanetAir.room(level, h.pos, VivaConfig.planetsAirBlocks())) {
            if (h.air > 0) for (ServerPlayer p : near) p.displayClientMessage(Component.translatable("vivacore.planets.air.lost"), true);
            h.air = 0;
            return;
        }
        Planet.Deed deed = planet.deeds().get(Planet.AIR);
        int all = deed.hold();
        if (++h.air < all) {
            for (ServerPlayer p : near) p.displayClientMessage(Component.translatable("vivacore.planets.air.holds", clock(h.air), clock(all)), true);
            return;
        }
        h.phase = Phase.DONE;
        s.stations++;
        PlanetData.get(level.getServer()).setDirty();
        for (ServerPlayer p : here) p.sendSystemMessage(Component.translatable("vivacore.planets.air.done", s.stations));
        Planet.Deed garden = planet.deeds().get(Planet.GARDEN);
        if (garden != null && s.gardens < garden.times()) for (ServerPlayer p : near) p.sendSystemMessage(Component.translatable("vivacore.planets.garden.hint", garden.need()));
        Planets.score(level.getServer(), planet, deed.score(), near);
    }

    // ---------------------------------------------------------------- маяк

    /** Маяк ищем не дальше стольких блоков от выжженного очага; держать его — стоя не дальше HOLD. */
    private static final int BEACON_REACH = 16, HOLD = 24;

    /** Выжженный обломок: у маяка держатся hold секунд подряд, а заражённые идут на него волнами. Маяк сломали или все отошли — сначала. */
    static void beacon(ServerLevel level, Planet planet, State s, Hearth h, List<ServerPlayer> here) {
        Planet.Deed deed = planet.deeds().get(Planet.BEACON);
        boolean stands = level.isPositionEntityTicking(h.pos) && near(here, h.pos, 48) && standing(level, h, deed);
        List<ServerPlayer> near = !stands ? List.of() : here.stream().filter(p -> p.blockPosition().distSqr(h.beacon) <= HOLD * HOLD).toList();
        if (near.isEmpty()) {
            if (h.air > 0) for (ServerPlayer p : here) if (flat(p.blockPosition(), h.pos) <= 96) p.displayClientMessage(Component.translatable("vivacore.planets.beacon.lost"), true);
            h.air = 0;
            return;
        }
        if (++h.air < deed.hold()) {
            for (ServerPlayer p : near) p.displayClientMessage(Component.translatable("vivacore.planets.beacon.holds", clock(h.air), clock(deed.hold())), true);
            if (h.air % deed.every() == 1 || deed.every() == 1) wave(level, planet, s, h.beacon, deed.wave(), near);
            return;
        }
        h.phase = Phase.DONE;
        s.stations++;
        PlanetData.get(level.getServer()).setDirty();
        for (ServerPlayer p : here) p.sendSystemMessage(Component.translatable("vivacore.planets.beacon.done", s.stations));
        Planets.score(level.getServer(), planet, deed.score(), near);
    }

    /** Маяк на месте; место помним, чтобы не искать каждую секунду. */
    private static boolean standing(ServerLevel level, Hearth h, Planet.Deed deed) {
        if (h.beacon != null && deed.blocks().contains(level.getBlockState(h.beacon).getBlock())) return true;
        h.beacon = null;
        for (BlockPos p : BlockPos.betweenClosed(h.pos.offset(-BEACON_REACH, -8, -BEACON_REACH), h.pos.offset(BEACON_REACH, 12, BEACON_REACH))) {
            if (level.hasChunk(p.getX() >> 4, p.getZ() >> 4) && deed.blocks().contains(level.getBlockState(p).getBlock())) {
                h.beacon = p.immutable();
                return true;
            }
        }
        return false;
    }

    private static void wave(ServerLevel level, Planet planet, State s, BlockPos at, int count, List<ServerPlayer> near) {
        for (int i = 0; i < count && !PlanetMobs.full(planet); i++) {
            BlockPos from = PlanetMobs.spot(level, s, at, 20, 36, 6, level.random);
            String id = PlanetMobs.pick(planet, Planets.infection(level.getServer(), planet), level.random);
            Mob m = from == null || id == null ? null : PlanetMobs.spawn(level, planet, id, from, MobSpawnType.EVENT, PlanetMobs.TAG);
            if (m != null) m.setTarget(near.get(level.random.nextInt(near.size())));
        }
    }

    // ---------------------------------------------------------------- теплица

    /** На ожившей станции выросло need растений — очки, один раз на станцию. Смотрим раз в десять секунд и только рядом с игроком. */
    private static void garden(ServerLevel level, Planet planet, State s, Hearth h, List<ServerPlayer> here) {
        Planet.Deed deed = planet.deeds().get(Planet.GARDEN);
        if (deed == null || !h.base || h.garden || s.gardens >= deed.times() || level.getServer().getTickCount() % 200 >= 20 || !near(here, h.pos, 32)) return;
        grown(level, planet, s, h, here.stream().filter(p -> p.blockPosition().distSqr(h.pos) <= 48 * 48).toList());
    }

    static void grown(ServerLevel level, Planet planet, State s, Hearth h, List<ServerPlayer> near) {
        Planet.Deed deed = planet.deeds().get(Planet.GARDEN);
        int n = 0;
        for (BlockPos p : BlockPos.betweenClosed(h.pos.offset(-24, -8, -24), h.pos.offset(24, 8, 24))) {
            if (level.hasChunk(p.getX() >> 4, p.getZ() >> 4) && ripe(level.getBlockState(p), deed) && PlanetAir.has(level, p)) n++;
        }
        if (n < deed.need()) return;
        h.garden = true;
        s.gardens++;
        PlanetData.get(level.getServer()).setDirty();
        for (ServerPlayer p : near) p.sendSystemMessage(Component.translatable("vivacore.planets.garden.done", s.gardens));
        Planets.score(level.getServer(), planet, deed.score(), near);
    }

    /** Растение из списка и выросло до конца; у кого возраста нет — уже выросло. */
    private static boolean ripe(BlockState state, Planet.Deed deed) {
        if (!deed.blocks().contains(state.getBlock())) return false;
        for (var property : state.getProperties()) {
            if (property instanceof IntegerProperty age && age.getName().equals("age")) return state.getValue(age).equals(java.util.Collections.max(age.getPossibleValues()));
        }
        return true;
    }

    private static String clock(int seconds) {
        return seconds / 60 + ":" + String.format(java.util.Locale.ROOT, "%02d", seconds % 60);
    }
}
