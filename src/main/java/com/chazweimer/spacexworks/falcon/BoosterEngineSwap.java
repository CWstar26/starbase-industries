package com.chazweimer.spacexworks.falcon;

/**
 * Locked Q46: an engine that failed on the pad is marked failed and the rocket cannot launch until it is replaced
 * through the strongback refit's booster-engine slot. A test-passed sea-level Merlin (new or refurbished) placed in
 * that slot swaps into the first failed sea-level position; the failed engine comes out in the slot.
 */
public final class BoosterEngineSwap {
    private BoosterEngineSwap() {}

    /** First failed sea-level position (0..8), or -1 when none failed. */
    public static int failedPosition(boolean[] failed) {
        for (int i = 0; i < failed.length && i < FalconVehicleBlockEntity.SLOT_MVAC; i++) {
            if (failed[i]) {
                return i;
            }
        }
        return -1;
    }
}
