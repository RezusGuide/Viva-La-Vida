package dev.rezus.vivacore.orders;

import dev.rezus.vivacore.orion.block.FacingShapedBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Доска заказов: ставит оператор, в выживании не ломается. ПКМ — заказы на сегодня. */
public class OrderBoardBlock extends FacingShapedBlock {
    private static final VoxelShape SHAPE = Shapes.or(Shapes.box(1 / 16.0, 0, 7 / 16.0, 3 / 16.0, 15 / 16.0, 9 / 16.0),
            Shapes.box(13 / 16.0, 0, 7 / 16.0, 15 / 16.0, 15 / 16.0, 9 / 16.0), Shapes.box(0, 4 / 16.0, 5 / 16.0, 1, 1, 10 / 16.0));

    public OrderBoardBlock(Properties p) {
        super(p, SHAPE, false);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (player instanceof ServerPlayer p) Orders.open(p, pos.getCenter(), false);
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
