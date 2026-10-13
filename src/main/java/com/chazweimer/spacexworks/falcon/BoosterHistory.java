package com.chazweimer.spacexworks.falcon;

import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;

/** Idea 1: booster flight history. Flight count lives on the booster (vehicle block entity / item custom data). */
public final class BoosterHistory {
    private BoosterHistory() {}

    /** Item/block-entity custom data key for the booster's landed-flight count. */
    public static final String FLIGHTS = "Flights";
    /** Item custom data key mirroring the soot stage, for model hooks that read raw data. */
    public static final String SOOT = "Soot";

    /** Flights needed for the "Flight Proven" label. // PENDING CHAZ Q29 (proposed default 1). */
    public static final int FLIGHT_PROVEN_THRESHOLD = 1;

    /** Number of sooted texture stages (Graphics Lead draws 4). Stage 0 is the clean, unflown booster,
     *  so the soot property runs 0..SOOT_STAGES (5 states). // PENDING CHAZ Q30. */
    public static final int SOOT_STAGES = 4;

    /** Lowest flight count for sooted stage 1..4: flights 1, 2-3, 4-6, 7+. // PENDING CHAZ Q30 (proposed default). */
    public static final int[] SOOT_STAGE_MIN_FLIGHTS = {1, 2, 4, 7};

    public static boolean flightProven(int flights) {
        return flights >= FLIGHT_PROVEN_THRESHOLD;
    }

    /** 0 = clean (0 flights), 1..SOOT_STAGES = sooted stages. */
    public static int sootStage(int flights) {
        int stage = 0;
        for (int i = 0; i < SOOT_STAGE_MIN_FLIGHTS.length && i < SOOT_STAGES; i++) {
            if (flights >= SOOT_STAGE_MIN_FLIGHTS[i]) {
                stage = i + 1;
            }
        }
        return stage;
    }

    public static int flights(ItemStack stack) {
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        return data == null ? 0 : Math.max(0, data.copyTag().getInt(FLIGHTS));
    }

    /** Writes serial, flight count and soot stage onto a booster item. */
    public static void write(CompoundTag tag, String serial, int flights) {
        if (!serial.isEmpty()) {
            tag.putString("Serial", serial);
        }
        if (flights > 0) {
            tag.putInt(FLIGHTS, flights);
            tag.putInt(SOOT, sootStage(flights));
        }
    }
}
