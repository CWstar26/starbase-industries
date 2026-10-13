package com.chazweimer.spacexworks.falcon;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class BoosterEngineSwapTest {
    @Test
    void noFailureMeansNoSwap() {
        assertEquals(-1, BoosterEngineSwap.failedPosition(new boolean[10]));
    }

    @Test
    void firstFailedSeaLevelPositionIsReplaced() {
        boolean[] failed = new boolean[10];
        failed[4] = true;
        failed[7] = true;
        assertEquals(4, BoosterEngineSwap.failedPosition(failed));
    }

    @Test
    void mvacPositionIsNotASeaLevelSwap() {
        boolean[] failed = new boolean[10];
        failed[FalconVehicleBlockEntity.SLOT_MVAC] = true;
        assertEquals(-1, BoosterEngineSwap.failedPosition(failed));
    }
}
