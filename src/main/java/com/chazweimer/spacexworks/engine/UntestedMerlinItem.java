package com.chazweimer.spacexworks.engine;

import com.chazweimer.spacexworks.merlin.MerlinTooltips;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

/** Inventory-only assembly result. It is not placed in the world. */
public final class UntestedMerlinItem extends Item {
    public UntestedMerlinItem(Properties properties) {
        super(properties);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        MerlinTooltips.addType(stack, tooltip);
    }
}
