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
    void propellantRateNotLockedYet() {
        assertEquals(0, TestProgram.PROPELLANT_MB_PER_SECOND);
        assertEquals(0, TestProgram.propellantFor(60));
    }
}
