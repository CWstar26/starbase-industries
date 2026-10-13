package com.chazweimer.spacexworks.falcon;

/**
 * Idea 10 (locked): fairings are not recovered, and a reflown booster gets a new fairing and a test-passed MVac
 * at the strongback. So after a flight (recovered or lost landing) the fairing and the MVac do not come back with
 * the booster; the player refits them in the vehicle's fairing and MVac slots at the strongback.
 * A pad abort is not a flight: everything stays on the pad.
 */
public final class LandingReturn {
    private LandingReturn() {}

    /** Whether the engine in this vehicle slot comes back with the booster. */
    public static boolean returnsEngine(int slot, boolean flown) {
        return !(flown && slot == FalconVehicleBlockEntity.SLOT_MVAC);
    }

    /** Whether the fairing comes back with the booster. */
    public static boolean returnsFairing(boolean flown) {
        return !flown;
    }
}
