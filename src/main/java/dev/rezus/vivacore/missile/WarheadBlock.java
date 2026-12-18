package dev.rezus.vivacore.missile;

import dev.rezus.vivacore.VivaConfig;
import dev.rezus.vivacore.events.NukeEvent;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Неразорвавшаяся боеголовка (задача 22, продолжение, п. A): сбитая ракета воткнулась в землю. Сигнал редстоуна — взрыв,
 * тот же, что у удара (щиты, радиация). Руками не ломается и не подбирается (прочность −1: поэтому её не берут и
 * поршни, и контрапции Create, и сборка кораблей), если не включить {@code events.nuke.warheadBreakable}.
 * Номера в «09 Тесты» нет — {@code MissileGameTests}.
 */
public class WarheadBlock extends HorizontalDirectionalBlock {
    public static final com.mojang.serialization.MapCodec<WarheadBlock> CODEC = simpleCodec(WarheadBlock::new);
    private static final VoxelShape SHAPE = box(3, 0, 3, 13, 16, 13);

    public WarheadBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    @Override
    protected com.mojang.serialization.MapCodec<? extends HorizontalDirectionalBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState old, boolean moved) {
        if (!old.is(this)) check(level, pos);
    }

    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block neighbor, BlockPos from, boolean moved) {
        check(level, pos);
    }

    private static void check(Level level, BlockPos pos) {
        if (level instanceof ServerLevel server && level.hasNeighborSignal(pos)) {
            server.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
            NukeEvent.detonateWarhead(server, pos);
        }
    }

    /** Ломается, только если разрешено конфигом, — как обсидиан. */
    @Override
    protected float getDestroyProgress(BlockState state, Player player, BlockGetter level, BlockPos pos) {
        if (!VivaConfig.warheadBreakable()) return 0;
        return player.getDigSpeed(state, pos) / 50f / (player.hasCorrectToolForDrops(state) ? 30 : 100);
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        level.addParticle(random.nextInt(4) == 0 ? ParticleTypes.ELECTRIC_SPARK : ParticleTypes.SMOKE, pos.getX() + 0.5 + random.nextGaussian() * 0.2,
                pos.getY() + 1.2 + random.nextDouble(), pos.getZ() + 0.5 + random.nextGaussian() * 0.2, 0, 0.03, 0);
    }
}
