package com.chazweimer.spacexworks.stand;

import org.junit.jupiter.api.Test;

import static com.chazweimer.spacexworks.stand.ControllerStatus.*;
import static org.junit.jupiter.api.Assertions.*;

class ControllerStartTest {
    @Test
    void needsLinkEngineAndCartridgeInOrder() {
        assertEquals(STATUS_NOT_LINKED, startCheck(false, true, true, true, 30));
        assertEquals(STATUS_NO_ENGINE, startCheck(true, false, true, true, 30));
        assertEquals(STATUS_NO_CARTRIDGE, startCheck(true, true, false, true, 30));
        assertEquals(STATUS_RUNNING, startCheck(true, true, true, true, 30));
    }

    @Test
    void onlyRolledTestsNeedFreeOutput() {
        assertEquals(STATUS_OUTPUT_FULL, startCheck(true, true, true, false, 30));
        assertEquals(STATUS_RUNNING, startCheck(true, true, true, false, 10));
    }

    @Test
    void thirtySecondRuleAndSweepRamp() {
        assertTrue(TestProgram.appliesRoll(30));
        assertTrue(TestProgram.appliesRoll(60));
        assertFalse(TestProgram.appliesRoll(29));
        assertFalse(TestProgram.appliesRoll(TestProgram.Preset.SWEEP.seconds));
        assertEquals(60, TestProgram.throttleAt(20, 60, 100, 0));
        assertEquals(80, TestProgram.throttleAt(20, 60, 100, 200));
        assertEquals(100, TestProgram.throttleAt(20, 60, 100, 400));
        assertEquals(75, TestProgram.throttleAt(30, 75, 75, 100));
    }

    @Test
    void propellantRateIsLocked267() {
        assertEquals(267, TestProgram.PROPELLANT_MB_PER_SECOND);
        assertEquals(267, Math.round(377_300.0 / (9 * 157)));
    }

    @Test
    void presetPropellantTotals() {
        assertEquals(2_670, TestProgram.propellantFor(10, 100, 100));
        assertEquals(8_010, TestProgram.propellantFor(30, 100, 100));
        assertEquals(4_272, TestProgram.propellantFor(20, 60, 100));
        assertEquals(2_670, TestProgram.propellantFor(10));
    }

    @Test
    void drawScalesWithThrottleAndAccumulates() {
        assertEquals(1_602, TestProgram.propellantFor(10, 60, 60));
        assertEquals(0, TestProgram.propellantDrawnBy(20, 60, 100, 0));
        assertEquals(1_869, TestProgram.propellantDrawnBy(20, 60, 100, 200)); // first 10 s of the sweep, 60->80%
        assertEquals(4_272, TestProgram.propellantDrawnBy(20, 60, 100, 400));
        assertEquals(4_272, TestProgram.propellantDrawnBy(20, 60, 100, 9_999));
    }

    @Test
    void loxRp1Split() {
        assertEquals(1_655, TestProgram.loxPart(2_670));
        assertEquals(1_015, TestProgram.rp1Part(2_670));
        assertEquals(8_010, TestProgram.loxPart(8_010) + TestProgram.rp1Part(8_010));
    }

    @Test
    void shortTestsOnlyReport() {
        assertEquals(STATUS_SHORT, shortTestStatus(false));
        assertEquals(STATUS_SHORT_TESTED, shortTestStatus(true));
        assertFalse(TestProgram.appliesRoll(29)); // no roll, so no explosion and no efficiency change
    }

    @Test
    void throttleOnlyChangesPropellant() {
        assertTrue(TestProgram.propellantFor(30, 40, 40) < TestProgram.propellantFor(30, 100, 100));
    }
}
