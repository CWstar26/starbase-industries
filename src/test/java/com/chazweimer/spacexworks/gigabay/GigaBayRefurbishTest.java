package com.chazweimer.spacexworks.gigabay;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.chazweimer.spacexworks.merlin.MerlinRolls;
import org.junit.jupiter.api.Test;

class GigaBayRefurbishTest {
    @Test
    void refurbishSlotComesAfterOutputSoOldSavesKeepSlots() {
        assertEquals(18, GigaBayControllerBlockEntity.INPUT_SLOTS);
        assertEquals(18, GigaBayControllerBlockEntity.OUTPUT_SLOT);
        assertEquals(19, GigaBayControllerBlockEntity.REFURBISH_SLOT);
        assertEquals(20, GigaBayControllerBlockEntity.TOTAL_SLOTS);
        assertEquals(GigaBayControllerBlockEntity.TOTAL_SLOTS, GigaBayMenu.BAY_SLOTS);
        assertEquals(8, GigaBayMenu.REFURBISH_X);
        assertEquals(72, GigaBayMenu.REFURBISH_Y);
    }

    @Test
    void wornEnginesAreSteeredToTheEmptyRefurbishSlot() {
        assertTrue(GigaBayMath.steerToRefurbish(true, 1, true));
        assertTrue(GigaBayMath.steerToRefurbish(true, 7, true));
        assertFalse(GigaBayMath.steerToRefurbish(true, 1, false), "slot full: falls through to the inputs");
        assertFalse(GigaBayMath.steerToRefurbish(true, 0, true), "test-passed, never flown: assembly input");
        assertFalse(GigaBayMath.steerToRefurbish(false, 3, true), "not an engine with stats");
    }

    @Test
    void lockedRerollFloorIsOldPlusFive() {
        // Lowest possible fresh roll, so the floor decides.
        MerlinRolls.Roll low = bound -> 0;
        assertEquals(Math.min(MerlinRolls.MAX_EFFICIENCY, Math.max(MerlinRolls.rollFreshEfficiency(low), 85)),
                MerlinRolls.rollRefurbEfficiency(80, low));
        assertTrue(MerlinRolls.rollRefurbEfficiency(80, low) >= 85);
        assertEquals(MerlinRolls.MAX_EFFICIENCY, MerlinRolls.rollRefurbEfficiency(MerlinRolls.MAX_EFFICIENCY, low));
    }
}
