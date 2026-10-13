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

    @Test
    void stepOneNoGoWhenAnyInstalledEngineFlownSinceRefurbish() {
        boolean[] installed = new boolean[10];
        java.util.Arrays.fill(installed, true);
        int[] flights = new int[10];
        int[] refurb = new int[10];
        assertFalse(EngineFitness.anyNeedsRefurbish(installed, flights, refurb));
        flights[9] = 1; // MVac flown counts too
        assertTrue(EngineFitness.anyNeedsRefurbish(installed, flights, refurb));
        refurb[9] = 1; // refurbished at that count
        assertFalse(EngineFitness.anyNeedsRefurbish(installed, flights, refurb));
        flights[2] = 2;
        refurb[2] = 1;
        assertTrue(EngineFitness.anyNeedsRefurbish(installed, flights, refurb));
        installed[2] = false; // empty slot ignored
        assertFalse(EngineFitness.anyNeedsRefurbish(installed, flights, refurb));
    }

    @Test
    void bayInputsRejectFailedAndFlownUnrefurbishedEngines() {
        assertTrue(EngineFitness.bayInputAccepts(false, false, 0, 0, false)); // not an engine
        assertTrue(EngineFitness.bayInputAccepts(true, true, 0, 0, false));   // new tested engine
        assertTrue(EngineFitness.bayInputAccepts(true, true, 2, 2, false));   // refurbished
        assertFalse(EngineFitness.bayInputAccepts(true, true, 0, 0, true));   // failed
        assertFalse(EngineFitness.bayInputAccepts(true, true, 1, 0, false));  // flown, not refurbished
    }
}
