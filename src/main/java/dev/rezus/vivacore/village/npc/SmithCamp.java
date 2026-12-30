package dev.rezus.vivacore.village.npc;

import dev.rezus.vivacore.VivaConfig;
import dev.rezus.vivacore.VivaCore;
import dev.rezus.vivacore.home.HomeData;
import dev.rezus.vivacore.structures.SiteType;
import dev.rezus.vivacore.structures.Structures;
import dev.rezus.vivacore.village.Village;
import dev.rezus.vivacore.village.VillageCats;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.TicketType;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

/**
 * Стоянка кузнеца: место на открытой природной земле в {@code smithNear}…{@code smithFar} блоках от границы деревни. Подбираем раз и запоминаем. Мир не
 * меняем: блоков не ставим, а чанки берём только уже созданные — игроки там бывали. Смотрим не чаще одного места в секунду, чанки грузит сам
 * сервер в фоне. Чужое рядом (любой рукотворный блок сверху, сундук, дом игрока, постройки мода) — место не годится. Сущность одна: её id
 * записан в {@link ResidentData}, а двойника из старого чанка мир не пускает.
 */
final class SmithCamp {
    private SmithCamp() {}

    private static final TicketType<ChunkPos> TICKET = TicketType.create("vivacore_smith", Comparator.comparingLong(ChunkPos::toLong), 240);
    /** Сколько мест посмотреть подряд, прежде чем отдохнуть; отдых и терпение на загрузку, в секундах. */
    private static final int TRIES = 150, REST = 600, PATIENCE = 10;
    /** Не ближе стольких блоков к домам игроков и к постройкам мода. */
    private static final int HOMES = 48, SITES = 96;

    @Nullable
    private static ChunkPos looking;
    /** Есть ли на диске все девять чанков места; null — уже знаем, что есть. */
    @Nullable
    private static CompletableFuture<Boolean> exists;
    private static int age, rest, missing;
    static int tries;
    /** Обошли всё и места не нашли: староста говорит, что стучат где-то далеко. До первой удачи. */
    static boolean nowhere;
    /** Искать само. На сервере тестов — нет: тест зовёт поиск сам. */
    static boolean auto = !net.neoforged.neoforge.gametest.GameTestHooks.isGametestServer();

    static void reset() {
        looking = null;
        exists = null;
        tries = age = rest = missing = 0;
        nowhere = false;
    }

    /** Раз в секунду, пока кузнеца не нашли. */
    static void tick(ServerLevel level, SmithData d) {
        if (!auto) return;
        if (d.camp != null) stay(level, d);
        else if (rest > 0) rest--;
        else search(level, d);
    }

    // ---------------------------------------------------------------- сущность

    /** Он на месте; нет — поставить. Стоянку застроили — подвинуться рядом, а некуда — искать новую. */
    static void stay(ServerLevel level, SmithData d) {
        BlockPos camp = d.camp;
        if (camp == null || !level.isPositionEntityTicking(camp) || !level.areEntitiesLoaded(ChunkPos.asLong(camp))) return;
        ResidentData data = ResidentData.get(level.getServer());
        ResidentData.Entry e = data.entry(Smith.ID);
        if (blocked(level, camp)) {
            BlockPos beside = Spots.stand(level, camp, level.random);
            d.camp = beside;
            d.setDirty();
            if (beside == null) {
                if (e.uuid != null && level.getEntity(e.uuid) != null) level.getEntity(e.uuid).discard();
                e.uuid = null;
                data.setDirty();
            } else if (e.uuid != null && level.getEntity(e.uuid) instanceof Resident r) {
                VillageCats.resident(r, beside);
                r.life().moved();
            }
            return;
        }
        if (e.uuid != null && level.getEntity(e.uuid) != null) {
            missing = 0;
            return;
        }
        if (e.uuid != null && ++missing < 5) return;
        missing = 0;
        Resident r = Residents.create(level, Smith.ID, Vec3.atBottomCenterOf(camp), level.random.nextFloat() * 360);
        VillageCats.resident(r, camp);
        e.uuid = r.getUUID(); // до появления: иначе мир его не пустит
        data.setDirty();
        level.addFreshEntity(r);
        VivaCore.LOGGER.info("Viva Core: кузнец сел за деревней");
    }

    // ---------------------------------------------------------------- поиск

    static void search(ServerLevel level, SmithData d) {
        if (looking == null) {
            if (++tries > TRIES) {
                tries = 0;
                rest = REST;
                nowhere = true;
                VivaCore.LOGGER.info("Viva Core: места для кузнеца не нашлось, ещё раз через {} мин; поставить руками — /viva admin smith camp", REST / 60);
                return;
            }
            looking = candidate(level);
            if (looking == null) return;
            exists = exists(level, looking);
            age = 0;
        }
        if (++age > PATIENCE) {
            looking = null;
            return;
        }
        if (exists != null) {
            if (!exists.isDone()) return;
            if (exists.isCompletedExceptionally() || !exists.join()) {
                looking = null;
                return;
            }
            exists = null;
            level.getChunkSource().addRegionTicket(TICKET, looking, 1, looking); // сам чанк и восемь соседей
            return;
        }
        for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) if (level.getChunkSource().getChunkNow(looking.x + x, looking.z + z) == null) return;
        BlockPos at = scan(level, looking, level.random);
        looking = null;
        if (at == null) return;
        d.camp = at;
        d.setDirty();
        reset();
        VivaCore.LOGGER.info("Viva Core: кузнец выбрал место: {} (блоков от точки деревни: {})", at.toShortString(), (int) Math.sqrt(at.distSqr(Village.point(level.getServer()))));
    }

    /** Случайный чанк в кольце вокруг деревни; null — в этот раз не попали. */
    @Nullable
    static ChunkPos candidate(ServerLevel level) {
        BlockPos point = Village.point(level.getServer());
        if (point == null) return null;
        int far = Math.max(ResidentConfig.get(ResidentConfig.SMITH_FAR), ResidentConfig.get(ResidentConfig.SMITH_NEAR) + 16);
        int r = Village.extent(level.getServer(), VivaConfig.villageRadius()) + far + 32;
        for (int i = 0; i < 40; i++) {
            BlockPos at = point.offset(Mth.nextInt(level.random, -r, r), 0, Mth.nextInt(level.random, -r, r));
            if (ring(level, at)) return new ChunkPos(at);
        }
        return null;
    }

    /** Расстояние до границы деревни подходит, рядом нет ни домов игроков, ни построек мода, ни края мира. */
    static boolean ring(ServerLevel level, BlockPos at) {
        MinecraftServer server = level.getServer();
        GlobalPos g = GlobalPos.of(level.dimension(), at);
        int near = ResidentConfig.get(ResidentConfig.SMITH_NEAR), far = Math.max(ResidentConfig.get(ResidentConfig.SMITH_FAR), near + 16);
        if (Village.near(server, g, near) || !Village.near(server, g, far) || !level.getWorldBorder().isWithinBounds(at)) return false;
        for (HomeData.Home h : HomeData.get(server).all()) {
            if (h.pos() != null && h.pos().dimension() == level.dimension() && flat(h.pos().pos(), at) < HOMES) return false;
            if (h.walls() != null && flat(h.walls().door, at) < HOMES) return false; // отметил дом сам, печати нет
        }
        for (SiteType t : SiteType.values()) {
            BlockPos site = Structures.position(server, t);
            if (site != null && flat(site, at) < SITES) return false;
        }
        return true;
    }

    private static double flat(BlockPos a, BlockPos b) {
        return Math.hypot(a.getX() - b.getX(), a.getZ() - b.getZ());
    }

    /** Все девять чанков уже созданы: загружены или целиком лежат на диске. Новых ради кузнеца не создаём. */
    private static CompletableFuture<Boolean> exists(ServerLevel level, ChunkPos c) {
        List<CompletableFuture<Optional<CompoundTag>>> read = new ArrayList<>();
        for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) {
            if (level.getChunkSource().getChunkNow(c.x + x, c.z + z) == null) read.add(level.getChunkSource().chunkMap.read(new ChunkPos(c.x + x, c.z + z)));
        }
        return CompletableFuture.allOf(read.toArray(CompletableFuture[]::new))
                .thenApply(v -> read.stream().allMatch(f -> f.join().map(t -> "full".equals(ResourceLocation.parse(t.getString("Status")).getPath())).orElse(false)));
    }

    /** Осмотреть чанк и восемь соседей: вокруг только природа, а в середине есть ровная сухая площадка под открытым небом. null — не годится. */
    @Nullable
    static BlockPos scan(ServerLevel level, ChunkPos c, RandomSource random) {
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
        for (int cx = -1; cx <= 1; cx++) for (int cz = -1; cz <= 1; cz++) {
            LevelChunk chunk = level.getChunk(c.x + cx, c.z + cz);
            for (BlockPos be : chunk.getBlockEntities().keySet()) { // сундук, кровать, печь у поверхности — здесь живут
                if (be.getY() > chunk.getHeight(Heightmap.Types.WORLD_SURFACE, be.getX(), be.getZ()) - 8 && !wild(chunk.getBlockState(be))) return null;
            }
            for (int x = 0; x < 16; x++) for (int z = 0; z < 16; z++) {
                int y = chunk.getHeight(Heightmap.Types.WORLD_SURFACE, x, z);
                if (!wild(chunk.getBlockState(m.set(chunk.getPos().getMinBlockX() + x, y, chunk.getPos().getMinBlockZ() + z)))) return null;
            }
        }
        int from = random.nextInt(100);
        for (int i = 0; i < 100; i++) {
            int n = (from + i * 37) % 100; // все сто клеток середины, вразброс
            BlockPos at = open(level, c.getMinBlockX() + 3 + n % 10, c.getMinBlockZ() + 3 + n / 10);
            if (at != null) return at;
        }
        return null;
    }

    /** Площадка 5×5: перепад не больше блока, сверху ни листвы, ни воды, земля природная. */
    @Nullable
    private static BlockPos open(ServerLevel level, int x, int z) {
        int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z);
        for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++) {
            int h = level.getHeight(Heightmap.Types.MOTION_BLOCKING, x + dx, z + dz);
            BlockState ground = level.getBlockState(new BlockPos(x + dx, h - 1, z + dz));
            if (Math.abs(h - y) > 1 || !ground.getFluidState().isEmpty() || ground.is(BlockTags.LEAVES)) return null;
        }
        BlockPos at = new BlockPos(x, y, z);
        BlockState under = level.getBlockState(at.below());
        return (under.is(BlockTags.DIRT) || under.is(BlockTags.SAND)) && !blocked(level, at) ? at : null;
    }

    /** Здесь не усидеть: блок в ногах или в голове, вода, под ногами пусто. Снег в несколько слоёв — не помеха. */
    static boolean blocked(ServerLevel level, BlockPos at) {
        for (BlockPos p : new BlockPos[]{at, at.above()}) if (level.getBlockState(p).isSuffocating(level, p) || !level.getFluidState(p).isEmpty()) return true;
        return level.getBlockState(at.below()).getCollisionShape(level, at.below()).isEmpty();
    }

    /** Такое на поверхности бывает само. Чего не знаем — считаем чужим: мест много, лучше поискать ещё. */
    static boolean wild(BlockState s) {
        if (s.isAir() || !s.getFluidState().isEmpty() && s.getCollisionShape(net.minecraft.world.level.EmptyBlockGetter.INSTANCE, BlockPos.ZERO).isEmpty()) return true;
        ResourceLocation id = BuiltInRegistries.BLOCK.getKey(s.getBlock());
        if (id.getNamespace().equals("snowrealmagic")) { // снег на траве — природа, снег на заборе или ступеньках — нет
            String p = id.getPath();
            return !p.contains("fence") && !p.contains("wall") && !p.contains("stairs") && !p.contains("slab");
        }
        if (grows(id)) return true;
        return s.is(BlockTags.LEAVES) || s.is(BlockTags.DIRT) || s.is(BlockTags.SAND) || s.is(BlockTags.FLOWERS) || s.is(BlockTags.SAPLINGS)
                || s.is(BlockTags.SNOW) || s.is(BlockTags.ICE) || s.is(BlockTags.BASE_STONE_OVERWORLD) || s.is(BlockTags.REPLACEABLE_BY_TREES) || s.is(Blocks.GRAVEL)
                || s.is(Blocks.CLAY) || s.is(Blocks.BROWN_MUSHROOM) || s.is(Blocks.RED_MUSHROOM) || s.is(Blocks.SUGAR_CANE) || s.is(Blocks.CACTUS) || s.is(Blocks.SWEET_BERRY_BUSH)
                || s.is(Blocks.LILY_PAD) || s.is(Blocks.DEAD_BUSH) || s.is(Blocks.MOSS_CARPET);
    }

    /** Природа модов сборки: упавшие ветки и стволы, опавшая листва, дикие культуры. Виноград и тыквы — нет: их и сажают. */
    static boolean grows(ResourceLocation id) {
        String p = id.getPath();
        return switch (id.getNamespace()) {
            case "midgard" -> p.endsWith("_branch") || p.endsWith("_trunk") && !p.startsWith("stripped_") || p.endsWith("leaf_pile") || p.endsWith("_leaves") || p.endsWith("_sapling")
                    || p.startsWith("fallen_needle") || p.endsWith("_grass") || p.endsWith("_sand") || p.equals("shrub") || p.equals("conifer_topsoil");
            case "farmersdelight", "rusticdelight" -> p.startsWith("wild_");
            default -> false;
        };
    }
}
