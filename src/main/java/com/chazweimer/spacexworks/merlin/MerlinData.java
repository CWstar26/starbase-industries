package com.chazweimer.spacexworks.merlin;

import com.chazweimer.spacexworks.registry.ModMerlin;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import org.jetbrains.annotations.Nullable;

/** Item custom data for untested and flight-ready Merlin engines. */
public final class MerlinData {
    public static final String TYPE = "type";
    public static final String EFFICIENCY = "efficiency";
    public static final String FLIGHT_COUNT = "flight_count";

    private MerlinData() {}

    public static void writeUntested(ItemStack stack, MerlinType type) {
        CompoundTag tag = new CompoundTag();
        tag.putString(TYPE, type.id());
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
    }

    public static void writeEngine(ItemStack stack, int efficiency, int flightCount, MerlinType type) {
        CompoundTag tag = new CompoundTag();
        tag.putString(TYPE, type.id());
        tag.putInt(EFFICIENCY, efficiency);
        tag.putInt(FLIGHT_COUNT, flightCount);
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
    }

    public static boolean isUntested(ItemStack stack) {
        return stack.is(ModMerlin.UNTESTED.get()) && typeOf(stack) != null;
    }

    public static boolean isEngine(ItemStack stack) {
        return stack.is(ModMerlin.ENGINE.get()) && hasEngineStats(stack);
    }

    public static boolean hasEngineStats(ItemStack stack) {
        CompoundTag tag = tag(stack);
        return tag != null && tag.contains(EFFICIENCY) && tag.contains(FLIGHT_COUNT) && typeOf(stack) != null;
    }

    @Nullable
    public static MerlinType typeOf(ItemStack stack) {
        CompoundTag tag = tag(stack);
        if (tag == null || !tag.contains(TYPE)) {
            return null;
        }
        return MerlinType.byId(tag.getString(TYPE));
    }

    public static int efficiency(ItemStack stack) {
        CompoundTag tag = tag(stack);
        return tag == null ? 0 : tag.getInt(EFFICIENCY);
    }

    public static int flightCount(ItemStack stack) {
        CompoundTag tag = tag(stack);
        return tag == null ? 0 : tag.getInt(FLIGHT_COUNT);
    }

    public static void applyPostFlightWear(ItemStack stack, RandomSource random) {
        if (!hasEngineStats(stack)) {
            return;
        }
        MerlinWear.Result result = MerlinWear.apply(efficiency(stack), flightCount(stack), random::nextInt);
        writeEngine(stack, result.efficiency(), result.flightCount(), typeOf(stack));
    }

    @Nullable
    private static CompoundTag tag(ItemStack stack) {
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        return data == null ? null : data.copyTag();
    }
}
