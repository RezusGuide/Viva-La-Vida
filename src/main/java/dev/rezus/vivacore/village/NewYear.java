package dev.rezus.vivacore.village;

import dev.rezus.vivacore.events.NewYearEvent;
import dev.rezus.vivacore.village.npc.Population;
import dev.rezus.vivacore.village.npc.Resident;
import dev.rezus.vivacore.village.npc.Talks;
import dev.rezus.vivacore.zhiva.ZhivaStory;
import it.unimi.dsi.fastutil.ints.IntList;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.LongArrayTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.FireworkExplosion;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * Деревня в «Новый снег» ({@link NewYearEvent}): ёлка на площади (место проверяется на пустоту, после праздника убирается только то, что
 * поставили мы — чужое не трогаем), подарок старосты один раз каждому игроку, поздравления жителей, салют в полночь, сугробы у дверей жителей
 * не выше {@link #DOOR_LAYERS} слоёв (SRM копит до 6). Всё — ванильные блоки, новых моделей нет.
 */
public final class NewYear {
    private NewYear() {}

    public static final String TREE = "tree", KINDS = "treeKinds", GIFTED = "gifted", AT = "treeAt";
    /** Сколько слоёв снега оставляем у дверей жителей: дальше и кот не перешагнёт, и игрок спотыкается. */
    public static final int DOOR_LAYERS = 2;
    /** Ёлка: ствол, ветки, гирлянды трёх цветов, звезда. */
    private static final Block[] KIND = {Blocks.SPRUCE_LOG, Blocks.SPRUCE_LEAVES, Blocks.OCHRE_FROGLIGHT, Blocks.VERDANT_FROGLIGHT,
            Blocks.PEARLESCENT_FROGLIGHT, Blocks.GLOWSTONE};
    /** Ёлке нужно места: 5×5 и 9 в высоту над землёй. */
    static final int HALF = 2, HIGH = 9;

    public static boolean active(MinecraftServer server) {
        return NewYearEvent.active(server);
    }

    // ---------------------------------------------------------------- ёлка

    /** Начало праздника: ёлка на ближайшем к точке деревни пустом месте. Не нашлось — без ёлки (в лог). */
    public static void begin(MinecraftServer server, CompoundTag data) {
        ServerLevel level = server.overworld();
        BlockPos ground = spot(level);
        if (ground == null) {
            dev.rezus.vivacore.VivaCore.LOGGER.info("Viva Core: «Новый снег» — пустого места под ёлку у площади нет, ёлки не будет");
            return;
        }
        List<Long> at = new ArrayList<>();
        List<Byte> kinds = new ArrayList<>();
        for (int[] b : shape()) {
            BlockPos p = ground.offset(b[0], b[1], b[2]);
            BlockState s = KIND[b[3]].defaultBlockState();
            if (s.hasProperty(LeavesBlock.PERSISTENT)) s = s.setValue(LeavesBlock.PERSISTENT, true); // не опадут
            level.setBlock(p, s, Block.UPDATE_ALL);
            at.add(p.asLong());
            kinds.add((byte) b[3]);
        }
        data.put(TREE, new LongArrayTag(at));
        byte[] k = new byte[kinds.size()];
        for (int i = 0; i < k.length; i++) k[i] = kinds.get(i);
        data.putByteArray(KINDS, k);
        data.putLong(AT, ground.asLong());
        toys(level, ground, data);
    }

    /** Метка рамок с игрушками: по ней их и убираем. */
    public static final String TOY_TAG = "vivacore_newyear_toy";

    /**
     * Игрушки, о которых говорят жители (тексты писателя): бубенчик — колокол под нижней веткой, деревянная рыба и верблюд повыше —
     * в рамках на ветках. Рамки закреплены и неуязвимы: игрушку не снять и рамку не сломать. Всё внутри места, проверенного под ёлку.
     */
    static void toys(ServerLevel level, BlockPos ground, CompoundTag data) {
        BlockPos bell = ground.offset(2, 1, 0); // под веткой (2, 2, 0)
        if (level.getBlockState(bell).canBeReplaced() && level.getBlockState(bell.above()).is(Blocks.SPRUCE_LEAVES)) {
            level.setBlock(bell, Blocks.BELL.defaultBlockState().setValue(net.minecraft.world.level.block.BellBlock.ATTACHMENT,
                    net.minecraft.world.level.block.state.properties.BellAttachType.CEILING), Block.UPDATE_ALL);
            data.putLong(BELL, bell.asLong());
        }
        frame(level, ground.offset(2, 4, 0), Direction.EAST, new ItemStack(Items.COD)); // на ветке (1, 4, 0)
        frame(level, ground.offset(0, 5, -2), Direction.NORTH, new ItemStack(Items.CAMEL_SPAWN_EGG)); // на ветке (0, 5, -1)
    }

    static final String BELL = "treeBell";

    private static void frame(ServerLevel level, BlockPos at, Direction facing, ItemStack toy) {
        if (!level.getBlockState(at).isAir()) return;
        net.minecraft.world.entity.decoration.ItemFrame f = new net.minecraft.world.entity.decoration.ItemFrame(level, at, facing);
        f.setItem(toy, false);
        f.setInvulnerable(true);
        f.addTag(TOY_TAG);
        CompoundTag t = new CompoundTag();
        f.saveWithoutId(t);
        t.putBoolean("Fixed", true);
        f.load(t);
        level.addFreshEntity(f);
    }

    /** Блоки ёлки от земли: x, y, z, вид (индекс {@link #KIND}). */
    public static List<int[]> shape() {
        List<int[]> out = new ArrayList<>();
        for (int y = 1; y <= 6; y++) out.add(new int[]{0, y, 0, 0});
        for (int y = 2; y <= 6; y++) {
            int r = y <= 3 ? 2 : y <= 5 ? 1 : 0;
            for (int x = -r; x <= r; x++) for (int z = -r; z <= r; z++) {
                if (x == 0 && z == 0) continue;
                if (r == 2 && Math.abs(x) == 2 && Math.abs(z) == 2) continue; // углы — круглее
                if (y == 6 && x != 0 && z != 0) continue;
                int kind = 1;
                if ((y == 2 || y == 4) && (x + z + y) % 3 == 0) kind = 2 + Math.floorMod(x * 3 + z + y, 3); // гирлянда
                out.add(new int[]{x, y, z, kind});
            }
        }
        out.add(new int[]{0, 7, 0, 5});
        return out;
    }

    /**
     * Пустое место у площади: земля под всеми 5×5 твёрдая и на одной высоте, над ней {@link #HIGH} блоков воздуха (трава и снег не в счёт),
     * не в здании, не на участке, не на дорожке и не у места старосты. Ближайшее к точке деревни, до 24 блоков.
     */
    @Nullable
    public static BlockPos spot(ServerLevel level) {
        VillageData d = VillageData.get(level.getServer());
        if (d.point == null) return null;
        ReputationData rd = ReputationData.get(level.getServer());
        for (int r = 3; r <= 24; r++) {
            for (int dx = -r; dx <= r; dx++) for (int dz = -r; dz <= r; dz++) {
                if (Math.max(Math.abs(dx), Math.abs(dz)) != r) continue;
                BlockPos c = d.point.offset(dx, 0, dz);
                if (!level.isLoaded(c)) continue;
                BlockPos top = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, c);
                if (fits(level, d, rd, top.below())) return top.below();
            }
        }
        return null;
    }

    static boolean fits(ServerLevel level, VillageData d, ReputationData rd, BlockPos ground) {
        for (int x = -HALF; x <= HALF; x++) for (int z = -HALF; z <= HALF; z++) {
            BlockPos g = ground.offset(x, 0, z);
            if (!level.getBlockState(g).isFaceSturdy(level, g, Direction.UP) || rd.paths.contains(g.asLong())) return false;
            if (d.elderHome != null && Math.abs(g.getX() - d.elderHome.getX()) <= 1 && Math.abs(g.getZ() - d.elderHome.getZ()) <= 1) return false;
            for (int y = 1; y <= HIGH; y++) {
                BlockPos p = g.above(y);
                BlockState s = level.getBlockState(p);
                if (!s.isAir() && !(s.canBeReplaced() && !s.hasBlockEntity() && s.getFluidState().isEmpty())) return false;
                for (var boxes : rd.buildings.values()) for (var b : boxes) if (b.isInside(p)) return false;
                for (Plot plot : d.plots) if (plot.box.isInside(p)) return false;
            }
        }
        return true;
    }

    /** Конец праздника: убрать своё — только те блоки, что ещё наши; снег, налипший на ветки, тоже. */
    public static void finish(MinecraftServer server, CompoundTag data) {
        ServerLevel level = server.overworld();
        if (data.contains(AT)) {
            BlockPos g = BlockPos.of(data.getLong(AT));
            if (!level.isLoaded(g)) level.getChunk(g);
            for (Entity e : level.getEntitiesOfClass(net.minecraft.world.entity.decoration.ItemFrame.class, new net.minecraft.world.phys.AABB(g).inflate(4, HIGH, 4)))
                if (e.getTags().contains(TOY_TAG)) e.discard();
        }
        if (data.contains(BELL)) {
            BlockPos b = BlockPos.of(data.getLong(BELL));
            if (level.getBlockState(b).is(Blocks.BELL)) level.setBlock(b, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            data.remove(BELL);
        }
        long[] at = data.getLongArray(TREE);
        byte[] kinds = data.getByteArray(KINDS);
        for (int i = at.length - 1; i >= 0 && i < kinds.length; i--) {
            BlockPos p = BlockPos.of(at[i]);
            if (!level.isLoaded(p)) level.getChunk(p);
            if (level.getBlockState(p).is(KIND[kinds[i]])) level.setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            BlockPos up = p.above();
            if (level.getBlockState(up).getBlock() instanceof SnowLayerBlock) level.setBlock(up, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        }
        data.remove(TREE);
        data.remove(KINDS);
    }

    // ---------------------------------------------------------------- полночь и раз в 5 секунд

    /** Полночь: салют у ёлки (нет её — у точки деревни), жители радуются, коты и Жива — своим. */
    public static void midnight(MinecraftServer server, CompoundTag data) {
        ServerLevel level = server.overworld();
        BlockPos at = data.contains(AT) ? BlockPos.of(data.getLong(AT)).above(3) : VillageData.get(server).point;
        if (at != null && level.isLoaded(at)) dev.rezus.vivacore.project.Project.fireworks(level, at);
        for (Entity e : level.getAllEntities()) {
            if (!(e instanceof Resident r)) continue;
            String own = "vivacore.resident." + r.who() + ".newyear.midnight.1";
            r.say(Talks.known(own) && level.random.nextBoolean() ? own : "vivacore.resident.newyear.midnight." + (1 + level.random.nextInt(4)));
        }
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            dev.rezus.vivacore.companion.CatReactions.newYearMidnight(p);
            ZhivaStory.once(p, "warm", "newyear.midnight");
        }
    }

    /** Раз в 5 секунд: Жива о первом снеге; сугробы у дверей жителей. */
    public static void tick(MinecraftServer server, CompoundTag data) {
        if (server.getTickCount() % 100 != 0) return;
        ServerLevel level = server.overworld();
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (p.level() == level && level.isRainingAt(p.blockPosition().above())) ZhivaStory.once(p, "neutral", "newyear.snow");
        }
        if (server.getTickCount() % 600 == 0) clearDoors(level);
    }

    /** У дверей рядом с кроватями жителей снега не больше {@link #DOOR_LAYERS} слоёв — с обеих сторон двери. Только загруженное. */
    static int clearDoors(ServerLevel level) {
        return clearDoors(level, Population.beds(level.getServer()));
    }

    public static int clearDoors(ServerLevel level, List<BlockPos> beds) {
        int n = 0;
        for (BlockPos bed : beds) {
            if (!level.isLoaded(bed)) continue;
            for (BlockPos p : BlockPos.betweenClosed(bed.offset(-6, -1, -6), bed.offset(6, 2, 6))) {
                BlockState s = level.getBlockState(p);
                if (!(s.getBlock() instanceof DoorBlock) || s.getValue(DoorBlock.HALF) != net.minecraft.world.level.block.state.properties.DoubleBlockHalf.LOWER) continue;
                Direction f = s.getValue(DoorBlock.FACING);
                for (BlockPos side : List.of(p.relative(f), p.relative(f.getOpposite()))) {
                    BlockState snow = level.getBlockState(side);
                    if (snow.getBlock() instanceof SnowLayerBlock && snow.getValue(SnowLayerBlock.LAYERS) > DOOR_LAYERS) {
                        level.setBlock(side, snow.setValue(SnowLayerBlock.LAYERS, DOOR_LAYERS), Block.UPDATE_ALL);
                        n++;
                    }
                }
            }
        }
        return n;
    }

    /** Для тестов (NewYearGameTests): деревня на время — точка, рамка, без зданий и дорожек. Возвращает «вернуть как было». */
    public static Runnable lend(MinecraftServer server, BlockPos point, net.minecraft.world.level.levelgen.structure.BoundingBox box) {
        VillageData v = VillageData.get(server);
        ReputationData rd = ReputationData.get(server);
        var reg = server.registryAccess();
        CompoundTag village = v.save(new CompoundTag(), reg), rep = rd.save(new CompoundTag(), reg);
        v.box = box;
        v.point = point;
        rd.buildings.clear();
        rd.paths.clear();
        return () -> {
            VillageData ov = VillageData.load(village, reg);
            v.box = ov.box;
            v.point = ov.point;
            ReputationData od = ReputationData.load(rep, reg);
            rd.buildings.clear();
            rd.buildings.putAll(od.buildings);
            rd.paths.clear();
            rd.paths.addAll(od.paths);
        };
    }

    // ---------------------------------------------------------------- староста

    /** Кнопка у старосты, пока идёт праздник. */
    static boolean offered(ServerPlayer p) {
        return active(p.server);
    }

    /** Подарок: игрушка с ёлки с именем игрока — один раз за праздник (и после перезапуска). Сумка полна — у ног, поднять может только он. */
    public static Component gift(ServerPlayer p) {
        CompoundTag data = NewYearEvent.data(p.server);
        if (data == null) return null;
        ListTag gifted = data.getList(GIFTED, Tag.TAG_INT_ARRAY);
        for (Tag t : gifted) if (NbtUtils.loadUUID(t).equals(p.getUUID())) return Component.translatable("vivacore.elder.newyear.again", p.getDisplayName());
        gifted.add(NbtUtils.createUUID(p.getUUID()));
        data.put(GIFTED, gifted);
        NewYearEvent.dirty(p.server);
        ItemStack toy = toy(p);
        if (!p.getInventory().add(toy)) {
            ItemEntity drop = new ItemEntity(p.level(), p.getX(), p.getY(), p.getZ(), toy, 0, 0, 0);
            drop.setTarget(p.getUUID());
            drop.setNoPickUpDelay();
            p.level().addFreshEntity(drop);
        }
        return Component.translatable("vivacore.elder.newyear.gift", p.getDisplayName());
    }

    /** Игрушка с ёлки: звёздочка фейерверка своего цвета, с именем и подписью. */
    static ItemStack toy(ServerPlayer p) {
        ItemStack s = new ItemStack(Items.FIREWORK_STAR);
        int[] colors = {0xD83A3A, 0xF0C860, 0x41E0D8, 0x7BD84A, 0xC86BE0};
        s.set(DataComponents.FIREWORK_EXPLOSION, new FireworkExplosion(FireworkExplosion.Shape.SMALL_BALL,
                IntList.of(colors[Math.floorMod(p.getUUID().hashCode(), colors.length)]), IntList.of(), false, true));
        s.set(DataComponents.ITEM_NAME, Component.translatable("vivacore.newyear.toy"));
        s.set(DataComponents.LORE, new ItemLore(List.of(Component.translatable("vivacore.newyear.toy.lore", p.getDisplayName()))));
        return s;
    }
}
