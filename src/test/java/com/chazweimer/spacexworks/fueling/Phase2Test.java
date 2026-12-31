package com.chazweimer.spacexworks.fueling;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.chazweimer.spacexworks.propellant.PropellantTier;
import org.junit.jupiter.api.Test;

/** Phase 2 locked numbers and fueling sequence rules (Chaz, Dec 30, 2026). */
class Phase2Test {
    @Test
    void lockedNumbers() {
        assertEquals(1_000_000, Phase2Tuning.TANK_CAPACITY_MB);
        assertEquals(4, Phase2Tuning.TANK_HEIGHT);
        assertEquals(2_000, Phase2Tuning.PUMP_MB_PER_TICK);
        assertEquals(200, Phase2Tuning.PUMP_RF_PER_TICK);
        assertEquals(64, Phase2Tuning.PIPE_RANGE_BLOCKS);
        assertEquals(5_000, Phase2Tuning.PURGE_LN2_MB);
        assertEquals(10_000, Phase2Tuning.CHILLDOWN_LN2_MB);
        assertEquals(1, Phase2Tuning.SUBCOOL_LN2_MB);
        assertEquals(10, Phase2Tuning.SUBCOOL_PROPELLANT_MB);
        assertEquals(20 * 20, Phase2Tuning.PURGE_TICKS);
        assertEquals(30 * 20, Phase2Tuning.CHILLDOWN_TICKS);
        assertEquals(120 * 20, Phase2Tuning.LOAD_TICKS);
        assertEquals(10 * 20, Phase2Tuning.ENGINE_CHILL_TICKS);
        assertEquals(12_000, Phase2Tuning.WARM_TICKS);
    }

    @Test
    void sequenceOrderAndThreeMinuteLock() {
        var s = FuelingSequence.Step.IDLE;
        StringBuilder order = new StringBuilder();
        int total = 0;
        while (s != FuelingSequence.Step.READY) {
            s = s.next();
            order.append(s).append(' ');
            total += s.lengthTicks();
        }
        assertEquals("PURGE CHILLDOWN LOAD ENGINE_CHILL READY ", order.toString());
        assertEquals(180 * 20, total, "purge to end of engine chill is 3 minutes");
        assertEquals(190 * 20, total + 200, "plus the 10 s countdown");
    }

    @Test
    void countdownOnlyAfterEngineChill() {
        for (var s : FuelingSequence.Step.values()) {
            assertEquals(s == FuelingSequence.Step.READY, FuelingSequence.countdownAllowed(s), s.name());
        }
    }

    @Test
    void pacedLoadReachesFullLoadAt120s() {
        assertEquals(0, FuelingSequence.pacedTarget(476_000, 0));
        assertEquals(476_000, FuelingSequence.pacedTarget(476_000, Phase2Tuning.LOAD_TICKS));
        int half = FuelingSequence.pacedTarget(476_000, Phase2Tuning.LOAD_TICKS / 2);
        assertTrue(half >= 237_000 && half <= 239_000, "half " + half);
        int prev = 0;
        for (int t = 1; t <= Phase2Tuning.LOAD_TICKS; t++) {
            int now = FuelingSequence.pacedTarget(476_000, t);
            assertTrue(now >= prev);
            assertTrue(now - prev <= Phase2Tuning.PUMP_MB_PER_TICK, "per tick within pump rate");
            prev = now;
        }
    }

    @Test
    void ln2Amounts() {
        assertEquals(5_000, FuelingSequence.ln2Owed(Phase2Tuning.PURGE_LN2_MB, Phase2Tuning.PURGE_TICKS, Phase2Tuning.PURGE_TICKS));
        assertEquals(10_000, FuelingSequence.ln2Owed(Phase2Tuning.CHILLDOWN_LN2_MB, Phase2Tuning.CHILLDOWN_TICKS, Phase2Tuning.CHILLDOWN_TICKS));
        assertEquals(0, FuelingSequence.ln2Owed(Phase2Tuning.PURGE_LN2_MB, 0, Phase2Tuning.PURGE_TICKS));
        assertEquals(47_600, FuelingSequence.subcoolLn2(476_000));
        assertEquals(1, FuelingSequence.subcoolLn2(1));
        assertEquals(1, FuelingSequence.subcoolLn2(10));
        assertEquals(2, FuelingSequence.subcoolLn2(11));
    }

    @Test
    void warmingAfterTenMinutesDropsOneGrade() {
        assertFalse(FuelingSequence.warmed(100, 100 + 12_000, false));
        assertTrue(FuelingSequence.warmed(100, 100 + 12_001, false));
        assertFalse(FuelingSequence.warmed(100, 100 + 20_000, true), "drops only once");
        assertFalse(FuelingSequence.warmed(-1, 100_000, false), "not loaded");
        PropellantTier[] all = PropellantTier.values();
        assertEquals(PropellantTier.MID, FuelingSequence.dropGrade(PropellantTier.LATE, all));
        assertEquals(PropellantTier.EARLY, FuelingSequence.dropGrade(PropellantTier.MID, all));
        assertEquals(PropellantTier.EARLY, FuelingSequence.dropGrade(PropellantTier.EARLY, all));
    }

    @Test
    void scrubReasons() {
        assertEquals(6, FuelingSequence.Scrub.values().length);
        assertEquals("LN2 shortage", FuelingSequence.Scrub.LN2_SHORTAGE.label());
        assertEquals("propellant shortage", FuelingSequence.Scrub.PROPELLANT_SHORTAGE.label());
        assertEquals("temperature", FuelingSequence.Scrub.TEMPERATURE.label());
        assertEquals("flow", FuelingSequence.Scrub.FLOW.label());
        assertEquals("pressure", FuelingSequence.Scrub.PRESSURE.label());
    }
}
