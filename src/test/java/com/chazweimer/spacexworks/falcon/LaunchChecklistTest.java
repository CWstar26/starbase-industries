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

    @Test
    void rainOrThunderBlocksLaunch() {
        assertFalse(LaunchChecklist.ready(true, true, true, true, true, LaunchChecklist.weatherGo(true, false)));
        assertFalse(LaunchChecklist.ready(true, true, true, true, true, LaunchChecklist.weatherGo(false, true)));
        assertTrue(LaunchChecklist.ready(true, true, true, true, true, LaunchChecklist.weatherGo(false, false)));
    }

    @Test
    void clearWeatherDoesNotOverrideOtherSteps() {
        assertFalse(LaunchChecklist.ready(true, false, true, true, true, true));
    }
    @Test
    void stepsShowFiveLockedSteps() {
        boolean[] steps = LaunchChecklist.steps(true, false, true, false, true);
        org.junit.jupiter.api.Assertions.assertEquals(5, steps.length);
        org.junit.jupiter.api.Assertions.assertEquals(5, LaunchChecklist.STEP_NAMES.length);
        assertFalse(steps[0]);
        assertTrue(steps[1]);
        assertFalse(steps[2]);
        assertTrue(steps[3]);
        assertTrue(steps[4]);
    }
}
