package com.chazweimer.spacexworks.stand;

/**
 * The stand's own 5 s cycle (no controller), locked by Spec Keeper as a short test on both stands: no efficiency
 * roll, no explosion chance, a health report only. Its burn is the controller's math at 100% throttle; no new numbers.
 */
public final class StandaloneCycle {
    private StandaloneCycle() {}

    /** Cycle length in ticks (unchanged). */
    public static final int DURATION_TICKS = 100;
    /** Cycle length in seconds, derived from the ticks. */
    public static final int SECONDS = DURATION_TICKS / 20;
    /** Throttle of the cycle, percent. */
    public static final int THROTTLE = TestProgram.MAX_THROTTLE;

    /** Full propellant for one cycle: 267 mB/s x 5 s at 100% = 1,335 mB (the start check needs all of it). */
    public static int propellant() {
        return TestProgram.propellantFor(SECONDS, THROTTLE, THROTTLE);
    }

    /** Cumulative draw after {@code ticks} of the cycle; the stand draws the difference each tick, as the controller does. */
    public static int drawnBy(int ticks) {
        return TestProgram.propellantDrawnBy(SECONDS, THROTTLE, THROTTLE, ticks);
    }

    /** Always false: the cycle is shorter than the 30 s rule, so it never rolls efficiency or risks the 12% explosion. */
    public static boolean appliesRoll() {
        return TestProgram.appliesRoll(SECONDS);
    }

    /** Health report status: the controller's short-test outcome. */
    public static int resultStatus(boolean engineTested) {
        return ControllerStatus.shortTestStatus(engineTested);
    }
}
