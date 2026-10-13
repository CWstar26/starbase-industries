package com.chazweimer.spacexworks.merlin;

/**
 * Locked Q43: a flown engine that has not been refurbished cannot be installed.
 * An engine needs refurbishment when it has flown more flights than it had at its last refurbishment
 * (a never-refurbished engine counts from 0). Locked Q46: a failed engine cannot be installed either.
 */
public final class EngineFitness {
    private EngineFitness() {}

    public static boolean needsRefurbish(int flightCount, int refurbishedAtFlights) {
        return flightCount > Math.max(0, refurbishedAtFlights);
    }

    /** A tested engine that may go into a vehicle engine slot: not failed and not flown-unrefurbished. */
    public static boolean installable(boolean testedEngine, int flightCount, int refurbishedAtFlights, boolean failed) {
        return testedEngine && !failed && !needsRefurbish(flightCount, refurbishedAtFlights);
    }

    /** Giga Bay refurbish input: a tested engine that is not failed (the bay never spends RF or parts on a failed one). */
    public static boolean refurbishable(boolean testedEngine, boolean failed) {
        return testedEngine && !failed;
    }
}
