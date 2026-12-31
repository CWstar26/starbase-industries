package com.chazweimer.spacexworks.starship;

import static org.junit.jupiter.api.Assertions.*;

import java.util.HashSet;
import java.util.Set;
import org.junit.jupiter.api.Test;

class PadPitAirTest {
    private static long key(int x, int y, int z) {
        return ((long) (x + 512) << 40) | ((long) (y + 512) << 20) | (z + 512);
    }

    @Test
    void pitAirFillsThePitInteriorAndSkipsLining() {
        Set<Long> solid = new HashSet<>();
        for (PadLayout.Voxel v : PadLayout.voxels(PadLayout.Segment.TRENCH_PIT)) solid.add(key(v.x(), v.y(), v.z()));
        var air = PadLayout.pitAir();
        assertFalse(air.isEmpty());
        Set<Long> seen = new HashSet<>();
        for (int[] a : air) {
            assertTrue(Math.abs(a[0]) <= PadLayout.PAD_HALF && Math.abs(a[2]) <= PadLayout.PAD_HALF);
            assertTrue(a[1] > PadLayout.TRENCH_BOTTOM && a[1] < 0, "pit air y " + a[1]);
            assertFalse(solid.contains(key(a[0], a[1], a[2])), "pit air overlaps lining");
            assertTrue(seen.add(key(a[0], a[1], a[2])), "duplicate");
        }
        // every interior cell is either lining or pit air
        for (int y = PadLayout.TRENCH_BOTTOM + 1; y < 0; y++) {
            for (int x = -PadLayout.PAD_HALF; x <= PadLayout.PAD_HALF; x++) {
                for (int z = -PadLayout.PAD_HALF; z <= PadLayout.PAD_HALF; z++) {
                    long k = key(x, y, z);
                    assertTrue(solid.contains(k) || seen.contains(k), x + "," + y + "," + z);
                }
            }
        }
        // centre of the bore is open pit air
        assertTrue(seen.contains(key(0, -7, 0)));
    }
}
