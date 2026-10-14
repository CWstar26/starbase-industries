package com.chazweimer.spacexworks.stand;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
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

public class TestStandBlock extends BaseEntityBlock {
    public static final MapCodec<TestStandBlock> CODEC = simpleCodec(TestStandBlock::new);

    public TestStandBlock(Properties properties) {
        super(properties);
    }

    public TestStandBlock() {
        this(Properties.of()
                .strength(3.5F, 6.0F)
                .sound(SoundType.METAL)
                );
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
        return new TestStandBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide()) {
            return null;
        }
        return createTickerHelper(type, blockEntityType(), TestStandBlockEntity::serverTick);
    }

    /** The block entity type this stand layout uses; all share TestStandBlockEntity's logic. */
    protected BlockEntityType<? extends TestStandBlockEntity> blockEntityType() {
        return com.chazweimer.spacexworks.registry.ModMerlin.TEST_STAND_BE.get();
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        open(level, pos, player);
        return InteractionResult.sidedSuccess(level.isClientSide());
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (!(level.getBlockEntity(pos) instanceof TestStandBlockEntity stand)) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        if (!level.isClientSide()) {
            if (stand.tryInsertEngine(stack) || stand.tryFluidContainer(player, hand)) {
                return ItemInteractionResult.SUCCESS;
            }
            open(level, pos, player);
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide());
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moved) {
        // The stand itself drops via its loot table; contents drop however the block is removed.
        if (!level.isClientSide() && !state.is(newState.getBlock()) && level.getBlockEntity(pos) instanceof TestStandBlockEntity stand) {
            stand.dropContents(level, pos);
        }
        super.onRemove(state, level, pos, newState, moved);
    }

    private static void open(Level level, BlockPos pos, Player player) {
        if (player instanceof ServerPlayer server && level.getBlockEntity(pos) instanceof TestStandBlockEntity stand) {
            server.openMenu(stand, buf -> buf.writeBlockPos(pos));
        }
    }
}
