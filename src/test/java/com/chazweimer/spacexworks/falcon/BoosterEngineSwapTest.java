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

    @Test
    void failedPositionBeatsFlownPosition() {
        boolean[] failed = new boolean[10];
        boolean[] flown = new boolean[10];
        flown[1] = true;
        failed[6] = true;
        assertEquals(6, BoosterEngineSwap.target(failed, flown));
    }

    @Test
    void flownUnrefurbishedIsTargetWhenNoneFailed() {
        boolean[] flown = new boolean[10];
        flown[3] = true;
        flown[5] = true;
        assertEquals(3, BoosterEngineSwap.target(new boolean[10], flown));
    }

    @Test
    void neitherMeansReject() {
        boolean[] flown = new boolean[10];
        flown[FalconVehicleBlockEntity.SLOT_MVAC] = true; // MVac is not a sea-level swap target
        assertEquals(-1, BoosterEngineSwap.target(new boolean[10], flown));
    }
}
