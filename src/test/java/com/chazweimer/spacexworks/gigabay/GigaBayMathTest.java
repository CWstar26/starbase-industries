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
}
