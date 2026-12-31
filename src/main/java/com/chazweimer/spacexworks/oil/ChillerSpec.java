package com.chazweimer.spacexworks.oil;

import com.chazweimer.spacexworks.propellant.PropellantId;
import javax.annotation.Nullable;

/** Pure LN2 chiller rules: one grade per pass, early to mid, mid to late, for RP-1 and LOX;
 *  Phase 4: natural gas to liquid methane. */
public final class ChillerSpec {
    private ChillerSpec() {}

    public enum Status { RUNNING, NO_POWER, NO_PROPELLANT, NO_LN2, OUTPUT_FULL, WRONG_OUTPUT }

    /** The next grade up, or null if the fluid cannot be chilled further. */
    @Nullable
    public static PropellantId upgrade(@Nullable PropellantId id) {
        if (id == null) return null;
        return switch (id) {
            case DENSIFIED_RP1_EARLY -> PropellantId.DENSIFIED_RP1_MID;
            case DENSIFIED_RP1_MID -> PropellantId.DENSIFIED_RP1_LATE;
            case DENSIFIED_LOX_EARLY -> PropellantId.DENSIFIED_LOX_MID;
            case DENSIFIED_LOX_MID -> PropellantId.DENSIFIED_LOX_LATE;
            // Phase 4 (locked item 12): natural gas liquefied with LN2 into liquid methane.
            case NATURAL_GAS -> PropellantId.LIQUID_METHANE;
            default -> null;
        };
    }

    public static boolean acceptsInput(@Nullable PropellantId id) { return upgrade(id) != null; }

    public static final class State {
        public int energy, input, ln2, output;
        @Nullable public PropellantId inputId;
        @Nullable public PropellantId outputId;

        public Status tick() {
            PropellantId next = upgrade(inputId);
            int prop = VanillaFixTuning.CHILLER_PROPELLANT_PER_BATCH * VanillaFixTuning.CHILLER_BATCHES_PER_TICK;
            int nitrogen = VanillaFixTuning.CHILLER_LN2_PER_BATCH * VanillaFixTuning.CHILLER_BATCHES_PER_TICK;
            if (next == null || input < prop) return Status.NO_PROPELLANT;
            if (output > 0 && outputId != next) return Status.WRONG_OUTPUT;
            if (ln2 < nitrogen) return Status.NO_LN2;
            if (energy < VanillaFixTuning.CHILLER_RF_PER_TICK) return Status.NO_POWER;
            if (VanillaFixTuning.CHILLER_TANK_CAPACITY - output < prop) return Status.OUTPUT_FULL;
            energy -= VanillaFixTuning.CHILLER_RF_PER_TICK;
            input -= prop;
            ln2 -= nitrogen;
            output += prop;
            outputId = next;
            if (input == 0) inputId = null;
            return Status.RUNNING;
        }
    }
}
