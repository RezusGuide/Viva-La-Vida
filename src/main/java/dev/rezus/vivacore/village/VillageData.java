package dev.rezus.vivacore.village;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.saveddata.SavedData;

/** Деревня: точка, защищённая коробка, староста и кто до деревни уже дошёл. Всё — в обычном мире. */
public final class VillageData extends SavedData {
    public static final String ID = "vivacore_village";
    private static final SavedData.Factory<VillageData> FACTORY = new SavedData.Factory<>(VillageData::new, VillageData::load, null);

    @Nullable
    BlockPos point;
    float yaw;
    @Nullable
    BoundingBox box;
    @Nullable
    UUID elder;
    /** Где стоит староста (он без ИИ): сюда ведёт кот; null — у старого мира, пока староста не загрузится. */
    @Nullable
    BlockPos elderHome;
    /** Дошли до деревни; говорили со старостой; кот уже рассказал про ночь пробуждения. */
    /** Первое пробуждение заново при следующем входе (/viva admin intro reset). */
    final Set<UUID> again = new HashSet<>();
    final Set<UUID> arrived = new HashSet<>(), met = new HashSet<>(), introduced = new HashSet<>();
    /** Кому староста уже подарил кровать (23.12): один раз на игрока, смерть и перезапуск второй не дают. */
    final Set<UUID> bedGiven = new HashSet<>();
    /** Участки строек (Р1) — их и дома {@link #lands} складывает в границу; коробка {@link #box} остаётся ядром. */
    final java.util.List<Plot> plots = new java.util.ArrayList<>();
    int nextPlot = 1;
    /** Рост (Р6): земля сверх коробки, уровень и с какого дня он, приезжие жители. Меняет {@link Growth}. */
    final java.util.List<Land> lands = new java.util.ArrayList<>();
    int level = 1;
    long levelDay;
    final Set<String> newcomers = new java.util.TreeSet<>();

    public static VillageData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(FACTORY, ID);
    }

    /** Все участки, старые и новые. Только читать: менять — через {@link Builds}. */
    public java.util.List<Plot> plots() {
        return java.util.Collections.unmodifiableList(plots);
    }

    @Nullable
    public BlockPos point() {
        return point;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        if (point != null) {
            tag.putLong("point", point.asLong());
            tag.putFloat("yaw", yaw);
        }
        if (box != null) tag.putIntArray("box", new int[]{box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ()});
        if (elder != null) tag.putUUID("elder", elder);
        if (elderHome != null) tag.putLong("elderHome", elderHome.asLong());
        tag.put("arrived", list(arrived));
        tag.put("met", list(met));
        tag.put("introduced", list(introduced));
        tag.put("bedGiven", list(bedGiven));
        tag.put("again", list(again));
        ListTag plotList = new ListTag();
        for (Plot p : plots) plotList.add(p.save());
        tag.put("plots", plotList);
        tag.putInt("nextPlot", nextPlot);
        ListTag landList = new ListTag();
        for (Land l : lands) landList.add(l.save());
        tag.put("lands", landList);
        tag.putInt("level", level);
        tag.putLong("levelDay", levelDay);
        ListTag come = new ListTag();
        for (String who : newcomers) come.add(net.minecraft.nbt.StringTag.valueOf(who));
        tag.put("newcomers", come);
        return tag;
    }

    private static ListTag list(Set<UUID> ids) {
        ListTag list = new ListTag();
        for (UUID id : ids) list.add(NbtUtils.createUUID(id));
        return list;
    }

    static VillageData load(CompoundTag tag, HolderLookup.Provider registries) {
        VillageData d = new VillageData();
        if (tag.contains("point")) {
            d.point = BlockPos.of(tag.getLong("point"));
            d.yaw = tag.getFloat("yaw");
        }
        int[] b = tag.getIntArray("box");
        if (b.length == 6) d.box = new BoundingBox(b[0], b[1], b[2], b[3], b[4], b[5]);
        if (tag.hasUUID("elder")) d.elder = tag.getUUID("elder");
        if (tag.contains("elderHome")) d.elderHome = BlockPos.of(tag.getLong("elderHome"));
        for (Tag t : tag.getList("again", Tag.TAG_INT_ARRAY)) d.again.add(NbtUtils.loadUUID(t));
        for (Tag t : tag.getList("introduced", Tag.TAG_INT_ARRAY)) d.introduced.add(NbtUtils.loadUUID(t));
        for (Tag t : tag.getList("bedGiven", Tag.TAG_INT_ARRAY)) d.bedGiven.add(NbtUtils.loadUUID(t));
        for (Tag t : tag.getList("arrived", Tag.TAG_INT_ARRAY)) d.arrived.add(NbtUtils.loadUUID(t));
        for (Tag t : tag.getList("met", Tag.TAG_INT_ARRAY)) d.met.add(NbtUtils.loadUUID(t));
        for (Tag t : tag.getList("plots", Tag.TAG_COMPOUND)) {
            Plot p = Plot.load((CompoundTag) t);
            if (p != null) d.plots.add(p);
        }
        d.nextPlot = Math.max(1, tag.getInt("nextPlot"));
        for (Tag t : tag.getList("lands", Tag.TAG_COMPOUND)) {
            Land l = Land.load((CompoundTag) t);
            if (l != null) d.lands.add(l);
        }
        d.level = Math.max(1, tag.getInt("level")); // мир до Р6 — Хутор, принятое засчитает Growth
        d.levelDay = tag.getLong("levelDay");
        for (Tag t : tag.getList("newcomers", Tag.TAG_STRING)) d.newcomers.add(t.getAsString());
        return d;
    }
}
