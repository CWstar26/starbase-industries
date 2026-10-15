package com.chazweimer.spacexworks.falcon;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.level.block.Block;

/** Falcon 9 vehicle item: shows its serial and carried engine count. */
public final class FalconVehicleItem extends BlockItem {
    public FalconVehicleItem(Block block, Properties properties) {
        super(block, properties);
    }

    /**
     * Chaz (Oct 15): the rocket is placed ONLY through the strongback screen's rocket slot. Hand placement (on the
     * strongback side face or anywhere else) is refused with a hint.
     */
    @Override
    public net.minecraft.world.InteractionResult place(net.minecraft.world.item.context.BlockPlaceContext context) {
        if (context.getPlayer() != null && !context.getLevel().isClientSide()) {
            context.getPlayer().displayClientMessage(Component.translatable(FalconMessages.PLACE_VIA_STRONGBACK), true);
        }
        return net.minecraft.world.InteractionResult.FAIL;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        if (data != null) {
            CompoundTag tag = data.copyTag();
            if (tag.contains("Serial")) {
                tooltip.add(Component.translatable("tooltip.spacexworks.falcon_serial", tag.getString("Serial"))
                        .withStyle(ChatFormatting.GRAY));
            }
        }
        int flights = BoosterHistory.flights(stack);
        tooltip.add(Component.translatable("tooltip.spacexworks.booster_flights", flights).withStyle(ChatFormatting.GRAY));
        if (BoosterHistory.flightProven(flights)) {
            tooltip.add(Component.translatable("tooltip.spacexworks.flight_proven").withStyle(ChatFormatting.GOLD));
        }
        if (stack.has(com.chazweimer.spacexworks.registry.ModComponents.EXPENDABLE.get())) {
            tooltip.add(Component.translatable("tooltip.spacexworks.expendable").withStyle(ChatFormatting.RED));
        }
        tooltip.add(Component.translatable("tooltip.spacexworks.falcon_place").withStyle(ChatFormatting.DARK_GRAY));
        ItemContainerContents engines = stack.get(DataComponents.CONTAINER);
        if (engines != null) {
            net.minecraft.core.NonNullList<ItemStack> slots =
                    net.minecraft.core.NonNullList.withSize(FalconVehicleBlockEntity.SLOT_COUNT, ItemStack.EMPTY);
            engines.copyInto(slots);
            long count = 0;
            for (int i = 0; i <= FalconVehicleBlockEntity.SLOT_MVAC; i++) {
                if (!slots.get(i).isEmpty()) count++;
            }
            if (count > 0) {
                tooltip.add(Component.translatable("tooltip.spacexworks.falcon_engines", count).withStyle(ChatFormatting.GRAY));
            }
        }
    }
}
