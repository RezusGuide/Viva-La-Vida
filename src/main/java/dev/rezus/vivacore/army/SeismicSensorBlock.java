package dev.rezus.vivacore.army;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Сейсмодатчик ОРИОНа: маленькая мачта на плите. Пока стоит, армия слышит игроков под землёй в его радиусе
 * ({@link Seismic}). Сломать — киркой от каменной; выпадает боевой чип. Номера в «09 Тесты» нет — SeismicGameTests.
 */
public class SeismicSensorBlock extends Block {
    private static final VoxelShape SHAPE = Shapes.or(Block.box(2, 0, 2, 14, 3, 14), Block.box(6, 3, 6, 10, 12, 10),
            Block.box(4, 12, 4, 12, 15, 12));

    public SeismicSensorBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState old, boolean moving) {
        super.onPlace(state, level, pos, old, moving);
        if (level instanceof ServerLevel server && !old.is(this)) Seismic.data(server).add(pos);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState now, boolean moving) {
        if (level instanceof ServerLevel server && !now.is(this)) Seismic.data(server).remove(pos);
        super.onRemove(state, level, pos, now, moving);
    }
}
