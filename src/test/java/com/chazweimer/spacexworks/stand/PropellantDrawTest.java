package com.chazweimer.spacexworks.stand;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class PropellantDrawTest {
    @Test
    void aimsForSixtyTwoThirtyEightWhenBothAvailable() {
        PropellantDraw d = PropellantDraw.plan(2670, 10_000, 10_000);
        assertEquals(1655, d.lox);
        assertEquals(1015, d.rp1);
    }

    @Test
    void shortfallMadeUpFromOtherFluid() {
        PropellantDraw d = PropellantDraw.plan(1000, 100, 5000);
        assertEquals(100, d.lox);
        assertEquals(900, d.rp1);
        PropellantDraw e = PropellantDraw.plan(1000, 5000, 0);
        assertEquals(1000, e.lox);
        assertEquals(0, e.rp1);
    }

    @Test
    void refusesWhenTotalTooLow() {
        assertNull(PropellantDraw.plan(2670, 1000, 1669));
        assertNotNull(PropellantDraw.plan(2670, 1000, 1670));
    }

    @Test
    void zeroDrawIsFree() {
        PropellantDraw d = PropellantDraw.plan(0, 0, 0);
        assertEquals(0, d.lox + d.rp1);
    }
}
