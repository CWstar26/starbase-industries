package com.chazweimer.spacexworks.starship;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class Phase4PadTest {
    @Test
    void padBLayoutMatchesLockedDimensions() {
        assertEquals(27, PadLayout.PAD_HALF * 2 + 1);
        assertEquals(11, PadLayout.BORE_HALF * 2 + 1);
        assertEquals(20, PadLayout.CLAMP_SOCKETS);
        assertEquals(20, PadLayout.clampSockets().size());
        assertEquals(27, PadLayout.ARM_LENGTH);
        assertEquals(85, PadLayout.CARRIAGE_MIN);
        assertEquals(148, PadLayout.CARRIAGE_MAX);
        assertEquals(148, PadLayout.TOWER_TOP);
        assertEquals(92, PadLayout.boosterCatchY());
        assertEquals(13, PadLayout.ORDER.size());
        assertEquals(PadLayout.Segment.TRENCH_PIT, PadLayout.ORDER.get(0));
        assertEquals(PadLayout.Segment.CHOPSTICK_CARRIAGE, PadLayout.ORDER.get(12));
        for (PadLayout.Segment s : PadLayout.ORDER) {
            if (s == PadLayout.Segment.CHOPSTICK_CARRIAGE) continue;
            assertFalse(PadLayout.voxels(s).isEmpty(), s.id);
        }
        // bore stays open through the OLM
        for (PadLayout.Voxel v : PadLayout.voxels(PadLayout.Segment.OLM_MOUNT)) {
            assertFalse(PadLayout.inBore(v.x(), v.z()), "bore blocked at " + v);
        }
        // tower does not overlap the pad footprint
        for (PadLayout.Voxel v : PadLayout.voxels(PadLayout.Segment.TOWER_MODULE_1)) {
            assertTrue(v.z() < -PadLayout.PAD_HALF, "tower overlaps pad at " + v);
        }
    }
}

class Phase4PadShapeTest {
    private static boolean has(java.util.List<PadLayout.Voxel> vs, int x, int y, int z) {
        return vs.stream().anyMatch(v -> v.x() == x && v.y() == y && v.z() == z);
    }

    @Test
    void flameTrenchRunsSouthThirtyBlocksAndSlopesToGrade() {
        var t = PadLayout.voxels(PadLayout.Segment.TRENCH_PIT);
        assertEquals(30, PadLayout.FLAME_TRENCH_LENGTH);
        assertEquals(14, PadLayout.FLAME_TRENCH_START_Z);
        assertEquals(43, PadLayout.FLAME_TRENCH_END_Z);
        assertEquals(-14, PadLayout.flameTrenchFloorY(0));
        assertEquals(-1, PadLayout.flameTrenchFloorY(29));
        for (int i = 1; i < 30; i++) assertTrue(PadLayout.flameTrenchFloorY(i) >= PadLayout.flameTrenchFloorY(i - 1));
        for (int i = 0; i < 30; i++) {
            int z = 14 + i;
            int floor = PadLayout.flameTrenchFloorY(i);
            for (int x = -5; x <= 5; x++) {
                assertTrue(has(t, x, floor, z), x + "," + z);
            }
            assertTrue(t.stream().anyMatch(v -> v.x() == -6 && v.z() == z && v.role() == PadLayout.Role.TRENCH_LINING));
            assertTrue(t.stream().anyMatch(v -> v.x() == 6 && v.z() == z && v.role() == PadLayout.Role.TRENCH_LINING));
        }
        // south wall of the pit is open across the 11-wide mouth
        for (int x = -5; x <= 5; x++) for (int y = -13; y < 0; y++) assertFalse(has(t, x, y, 13), "mouth blocked " + x + "," + y);
        // trench stays south, away from the tower at negative Z
        assertTrue(t.stream().filter(v -> v.z() > 13).allMatch(v -> v.z() >= 14));
        assertFalse(PadLayout.flameTrenchAir().isEmpty());
    }

    @Test
    void olmIsPyramidalWithCornerLegsAndKeepsBoreSocketsAndDeck() {
        var o = PadLayout.voxels(PadLayout.Segment.OLM_MOUNT);
        assertEquals(13, PadLayout.olmHalfAt(0));
        assertEquals(8, PadLayout.olmHalfAt(19));
        assertTrue(PadLayout.olmHalfAt(10) < 13 && PadLayout.olmHalfAt(10) > 8);
        // corner legs reach the 27x27 corners all the way up
        for (int y = 0; y < 20; y++) {
            assertTrue(has(o, 13, y, 13), "leg " + y);
            assertTrue(has(o, -13, y, 13));
            assertTrue(has(o, 13, y, -13));
            assertTrue(has(o, -13, y, -13));
        }
        // not a solid box: interior between the sloped shell and the bore is open midway up
        assertFalse(has(o, 9, 10, 0));
        // top deck at Y 19 covers the clamp ring
        assertTrue(has(o, 8, 19, 0));
        assertEquals(20, o.stream().filter(v -> v.role() == PadLayout.Role.CLAMP_SOCKET).count());
        for (PadLayout.Voxel v : o) assertFalse(PadLayout.inBore(v.x(), v.z()));
        assertTrue(o.stream().anyMatch(v -> v.role() == PadLayout.Role.BORE_LINING));
    }
}
