package dev.rezus.vivacore.project;

import dev.rezus.vivacore.VivaRegistries;
import dev.rezus.vivacore.orion.block.FacingShapedBlock;
import dev.rezus.vivacore.orion.block.OrionBlocks;
import net.minecraft.core.BlockPos;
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
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;

/**
 * «Терминал исследований»: ставит оператор, в выживании не ломается. ПКМ — экран проекта. Для воронок и конвейеров Create (и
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

    public static void onCapabilities(RegisterCapabilitiesEvent e) {
        e.registerBlock(Capabilities.ItemHandler.BLOCK, (level, pos, state, be, side) -> level instanceof ServerLevel s ? new Intake(s.getServer()) : null,
                BLOCK.get());
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (player instanceof ServerPlayer p) {
            if (RodTrial.open(p.server)) RodTrial.handIn(p); // стадия 3: испытание стержней (21.12)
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
