package dev.rezus.vivacore.protection;

import dev.rezus.vivacore.VivaConfig;
import dev.rezus.vivacore.VivaCore;
import dev.rezus.vivacore.structures.SiteType;
import dev.rezus.vivacore.structures.Structures;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SolidBucketItem;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.EntityMobGriefingEvent;
import net.neoforged.neoforge.event.entity.EntityTeleportEvent;
import net.neoforged.neoforge.event.entity.living.LivingDestroyBlockEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.level.ExplosionEvent;

/**
 * Защита построек (тест 34). Заметка «17 Три стороны конфликта», раздел «Защита построек».
 * <p>
 * Коробка постройки — по размеру шаблона (как поставлена) плюс отступ protection.margin со всех сторон.
 * В коробке: игроки не ломают и не ставят блоки (кроме операторов в творческом режиме), не льют жидкости;
 * взрывы, мобы (иссушитель, дракон, разрушитель, эндермен) и контрапции Create не ломают и не сдвигают блоки
 * (Create — см. {@link CreateProtection}); эндер-жемчуг и плод хоруса не переносят внутрь коробки лаборатории.
 * Использование блоков (дверь с ключом, терминал, кнопки, рычаги) не трогаем — работает как обычно.
 * Блоки из тега vivacore:protection_exempt (ящики припасов, сейсмодатчики) ломать можно.
 * <p>
 * Цена: на событие — до трёх проверок «точка в коробке» по кешу {@link Structures#cache}.
 */
public final class SiteProtection {
    private SiteProtection() {}

    public static final TagKey<Block> EXEMPT =
            TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath(VivaCore.MOD_ID, "protection_exempt"));

    /** Коробка защищённой постройки, в которой pos (с отступом). null — не защищено. */
    @Nullable
    public static SiteType protectedAt(@Nullable LevelAccessor level, BlockPos pos) {
        if (!VivaConfig.protectionEnabled() || !(level instanceof Level l) || l.isClientSide() || l.dimension() != Level.OVERWORLD
                || l.getServer() == null) {
            return null;
        }
        int m = VivaConfig.protectionMargin();
        List<? extends String> types = VivaConfig.protectionStructures();
        for (Structures.Protected p : Structures.cache(l.getServer()).boxes()) {
            if (inside(p.box(), pos, m) && types.contains(p.type().id)) return p.type();
        }
        return null;
    }

    public static boolean isProtected(@Nullable LevelAccessor level, BlockPos pos) {
        return protectedAt(level, pos) != null || VivaConfig.protectionEnabled() && level instanceof Level l && !l.isClientSide()
                && l.dimension() == Level.OVERWORLD && l.getServer() != null && dev.rezus.vivacore.village.Village.protects(l.getServer(), pos);
    }

    /**
     * Для игроков: только постройки. Деревня держит лишь мобов, взрывы и огонь — игроки в ней ломают и строят, а за
     * деревенские блоки платят репутацией ({@code Reputation}, 21.12).
     */
    public static boolean blocksPlayer(@Nullable LevelAccessor level, BlockPos pos) {
        return protectedAt(level, pos) != null;
    }

    private static boolean inside(BoundingBox b, BlockPos p, int m) {
        return p.getX() >= b.minX() - m && p.getX() <= b.maxX() + m && p.getY() >= b.minY() - m && p.getY() <= b.maxY() + m
                && p.getZ() >= b.minZ() - m && p.getZ() <= b.maxZ() + m;
    }

    /** Нельзя ли сюда телепортироваться жемчугом / хорусом (коробки из protection.noTeleportInto). */
    public static boolean teleportBlocked(Level level, Vec3 target) {
        if (!VivaConfig.protectionEnabled() || level.isClientSide() || level.dimension() != Level.OVERWORLD || level.getServer() == null) {
            return false;
        }
        BlockPos pos = BlockPos.containing(target);
        int m = VivaConfig.protectionMargin();
        List<? extends String> types = VivaConfig.protectionNoTeleportInto();
        for (Structures.Protected p : Structures.cache(level.getServer()).boxes()) {
            if (types.contains(p.type().id) && inside(p.box(), pos, m)) return true;
        }
        return false;
    }

    /** Ваниль ищет место порталу в 16 блоках от точки, сам портал — до 4, край местности у постройки — ещё 6. */
    private static final int PORTAL_MARGIN = 28, PORTAL_FAR = 60;
    private static final SiteType[] PORTAL_SITES = {SiteType.LAB, SiteType.NEXUS};

    /**
     * Куда ставить новый портал в верхнем мире: из лаборатории и Третьего трюма точка сдвигается наружу, к ближайшей стороне,
     * где суша. Иначе из Незера выходят прямо внутрь, мимо латунной двери. Постройка ещё не поставлена — берём её план: она
     * встанет, когда игрок подойдёт, и не накроет ни его, ни портал. Запас 28: ванильный поиск места уходит ещё на 16 блоков.
     * Не вышло посчитать — точка прежняя, как в ванили.
     */
    public static BlockPos portalExit(ServerLevel level, BlockPos pos) {
        try {
            BoundingBox b = portalSite(level, pos, PORTAL_MARGIN);
            if (b == null) return pos;
            java.util.List<BlockPos> out = new java.util.ArrayList<>();
            for (int m : new int[] {PORTAL_MARGIN, PORTAL_FAR}) {
                int[] xs = {b.minX() - m, pos.getX(), b.maxX() + m}, zs = {b.minZ() - m, pos.getZ(), b.maxZ() + m};
                for (int x : xs) for (int z : zs) if (x != pos.getX() || z != pos.getZ()) out.add(new BlockPos(x, pos.getY(), z));
            }
            out.sort(java.util.Comparator.comparingDouble(pos::distSqr));
            return out.stream().filter(p -> dry(level, p)).findFirst().orElse(out.getFirst());
        } catch (RuntimeException e) {
            dev.rezus.vivacore.VivaCore.LOGGER.warn("Viva Core: место портала не посчитано, оставлено ванильное", e);
            return pos;
        }
    }

    /** Портал внутри лаборатории или Третьего трюма: выходом быть не может. */
    public static boolean portalInside(ServerLevel level, BlockPos pos) {
        try {
            return portalSite(level, pos, 0) != null;
        } catch (RuntimeException e) {
            return false;
        }
    }

    private static BoundingBox portalSite(ServerLevel level, BlockPos pos, int margin) {
        if (!VivaConfig.protectionEnabled() || level.dimension() != Level.OVERWORLD) return null;
        for (SiteType type : PORTAL_SITES) {
            BoundingBox b = Structures.footprint(level, type);
            if (b != null && pos.getX() > b.minX() - margin - 1 && pos.getX() < b.maxX() + margin + 1
                    && pos.getZ() > b.minZ() - margin - 1 && pos.getZ() < b.maxZ() + margin + 1) return b;
        }
        return null;
    }

    /** Суша по шуму генератора, без создания чанков: точка и четыре вокруг неё. */
    private static boolean dry(ServerLevel level, BlockPos p) {
        var cache = level.getChunkSource();
        for (int[] d : new int[][] {{0, 0}, {8, 0}, {-8, 0}, {0, 8}, {0, -8}}) {
            int x = p.getX() + d[0], z = p.getZ() + d[1];
            int top = cache.getGenerator().getBaseHeight(x, z, Heightmap.Types.WORLD_SURFACE_WG, level, cache.randomState());
            if (top != cache.getGenerator().getBaseHeight(x, z, Heightmap.Types.OCEAN_FLOOR_WG, level, cache.randomState())) return false;
        }
        return true;
    }

    /** Раздатчик в pos, повёрнутый в facing: снаружи коробки внутрь — нельзя (DispenserBlockMixin). */
    public static boolean dispenseBlocked(Level level, BlockPos pos, Direction facing) {
        return isProtected(level, pos.relative(facing)) && !isProtected(level, pos);
    }

    /** Огонь в pos убрать (BaseFireBlockMixin): в коробке — да, кроме огня, который ставит сама постройка. */
    public static boolean fireBlocked(Level level, BlockPos pos) {
        return !level.isClientSide() && !Structures.isBuilding() && isProtected(level, pos);
    }

    /** Огонь в pos зажжёт портал в Незер: целая пустая рамка в деревне. В постройках — нет. */
    public static boolean portalFrame(Level level, BlockPos pos) {
        return level.dimension() == Level.OVERWORLD && !blocksPlayer(level, pos)
                && net.minecraft.world.level.portal.PortalShape.findEmptyPortalShape(level, pos, Direction.Axis.X).isPresent();
    }

    /**
     * Огниво и огненный заряд в руке игрока по блоку в коробке (или с краю внутрь) — отказ: поджога в постройке нет
     * (огонь и так не устоит — BaseFireBlockMixin, — но так не тратится прочность огнива и не поджигается свеча/костёр/TNT).
     */
    public static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        ItemStack stack = event.getItemStack();
        if (!(stack.getItem() instanceof net.minecraft.world.item.FlintAndSteelItem)
                && !(stack.getItem() instanceof net.minecraft.world.item.FireChargeItem)) {
            return;
        }
        if (bypass(event.getEntity()) || event.getLevel().isClientSide()) return;
        BlockPos pos = event.getPos();
        Direction face = event.getFace();
        if (blocksPlayer(event.getLevel(), pos) || (face != null && blocksPlayer(event.getLevel(), pos.relative(face)))) {
            event.setCanceled(true);
        }
    }

    /** Оператор в творческом режиме может строить в постройках. */
    public static boolean bypass(@Nullable Entity e) {
        return e instanceof Player p && p.isCreative() && p.hasPermissions(VivaConfig.protectionOpLevel());
    }

    // ---------- события ----------

    public static void onBreak(BlockEvent.BreakEvent event) {
        if (bypass(event.getPlayer()) || event.getState().is(EXEMPT)) return;
        if (blocksPlayer(event.getLevel(), event.getPos())) event.setCanceled(true);
    }

    public static void onPlace(BlockEvent.EntityPlaceEvent event) {
        if (bypass(event.getEntity())) return;
        boolean player = event.getEntity() instanceof Player;
        if (player ? blocksPlayer(event.getLevel(), event.getPos()) : isProtected(event.getLevel(), event.getPos())) event.setCanceled(true);
    }

    /** Топор, мотыга, лопата (обтёсывание, вспахивание, тропинка) — тоже изменение блока. */
    public static void onToolModify(BlockEvent.BlockToolModificationEvent event) {
        if (event.isSimulated() || bypass(event.getPlayer())) return;
        if (event.getPlayer() != null ? blocksPlayer(event.getLevel(), event.getPos()) : isProtected(event.getLevel(), event.getPos())) event.setCanceled(true);
    }

    public static void onTrample(BlockEvent.FarmlandTrampleEvent event) {
        if (isProtected(event.getLevel(), event.getPos())) event.setCanceled(true);
    }

    /** Ведро: в 1.21 у NeoForge нет события ведра — смотрим, куда игрок целится, как сам BucketItem. */
    public static void onUseItem(PlayerInteractEvent.RightClickItem event) {
        ItemStack stack = event.getItemStack();
        if (!(stack.getItem() instanceof BucketItem) && !(stack.getItem() instanceof SolidBucketItem)) return;
        Player player = event.getEntity();
        if (bypass(player) || player.level().isClientSide()) return;
        BlockHitResult hit = bucketTarget(player);
        if (hit.getType() != HitResult.Type.BLOCK) return;
        if (blocksPlayer(player.level(), hit.getBlockPos()) || blocksPlayer(player.level(), hit.getBlockPos().relative(hit.getDirection()))) {
            event.setCanceled(true);
        }
    }

    /** Цель ведра — луч от глаз на дальность руки, жидкость-источник тоже цель (как Item.getPlayerPOVHitResult). */
    public static BlockHitResult bucketTarget(Player player) {
        Vec3 eye = player.getEyePosition();
        Vec3 end = eye.add(player.getViewVector(1f).scale(player.blockInteractionRange()));
        return player.level().clip(new ClipContext(eye, end, ClipContext.Block.OUTLINE, ClipContext.Fluid.SOURCE_ONLY, player));
    }

    public static void onExplosion(ExplosionEvent.Detonate event) {
        if (!VivaConfig.protectionEnabled()) return;
        Level level = event.getLevel();
        event.getAffectedBlocks().removeIf(pos -> isProtected(level, pos));
    }

    /** Иссушитель, дракон, разрушитель и другие мобы, ломающие блоки телом. */
    public static void onLivingDestroyBlock(LivingDestroyBlockEvent event) {
        if (isProtected(event.getEntity().level(), event.getPos())) event.setCanceled(true);
    }

    /** Мобы с mobGriefing (эндермен берёт блоки, кролик ест морковь, …): внутри коробки — нельзя. */
    public static void onMobGriefing(EntityMobGriefingEvent event) {
        Entity e = event.getEntity();
        if (e != null && !(e instanceof Player) && isProtected(e.level(), e.blockPosition())) event.setCanGrief(false);
    }

    public static void onEnderPearl(EntityTeleportEvent.EnderPearl event) {
        if (teleportBlocked(event.getEntity().level(), event.getTarget())) event.setCanceled(true);
    }

    public static void onChorus(EntityTeleportEvent.ChorusFruit event) {
        if (teleportBlocked(event.getEntity().level(), event.getTarget())) event.setCanceled(true);
    }
}
