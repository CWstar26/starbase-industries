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
    /** Flight count at the engine's last refurbishment (Q43); absent = never refurbished. */
    public static final String REFURBISHED_AT = "refurbished_at";
    /** Q46: set on an engine that failed on the pad (hold-down or static fire). */
    public static final String FAILED = "failed";

    private MerlinData() {}

    public static void writeUntested(ItemStack stack, MerlinType type) {
        CompoundTag tag = new CompoundTag();
        tag.putString(TYPE, type.id());
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
    }

    /** Writes the engine stats; other engine keys already on the stack (refurbish point, failed) are kept. */
    public static void writeEngine(ItemStack stack, int efficiency, int flightCount, MerlinType type) {
        CompoundTag old = tag(stack);
        CompoundTag tag = new CompoundTag();
        if (old != null) {
            if (old.contains(REFURBISHED_AT)) tag.putInt(REFURBISHED_AT, old.getInt(REFURBISHED_AT));
            if (old.getBoolean(FAILED)) tag.putBoolean(FAILED, true);
        }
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

    public static int refurbishedAt(ItemStack stack) {
        CompoundTag tag = tag(stack);
        return tag == null ? 0 : tag.getInt(REFURBISHED_AT);
    }

    public static boolean isFailed(ItemStack stack) {
        CompoundTag tag = tag(stack);
        return tag != null && tag.getBoolean(FAILED);
    }

    /** Records a refurbishment at the engine's current flight count (Q43). */
    public static void markRefurbished(ItemStack stack) {
        setKey(stack, t -> t.putInt(REFURBISHED_AT, t.getInt(FLIGHT_COUNT)));
    }

    public static void setRefurbishedAt(ItemStack stack, int flights) {
        setKey(stack, t -> t.putInt(REFURBISHED_AT, Math.max(0, flights)));
    }

    public static void setFailed(ItemStack stack, boolean failed) {
        setKey(stack, t -> {
            if (failed) t.putBoolean(FAILED, true); else t.remove(FAILED);
        });
    }

    /** Q43 + Q46: tested, not failed, not flown-unrefurbished. */
    public static boolean installable(ItemStack stack) {
        return EngineFitness.installable(isEngine(stack), flightCount(stack), refurbishedAt(stack), isFailed(stack));
    }

    /** Giga Bay regular input slots (see {@link EngineFitness#bayInputAccepts}). */
    public static boolean bayInputAccepts(ItemStack stack) {
        return EngineFitness.bayInputAccepts(stack.is(ModMerlin.ENGINE.get()), isEngine(stack), flightCount(stack),
                refurbishedAt(stack), isFailed(stack));
    }

    private static void setKey(ItemStack stack, java.util.function.Consumer<CompoundTag> edit) {
        CompoundTag tag = tag(stack);
        if (tag == null) {
            tag = new CompoundTag();
        }
        edit.accept(tag);
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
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
