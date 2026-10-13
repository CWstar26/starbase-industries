package com.chazweimer.spacexworks.falcon;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class BoosterHistoryTest {
    @Test
    void sootTableMatchesProposedDefault() {
        int[] expected = {0, 1, 2, 2, 3, 3, 3, 4, 4, 4};
        for (int flights = 0; flights < expected.length; flights++) {
            assertEquals(expected[flights], BoosterHistory.sootStage(flights), "flights " + flights);
        }
        assertEquals(BoosterHistory.SOOT_STAGES, BoosterHistory.sootStage(500));
    }

    @Test
    void flightProvenAtThreshold() {
        assertFalse(BoosterHistory.flightProven(BoosterHistory.FLIGHT_PROVEN_THRESHOLD - 1));
        assertTrue(BoosterHistory.flightProven(BoosterHistory.FLIGHT_PROVEN_THRESHOLD));
    }

    @Test
    void tableHasOneEntryPerSootedStage() {
        assertEquals(BoosterHistory.SOOT_STAGES, BoosterHistory.SOOT_STAGE_MIN_FLIGHTS.length);
    }
}
