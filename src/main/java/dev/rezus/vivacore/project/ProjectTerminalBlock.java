package dev.rezus.vivacore.project;

import dev.rezus.vivacore.VivaCore;
import dev.rezus.vivacore.VivaRegistries;
import dev.rezus.vivacore.orion.block.FacingShapedBlock;
import dev.rezus.vivacore.orion.block.OrionBlocks;
import dev.rezus.vivacore.stage.ServerStage;
import dev.rezus.vivacore.structures.SiteType;
import dev.rezus.vivacore.structures.Structures;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;

/**
 * «Терминал исследований»: стоит в жилом отсеке ({@link #ensureAtCrash}) или там, где его поставил оператор; в выживании не ломается. ПКМ — экран проекта. Для воронок и конвейеров Create (и
 * ванильных воронок) это приёмник предметов: берёт только нужное текущей фазе, обратно не отдаёт.
 */
public class ProjectTerminalBlock extends FacingShapedBlock {
    public static final DeferredBlock<ProjectTerminalBlock> BLOCK = VivaRegistries.BLOCKS.register("project_terminal",
            () -> new ProjectTerminalBlock(BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(-1f, 3600000f).noLootTable()
                    .sound(SoundType.METAL).noOcclusion().lightLevel(s -> 6).pushReaction(PushReaction.BLOCK)));
    public static final DeferredItem<BlockItem> ITEM = VivaRegistries.ITEMS.registerSimpleBlockItem(BLOCK);

    public ProjectTerminalBlock(Properties p) {
        super(p, OrionBlocks.codeTerminalShape(), false);
    }

    public static void init() {}

    /**
     * Терминал исследований в мире есть всегда, ровно один: без него не сдать стержни, и стадия 4 не откроется. Поставленный оператором
     * считается. Нет ни одного — встаёт в жилом отсеке на место мёртвой консоли, к которой свободно подойти, нет консолей — на свободный
     * пол. Пропавший из отсека возвращается на своё место. Зовётся раз в секунду ({@code Structures.onServerTick}).
     * @return true — терминал стоит или поставлен; false — отсека ещё нет, он не загружен или места не нашлось
     */
    public static boolean ensureAtCrash(MinecraftServer server) {
        ServerLevel level = server.overworld();
        ProjectData d = ProjectData.get(server);
        BlockPos known = d.terminal;
        if (known != null && (!level.isLoaded(known) || level.getBlockState(known).is(BLOCK.get()))) return true;
        BoundingBox box = Structures.box(server, SiteType.CRASH);
        BlockPos from = Structures.position(server, SiteType.CRASH);
        if (box == null || from == null || warned && server.getTickCount() % 1200 >= 20) return false;
        int r = OPERATOR_AROUND;
        if (!level.hasChunksAt(box.minX() - r, box.minZ() - r, box.maxX() + r, box.maxZ() + r)) return false;
        BlockPos back = known != null && box.isInside(known) ? known : null;
        BlockPos best = null;
        int bestRank = Integer.MAX_VALUE;
        for (BlockPos q : BlockPos.betweenClosed(box.minX() - r, box.minY() - r, box.minZ() - r, box.maxX() + r, box.maxY() + r, box.maxZ() + r)) {
            BlockState s = level.getBlockState(q);
            if (s.is(BLOCK.get())) {
                d.terminal = q.immutable();
                d.setDirty();
                return true;
            }
            if (back != null || !box.isInside(q)) continue;
            int rank = rank(level, s, q, from);
            if (rank < bestRank || rank == bestRank && rank != Integer.MAX_VALUE && q.distSqr(from) < best.distSqr(from)) {
                best = q.immutable();
                bestRank = rank;
            }
        }
        BlockPos at = back != null ? back : best;
        if (at == null) {
            if (!warned) VivaCore.LOGGER.warn("Viva Core: в отсеке нет места для терминала исследований — нужна команда /viva admin project place");
            warned = true;
            return false;
        }
        BlockState was = level.getBlockState(at);
        level.setBlockAndUpdate(at, BLOCK.get().defaultBlockState().setValue(FACING, was.is(OrionBlocks.DEAD_CONSOLE.get()) ? was.getValue(FACING) : toward(at, from)));
        d.terminal = at;
        d.setDirty();
        VivaCore.LOGGER.info("Viva Core: терминал исследований поставлен в отсеке — {}", at.toShortString());
        return true;
    }

    /** Терминал, поставленный командой до этой правки, ищем и рядом с отсеком. */
    private static final int OPERATOR_AROUND = 16;
    private static boolean warned;

    /** 0 — консоль со свободным подходом, 1 — свободный пол, 2 — любая консоль; MAX_VALUE — не годится. */
    private static int rank(ServerLevel level, BlockState s, BlockPos q, BlockPos from) {
        if (s.is(OrionBlocks.DEAD_CONSOLE.get())) return walkable(level, q.relative(s.getValue(FACING))) ? 0 : 2;
        // не на точке пробуждения и не вплотную к ней
        return s.isAir() && q.getY() == from.getY() && q.distSqr(from) >= 9 && walkable(level, q) && walkable(level, q.relative(toward(q, from))) ? 1 : Integer.MAX_VALUE;
    }

    /** Здесь игрок встанет во весь рост. */
    private static boolean walkable(ServerLevel level, BlockPos q) {
        return level.getBlockState(q).getCollisionShape(level, q).isEmpty() && level.getBlockState(q.above()).getCollisionShape(level, q.above()).isEmpty()
                && level.getBlockState(q.below()).isFaceSturdy(level, q.below(), Direction.UP);
    }

    private static Direction toward(BlockPos at, BlockPos to) {
        return Direction.getNearest(to.getX() - at.getX(), 0, to.getZ() - at.getZ());
    }

    public static void onCapabilities(RegisterCapabilitiesEvent e) {
        e.registerBlock(Capabilities.ItemHandler.BLOCK, (level, pos, state, be, side) -> level instanceof ServerLevel s ? new Intake(s.getServer()) : null,
                BLOCK.get());
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (player instanceof ServerPlayer p) {
            if (ServerStage.get(p.server) < RodTrial.STAGE) p.displayClientMessage(Component.translatable("vivacore.rods.no_power"), true);
            else if (RodTrial.open(p.server)) RodTrial.handIn(p); // стадия 3: испытание стержней (21.12)
            else Project.show(p, pos);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    /** Приёмник: один всегда пустой слот. */
    private record Intake(MinecraftServer server) implements IItemHandler {
        @Override
        public int getSlots() {
            return 1;
        }

        @Override
        public ItemStack getStackInSlot(int slot) {
            return ItemStack.EMPTY;
        }

        @Override
        public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
            int rods = RodTrial.room(server, stack);
            if (rods > 0) {
                int take = Math.min(stack.getCount(), rods);
                if (!simulate) take = RodTrial.give(server, take, null);
                return stack.copyWithCount(stack.getCount() - take);
            }
            Project.Need n = Project.wanted(server, stack);
            if (n == null) return stack;
            int take = Math.min(stack.getCount(), n.count() - ProjectData.get(server).have(n));
            if (!simulate) take = Project.give(server, n, take, null);
            return stack.copyWithCount(stack.getCount() - take);
        }

        @Override
        public ItemStack extractItem(int slot, int amount, boolean simulate) {
            return ItemStack.EMPTY;
        }

        @Override
        public int getSlotLimit(int slot) {
            return 64;
        }

        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return RodTrial.room(server, stack) > 0 || Project.wanted(server, stack) != null;
        }
    }
}
