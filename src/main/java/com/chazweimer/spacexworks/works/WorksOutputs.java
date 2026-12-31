package com.chazweimer.spacexworks.works;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Turns a machine recipe's output id into an item stack (kept apart so recipe tables stay unit-testable). */
public final class WorksOutputs {
    private WorksOutputs() {}

    public static ItemStack result(WorksRecipes.Recipe r) {
        Item item = BuiltInRegistries.ITEM.get(ResourceLocation.parse(r.output()));
        if (item == Items.AIR) return ItemStack.EMPTY;
        ItemStack stack = new ItemStack(item, r.outputCount());
        if (r.merlin() != null) {
            com.chazweimer.spacexworks.merlin.MerlinData.writeUntested(stack,
                    "mvac".equals(r.merlin()) ? com.chazweimer.spacexworks.merlin.MerlinType.MVAC
                            : com.chazweimer.spacexworks.merlin.MerlinType.SEA_LEVEL);
        }
        return stack;
    }


}
