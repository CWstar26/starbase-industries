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

    @Test
    void worstCaseLinesFitWidthAndHeightWithoutDroppingLandingZone() {
        int w = ConsoleLayout.PANEL_TEXT_WIDTH;
        String[] singleLines = {
            "Launch Console  Mated: yes",
            "Launch Console  Not linked",
            "1. Engines + TEA-TEB: NO-GO",
            "2. Recovery hardware: NO-GO",
            "3. Umbilicals: NO-GO",
            "4. Full load: NO-GO",
            "5. Clear pad: GO",
            "Weather NO-GO  Countdown: 10",
            "Flight: Scrubbed (static fire)",
            "Flight: T+04:10 landing burn",
            "LOX 100000 mB densified",
            "RP-1 100000 mB densified",
            ConsoleLayout.altitudeLine(99999, 9999),
            ConsoleLayout.remainingLine(100, "recovered"),
            ConsoleLayout.remainingLine(100, "Expended"),
        };
        for (String s : singleLines) {
            assertTrue(ConsoleLayout.asciiWidth(s) <= w, "exceeds " + w + "px (" + ConsoleLayout.asciiWidth(s) + "): " + s);
        }

        String reasons = ConsoleLayout.reasons(
                FalconFlightMath.REASON_EFFICIENCY | FalconFlightMath.REASON_ENGINES | FalconFlightMath.REASON_HARDWARE);
        String engines = "Engines: shut shut shut shut shut shut shut shut shut shut";
        String landing = "Landing zone: -99999 320 -99999";

        int reasonLines = ConsoleLayout.wrappedLineCount(reasons, w);
        int engineLines = ConsoleLayout.wrappedLineCount(engines, w);
        int landingLines = ConsoleLayout.wrappedLineCount(landing, w);
        int totalLines = 1 + 5 + 1 + 1 + 1 + 1 + 1 + reasonLines + 1 + engineLines + landingLines;

        assertTrue(reasonLines <= 3, "reasons lines=" + reasonLines);
        assertTrue(totalLines <= ConsoleLayout.MAX_LINES, "totalLines=" + totalLines + " > MAX_LINES=" + ConsoleLayout.MAX_LINES);
        assertTrue(ConsoleLayout.fits(totalLines), "worst-case console text must fit above buttons without dropping landing zone");
    }
}
