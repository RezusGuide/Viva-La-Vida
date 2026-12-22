package dev.rezus.vivacore.builder;

import com.mojang.serialization.MapCodec;
import dev.rezus.vivacore.client.PaperClient;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.resources.RegistryOps;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Бумага строителя на стене: ПКМ — читать, сломать — та же бумага в руки. */
public final class PaperBlock extends BaseEntityBlock {
    static final MapCodec<PaperBlock> CODEC = simpleCodec(PaperBlock::new);
    static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    static final BooleanProperty STAMPED = BooleanProperty.create("stamped");
    private static final VoxelShape NORTH = box(2, 1, 15, 14, 15, 16), SOUTH = box(2, 1, 0, 14, 15, 1), WEST = box(15, 1, 2, 16, 15, 14), EAST = box(0, 1, 2, 1, 15, 14);

    PaperBlock(Properties p) {
        super(p);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(STAMPED, false));
    }

    @Override
    protected MapCodec<PaperBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        b.add(FACING, STAMPED);
    }

    @Override
    protected RenderShape getRenderShape(BlockState s) {
        return RenderShape.MODEL;
    }

    @Override
    protected VoxelShape getShape(BlockState s, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return switch (s.getValue(FACING)) {
            case SOUTH -> SOUTH;
            case WEST -> WEST;
            case EAST -> EAST;
            default -> NORTH;
        };
    }

    @Override
    protected boolean canSurvive(BlockState s, LevelReader level, BlockPos pos) {
        Direction f = s.getValue(FACING);
        BlockPos wall = pos.relative(f.getOpposite());
        return level.getBlockState(wall).isFaceSturdy(level, wall, f);
    }

    @Nullable
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        if (ctx.getClickedFace().getAxis().isVertical()) return null;
        Paper paper = ctx.getItemInHand().get(BuilderItems.CONTENT.get());
        BlockState s = defaultBlockState().setValue(FACING, ctx.getClickedFace()).setValue(STAMPED, paper != null && paper.stamped());
        return s.canSurvive(ctx.getLevel(), ctx.getClickedPos()) ? s : null;
    }

    @Override
    protected BlockState updateShape(BlockState s, Direction d, BlockState other, LevelAccessor level, BlockPos pos, BlockPos from) {
        return d == s.getValue(FACING).getOpposite() && !s.canSurvive(level, pos) ? Blocks.AIR.defaultBlockState() : super.updateShape(s, d, other, level, pos, from);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState s, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level.isClientSide && level.getBlockEntity(pos) instanceof Entity e && e.paper != null) PaperClient.read(e.paper);
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected List<ItemStack> getDrops(BlockState s, LootParams.Builder params) {
        return params.getOptionalParameter(LootContextParams.BLOCK_ENTITY) instanceof Entity e && e.paper != null ? List.of(Papers.stack(e.paper)) : List.of();
    }

    @Override
    public ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState s) {
        return level.getBlockEntity(pos) instanceof Entity e && e.paper != null ? Papers.stack(e.paper) : ItemStack.EMPTY;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState s) {
        return new Entity(pos, s);
    }

    public static final class Entity extends BlockEntity {
        @Nullable Paper paper;

        Entity(BlockPos pos, BlockState s) {
            super(BuilderItems.PAPER_ENTITY.get(), pos, s);
        }

        @Nullable
        public Paper paper() {
            return paper;
        }

        @Override
        protected void applyImplicitComponents(DataComponentInput in) {
            super.applyImplicitComponents(in);
            paper = in.get(BuilderItems.CONTENT.get());
        }

        @Override
        protected void collectImplicitComponents(DataComponentMap.Builder out) {
            super.collectImplicitComponents(out);
            if (paper != null) out.set(BuilderItems.CONTENT.get(), paper);
        }

        @Override
        protected void saveAdditional(CompoundTag tag, HolderLookup.Provider r) {
            super.saveAdditional(tag, r);
            if (paper != null) Paper.CODEC.encodeStart(RegistryOps.create(net.minecraft.nbt.NbtOps.INSTANCE, r), paper).ifSuccess(t -> tag.put("paper", t));
        }

        @Override
        protected void loadAdditional(CompoundTag tag, HolderLookup.Provider r) {
            super.loadAdditional(tag, r);
            paper = tag.contains("paper") ? Paper.CODEC.parse(RegistryOps.create(net.minecraft.nbt.NbtOps.INSTANCE, r), tag.get("paper")).result().orElse(null) : null;
        }

        @Override
        public CompoundTag getUpdateTag(HolderLookup.Provider r) {
            return saveWithoutMetadata(r);
        }

        @Override
        public Packet<ClientGamePacketListener> getUpdatePacket() {
            return ClientboundBlockEntityDataPacket.create(this);
        }
    }
}
