package com.chazweimer.spacexworks.falcon;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class HoldDownTest {
    @Test
    void holdsForExactlyHoldDownTicks() {
        assertTrue(HoldDown.holding(0));
        assertTrue(HoldDown.holding(HoldDown.HOLD_DOWN_TICKS - 1));
        assertFalse(HoldDown.holding(HoldDown.HOLD_DOWN_TICKS));
    }

    @Test
    void defaultHookNeverFails() {
        for (int t = 1; t <= HoldDown.HOLD_DOWN_TICKS; t++) {
            assertFalse(HoldDown.NONE.engineFailure(t, new int[10], new boolean[10]));
        }
        assertSame(HoldDown.NONE, HoldDown.hook());
    }

    @Test
    void nullHookFallsBackToNone() {
        HoldDown.setHook((t, e, p) -> true);
        assertTrue(HoldDown.hook().engineFailure(1, new int[10], new boolean[10]));
        HoldDown.setHook(null);
        assertSame(HoldDown.NONE, HoldDown.hook());
    }
}
