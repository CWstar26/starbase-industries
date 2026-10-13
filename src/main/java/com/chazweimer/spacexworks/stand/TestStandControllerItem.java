package com.chazweimer.spacexworks.stand;

import com.chazweimer.spacexworks.registry.ModMerlin;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Block;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/** Sneak + right-click a Merlin test stand to store its position; placing refuses beyond 64 blocks. */
public final class TestStandControllerItem extends BlockItem {
    public static final String LINK_KEY = "LinkedStand";

    public TestStandControllerItem(Block block, Properties properties) {
        super(block, properties);
    }

    @Nullable
    public static BlockPos linkedStand(ItemStack stack) {
        CompoundTag tag = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        if (!tag.contains(LINK_KEY)) {
            return null;
        }
        return BlockPos.of(tag.getLong(LINK_KEY));
    }

    public static void setLinkedStand(ItemStack stack, BlockPos pos) {
        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.putLong(LINK_KEY, pos.asLong()));
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        if (context.getPlayer() != null && context.getPlayer().isSecondaryUseActive()
                && context.getLevel().getBlockState(context.getClickedPos()).is(ModMerlin.TEST_STAND_BLOCK.get())) {
            if (!context.getLevel().isClientSide()) {
                BlockPos pos = context.getClickedPos().immutable();
                setLinkedStand(context.getItemInHand(), pos);
                context.getPlayer().displayClientMessage(
                        Component.translatable("message.spacexworks.controller_linked", pos.getX(), pos.getY(), pos.getZ()), true);
            }
            return InteractionResult.sidedSuccess(context.getLevel().isClientSide());
        }
        return super.useOn(context);
    }

    @Override
    public InteractionResult place(BlockPlaceContext context) {
        BlockPos stand = linkedStand(context.getItemInHand());
        BlockPos at = context.getClickedPos();
        if (stand != null && !ControllerLink.inRange(stand.getX(), stand.getY(), stand.getZ(), at.getX(), at.getY(), at.getZ())) {
            if (context.getPlayer() != null && !context.getLevel().isClientSide()) {
                context.getPlayer().displayClientMessage(
                        Component.translatable("message.spacexworks.controller_too_far", ControllerLink.MAX_DISTANCE), true);
            }
            return InteractionResult.FAIL;
        }
        return super.place(context);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        BlockPos stand = linkedStand(stack);
        tooltip.add(stand == null
                ? Component.translatable("tooltip.spacexworks.controller_not_linked")
                : Component.translatable("tooltip.spacexworks.controller_linked", stand.getX(), stand.getY(), stand.getZ()));
    }
}
