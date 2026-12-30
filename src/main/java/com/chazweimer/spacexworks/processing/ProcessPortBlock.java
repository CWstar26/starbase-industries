package com.chazweimer.spacexworks.processing;

import com.mojang.serialization.MapCodec;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.fluids.FluidUtil;

/** Standard NeoForge capabilities on every face, so any mod's pipes and cables work. */
public final class ProcessPortBlock extends BaseEntityBlock {
    public enum Kind { FLUID_INPUT, FLUID_OUTPUT, ENERGY }
    private final Kind kind;
    private final MapCodec<ProcessPortBlock> codec;

    public ProcessPortBlock(Properties properties, Kind kind) {
        super(properties);
        this.kind = kind;
        this.codec = simpleCodec(p -> new ProcessPortBlock(p, kind));
    }

    public Kind kind() { return kind; }
    @Override protected MapCodec<? extends BaseEntityBlock> codec() { return codec; }
    @Override protected RenderShape getRenderShape(BlockState s) { return RenderShape.MODEL; }
    @Nullable @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState s) { return new ProcessPortBlockEntity(pos, s); }

    @Nullable
    public static ProcessControllerBlockEntity controller(Level level, BlockPos pos) {
        return level.getBlockEntity(pos) instanceof ProcessPortBlockEntity port ? port.controller() : null;
    }

    @Nullable
    public static MachineHost host(Level level, BlockPos pos) {
        return level.getBlockEntity(pos) instanceof ProcessPortBlockEntity port ? port.host() : null;
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                              Player player, InteractionHand hand, BlockHitResult hit) {
        MachineHost be = host(level, pos);
        if (be == null || kind == Kind.ENERGY) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        var handler = kind == Kind.FLUID_INPUT ? be.inputHandler() : be.outputHandler();
        if (FluidUtil.getFluidHandler(stack).isPresent()) {
            if (level.isClientSide()) return ItemInteractionResult.SUCCESS;
            FluidUtil.interactWithFluidHandler(player, hand, handler);
            return ItemInteractionResult.CONSUME;
        }
        return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        MachineHost be = host(level, pos);
        if (be != null) {
            if (player instanceof net.minecraft.server.level.ServerPlayer server) be.openFromPort(server);
            return InteractionResult.sidedSuccess(level.isClientSide());
        }
        return InteractionResult.sidedSuccess(level.isClientSide());
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState next, boolean moved) {
        if (!state.is(next.getBlock()) && !level.isClientSide()) {
            MachineHost be = host(level, pos);
            if (be != null) be.shellRemoved(pos);
        }
        super.onRemove(state, level, pos, next, moved);
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext ctx, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.spacexworks.processing.port"));
    }
}
