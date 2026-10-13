package com.chazweimer.spacexworks.falcon;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class LaunchChecklistTest {
    @Test
    void allStepsWithCartridgeLaunch() {
        assertTrue(LaunchChecklist.ready(true, true, true, true, true));
    }

    @Test
    void missingCartridgeFailsStepOne() {
        assertFalse(LaunchChecklist.ready(true, false, true, true, true));
    }

    @Test
    void cartridgeAloneDoesNotSatisfyStepOne() {
        assertFalse(LaunchChecklist.ready(false, true, true, true, true));
    }
}
