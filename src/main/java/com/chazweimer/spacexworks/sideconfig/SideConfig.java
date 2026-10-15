package com.chazweimer.spacexworks.sideconfig;

import java.util.Arrays;

/**
 * Per-face modes for one block. Face indices are Minecraft's Direction 3D data values
 * (0 down, 1 up, 2 north, 3 south, 4 west, 5 east), so this class needs no Minecraft types and is unit-testable.
 */
public final class SideConfig {
    public static final int FACES = 6;
    public static final int DOWN = 0, UP = 1, NORTH = 2, SOUTH = 3, WEST = 4, EAST = 5;
    /** Menu button ids: BUTTON_BASE + target * FACES + face cycles that face of that target (port index, or 0). */
    public static final int BUTTON_BASE = 1000;
    /** Q3: a capability query with no side always gets the locked default (input), whatever the faces are set to. */
    public static final int NO_SIDE = -1;

    private final FaceMode[] modes = new FaceMode[FACES];

    public SideConfig() {
        Arrays.fill(modes, FaceMode.DEFAULT);
    }

    public FaceMode get(int face) {
        return face >= 0 && face < FACES ? modes[face] : FaceMode.DEFAULT;
    }

    public void set(int face, FaceMode mode) {
        if (face >= 0 && face < FACES) {
            modes[face] = mode == null ? FaceMode.DEFAULT : mode;
        }
    }

    /** Advances the face to its next mode and returns it. */
    public FaceMode cycle(int face) {
        FaceMode next = get(face).next();
        set(face, next);
        return next;
    }

    public boolean isDefault() {
        return Arrays.stream(modes).allMatch(m -> m == FaceMode.DEFAULT);
    }

    /** Saved and synced form: one ordinal per face. */
    public int[] toArray() {
        int[] out = new int[FACES];
        for (int i = 0; i < FACES; i++) {
            out[i] = modes[i].ordinal();
        }
        return out;
    }

    /** Restores from {@link #toArray()}; anything missing or unknown falls back to the locked default (input). */
    public void load(int[] saved) {
        Arrays.fill(modes, FaceMode.DEFAULT);
        if (saved == null) {
            return;
        }
        for (int i = 0; i < Math.min(FACES, saved.length); i++) {
            modes[i] = FaceMode.byOrdinal(saved[i]);
        }
    }

    public static int buttonId(int target, int face) {
        return BUTTON_BASE + target * FACES + face;
    }

    /** Target index of a button id, or -1 if it is not a side-config button. */
    public static int buttonTarget(int id) {
        return id < BUTTON_BASE ? -1 : (id - BUTTON_BASE) / FACES;
    }

    public static int buttonFace(int id) {
        return id < BUTTON_BASE ? -1 : (id - BUTTON_BASE) % FACES;
    }
}
