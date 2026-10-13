package com.chazweimer.spacexworks.falcon;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.chazweimer.spacexworks.merlin.MerlinRolls;
import com.chazweimer.spacexworks.propellant.PropellantTier;
import java.util.ArrayDeque;
import java.util.Queue;
import org.junit.jupiter.api.Test;

class FalconFlightMathTest {
    @Test
    void chanceShrinksByTwoPartsPerPointAbove75AndFloorsAtZero() {
        assertEquals(400, FalconFlightMath.chanceParts(FalconFlightMath.DEGRADED_PARTS, 75));
        assertEquals(400, FalconFlightMath.chanceParts(FalconFlightMath.DEGRADED_PARTS, 50));
        assertEquals(120, FalconFlightMath.chanceParts(FalconFlightMath.SHUTDOWN_PARTS, 90));
        assertEquals(0, FalconFlightMath.chanceParts(FalconFlightMath.FAILURE_PARTS, 100));
        assertFalse(FalconFlightMath.hit(0, script(0)));
    }

    @Test
    void threeRollsAreIndependent() {
        FalconFlightMath.Simulation sim = FalconFlightMath.simulate(
                new int[] {75},
                new boolean[] {true},
                true,
                PropellantTier.EARLY,
                PropellantTier.EARLY,
                script(0, 0, 0));
        assertTrue(sim.degraded()[0]);
        assertTrue(sim.earlyShutdown()[0]);
        assertTrue(sim.failed()[0]);
        assertEquals(1, sim.failedCount());
        assertEquals(FalconFlightMath.REASON_EFFICIENCY, sim.reasons());
        assertFalse(sim.orbit());
        assertEquals(0, sim.remainingPercent());
    }

    @Test
    void orbitNeedsEfficiencyFailuresAndHardware() {
        FalconFlightMath.Simulation low = FalconFlightMath.simulate(
                new int[] {70},
                new boolean[] {true},
                true,
                PropellantTier.EARLY,
                PropellantTier.EARLY,
                script(9999, 9999, 9999));
        assertEquals(FalconFlightMath.REASON_EFFICIENCY, low.reasons());
        assertFalse(low.orbit());

        FalconFlightMath.Simulation boosted = FalconFlightMath.simulate(
                new int[] {79},
                new boolean[] {true},
                true,
                PropellantTier.LATE,
                PropellantTier.LATE,
                script(9999, 9999, 9999, 0));
        assertTrue(boosted.orbit());
        assertEquals(2, boosted.tierBonus());
        assertEquals(5, boosted.remainingPercent());

        FalconFlightMath.Simulation bare = FalconFlightMath.simulate(
                new int[] {90},
                new boolean[] {true},
                false,
                PropellantTier.LATE,
                PropellantTier.LATE,
                script(9999, 9999, 9999));
        assertEquals(FalconFlightMath.REASON_HARDWARE, bare.reasons());

        FalconFlightMath.Simulation engines = FalconFlightMath.simulate(
                new int[] {90, 90, 90},
                new boolean[] {true, true, true},
                true,
                PropellantTier.EARLY,
                PropellantTier.EARLY,
                script(400, 200, 0, 400, 200, 0, 400, 200, 0));
        assertEquals(3, engines.failedCount());
        assertEquals(FalconFlightMath.REASON_ENGINES, engines.reasons());
        assertFalse(engines.orbit());
    }

    @Test
    void remainingBandAndRecoveryThreshold() {
        FalconFlightMath.Simulation high = FalconFlightMath.simulate(
                new int[] {90},
                new boolean[] {true},
                true,
                PropellantTier.MID,
                PropellantTier.LATE,
                script(9999, 9999, 9999, 20));
        assertEquals(25, high.remainingPercent());
        assertEquals(1, high.tierBonus());
        assertEquals(80, FalconFlightMath.averageEfficiency(new int[] {80, 81}, new boolean[] {true, true}));
        assertEquals(80, FalconFlightMath.lowestEfficiency(new int[] {80, 81}, new boolean[] {true, true}));
        assertEquals(0, FalconFlightMath.averageEfficiency(new int[] {90}, new boolean[] {false}));
        assertEquals(6600, FalconFlightMath.recoveryThreshold(50, 90));
        assertTrue(FalconFlightMath.recoverySucceeds(50, 90, script(6599)));
        assertFalse(FalconFlightMath.recoverySucceeds(50, 90, script(6600)));
    }

    @Test
    void landingDamageRangeAndTierFloor() {
        assertEquals(PropellantTier.EARLY, FalconFlightMath.lowerTier(PropellantTier.LATE, PropellantTier.EARLY));
        assertEquals(PropellantTier.EARLY, FalconFlightMath.lowerTier(PropellantTier.EARLY, PropellantTier.LATE));
        assertTrue(FalconFlightMath.recoveryHardware(true, true));
        assertFalse(FalconFlightMath.recoveryHardware(true, false));
        assertEquals(3, FalconFlightMath.destroyCount(10, script(0)));
        assertEquals(6, FalconFlightMath.destroyCount(10, script(30)));
        assertEquals(5, FalconFlightMath.extraEfficiencyLoss(script(0)));
        assertEquals(15, FalconFlightMath.extraEfficiencyLoss(script(10)));
        assertEquals(45, FalconFlightMath.applyExtraLoss(50, script(0)));
        boolean[] mask = FalconFlightMath.destructionMask(new boolean[] {true, true, true, true, true, true, true, true, true, true}, script(0, 0, 0, 0));
        int marked = 0;
        for (boolean destroyed : mask) {
            if (destroyed) {
                marked++;
            }
        }
        assertEquals(3, marked);
    }

    private static MerlinRolls.Roll script(int... values) {
        Queue<Integer> queue = new ArrayDeque<>();
        for (int value : values) {
            queue.add(value);
        }
        return bound -> queue.remove();
    }
}
