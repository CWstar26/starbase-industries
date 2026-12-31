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
