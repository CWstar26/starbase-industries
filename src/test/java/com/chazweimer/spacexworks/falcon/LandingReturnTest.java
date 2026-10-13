package com.chazweimer.spacexworks.falcon;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class LandingReturnTest {
    @Test
    void flownBoosterLeavesFairingAndMvacBehind() {
        assertFalse(LandingReturn.returnsFairing(true));
        assertFalse(LandingReturn.returnsEngine(FalconVehicleBlockEntity.SLOT_MVAC, true));
    }

    @Test
    void flownBoosterKeepsSeaLevelEngines() {
        for (int slot = 0; slot < FalconVehicleBlockEntity.SLOT_MVAC; slot++) {
            assertTrue(LandingReturn.returnsEngine(slot, true));
        }
    }

    @Test
    void padAbortKeepsEverything() {
        assertTrue(LandingReturn.returnsFairing(false));
        for (int slot = 0; slot <= FalconVehicleBlockEntity.SLOT_MVAC; slot++) {
            assertTrue(LandingReturn.returnsEngine(slot, false));
        }
    }
}
