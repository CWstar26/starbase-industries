package com.chazweimer.spacexworks.falcon;

import static org.junit.jupiter.api.Assertions.*;

import java.util.HashSet;
import java.util.Set;

import org.junit.jupiter.api.Test;

class LaunchStructureTest {
    static final class World implements LaunchStructure.Probe {
        final Set<String> pads = new HashSet<>(), backs = new HashSet<>();
        World pad7() { for (int x = -3; x <= 3; x++) for (int z = -3; z <= 3; z++) pads.add(x + "," + -1 + "," + z); return this; }
        World back(int x, int z, int h) { for (int y = 0; y < h; y++) backs.add(x + "," + y + "," + z); return this; }
        public boolean pad(int dx, int dy, int dz) { return pads.contains(dx + "," + dy + "," + dz); }
        public boolean strongback(int dx, int dy, int dz) { return backs.contains(dx + "," + dy + "," + dz); }
    }

    @Test
    void fullPadAndStrongbackOnEdgeIsValid() {
        World w = new World().pad7().back(3, 0, 57); // east edge, 2 blocks from the 3x3 rocket
        assertEquals(3, LaunchStructure.validSide(w));
        assertTrue(LaunchStructure.valid(w, 3));
        assertFalse(LaunchStructure.valid(w, 0));
    }

    @Test
    void shortStrongbackMissingPadOrWrongDistanceIsInvalid() {
        assertEquals(-1, LaunchStructure.validSide(new World().pad7().back(3, 0, 56)));
        World holed = new World().pad7().back(0, -3, 57);
        holed.pads.remove("-3,-1,3");
        assertEquals(-1, LaunchStructure.validSide(holed));
        assertEquals(-1, LaunchStructure.validSide(new World().pad7().back(2, 0, 57))); // touching the rocket
        assertEquals(0, LaunchStructure.validSide(new World().pad7().back(0, -3, 57)));
    }

    @Test
    void padVariantsOnA7x7() {
        Set<String> pad = new HashSet<>();
        for (int x = -3; x <= 3; x++) for (int z = -3; z <= 3; z++) pad.add(x + "," + z);
        int edge = 0, grate = 0, center = 0;
        for (String key : pad) {
            String[] p = key.split(",");
            int x = Integer.parseInt(p[0]), z = Integer.parseInt(p[1]);
            switch (LaunchStructure.padPart((dx, dz) -> pad.contains((x + dx) + "," + (z + dz)))) {
                case EDGE -> edge++;
                case GRATE -> { grate++; assertTrue(Math.abs(x) <= 1 && Math.abs(z) <= 1); }
                case CENTER -> center++;
            }
        }
        assertEquals(24, edge);
        assertEquals(16, center);
        assertEquals(9, grate);
    }

    @Test
    void strongbackPartsAndArmHeights() {
        assertEquals(LaunchStructure.StrongbackPart.BASE, LaunchStructure.strongbackPart(false, true));
        assertEquals(LaunchStructure.StrongbackPart.BASE, LaunchStructure.strongbackPart(false, false));
        assertEquals(LaunchStructure.StrongbackPart.SEGMENT, LaunchStructure.strongbackPart(true, true));
        assertEquals(LaunchStructure.StrongbackPart.TOP, LaunchStructure.strongbackPart(true, false));
        assertArrayEquals(new int[] {10, 40, 52}, LaunchStructure.UMBILICAL_BLOCKS);
        assertEquals(9, LaunchStructure.armDy(0));
        assertEquals(51, LaunchStructure.armDy(2));
    }
}
