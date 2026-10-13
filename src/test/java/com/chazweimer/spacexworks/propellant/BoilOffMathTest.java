package com.chazweimer.spacexworks.propellant;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class BoilOffMathTest {
    @Test
    void earlyFullRateRemovesEightPercentPerHourAsTwelveSlices() {
        BoilOffMath.Step step = BoilOffMath.step(150_000, 0, PropellantTier.EARLY.boilNumerator());
        assertEquals(1_000, step.drained());
        assertEquals(0, step.remainder());
    }

    @Test
    void insulatedEarlyRateIsHalf() {
        BoilOffMath.Step step = BoilOffMath.step(150_000, 0, PropellantTier.EARLY.insulatedNumerator());
        assertEquals(500, step.drained());
    }

    @Test
    void fractionalMillibucketsAccumulateUntilTheyReachOne() {
        BoilOffMath.Step first = BoilOffMath.step(100, 0, PropellantTier.EARLY.boilNumerator());
        assertEquals(0, first.drained());
        assertEquals(3_200, first.remainder());

        BoilOffMath.Step second = BoilOffMath.step(100, first.remainder(), PropellantTier.EARLY.boilNumerator());
        assertEquals(1, second.drained());
        assertEquals(1_600, second.remainder());
    }

    @Test
    void lateInsulatedRateDrainsOneMillibucketFromAFullDenominator() {
        BoilOffMath.Step step = BoilOffMath.step(BoilOffMath.DENOMINATOR, 0, PropellantTier.LATE.insulatedNumerator());
        assertEquals(1, step.drained());
        assertEquals(0, step.remainder());
    }

    @Test
    void emptyTankClearsTheRemainder() {
        BoilOffMath.Step step = BoilOffMath.step(0, 100, PropellantTier.MID.boilNumerator());
        assertEquals(0, step.drained());
        assertEquals(0, step.remainder());
    }

    @Test
    void checkIntervalIsFiveMinutesOfTicks() {
        assertEquals(6_000, BoilOffMath.TICKS_PER_CHECK);
    }

    @Test
    void numeratorsMatchTheLockedHourlyRates() {
        assertEquals(0.08, hourly(PropellantTier.EARLY.boilNumerator()), 1.0e-12);
        assertEquals(0.03, hourly(PropellantTier.MID.boilNumerator()), 1.0e-12);
        assertEquals(0.005, hourly(PropellantTier.LATE.boilNumerator()), 1.0e-12);
        assertEquals(PropellantTier.EARLY.boilNumerator() / 2, PropellantTier.EARLY.insulatedNumerator());
        assertEquals(PropellantTier.MID.boilNumerator() / 2, PropellantTier.MID.insulatedNumerator());
        assertEquals(PropellantTier.LATE.boilNumerator() / 2, PropellantTier.LATE.insulatedNumerator());
    }

    private static double hourly(int numerator) {
        return (numerator / (double) BoilOffMath.DENOMINATOR) * 12.0;
    }
}
