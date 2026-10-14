package com.chazweimer.spacexworks.stand;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import org.jetbrains.annotations.Nullable;

/**
 * A5: horizontal Merlin test stand. Same tanks, slots, screen, capabilities and locked test rules as the vertical
 * stand (it is a {@link TestStandBlock} with a {@link HorizontalTestStandBlockEntity}); only the layout differs.
 * FACING is the direction the nozzle points; the player places it with the nozzle pointing away from them.
 * Single block: collision and selection stay the block's own cube, the model overhangs (hence noOcclusion).
 */
public final class HorizontalTestStandBlock extends TestStandBlock {
    public static final MapCodec<HorizontalTestStandBlock> CODEC = simpleCodec(HorizontalTestStandBlock::new);
    public static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;

    public HorizontalTestStandBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    public HorizontalTestStandBlock() {
        this(Properties.of().strength(3.5F, 6.0F).sound(SoundType.METAL).noOcclusion());
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        return defaultBlockState().setValue(FACING, ctx.getHorizontalDirection());
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new HorizontalTestStandBlockEntity(pos, state);
    }

    @Override
    protected BlockEntityType<? extends TestStandBlockEntity> blockEntityType() {
        return com.chazweimer.spacexworks.registry.ModMerlin.HORIZONTAL_TEST_STAND_BE.get();
    }
}
