package com.chazweimer.spacexworks.falcon;

import com.chazweimer.spacexworks.merlin.MerlinRolls;

/**
 * Idea 6: hold-down release and pad abort. After ignition the rocket is held on the pad for HOLD_DOWN_TICKS.
 * Locked (Q33): at the start of the hold each present engine is rolled once with the same per-engine failure rule
 * as MECO, {@code FalconFlightMath.hit(chanceParts(FAILURE_PARTS, eff), roll)}. Any failure aborts on the pad.
 * The MECO check is unchanged.
 */
public final class HoldDown {
    private HoldDown() {}

    /** Hold after ignition, ticks. Locked (Q31): 60 = 3 s. */
    public static final int HOLD_DOWN_TICKS = 60;

    /** Hold tick on which the engines are rolled (once per launch). */
    public static final int ENGINE_CHECK_TICK = 1;

    /** Decides whether an engine fails during the hold. {@code heldTicks} counts from 1. */
    @FunctionalInterface
    public interface PadFailureHook {
        /** Failed engine positions (length 10), or null when nothing failed. */
        @org.jetbrains.annotations.Nullable
        boolean[] engineFailure(int heldTicks, int[] efficiency, boolean[] present, MerlinRolls.Roll roll);
    }

    /** The locked pad-hold check: one MECO-rule failure roll per present engine on ENGINE_CHECK_TICK. */
    public static final PadFailureHook ENGINE_CHECK = (heldTicks, efficiency, present, roll) ->
            heldTicks == ENGINE_CHECK_TICK ? failedEngines(efficiency, present, roll) : null;

    private static PadFailureHook hook = ENGINE_CHECK;

    public static PadFailureHook hook() {
        return hook;
    }

    /** Replace the failure check (tests). Null restores the locked check. */
    public static void setHook(PadFailureHook next) {
        hook = next == null ? ENGINE_CHECK : next;
    }

    /** Rolls every present engine with the MECO failure rule; true if any fails. */
    public static boolean anyEngineFails(int[] efficiency, boolean[] present, MerlinRolls.Roll roll) {
        return failedEngines(efficiency, present, roll) != null;
    }

    /** Rolls every present engine with the MECO failure rule; the failed positions, or null if none failed. */
    @org.jetbrains.annotations.Nullable
    public static boolean[] failedEngines(int[] efficiency, boolean[] present, MerlinRolls.Roll roll) {
        boolean[] failed = new boolean[efficiency.length];
        boolean any = false;
        for (int i = 0; i < efficiency.length; i++) {
            if (present[i] && FalconFlightMath.hit(FalconFlightMath.chanceParts(FalconFlightMath.FAILURE_PARTS, efficiency[i]), roll)) {
                failed[i] = true;
                any = true;
            }
        }
        return any ? failed : null;
    }

    /** Console engine codes after a pad abort: FAILURE at each failed position, others unchanged. */
    public static int[] markFailures(int[] codes, boolean[] failed) {
        int[] out = codes.clone();
        for (int i = 0; i < out.length && i < failed.length; i++) {
            if (failed[i]) {
                out[i] = MountedEngine.FAILURE;
            }
        }
        return out;
    }

    /** True while the rocket is still clamped: {@code heldTicks} ticks already elapsed since ignition. */
    public static boolean holding(int heldTicks) {
        return heldTicks < HOLD_DOWN_TICKS;
    }
}
