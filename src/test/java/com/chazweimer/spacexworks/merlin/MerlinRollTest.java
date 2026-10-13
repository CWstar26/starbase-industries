package com.chazweimer.spacexworks.merlin;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayDeque;
import java.util.Queue;
import org.junit.jupiter.api.Test;

class MerlinRollTest {
    @Test
    void freshBandsAreInclusiveAndWeighted() {
        assertEquals(75, MerlinRolls.rollFreshEfficiency(script(0, 0)));
        assertEquals(84, MerlinRolls.rollFreshEfficiency(script(14, 9)));
        assertEquals(85, MerlinRolls.rollFreshEfficiency(script(15, 0)));
        assertEquals(92, MerlinRolls.rollFreshEfficiency(script(64, 7)));
        assertEquals(93, MerlinRolls.rollFreshEfficiency(script(65, 0)));
        assertEquals(97, MerlinRolls.rollFreshEfficiency(script(89, 4)));
        assertEquals(98, MerlinRolls.rollFreshEfficiency(script(90, 0)));
        assertEquals(100, MerlinRolls.rollFreshEfficiency(script(99, 2)));
    }

    @Test
    void gradesFollowTheBandsAndStayPoorBelow75() {
        assertEquals("Poor", MerlinRolls.gradeName(50));
        assertEquals("Poor", MerlinRolls.gradeName(74));
        assertEquals("Poor", MerlinRolls.gradeName(84));
        assertEquals("Standard", MerlinRolls.gradeName(85));
        assertEquals("Good", MerlinRolls.gradeName(94));
        assertEquals("Excellent", MerlinRolls.gradeName(98));
    }

    @Test
    void wearUsesTheCountBeforeIncrementAndFloorsAt50() {
        assertEquals(5, MerlinWear.chancePercent(0));
        assertEquals(5, MerlinWear.chancePercent(5));
        assertEquals(15, MerlinWear.chancePercent(6));
        assertEquals(15, MerlinWear.chancePercent(15));
        assertEquals(30, MerlinWear.chancePercent(16));

        MerlinWear.Result hit = MerlinWear.apply(52, 5, script(0, 2));
        assertTrue(hit.wore());
        assertEquals(50, hit.efficiency());
        assertEquals(6, hit.flightCount());

        MerlinWear.Result miss = MerlinWear.apply(90, 16, script(99));
        assertFalse(miss.wore());
        assertEquals(90, miss.efficiency());
        assertEquals(17, miss.flightCount());
    }

    @Test
    void refurbKeepsAtLeastFivePointsAndCapsAt100() {
        assertEquals(95, MerlinRolls.rollRefurbEfficiency(90, script(0, 0)));
        assertEquals(100, MerlinRolls.rollRefurbEfficiency(98, script(0, 0)));
        assertEquals(93, MerlinRolls.rollRefurbEfficiency(50, script(65, 0)));
    }

    private static MerlinRolls.Roll script(int... values) {
        Queue<Integer> queue = new ArrayDeque<>();
        for (int value : values) {
            queue.add(value);
        }
        return bound -> queue.remove();
    }
}
