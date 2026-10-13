package com.chazweimer.spacexworks.stand;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class PropellantDrawTest {
    @Test
    void splitsSixtyTwoThirtyEight() {
        PropellantDraw d = PropellantDraw.plan(2670, 10_000, 10_000);
        assertEquals(1655, d.lox);
        assertEquals(1015, d.rp1);
    }

    @Test
    void noSubstitutionBetweenFluids() {
        assertNull(PropellantDraw.plan(1000, 100, 5000));
        assertNull(PropellantDraw.plan(1000, 5000, 0));
        assertNull(PropellantDraw.plan(1000, 619, 10_000));
        assertNull(PropellantDraw.plan(1000, 10_000, 379));
        PropellantDraw ok = PropellantDraw.plan(1000, 620, 380);
        assertNotNull(ok);
        assertEquals(620, ok.lox);
        assertEquals(380, ok.rp1);
    }

    @Test
    void stepsAddUpToTheStartCheckSplit() {
        int total = TestProgram.propellantFor(60, 100, 100);
        int loxSum = 0;
        int rp1Sum = 0;
        int drawn = 0;
        for (int t = 1; t <= 60 * 20; t++) {
            int target = TestProgram.propellantDrawnBy(60, 100, 100, t);
            PropellantDraw s = PropellantDraw.step(drawn, target);
            assertTrue(s.lox >= 0 && s.rp1 >= 0);
            loxSum += s.lox;
            rp1Sum += s.rp1;
            drawn = target;
        }
        PropellantDraw whole = PropellantDraw.plan(total, Long.MAX_VALUE, Long.MAX_VALUE);
        assertEquals(whole.lox, loxSum);
        assertEquals(whole.rp1, rp1Sum);
    }

    @Test
    void longestTestFitsTheInternalTanks() {
        int total = TestProgram.propellantFor(60, 100, 100);
        assertNotNull(PropellantDraw.plan(total, StandFluids.LOX_CAPACITY, StandFluids.RP1_CAPACITY));
        assertEquals(10_000, StandFluids.LOX_CAPACITY);
        assertEquals(6_500, StandFluids.RP1_CAPACITY);
    }

    @Test
    void zeroDrawIsFree() {
        PropellantDraw d = PropellantDraw.plan(0, 0, 0);
        assertEquals(0, d.lox + d.rp1);
    }
}
