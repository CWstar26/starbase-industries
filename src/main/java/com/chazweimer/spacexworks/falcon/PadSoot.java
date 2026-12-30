package com.chazweimer.spacexworks.falcon;

/**
 * Launch pad soot (locked): 4 stages driven by flights from that pad, reusing BoosterHistory's locked thresholds
 * (stage 0 = clean, stage 1 = flight 1, stage 2 = flights 2-3, stage 3 = flights 4-6, stage 4 = flights 7+).
 */
public final class PadSoot {
    private PadSoot() {}

    public static final int MAX_STAGE = BoosterHistory.SOOT_STAGES;

    /** Soot stage 0..4 for a pad's total flight count. */
    public static int stageForFlights(int flights) {
        return BoosterHistory.sootStage(flights);
    }

    /** Minimum flight count required to reach {@code stage} (0 for stage <= 0). */
    public static int minFlightsForStage(int stage) {
        if (stage <= 0) {
            return 0;
        }
        int clamped = Math.min(stage, MAX_STAGE);
        return BoosterHistory.SOOT_STAGE_MIN_FLIGHTS[clamped - 1];
    }

    /** Next pad flight count after a liftoff, respecting any existing soot on the pad center tile. */
    public static int nextPadFlights(int storedFlights, int existingCenterSoot) {
        return Math.max(Math.max(0, storedFlights), minFlightsForStage(existingCenterSoot)) + 1;
    }
}
