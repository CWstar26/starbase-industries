package com.chazweimer.spacexworks.merlin;

import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

public final class MerlinTooltips {
    private MerlinTooltips() {}

    public static void addEngine(ItemStack stack, List<Component> tooltip) {
        if (!MerlinData.hasEngineStats(stack)) {
            return;
        }
        int efficiency = MerlinData.efficiency(stack);
        tooltip.add(Component.translatable("tooltip.spacexworks.efficiency", efficiency));
        tooltip.add(Component.translatable("tooltip.spacexworks.grade", MerlinRolls.gradeName(efficiency)));
        addType(stack, tooltip);
        tooltip.add(Component.translatable("tooltip.spacexworks.flights", MerlinData.flightCount(stack)));
    }

    public static void addType(ItemStack stack, List<Component> tooltip) {
        MerlinType type = MerlinData.typeOf(stack);
        if (type != null) {
            tooltip.add(Component.translatable("tooltip.spacexworks.engine_type", type.display()));
        }
    }
}
