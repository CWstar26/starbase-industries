package com.chazweimer.spacexworks.merlin;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class EngineFitnessTest {
    @Test
    void newEngineIsInstallable() {
        assertFalse(EngineFitness.needsRefurbish(0, 0));
        assertTrue(EngineFitness.installable(true, 0, 0, false));
    }

    @Test
    void flownUnrefurbishedIsLockedOut() {
        assertTrue(EngineFitness.needsRefurbish(1, 0));
        assertFalse(EngineFitness.installable(true, 1, 0, false));
        assertFalse(EngineFitness.installable(true, 3, 2, false));
    }

    @Test
    void refurbishedAtCurrentCountIsInstallable() {
        assertTrue(EngineFitness.installable(true, 2, 2, false));
    }

    @Test
    void failedOrUntestedIsNotInstallable() {
        assertFalse(EngineFitness.installable(true, 0, 0, true));
        assertFalse(EngineFitness.installable(false, 0, 0, false));
    }

    @Test
    void failedEngineIsNotRefurbishable() {
        assertTrue(EngineFitness.refurbishable(true, false));
        assertFalse(EngineFitness.refurbishable(true, true));
        assertFalse(EngineFitness.refurbishable(false, false));
    }
}
