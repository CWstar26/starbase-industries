package com.chazweimer.spacexworks.gigabay;

import com.chazweimer.spacexworks.registry.ModGigaBay;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import org.jetbrains.annotations.Nullable;

public final class GigaBayControllerBlock extends BaseEntityBlock {
    public static final BooleanProperty FORMED = BooleanProperty.create("formed");
    /** B1: the front faces the player who placed it (wall faces only, so horizontal). */
    public static final net.minecraft.world.level.block.state.properties.DirectionProperty FACING =
            net.minecraft.world.level.block.HorizontalDirectionalBlock.FACING;
    public static final MapCodec<GigaBayControllerBlock> CODEC = simpleCodec(GigaBayControllerBlock::new);

    public GigaBayControllerBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FORMED, false).setValue(FACING, net.minecraft.core.Direction.NORTH));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FORMED, FACING);
    }

    @Override
    public BlockState getStateForPlacement(net.minecraft.world.item.context.BlockPlaceContext ctx) {
        return defaultBlockState().setValue(FACING, ctx.getHorizontalDirection().getOpposite());
    }

    /** vis-5: placing the controller while carrying the rest of the bay builds it (free in creative). */
    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable net.minecraft.world.entity.LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (level instanceof net.minecraft.server.level.ServerLevel server && placer instanceof Player player) {
            GigaBayBuilder.onPlaced(server, pos, state, player);
        }
    }

    @Override
    protected BlockState rotate(BlockState state, net.minecraft.world.level.block.Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, net.minecraft.world.level.block.Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() { return CODEC; }

    @Override
    public RenderShape getRenderShape(BlockState state) { return RenderShape.MODEL; }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new GigaBayControllerBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide() ? null
                : createTickerHelper(type, ModGigaBay.CONTROLLER_BE.get(), GigaBayControllerBlockEntity::serverTick);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (player instanceof ServerPlayer server && level.getBlockEntity(pos) instanceof GigaBayControllerBlockEntity bay) {
            bay.revalidate();
            // Chaz lock: sneak + right-click with an empty hand takes the finished vehicle (components intact; dropped if
            // the inventory is full). A plain right-click always opens the GUI.
            if (bay.isFormed() && player.isShiftKeyDown() && player.getMainHandItem().isEmpty()) {
                ItemStack vehicle = bay.takeOutput();
                if (!vehicle.isEmpty()) {
                    if (!player.getInventory().add(vehicle)) player.drop(vehicle, false);
                    return InteractionResult.SUCCESS;
                }
            }
            // Formed bay opens the GUI (Chaz direction #1); an unformed bay still explains what is missing.
            if (bay.isFormed()) server.openMenu(bay, buf -> GigaBayMenu.writeOpenData(buf, pos, bay.ports()));
            else server.sendSystemMessage(bay.statusMessage());
        }
        return InteractionResult.sidedSuccess(level.isClientSide());
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moved) {
        if (!state.is(newState.getBlock()) && level.getBlockEntity(pos) instanceof GigaBayControllerBlockEntity bay) {
            bay.refundBuild(); // vis-5: blocks not yet placed by an interrupted auto-build drop, never lost
            bay.dropContents();
        }
        super.onRemove(state, level, pos, newState, moved);
    }
}
