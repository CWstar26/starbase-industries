package com.chazweimer.spacexworks.falcon;

import static org.junit.jupiter.api.Assertions.*;

import com.chazweimer.spacexworks.stand.PropellantDraw;
import com.chazweimer.spacexworks.stand.TestProgram;
import org.junit.jupiter.api.Test;

class StaticFireTest {
    @Test
    void lockedNumbers() {
        assertEquals(100, StaticFire.TICKS);
        assertEquals(12_015, StaticFire.PROPELLANT_MB);
    }

    @Test
    void drawSplitsSixtyTwoThirtyEight() {
        PropellantDraw d = StaticFire.draw(100_000, 100_000);
        assertNotNull(d);
        assertEquals(TestProgram.loxPart(12_015), d.lox);
        assertEquals(12_015, d.lox + d.rp1);
    }

    @Test
    void shortFluidRefuses() {
        assertNull(StaticFire.draw(TestProgram.loxPart(12_015) - 1, 100_000));
        assertNull(StaticFire.draw(100_000, TestProgram.rp1Part(12_015) - 1));
    }

    @Test
    void mvacNeverRolled() {
        int[] eff = new int[10];
        boolean[] present = new boolean[10];
        present[9] = true; // only the MVac present
        assertNull(StaticFire.failedEngines(eff, present, bound -> 0)); // a roll of 0 would always hit
    }

    @Test
    void certainFailureMarksFiringEngines() {
        int[] eff = new int[10];
        boolean[] present = new boolean[10];
        java.util.Arrays.fill(present, true);
        boolean[] failed = StaticFire.failedEngines(eff, present, bound -> 0);
        assertNotNull(failed);
        assertTrue(failed[0]);
        assertFalse(failed[9]);
    }
}
