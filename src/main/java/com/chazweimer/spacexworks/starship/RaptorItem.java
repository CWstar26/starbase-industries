package com.chazweimer.spacexworks.starship;

import com.chazweimer.spacexworks.merlin.MerlinRolls;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

/** Raptor engine item (untested or tested). Tested engines show efficiency, grade and flights like Merlin. */
public final class RaptorItem extends Item {
    private final boolean tested;

    public RaptorItem(Properties properties, boolean tested) {
        super(properties);
        this.tested = tested;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        if (!tested) {
            tooltip.add(Component.translatable("tooltip.spacexworks.untested_raptor"));
            return;
        }
        if (RaptorData.isTested(stack)) {
            int efficiency = RaptorData.efficiency(stack);
            tooltip.add(Component.translatable("tooltip.spacexworks.efficiency", efficiency));
            tooltip.add(Component.translatable("tooltip.spacexworks.grade", MerlinRolls.gradeName(efficiency)));
            tooltip.add(Component.translatable("tooltip.spacexworks.flights", RaptorData.flightCount(stack)));
        }
        tooltip.add(Component.translatable("tooltip.spacexworks.raptor_engine"));
    }
}
