package dev.rezus.vivacore.village;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.IntArrayTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * Что было на участке до стройки (Р1): блоки (шаблон без воздуха) и коробки старой отметки здания. Отдельно от {@link VillageData}: это
 * большой и временный груз, после приёмки или возврата его нет.
 */
final class BuildData extends SavedData {
    static final String ID = "vivacore_builds";
    private static final SavedData.Factory<BuildData> FACTORY = new SavedData.Factory<>(BuildData::new, BuildData::load, null);

    /** Участок → шаблон старых блоков. */
    final Map<Integer, CompoundTag> blocks = new HashMap<>();
    /** Участок → где до стройки был воздух (по биту на блок, в порядке {@code BlockPos.betweenClosed}: x, потом y, потом z): там считают построенное. */
    final Map<Integer, long[]> air = new HashMap<>();
    /** Участок → коробки отметки старого здания (отметку перенесли на участок при открытии). */
    final Map<Integer, List<BoundingBox>> boxes = new HashMap<>();

    /** Участок → дорожки деревни на нём до стройки: сломали — отметка пропала, отменили — вернётся, если блок на месте. */
    final Map<Integer, long[]> paths = new HashMap<>();

    static BuildData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(FACTORY, ID);
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        CompoundTag b = new CompoundTag();
        blocks.forEach((id, t) -> b.put(String.valueOf(id), t));
        tag.put("blocks", b);
        CompoundTag x = new CompoundTag();
        boxes.forEach((id, list) -> {
            ListTag l = new ListTag();
            for (BoundingBox box : list) l.add(new IntArrayTag(new int[]{box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ()}));
            x.put(String.valueOf(id), l);
        });
        tag.put("boxes", x);
        CompoundTag a = new CompoundTag();
        air.forEach((id, bits) -> a.putLongArray(String.valueOf(id), bits));
        tag.put("air", a);
        CompoundTag w = new CompoundTag();
        paths.forEach((id, at) -> w.putLongArray(String.valueOf(id), at));
        tag.put("paths", w);
        return tag;
    }

    static BuildData load(CompoundTag tag, HolderLookup.Provider registries) {
        BuildData d = new BuildData();
        CompoundTag b = tag.getCompound("blocks");
        for (String k : b.getAllKeys()) d.blocks.put(Integer.parseInt(k), b.getCompound(k));
        CompoundTag x = tag.getCompound("boxes");
        for (String k : x.getAllKeys()) {
            List<BoundingBox> list = new ArrayList<>();
            for (Tag t : x.getList(k, Tag.TAG_INT_ARRAY)) {
                int[] a = ((IntArrayTag) t).getAsIntArray();
                if (a.length == 6) list.add(new BoundingBox(a[0], a[1], a[2], a[3], a[4], a[5]));
            }
            d.boxes.put(Integer.parseInt(k), list);
        }
        CompoundTag a = tag.getCompound("air");
        for (String k : a.getAllKeys()) d.air.put(Integer.parseInt(k), a.getLongArray(k));
        CompoundTag w = tag.getCompound("paths");
        for (String k : w.getAllKeys()) d.paths.put(Integer.parseInt(k), w.getLongArray(k));
        return d;
    }
}
