package com.chazweimer.spacexworks.starship;

import com.chazweimer.spacexworks.registry.ModStarship;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;

/**
 * Phase 4 Raptor engine data (locked item 11: same test-stand rules as Merlin, on methalox).
 * An untested Raptor carries no stats; a tested one carries efficiency (and grade) and a flight count, like Merlin.
 */
public final class RaptorData {
    public static final String EFFICIENCY = "efficiency";
    public static final String FLIGHT_COUNT = "flight_count";
    public static final String FAILED = "failed";

    private RaptorData() {}

    public static boolean isUntested(ItemStack stack) {
        return !stack.isEmpty() && stack.is(ModStarship.UNTESTED_RAPTOR.get());
    }

    public static boolean isTested(ItemStack stack) {
        return !stack.isEmpty() && stack.is(ModStarship.RAPTOR_ENGINE.get()) && tag(stack) != null
                && tag(stack).contains(EFFICIENCY);
    }

    public static boolean isRaptor(ItemStack stack) {
        return isUntested(stack) || (!stack.isEmpty() && stack.is(ModStarship.RAPTOR_ENGINE.get()));
    }

    public static void writeTested(ItemStack stack, int efficiency, int flightCount) {
        CompoundTag tag = new CompoundTag();
        tag.putInt(EFFICIENCY, efficiency);
        tag.putInt(FLIGHT_COUNT, flightCount);
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
    }

    public static int efficiency(ItemStack stack) {
        CompoundTag t = tag(stack);
        return t == null ? 0 : t.getInt(EFFICIENCY);
    }

    public static int flightCount(ItemStack stack) {
        CompoundTag t = tag(stack);
        return t == null ? 0 : t.getInt(FLIGHT_COUNT);
    }

    public static boolean isFailed(ItemStack stack) {
        CompoundTag t = tag(stack);
        return t != null && t.getBoolean(FAILED);
    }

    /** Tested, not failed: can be mounted on Super Heavy or the ship. */
    public static boolean installable(ItemStack stack) {
        return isTested(stack) && !isFailed(stack);
    }

    private static CompoundTag tag(ItemStack stack) {
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        return data == null ? null : data.copyTag();
    }
}
