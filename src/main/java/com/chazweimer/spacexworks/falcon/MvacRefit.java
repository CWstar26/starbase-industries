package com.chazweimer.spacexworks.falcon;


/**
 * Locked: the vehicle's MVac slot (strongback refit) takes only a new MVac that has passed the test stand.
 * Rule: a tested Merlin engine item (efficiency + flight_count stats) of type MVAC with flight_count == 0.
 * A flown engine has flight_count > 0; refurbishment keeps flight_count, so refurbished MVacs are rejected too.
 */
public final class MvacRefit {
    private MvacRefit() {}

    public static boolean accepts(boolean testedEngine, boolean mvac, int flightCount) {
        return testedEngine && mvac && flightCount == 0;
    }
}
