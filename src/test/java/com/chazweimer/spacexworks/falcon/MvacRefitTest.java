package com.chazweimer.spacexworks.falcon;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class MvacRefitTest {
    @Test
    void acceptsNewTestedMvac() {
        assertTrue(MvacRefit.accepts(true, true, 0));
    }

    @Test
    void rejectsFlownOrRefurbishedMvac() {
        assertFalse(MvacRefit.accepts(true, true, 1));
        assertFalse(MvacRefit.accepts(true, true, 3));
    }

    @Test
    void rejectsUntestedAndSeaLevel() {
        assertFalse(MvacRefit.accepts(false, true, 0));
        assertFalse(MvacRefit.accepts(true, false, 0));
    }
}
