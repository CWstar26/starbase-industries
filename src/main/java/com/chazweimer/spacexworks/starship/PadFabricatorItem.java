package com.chazweimer.spacexworks.starship;

import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.block.Block;

/** Pad fabricator item. Tooltip says where to place it: west side of the pad, facing the way the tower side should point. */
public final class PadFabricatorItem extends BlockItem {
    public PadFabricatorItem(Block block, Properties properties) {
        super(block, properties);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.spacexworks.pad_fabricator"));
    }
}
