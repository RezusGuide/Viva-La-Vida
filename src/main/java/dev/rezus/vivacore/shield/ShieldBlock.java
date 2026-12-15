package dev.rezus.vivacore.shield;

import com.simibubi.create.content.kinetics.base.KineticBlock;
import com.simibubi.create.foundation.block.IBE;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Блок щита: вал входит снизу (ось Y). Задача 19, п. 4; номера в «09 Тесты» нет. */
public class ShieldBlock extends KineticBlock implements IBE<ShieldBlockEntity> {
    private static final VoxelShape SHAPE = net.minecraft.world.phys.shapes.Shapes.or(
            box(0, 0, 0, 16, 8, 16), box(4, 8, 4, 12, 14, 12), box(2, 14, 2, 14, 16, 14));

    private final ShieldTier tier;

    public ShieldBlock(Properties properties, ShieldTier tier) {
        super(properties);
        this.tier = tier;
    }

    public ShieldTier tier() {
        return tier;
    }

    @Override
    public Direction.Axis getRotationAxis(BlockState state) {
        return Direction.Axis.Y;
    }

    @Override
    public boolean hasShaftTowards(LevelReader level, BlockPos pos, BlockState state, Direction face) {
        return face == Direction.DOWN;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return SHAPE;
    }

    @Override
    public Class<ShieldBlockEntity> getBlockEntityClass() {
        return ShieldBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends ShieldBlockEntity> getBlockEntityType() {
        return ShieldRegistry.BLOCK_ENTITY.get();
    }
}
