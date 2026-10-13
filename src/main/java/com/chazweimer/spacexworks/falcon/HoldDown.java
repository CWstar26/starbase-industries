package com.chazweimer.spacexworks.falcon;

/**
 * Idea 6: hold-down release and pad abort. After ignition the rocket is held on the pad for HOLD_DOWN_TICKS;
 * an engine failure reported by {@link #hook} inside that window aborts the launch on the pad.
 * The mod has no engine-failure mechanic at ignition (the only engine failure roll is the MECO simulation in
 * FalconFlightMath), so the default hook never fails. No failure chance is invented here.
 */
public final class HoldDown {
    private HoldDown() {}

    /** Hold after ignition, ticks. // PENDING CHAZ Q31 (proposed default 60 = 3 s). */
    public static final int HOLD_DOWN_TICKS = 60;

    /** Decides whether an engine fails during the hold. {@code heldTicks} counts from 1. */
    @FunctionalInterface
    public interface PadFailureHook {
        boolean engineFailure(int heldTicks, int[] efficiency, boolean[] present);
    }

    /** No failure mechanic is defined yet. // PENDING CHAZ (new question: pad failure chance). */
    public static final PadFailureHook NONE = (heldTicks, efficiency, present) -> false;

    private static PadFailureHook hook = NONE;

    public static PadFailureHook hook() {
        return hook;
    }

    /** Replace the failure check (future mechanic or tests). */
    public static void setHook(PadFailureHook next) {
        hook = next == null ? NONE : next;
    }

    /** True while the rocket is still clamped: {@code heldTicks} ticks already elapsed since ignition. */
    public static boolean holding(int heldTicks) {
        return heldTicks < HOLD_DOWN_TICKS;
    }
}
