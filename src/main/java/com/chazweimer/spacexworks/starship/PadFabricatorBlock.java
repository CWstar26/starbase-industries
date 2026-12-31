package com.chazweimer.spacexworks.starship;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.BlockHitResult;
import org.jetbrains.annotations.Nullable;

/**
 * pad_fabricator builder block. It stands on the west side of the pad perimeter; the origin (bore centre at grade) is
 * {@link PadFabricatorBlockEntity#ORIGIN_DISTANCE} blocks to its left. The south side is left clear for the flame trench.
 * Right-click: build the next segment (needs steel in the inventory, or creative). Sneak-right-click: cancel and refund.
 */
public final class PadFabricatorBlock extends BaseEntityBlock {
    public static final MapCodec<PadFabricatorBlock> CODEC = simpleCodec(PadFabricatorBlock::new);
    public static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;

    public PadFabricatorBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    public PadFabricatorBlock() {
        this(Properties.of().strength(5.0F, 12.0F).sound(net.minecraft.world.level.block.SoundType.METAL));
    }

    @Override protected MapCodec<? extends BaseEntityBlock> codec() { return CODEC; }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        b.add(FACING);
    }

    @Nullable
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        return defaultBlockState().setValue(FACING, ctx.getHorizontalDirection());
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new PadFabricatorBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide()) return null;
        return (l, p, s, be) -> {
            if (be instanceof PadFabricatorBlockEntity f) PadFabricatorBlockEntity.serverTick(l, p, s, f);
        };
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
                                              InteractionHand hand, BlockHitResult hit) {
        return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide() && level.getBlockEntity(pos) instanceof PadFabricatorBlockEntity f && level instanceof ServerLevel) {
            String msg = player.isShiftKeyDown() ? f.cancel(player) : f.buildNext(player);
            player.displayClientMessage(Component.literal(msg), false);
        }
        return InteractionResult.sidedSuccess(level.isClientSide());
    }
}
