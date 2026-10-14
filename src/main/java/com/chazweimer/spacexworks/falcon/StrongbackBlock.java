package com.chazweimer.spacexworks.falcon;

import com.chazweimer.spacexworks.registry.ModFalcon;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import org.jetbrains.annotations.Nullable;

public final class StrongbackBlock extends BaseEntityBlock {
    public static final MapCodec<StrongbackBlock> CODEC = simpleCodec(StrongbackBlock::new);

    /** A3: base / segment / top, from the strongback blocks below and above. */
    public enum Part implements net.minecraft.util.StringRepresentable {
        BASE("base"), SEGMENT("segment"), TOP("top");

        private final String name;

        Part(String name) {
            this.name = name;
        }

        @Override
        public String getSerializedName() {
            return name;
        }
    }

    public static final net.minecraft.world.level.block.state.properties.EnumProperty<Part> PART =
            net.minecraft.world.level.block.state.properties.EnumProperty.create("part", Part.class);

    public StrongbackBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(PART, Part.BASE));
    }

    @Override
    protected void createBlockStateDefinition(net.minecraft.world.level.block.state.StateDefinition.Builder<net.minecraft.world.level.block.Block, BlockState> builder) {
        builder.add(PART);
    }

    static Part partFor(net.minecraft.world.level.LevelReader level, BlockPos pos) {
        LaunchStructure.StrongbackPart p = LaunchStructure.strongbackPart(
                level.getBlockState(pos.below()).getBlock() instanceof StrongbackBlock,
                level.getBlockState(pos.above()).getBlock() instanceof StrongbackBlock);
        return switch (p) {
            case BASE -> Part.BASE;
            case SEGMENT -> Part.SEGMENT;
            case TOP -> Part.TOP;
        };
    }

    @Override
    public BlockState getStateForPlacement(net.minecraft.world.item.context.BlockPlaceContext context) {
        return defaultBlockState().setValue(PART, partFor(context.getLevel(), context.getClickedPos()));
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction direction, BlockState neighbor,
                                     net.minecraft.world.level.LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
        if (direction.getAxis().isVertical()) {
            return state.setValue(PART, partFor(level, pos));
        }
        return state;
    }

    /** The bottom block of this strongback column (the one linked to the vehicle and console). */
    public static BlockPos base(net.minecraft.world.level.BlockGetter level, BlockPos pos) {
        BlockPos p = pos;
        while (level.getBlockState(p.below()).getBlock() instanceof StrongbackBlock) {
            p = p.below();
        }
        return p;
    }

    public StrongbackBlock() {
        this(Properties.of().strength(3.5F, 6.0F).sound(SoundType.METAL).noOcclusion()); // cutout truss: must not cull neighbour faces
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new StrongbackBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide()) {
            return null;
        }
        return createTickerHelper(type, ModFalcon.STRONGBACK_BE.get(), StrongbackBlockEntity::serverTick);
    }

    @Override
    protected ItemInteractionResult useItemOn(
            ItemStack stack,
            BlockState state,
            Level level,
            BlockPos pos,
            Player player,
            net.minecraft.world.InteractionHand hand,
            BlockHitResult hit
    ) {
        Direction face = hit.getDirection();
        if (!stack.is(ModFalcon.VEHICLE_ITEM.get()) || !face.getAxis().isHorizontal()) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        // A3: on a full 7x7 pad with the 57-tall strongback on its edge, the vehicle goes 3 blocks out from the
        // strongback base (rocket centre); otherwise the pre-A3 adjacent placement still works.
        BlockPos base = base(level, pos);
        BlockPos padCentre = base.relative(face, LaunchStructure.STRONGBACK_OFFSET);
        boolean structure = LaunchStructures.valid(level, padCentre, face.getOpposite());
        BlockPos place = structure ? padCentre : pos.relative(face);
        BlockPos mateTo = structure ? base : pos;
        if (!level.getBlockState(place).canBeReplaced()) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        if (level.isClientSide()) {
            return ItemInteractionResult.sidedSuccess(true);
        }
        level.setBlock(place, ModFalcon.VEHICLE_BLOCK.get().defaultBlockState(), 3);
        if (level.getBlockEntity(place) instanceof FalconVehicleBlockEntity placed) {
            // Restore serial, engines and hardware carried on the item (lock 6).
            placed.applyComponentsFromItemStack(stack);
            placed.setChanged();
        }
        if (!(level.getBlockEntity(place) instanceof FalconVehicleBlockEntity vehicle) || !vehicle.tryMate(mateTo)) {
            level.removeBlock(place, false);
            return ItemInteractionResult.FAIL;
        }
        if (!player.getAbilities().instabuild) {
            stack.shrink(1);
        }
        return ItemInteractionResult.SUCCESS;
    }

}
