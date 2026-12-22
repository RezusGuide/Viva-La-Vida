package dev.rezus.vivacore.village.npc;

import com.simibubi.create.content.contraptions.AbstractContraptionEntity;
import dev.rezus.vivacore.VivaCore;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.phys.AABB;

/**
 * Опасное для жителя (Р7): блоки с тегом {@code vivacore:resident_danger} — дробильные колёса, пилы, буры, спавнеры, ягоды и прочее, — и
 * движущиеся машины Create. Житель обходит их с запасом {@code dangerMargin}. Блоки ищем по секциям чанка: сперва палитра секции
 * ({@link LevelChunkSection#maybeHas} — почти даром), и только если опасное там может быть, — сами блоки. Что нашли, помним до
 * {@link #forget}.
 */
final class Danger {
    static final TagKey<Block> TAG = TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath(VivaCore.MOD_ID, "resident_danger"));
    private static final long[] NONE = new long[0];

    /** Секция → опасные блоки в ней. */
    private final Long2ObjectOpenHashMap<long[]> sections = new Long2ObjectOpenHashMap<>();
    /** Где движется машина Create; ищем раз в несколько секунд. */
    private List<AABB> moving = List.of();
    private long movingAt = Long.MIN_VALUE;

    static boolean is(BlockState s) {
        return s.is(TAG);
    }

    /** Клетка у опасного: ближе margin по каждой оси к опасному блоку, к машине в движении или к месту, где житель уже пострадал. */
    boolean near(ServerLevel level, BlockPos at, int margin) {
        return block(level, at, margin) != null || moving(level, at, margin) || remembered(level, at);
    }

    /** Ближайший опасный блок в запасе margin; null — нет. */
    @Nullable
    BlockPos block(ServerLevel level, BlockPos at, int margin) {
        if (margin < 0) return null;
        int sx0 = SectionPos.blockToSectionCoord(at.getX() - margin), sx1 = SectionPos.blockToSectionCoord(at.getX() + margin);
        int sy0 = SectionPos.blockToSectionCoord(at.getY() - margin), sy1 = SectionPos.blockToSectionCoord(at.getY() + margin);
        int sz0 = SectionPos.blockToSectionCoord(at.getZ() - margin), sz1 = SectionPos.blockToSectionCoord(at.getZ() + margin);
        BlockPos best = null;
        int bestD = Integer.MAX_VALUE;
        for (int sx = sx0; sx <= sx1; sx++) for (int sy = sy0; sy <= sy1; sy++) for (int sz = sz0; sz <= sz1; sz++) {
            for (long p : section(level, sx, sy, sz)) {
                int dx = Math.abs(BlockPos.getX(p) - at.getX()), dy = Math.abs(BlockPos.getY(p) - at.getY()), dz = Math.abs(BlockPos.getZ(p) - at.getZ());
                int d = Math.max(dx, Math.max(dy, dz));
                if (d <= margin && d < bestD) {
                    bestD = d;
                    best = BlockPos.of(p);
                }
            }
        }
        return best;
    }

    private long[] section(ServerLevel level, int sx, int sy, int sz) {
        long key = SectionPos.asLong(sx, sy, sz);
        long[] known = sections.get(key);
        if (known != null) return known;
        LevelChunk chunk = level.getChunkSource().getChunkNow(sx, sz);
        if (chunk == null) return NONE; // не загружен: не запоминаем
        int index = level.getSectionIndexFromSectionY(sy);
        long[] found = NONE;
        if (index >= 0 && index < chunk.getSectionsCount()) {
            LevelChunkSection sec = chunk.getSection(index);
            if (!sec.hasOnlyAir() && sec.maybeHas(Danger::is)) {
                LongArrayList list = new LongArrayList();
                for (int y = 0; y < 16; y++) for (int z = 0; z < 16; z++) for (int x = 0; x < 16; x++)
                    if (is(sec.getBlockState(x, y, z))) list.add(BlockPos.asLong(SectionPos.sectionToBlockCoord(sx) + x, SectionPos.sectionToBlockCoord(sy) + y,
                            SectionPos.sectionToBlockCoord(sz) + z));
                found = list.toLongArray();
            }
        }
        sections.put(key, found);
        return found;
    }

    private boolean moving(ServerLevel level, BlockPos at, int margin) {
        if (level.getGameTime() - movingAt > 100) {
            movingAt = level.getGameTime();
            List<AABB> boxes = new ArrayList<>();
            BlockPos point = dev.rezus.vivacore.village.Village.point(level.getServer());
            if (point != null) {
                int r = dev.rezus.vivacore.village.Village.extent(level.getServer(), ResidentConfig.get(ResidentConfig.RADIUS)) + ResidentConfig.get(ResidentConfig.HOME_DISTANCE);
                for (AbstractContraptionEntity c : level.getEntitiesOfClass(AbstractContraptionEntity.class, new AABB(point).inflate(r, 96, r))) boxes.add(c.getBoundingBox());
            }
            moving = boxes;
        }
        if (moving.isEmpty()) return false;
        AABB cell = new AABB(at).inflate(margin + 1);
        for (AABB b : moving) if (b.intersects(cell)) return true;
        return false;
    }

    /** Здесь житель уже попал в механизм — больше не ходит (хранится в мире; рядом ставили или ломали блоки — забыто). */
    private static boolean remembered(ServerLevel level, BlockPos at) {
        var avoid = ResidentData.get(level.getServer()).avoid;
        return !avoid.isEmpty() && (avoid.contains(at.asLong()) || avoid.contains(at.below().asLong()) || avoid.contains(at.above().asLong()));
    }

    /** Блок рядом с запомненным местом поставили или сломали: механизм могли убрать — место больше не помним. */
    static void rebuilt(ServerLevel level, BlockPos at) {
        ResidentData data = ResidentData.get(level.getServer());
        if (!data.avoid.isEmpty() && data.avoid.removeIf((long p) -> BlockPos.of(p).closerThan(at, 3))) data.setDirty();
    }

    /** Блоки поменялись: всё, что помним, могло устареть. */
    void forget() {
        sections.clear();
        movingAt = Long.MIN_VALUE;
    }

    /** Урон от механизма: тип урона Create (кроме картофельной пушки — её держит игрок) или опасный блок вплотную. */
    static boolean mechanism(ServerLevel level, DamageSource s, BlockPos at) {
        var key = s.typeHolder().unwrapKey().orElse(null);
        if (key != null && key.location().getNamespace().equals("create") && !key.location().getPath().equals("potato_cannon")) return true;
        if (s.getEntity() != null) return false;
        for (BlockPos p : BlockPos.betweenClosed(at.offset(-1, -1, -1), at.offset(1, 2, 1))) if (is(level.getBlockState(p))) return true;
        return false;
    }
}
