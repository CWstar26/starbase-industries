package com.chazweimer.spacexworks.falcon;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.chazweimer.spacexworks.merlin.MerlinRolls;
import java.util.Arrays;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

class HoldDownTest {
    private static int[] eff(int value) {
        int[] e = new int[10];
        Arrays.fill(e, value);
        return e;
    }

    private static boolean[] all() {
        boolean[] p = new boolean[10];
        Arrays.fill(p, true);
        return p;
    }

    private static MerlinRolls.Roll constant(int value) {
        return bound -> value;
    }

    @AfterEach
    void reset() {
        HoldDown.setHook(null);
    }

    @Test
    void holdsForExactlyHoldDownTicks() {
        assertEquals(60, HoldDown.HOLD_DOWN_TICKS);
        assertTrue(HoldDown.holding(0));
        assertTrue(HoldDown.holding(HoldDown.HOLD_DOWN_TICKS - 1));
        assertFalse(HoldDown.holding(HoldDown.HOLD_DOWN_TICKS));
    }

    @Test
    void defaultHookIsTheEngineCheck() {
        assertSame(HoldDown.ENGINE_CHECK, HoldDown.hook());
        HoldDown.setHook((t, e, p, r) -> new boolean[10]);
        HoldDown.setHook(null);
        assertSame(HoldDown.ENGINE_CHECK, HoldDown.hook());
    }

    @Test
    void usesMecoFailureRulePerEngine() {
        // Efficiency 75 -> 50 parts in 10000: roll 49 fails, roll 50 passes.
        assertTrue(HoldDown.anyEngineFails(eff(75), all(), constant(49)));
        assertFalse(HoldDown.anyEngineFails(eff(75), all(), constant(50)));
        // Efficiency 100 -> 50 - 50 = 0 parts: never fails.
        assertFalse(HoldDown.anyEngineFails(eff(100), all(), constant(0)));
        for (int effValue : new int[] {60, 75, 80, 90, 100}) {
            int parts = FalconFlightMath.chanceParts(FalconFlightMath.FAILURE_PARTS, effValue);
            assertEquals(parts > 0, HoldDown.anyEngineFails(eff(effValue), all(), constant(parts - 1)));
        }
    }

    @Test
    void absentEnginesAreNotRolled() {
        int[] calls = {0};
        assertFalse(HoldDown.anyEngineFails(eff(75), new boolean[10], bound -> { calls[0]++; return 0; }));
        assertEquals(0, calls[0]);
        boolean[] one = new boolean[10];
        one[3] = true;
        assertTrue(HoldDown.anyEngineFails(eff(75), one, bound -> { calls[0]++; return 0; }));
        assertEquals(1, calls[0]);
    }

    @Test
    void rollsOnlyOnceOnTheCheckTick() {
        int[] calls = {0};
        MerlinRolls.Roll counting = bound -> { calls[0]++; return 9999; };
        for (int t = 1; t <= HoldDown.HOLD_DOWN_TICKS; t++) {
            assertNull(HoldDown.ENGINE_CHECK.engineFailure(t, eff(75), all(), counting));
        }
        assertEquals(10, calls[0]);
        assertNotNull(HoldDown.ENGINE_CHECK.engineFailure(HoldDown.ENGINE_CHECK_TICK, eff(75), all(), constant(0)));
        assertNull(HoldDown.ENGINE_CHECK.engineFailure(HoldDown.ENGINE_CHECK_TICK + 1, eff(75), all(), constant(0)));
    }

    @Test
    void recordsWhichPositionsFailed() {
        int[] e = eff(100);
        e[2] = 60;
        e[9] = 60; // MVac position
        boolean[] failed = HoldDown.failedEngines(e, all(), constant(0));
        assertNotNull(failed);
        for (int i = 0; i < 10; i++) {
            assertEquals(i == 2 || i == 9, failed[i], "position " + i);
        }
        assertNull(HoldDown.failedEngines(eff(100), all(), constant(0)));
    }

    @Test
    void marksFailedPositionsOnTheEnginesLine() {
        int[] codes = new int[10];
        Arrays.fill(codes, MountedEngine.NOMINAL);
        boolean[] failed = new boolean[10];
        failed[4] = true;
        int[] expected = codes.clone();
        expected[4] = MountedEngine.FAILURE;
        assertArrayEquals(expected, HoldDown.markFailures(codes, failed));
    }
}
