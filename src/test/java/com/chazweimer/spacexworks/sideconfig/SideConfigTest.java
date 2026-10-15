package com.chazweimer.spacexworks.sideconfig;

import org.junit.jupiter.api.Test;

import static com.chazweimer.spacexworks.sideconfig.SideConfig.*;
import static org.junit.jupiter.api.Assertions.*;

/** B1 mode logic (locked by Spec Keeper): default input everywhere, input/output/off per face. */
class SideConfigTest {
    @Test
    void everyFaceDefaultsToInput() {
        SideConfig c = new SideConfig();
        for (int f = 0; f < FACES; f++) {
            assertEquals(FaceMode.INPUT, c.get(f));
            assertTrue(c.get(f).exposes());
            assertTrue(c.get(f).allowsInsert());
            assertFalse(c.get(f).allowsExtract(), "nothing pushes or is pulled by default");
        }
        assertTrue(c.isDefault());
        assertEquals(FaceMode.INPUT, FaceMode.DEFAULT);
    }

    @Test
    void modesMeanWhatTheLockSays() {
        assertTrue(FaceMode.INPUT.allowsInsert());
        assertFalse(FaceMode.INPUT.allowsExtract());
        assertFalse(FaceMode.OUTPUT.allowsInsert());
        assertTrue(FaceMode.OUTPUT.allowsExtract());
        assertFalse(FaceMode.OFF.exposes());
        assertFalse(FaceMode.OFF.allowsInsert());
        assertFalse(FaceMode.OFF.allowsExtract());
        assertEquals(3, FaceMode.values().length, "only input, output and off");
    }

    @Test
    void clickingCyclesInputOutputOff() {
        SideConfig c = new SideConfig();
        assertEquals(FaceMode.OUTPUT, c.cycle(NORTH));
        assertEquals(FaceMode.OFF, c.cycle(NORTH));
        assertEquals(FaceMode.INPUT, c.cycle(NORTH));
        assertEquals(FaceMode.INPUT, c.get(SOUTH));
        assertTrue(c.isDefault());
    }

    @Test
    void saveAndSyncRoundTrip() {
        SideConfig c = new SideConfig();
        c.set(DOWN, FaceMode.OUTPUT);
        c.set(EAST, FaceMode.OFF);
        SideConfig copy = new SideConfig();
        copy.load(c.toArray());
        for (int f = 0; f < FACES; f++) {
            assertEquals(c.get(f), copy.get(f));
        }
        copy.load(null);
        assertTrue(copy.isDefault(), "old saves without the tag load as all-input");
        copy.load(new int[] {1, 7});
        assertEquals(FaceMode.OUTPUT, copy.get(DOWN));
        assertEquals(FaceMode.INPUT, copy.get(UP), "unknown value falls back to the default");
        assertEquals(FaceMode.INPUT, copy.get(EAST), "missing value falls back to the default");
    }

    @Test
    void buttonIdsEncodeTargetAndFace() {
        for (int target = 0; target < 12; target++) {
            for (int f = 0; f < FACES; f++) {
                int id = buttonId(target, f);
                assertEquals(target, buttonTarget(id));
                assertEquals(f, buttonFace(id));
            }
        }
        assertEquals(-1, buttonTarget(0), "the vehicle's Mate button (0) is not a side-config button");
        assertEquals(-1, buttonTarget(160));
    }

    @Test
    void facesAreLabelledRelativeToTheFront() {
        // Front north: a player standing north of the block faces south, so their left is east.
        assertEquals(NORTH, RelativeFace.FRONT.toAbsolute(NORTH));
        assertEquals(SOUTH, RelativeFace.BACK.toAbsolute(NORTH));
        assertEquals(EAST, RelativeFace.LEFT.toAbsolute(NORTH));
        assertEquals(WEST, RelativeFace.RIGHT.toAbsolute(NORTH));
        assertEquals(UP, RelativeFace.TOP.toAbsolute(NORTH));
        assertEquals(DOWN, RelativeFace.BOTTOM.toAbsolute(NORTH));
        // Front east: viewer faces west, left is south.
        assertEquals(SOUTH, RelativeFace.LEFT.toAbsolute(EAST));
        assertEquals(NORTH, RelativeFace.RIGHT.toAbsolute(EAST));
        assertEquals(WEST, RelativeFace.BACK.toAbsolute(EAST));
        // Every front maps the six relative faces onto six distinct absolute faces.
        for (int front : new int[] {NORTH, SOUTH, WEST, EAST}) {
            boolean[] seen = new boolean[FACES];
            for (RelativeFace rf : RelativeFace.values()) {
                int abs = rf.toAbsolute(front);
                assertFalse(seen[abs]);
                seen[abs] = true;
            }
        }
        assertEquals("F", RelativeFace.FRONT.letter());
        assertEquals("N", RelativeFace.compassLetter(NORTH));
    }
}
