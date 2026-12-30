package dev.rezus.vivacore.village;

import dev.rezus.vivacore.VivaCore;
import dev.rezus.vivacore.compat.SableCompat;
import dev.rezus.vivacore.events.NewYearEvent;
import dev.rezus.vivacore.events.Snowfall;
import dev.rezus.vivacore.home.HomeData;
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
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.SpreadingSnowyDirtBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;

/**
 * Деревня в «Новый снег» ({@link NewYearEvent}): ёлка на площади, подарок старосты один раз каждому игроку, поздравления жителей, салют в полночь.
 * Площадь к празднику уже перестроена игроками, поэтому ёлка ({@link #spot}) встаёт только на голой земле с проходом вокруг, а всё, что она
 * сменила (трава, дёрн под стволом), записано и возвращается ({@link #finish}). Снег кладёт и убирает {@link Snowfall}. Блоки — ванильные.
 */
public final class NewYear {
    private NewYear() {}

    public static final String TREE = "tree", KINDS = "treeKinds", GIFTED = "gifted", AT = "treeAt";
    /** Ёлка: ствол, ветки, гирлянды трёх цветов, звезда. */
    private static final Block[] KIND = {Blocks.SPRUCE_LOG, Blocks.SPRUCE_LEAVES, Blocks.OCHRE_FROGLIGHT, Blocks.VERDANT_FROGLIGHT,
            Blocks.PEARLESCENT_FROGLIGHT, Blocks.GLOWSTONE};
    /** Ёлке нужно места: 5×5 и 9 в высоту над землёй. */
    static final int HALF = 2, HIGH = 9;
    /** Проход вокруг ёлки, блоков; грунт под ней — на столько блоков вглубь (не крыша и не пол над подвалом). */
    static final int GAP = 2, DEEP = 4;
    /** Дальше от точки деревни ёлку не ищем. */
    private static final int FAR = 24;
    /** Что было на месте ёлки: клетки и их прежние блоки. */
    static final String BEFORE_AT = "beforeAt", BEFORE = "before";

    public static boolean active(MinecraftServer server) {
        return NewYearEvent.active(server);
    }

    // ---------------------------------------------------------------- ёлка

    /** Начало праздника. Деревня не загружена или место занято — ёлка появится позже ({@link #tick} пробует раз в минуту). */
    public static void begin(MinecraftServer server, CompoundTag data) {
        if (!tree(server, data)) VivaCore.LOGGER.info("Viva Core: «Новый снег» — ёлку пока поставить негде (площадь не загружена или занята), попробуем позже");
    }

    /** Поставить ёлку на ближайшем к точке деревни пустом месте. */
    static boolean tree(MinecraftServer server, CompoundTag data) {
        ServerLevel level = server.overworld();
        BlockPos ground = spot(level);
        if (ground == null) return false;
        List<Long> was = new ArrayList<>();
        ListTag states = new ListTag();
        for (int x = -HALF; x <= HALF; x++) for (int z = -HALF; z <= HALF; z++) for (int y = 0; y <= HIGH; y++) {
            BlockPos p = ground.offset(x, y, z);
            Snowfall.clear(level, p);
            BlockState s = level.getBlockState(p);
            if (s.isAir()) continue;
            was.add(p.asLong());
            states.add(NbtUtils.writeBlockState(s));
            if (y > 0) level.setBlock(p, Blocks.AIR.defaultBlockState(), QUIET);
        }
        data.put(BEFORE_AT, new LongArrayTag(was));
        data.put(BEFORE, states);
        List<Long> at = new ArrayList<>();
        List<Byte> kinds = new ArrayList<>();
        for (int[] b : shape()) {
            BlockPos p = ground.offset(b[0], b[1], b[2]);
            BlockState s = KIND[b[3]].defaultBlockState();
            if (s.hasProperty(LeavesBlock.PERSISTENT)) s = s.setValue(LeavesBlock.PERSISTENT, true); // не опадут
            level.setBlock(p, s, QUIET);
            at.add(p.asLong());
            kinds.add((byte) b[3]);
        }
        data.put(TREE, new LongArrayTag(at));
        byte[] k = new byte[kinds.size()];
        for (int i = 0; i < k.length; i++) k[i] = kinds.get(i);
        data.putByteArray(KINDS, k);
        data.putLong(AT, ground.asLong());
        toys(level, ground, data);
        VivaCore.LOGGER.info("Viva Core: «Новый снег» — ёлка стоит у {}", ground.toShortString());
        return true;
    }

    /** Соседей не будим: ни редстоун, ни трава рядом от ёлки не меняются. */
    private static final int QUIET = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;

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
                    net.minecraft.world.level.block.state.properties.BellAttachType.CEILING), QUIET);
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
            int r = y <= 3 ? 2 : 1;
            for (int x = -r; x <= r; x++) for (int z = -r; z <= r; z++) {
                if (x == 0 && z == 0) continue;
                if (r == 2 && Math.abs(x) == 2 && Math.abs(z) == 2) continue; // углы — круглее
                if (y == 6 && x != 0 && z != 0) continue; // верхушка — крестом вокруг ствола
                int kind = 1;
                if ((y == 2 || y == 4) && (x + z + y) % 3 == 0) kind = 2 + Math.floorMod(x * 3 + z + y, 3); // гирлянда
                out.add(new int[]{x, y, z, kind});
            }
        }
        out.add(new int[]{0, 7, 0, 5});
        return out;
    }

    /**
     * Пустое место у площади, ближайшее к точке деревни, до {@link #FAR} блоков. Ищем, только когда всё это место загружено: иначе ёлка встала
     * бы на краю, а не у площади.
     */
    @Nullable
    public static BlockPos spot(ServerLevel level) {
        VillageData d = VillageData.get(level.getServer());
        if (d.point == null) return null;
        int far = FAR + HALF + GAP;
        if (!level.hasChunksAt(d.point.offset(-far, 0, -far), d.point.offset(far, 0, far))) return null;
        for (int r = 3; r <= FAR; r++) {
            for (int dx = -r; dx <= r; dx++) for (int dz = -r; dz <= r; dz++) {
                if (Math.max(Math.abs(dx), Math.abs(dz)) != r) continue;
                BlockPos ground = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, d.point.offset(dx, 0, dz)).below();
                if (Math.abs(ground.getY() - d.point.getY()) <= 8 && fits(level, d, ground)) return ground;
            }
        }
        return null;
    }

    /**
     * Можно ли здесь ставить: под 5×5 ровный сплошной грунт, над ним {@link #HIGH} блоков пусто (трава и снег не в счёт), вокруг — проход в
     * {@link #GAP} блока без дверей, заборов и вещей; ни зданий, ни участков, ни домов и поставленных игроками блоков, ни дорожек, ни
     * старосты; никто и ничто не стоит (игрок, житель, рамка, стойка, поезд, корабль).
     */
    static boolean fits(ServerLevel level, VillageData d, BlockPos ground) {
        ReputationData rd = ReputationData.get(level.getServer());
        var homes = HomeData.get(level.getServer()).cells();
        int wide = HALF + GAP;
        for (int x = -wide; x <= wide; x++) for (int z = -wide; z <= wide; z++) {
            boolean tree = Math.abs(x) <= HALF && Math.abs(z) <= HALF;
            for (int y = tree ? 1 - DEEP : 0; y <= (tree ? HIGH : 3); y++) {
                BlockPos p = ground.offset(x, y, z);
                BlockState s = level.getBlockState(p);
                if (s.hasBlockEntity() && !(s.getBlock() instanceof SnowLayerBlock)) return false;
                if (y == 0 && tree && (!s.isFaceSturdy(level, p, Direction.UP) || rd.paths.contains(p.asLong()))) return false;
                if (y < 0 && !s.isCollisionShapeFullBlock(level, p)) return false;
                if (y > 0 && tree && !s.isAir() && !(s.canBeReplaced() && s.getFluidState().isEmpty())) return false;
                if (y > 0 && !tree && !(s.getBlock() instanceof SnowLayerBlock) && !s.getCollisionShape(level, p).isEmpty()) return false;
                if (rd.placed.containsKey(p.asLong()) || homes.contains(p.asLong())) return false;
            }
        }
        BoundingBox all = new BoundingBox(ground.getX() - wide, ground.getY(), ground.getZ() - wide, ground.getX() + wide, ground.getY() + HIGH, ground.getZ() + wide);
        for (var boxes : rd.buildings.values()) for (var b : boxes) if (b.intersects(all)) return false;
        for (Plot plot : d.plots) if (plot.box.intersects(all)) return false;
        for (Land land : d.lands) if (land.box != null && land.box.intersects(all)) return false;
        if (d.elderHome != null && all.isInside(d.elderHome)) return false;
        AABB box = AABB.of(all);
        return level.getEntities((Entity) null, box, e -> !(e instanceof ItemEntity || e instanceof net.minecraft.world.entity.ExperienceOrb)).isEmpty()
                && !SableCompat.shipIn(level, box);
    }

    /** Конец праздника: убрать своё — только те блоки, что ещё наши, со снегом на ветках — и вернуть, что росло на этом месте. */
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
            Snowfall.forget(level, up);
            if (level.getBlockState(up).getBlock() instanceof SnowLayerBlock) level.setBlock(up, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        }
        data.remove(TREE);
        data.remove(KINDS);
        long[] was = data.getLongArray(BEFORE_AT);
        ListTag states = data.getList(BEFORE, Tag.TAG_COMPOUND);
        var blocks = level.holderLookup(net.minecraft.core.registries.Registries.BLOCK);
        int ground = data.contains(AT) ? BlockPos.of(data.getLong(AT)).getY() : 0;
        for (int i = 0; i < was.length && i < states.size(); i++) {
            BlockPos p = BlockPos.of(was[i]);
            BlockState now = level.getBlockState(p), old = NbtUtils.readBlockState(blocks, states.getCompound(i));
            // над землёй — только в пустое; сама земля — если дёрн под стволом стал землёй
            boolean back = p.getY() > ground ? now.isAir() : now.is(Blocks.DIRT) && old.getBlock() instanceof SpreadingSnowyDirtBlock;
            if (back) level.setBlock(p, old, QUIET);
        }
        data.remove(BEFORE_AT);
        data.remove(BEFORE);
    }

    /** Рамка с игрушкой загрузилась, а праздника уже нет (деревня спала, когда он кончился) — не пускаем её в мир. */
    static void onJoin(EntityJoinLevelEvent e) {
        if (e.getLevel() instanceof ServerLevel level && e.getEntity() instanceof net.minecraft.world.entity.decoration.ItemFrame f
                && f.getTags().contains(TOY_TAG) && !active(level.getServer())) e.setCanceled(true);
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

    /** Раз в 5 секунд: Жива о первом снеге; раз в минуту — ёлка, если её ещё нет. */
    public static void tick(MinecraftServer server, CompoundTag data) {
        if (server.getTickCount() % 100 != 0) return;
        ServerLevel level = server.overworld();
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (p.level() == level && level.isRaining() && level.canSeeSky(p.blockPosition().above())
                    && level.getBiome(p.blockPosition()).value().hasPrecipitation()) ZhivaStory.once(p, "neutral", "newyear.snow");
        }
        if (server.getTickCount() % 1200 == 0 && !data.contains(AT) && tree(server, data)) NewYearEvent.dirty(server);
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

    /** Для тестов: здание деревни в этих границах; block — вместо здания один блок, поставленный игроком. Возвращает «убрать». */
    public static Runnable claim(MinecraftServer server, BoundingBox box, boolean block) {
        ReputationData rd = ReputationData.get(server);
        long at = box.getCenter().asLong();
        if (block) rd.placed.put(at, net.minecraft.Util.NIL_UUID);
        else rd.buildings.put("test_newyear", List.of(box));
        return () -> {
            rd.placed.remove(at);
            rd.buildings.remove("test_newyear");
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
