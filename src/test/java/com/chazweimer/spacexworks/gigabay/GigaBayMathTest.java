package com.chazweimer.spacexworks.gigabay;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class GigaBayMathTest {
    @Test
    void energySpreadSumsExactly() {
        long total = 0;
        for (int t = 0; t < 1200; t++) total += GigaBayMath.energyForTick(3_000_000, 1200, t);
        assertEquals(3_000_000, total);
    }

    @Test
    void fixedBufferHoldsOneFullCraft() {
        assertEquals(5_000_000, GigaBayMath.BUFFER_CAPACITY);
        assertTrue(GigaBayMath.BUFFER_CAPACITY >= 3_000_000, "buffer must hold one full Falcon 9 craft");
        for (int t = 0; t < 1200; t++) assertEquals(2_500, GigaBayMath.energyForTick(3_000_000, 1200, t));
    }

    /** Simulates the bay tick: inflow fills the buffer (capped), then the throttle takes; returns ticks to finish. */
    private static int ticksToCraft(int inflowPerTick, int startBuffer, int[] spentOut) {
        int buffer = startBuffer, spent = 0, ticks = 0;
        while (spent < 3_000_000) {
            buffer = Math.min(GigaBayMath.BUFFER_CAPACITY, buffer + inflowPerTick);
            int take = GigaBayMath.throttleTake(buffer, 3_000_000, 1200, spent);
            buffer -= take;
            spent += take;
            ticks++;
            if (ticks > 1_000_000) throw new AssertionError("never finished");
        }
        spentOut[0] = spent;
        return ticks;
    }

    @Test
    void throttleFullPowerTakes1200Ticks() {
        int[] spent = new int[1];
        assertEquals(2_500, GigaBayMath.fullRate(3_000_000, 1200));
        assertEquals(1200, ticksToCraft(0, GigaBayMath.BUFFER_CAPACITY, spent), "full buffer");
        assertEquals(3_000_000, spent[0]);
        assertEquals(1200, ticksToCraft(2_500, 0, spent), "2,500 RF/t inflow, empty buffer");
        assertEquals(3_000_000, spent[0]);
    }

    @Test
    void throttleHalfPowerTakes2400Ticks() {
        int[] spent = new int[1];
        assertEquals(2400, ticksToCraft(1_250, 0, spent));
        assertEquals(3_000_000, spent[0], "total cost unchanged at half power");
    }

    @Test
    void throttleNeverLosesProgress() {
        int spent = 1_000_000;
        assertEquals(0, GigaBayMath.throttleTake(0, 3_000_000, 1200, spent), "no power: takes nothing");
        assertEquals(400, GigaBayMath.progressTicks(spent, 3_000_000, 1200), "progress kept while unpowered");
        assertEquals(700, GigaBayMath.throttleTake(700, 3_000_000, 1200, spent), "short tick takes what is there");
        assertEquals(2_500, GigaBayMath.throttleTake(GigaBayMath.BUFFER_CAPACITY, 3_000_000, 1200, spent));
        assertEquals(1_000, GigaBayMath.throttleTake(GigaBayMath.BUFFER_CAPACITY, 3_000_000, 1200, 2_999_000), "never overshoots");
        assertEquals(1200, GigaBayMath.progressTicks(3_000_000, 3_000_000, 1200));
    }

    @Test
    void zoneCounts() {
        int edge = 0, floorRoof = 0, wall = 0, inside = 0;
        for (int y = 0; y < 18; y++) for (int x = 0; x < 9; x++) for (int z = 0; z < 9; z++) {
            switch (GigaBayMath.classify(x, y, z)) {
                case EDGE -> edge++;
                case FLOOR_ROOF -> floorRoof++;
                case WALL -> wall++;
                case INSIDE -> inside++;
            }
        }
        assertEquals(128, edge, "edge count");
        assertEquals(2 * 49, floorRoof);
        assertEquals(4 * 7 * 16, wall);
        assertEquals(7 * 7 * 16, inside);
        assertEquals("B1001", GigaBayMath.serial(1));
        assertEquals("B1002", GigaBayMath.serial(2));
    }

    @Test
    void reusableFalconBeatsExpendableWhenBothMatch() {
        // Reusable = expendable + 4 legs + 4 grid fins; listed after the expendable one.
        int expendable = 10;
        int reusable = expendable + 8;
        assertEquals(1, GigaBayMath.mostIngredients(new int[] {expendable, reusable}));
        assertEquals(0, GigaBayMath.mostIngredients(new int[] {reusable, expendable}));
        assertEquals(-1, GigaBayMath.mostIngredients(new int[0]));
    }
}
