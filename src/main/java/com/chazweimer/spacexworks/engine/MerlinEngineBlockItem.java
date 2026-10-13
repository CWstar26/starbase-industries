package com.chazweimer.spacexworks.engine;

import com.chazweimer.spacexworks.merlin.MerlinTooltips;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.block.Block;

public final class MerlinEngineBlockItem extends BlockItem {
    public MerlinEngineBlockItem(Block block, Properties properties) {
        super(block, properties);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        MerlinTooltips.addEngine(stack, tooltip);
    }
}
