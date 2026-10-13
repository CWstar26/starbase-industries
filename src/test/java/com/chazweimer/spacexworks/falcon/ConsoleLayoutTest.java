package com.chazweimer.spacexworks.falcon;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class ConsoleLayoutTest {
    @Test
    void worstCaseTextEndsAboveButtons() {
        assertTrue(ConsoleLayout.fits(ConsoleLayout.MAX_LINES));
    }

    @Test
    void reasonsJoinOnOneLine() {
        assertEquals("", ConsoleLayout.reasons(0));
        assertEquals("Failed: efficiency <80%", ConsoleLayout.reasons(FalconFlightMath.REASON_EFFICIENCY));
        assertEquals("Failed: efficiency <80%, too many engine failures, no recovery hardware",
                ConsoleLayout.reasons(FalconFlightMath.REASON_EFFICIENCY | FalconFlightMath.REASON_ENGINES | FalconFlightMath.REASON_HARDWARE));
    }
}
