package com.chazweimer.spacexworks.falcon;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import org.junit.jupiter.api.Test;

class FlightLogTest {
    @Test
    void dayIsOneBased() {
        assertEquals(1, FlightLogBook.day(0));
        assertEquals(1, FlightLogBook.day(23999));
        assertEquals(2, FlightLogBook.day(24000));
    }

    @Test
    void entriesNumberedAndLastKeepsNewest() {
        FlightLogBook log = new FlightLogBook();
        for (int i = 0; i < 12; i++) {
            log.add("B10" + i, i + 1, i % 2 == 0 ? FlightLogBook.Outcome.LANDED : FlightLogBook.Outcome.LOST);
        }
        List<FlightLogBook.Entry> last = log.last(10);
        assertEquals(10, last.size());
        assertEquals(3, last.get(0).flight());
        assertEquals(12, last.get(9).flight());
    }

    @Test
    void lineFormatAndUnknownOutcome() {
        assertEquals("#4  B1001  Day 7  Lost", new FlightLogBook.Entry(4, "B1001", 7, FlightLogBook.Outcome.LOST).line());
        assertEquals("#5  B1001  Day 7  Scrubbed (pad abort)",
                new FlightLogBook.Entry(5, "B1001", 7, FlightLogBook.Outcome.SCRUBBED).line());
        assertEquals(FlightLogBook.Outcome.SCRUBBED, FlightLogBook.outcome("SCRUBBED"));
        assertEquals(10, FlightLog.CHAT_ENTRIES);
        assertEquals(FlightLogBook.Outcome.LOST, FlightLogBook.outcome("bogus"));
    }

    @Test
    void expendedIsASuccessfulMission() {
        assertEquals("#2  B1002  Day 3  Expended", new FlightLogBook.Entry(2, "B1002", 3, FlightLogBook.Outcome.EXPENDED).line());
        org.junit.jupiter.api.Assertions.assertTrue(FlightLogBook.Outcome.EXPENDED.missionSuccess());
        org.junit.jupiter.api.Assertions.assertTrue(FlightLogBook.Outcome.LANDED.missionSuccess());
        org.junit.jupiter.api.Assertions.assertFalse(FlightLogBook.Outcome.LOST.missionSuccess());
        org.junit.jupiter.api.Assertions.assertFalse(FlightLogBook.Outcome.SCRUBBED.missionSuccess());
    }
}
