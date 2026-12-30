package com.chazweimer.spacexworks.oil;

import com.chazweimer.spacexworks.registry.ModOil;
import com.mojang.serialization.MapCodec;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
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
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.fluids.FluidUtil;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;

public final class ChillerBlock extends BaseEntityBlock {
    public static final MapCodec<ChillerBlock> CODEC = simpleCodec(ChillerBlock::new);

    public ChillerBlock(Properties properties) { super(properties); }

    @Override protected MapCodec<? extends BaseEntityBlock> codec() { return CODEC; }
    @Override protected RenderShape getRenderShape(BlockState s) { return RenderShape.MODEL; }
    @Nullable @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState s) { return new ChillerBlockEntity(pos, s); }

    @Nullable @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState s, BlockEntityType<T> type) {
        return level.isClientSide() ? null : createTickerHelper(type, ModOil.CHILLER_BE.get(), ChillerBlockEntity::serverTick);
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                             Player player, InteractionHand hand, BlockHitResult hit) {
        if (FluidUtil.getFluidHandler(stack).isPresent() && level.getBlockEntity(pos) instanceof ChillerBlockEntity be) {
            if (level.isClientSide()) return ItemInteractionResult.SUCCESS;
            // A full bucket fills; an empty bucket takes the chilled output.
            var held = FluidUtil.getFluidHandler(stack).orElse(null);
            boolean empty = held == null || held.getFluidInTank(0).isEmpty();
            IFluidHandler target = empty ? new DrainOnly(be.fluidHandler()) : be.fluidHandler();
            FluidUtil.interactWithFluidHandler(player, hand, target);
            return ItemInteractionResult.CONSUME;
        }
        return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
    }

    private record DrainOnly(IFluidHandler inner) implements IFluidHandler {
        @Override public int getTanks() { return inner.getTanks(); }
        @Override public net.neoforged.neoforge.fluids.FluidStack getFluidInTank(int t) { return inner.getFluidInTank(t); }
        @Override public int getTankCapacity(int t) { return inner.getTankCapacity(t); }
        @Override public boolean isFluidValid(int t, net.neoforged.neoforge.fluids.FluidStack s) { return false; }
        @Override public int fill(net.neoforged.neoforge.fluids.FluidStack r, FluidAction a) { return 0; }
        @Override public net.neoforged.neoforge.fluids.FluidStack drain(net.neoforged.neoforge.fluids.FluidStack r, FluidAction a) { return inner.drain(r, a); }
        @Override public net.neoforged.neoforge.fluids.FluidStack drain(int m, FluidAction a) { return inner.drain(m, a); }
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState s, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (player instanceof ServerPlayer server && level.getBlockEntity(pos) instanceof ChillerBlockEntity be) {
            server.openMenu(be, buf -> buf.writeBlockPos(pos));
        }
        return InteractionResult.sidedSuccess(level.isClientSide());
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext ctx, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.spacexworks.ln2_chiller"));
    }
}
