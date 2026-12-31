package com.chazweimer.spacexworks.starship;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class Phase4StarshipTest {
    @Test
    void lockedOneToOneScaleAndCounts() {
        assertEquals(1.0, StarshipSpec.BLOCKS_PER_METER);
        assertEquals(9, StarshipSpec.WIDTH);
        assertEquals(72, StarshipSpec.BOOSTER_HEIGHT);
        assertEquals(52, StarshipSpec.SHIP_HEIGHT);
        assertEquals(124, StarshipSpec.STACK_HEIGHT);
        assertEquals(33, StarshipSpec.BOOSTER_ENGINES);
        assertEquals(6, StarshipSpec.SHIP_ENGINES);
        assertEquals(10_000_000, StarshipSpec.LAUNCH_RF);
    }

    @Test
    void propellantSplitByMethaloxRatio() {
        assertEquals(6_400_000, StarshipSpec.STACK_PROPELLANT_MB);
        assertEquals(4_500_000, StarshipSpec.BOOSTER_PROPELLANT_MB);
        assertEquals(1_900_000, StarshipSpec.SHIP_PROPELLANT_MB);
        int bLox = StarshipSpec.loxShare(StarshipSpec.BOOSTER_PROPELLANT_MB);
        int bCh4 = StarshipSpec.ch4Share(StarshipSpec.BOOSTER_PROPELLANT_MB);
        int sLox = StarshipSpec.loxShare(StarshipSpec.SHIP_PROPELLANT_MB);
        int sCh4 = StarshipSpec.ch4Share(StarshipSpec.SHIP_PROPELLANT_MB);
        assertEquals(4_500_000, bLox + bCh4);
        assertEquals(1_900_000, sLox + sCh4);
        assertTrue(bLox > bCh4 && sLox > sCh4);
        double share = (double) bLox / 4_500_000;
        assertTrue(share > 0.56 && share < 0.575, "LOX volume share " + share);
    }
}
