package com.chazweimer.spacexworks.starship;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.chazweimer.spacexworks.starship.StarshipConsoleLogic.Light;
import org.junit.jupiter.api.Test;

class StarshipConsoleLogicTest {
    @Test
    void idleRowsArePending() {
        for (int r = 0; r < 5; r++) assertEquals(Light.PENDING, StarshipConsoleLogic.rowState(r, 0, 0, -1, false));
    }

    @Test
    void activeStepMarksEarlierDoneAndLaterPending() {
        assertEquals(Light.DONE, StarshipConsoleLogic.rowState(0, 3, 0, -1, false));
        assertEquals(Light.DONE, StarshipConsoleLogic.rowState(1, 3, 0, -1, false));
        assertEquals(Light.ACTIVE, StarshipConsoleLogic.rowState(2, 3, 0, -1, false));
        assertEquals(Light.PENDING, StarshipConsoleLogic.rowState(3, 3, 0, -1, false));
        assertEquals(Light.PENDING, StarshipConsoleLogic.rowState(4, 3, 0, -1, false));
    }

    @Test
    void readyCompletesFuelingAndCountdownActivatesLastRow() {
        for (int r = 0; r < 4; r++) assertEquals(Light.DONE, StarshipConsoleLogic.rowState(r, 5, 0, -1, false));
        assertEquals(Light.PENDING, StarshipConsoleLogic.rowState(4, 5, 0, -1, false));
        assertEquals(Light.ACTIVE, StarshipConsoleLogic.rowState(4, 5, 0, 120, false));
        for (int r = 0; r < 5; r++) assertEquals(Light.DONE, StarshipConsoleLogic.rowState(r, 0, 0, -1, true));
    }

    @Test
    void scrubMarksTheStepThatWasRunning() {
        assertEquals(Light.DONE, StarshipConsoleLogic.rowState(0, 0, 2, -1, false));
        assertEquals(Light.SCRUB, StarshipConsoleLogic.rowState(1, 0, 2, -1, false));
        assertEquals(Light.PENDING, StarshipConsoleLogic.rowState(2, 0, 2, -1, false));
        assertEquals(Light.PENDING, StarshipConsoleLogic.rowState(0, 0, 0, -1, false));
    }

    @Test
    void tMinusClockCountsDownToLiftoff() {
        assertEquals(190, StarshipConsoleLogic.tMinusSeconds(1, 0, -1));
        assertEquals(170, StarshipConsoleLogic.tMinusSeconds(2, 0, -1));
        assertEquals(10, StarshipConsoleLogic.tMinusSeconds(5, 0, 200));
        assertEquals(1, StarshipConsoleLogic.tMinusSeconds(5, 0, 1));
        assertEquals(-1, StarshipConsoleLogic.tMinusSeconds(0, 0, -1));
        assertEquals("T-03:10", StarshipConsoleLogic.clock(190));
        assertEquals("T-00:09", StarshipConsoleLogic.clock(9));
        assertEquals("T--:--", StarshipConsoleLogic.clock(-1));
    }

    @Test
    void easingAndSmoothing() {
        assertEquals(0f, StarshipConsoleLogic.easeOutCubic(0f));
        assertEquals(1f, StarshipConsoleLogic.easeOutCubic(1f));
        assertTrue(StarshipConsoleLogic.easeOutCubic(0.5f) > 0.5f);
        assertEquals(0f, StarshipConsoleLogic.staggered(0f, 3, 0f, 0.06f, 0.35f));
        assertEquals(1f, StarshipConsoleLogic.staggered(5f, 3, 0f, 0.06f, 0.35f));
        float v = 0f;
        for (int i = 0; i < 200; i++) v = StarshipConsoleLogic.approach(v, 1f, 0.016f, 10f);
        assertEquals(1f, v, 0.001f);
        assertEquals(0.3f, StarshipConsoleLogic.approach(0.3f, 1f, 0f, 10f));
        assertEquals(50, StarshipConsoleLogic.percent(5_000_000, 10_000_000));
        assertEquals(4, StarshipConsoleLogic.scrubCode("LN2 shortage"));
        assertEquals(0, StarshipConsoleLogic.scrubCode(""));
    }
}
