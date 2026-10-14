package com.chazweimer.spacexworks.falcon;

/**
 * A3 launch structure (locked): a 7x7 launch pad centred on the 3x3 rocket, one level below the vehicle block;
 * a 1-wide strongback on the pad's edge, 2 blocks from the rocket skin (3 from the rocket's centre column), as tall
 * as the rocket (57); umbilical arms at strongback blocks 10, 40 and 52 facing the rocket. Pure logic for tests.
 * Coordinates are relative to the vehicle block (the rocket's centre column at its base).
 */
public final class LaunchStructure {
    public static final int PAD_SIZE = 7;
    public static final int PAD_RADIUS = PAD_SIZE / 2;
    /** Rocket half-width (3x3). */
    public static final int ROCKET_RADIUS = 1;
    /** Centre column to strongback: rocket radius 1 + 1-block gap + 1 = 3 (the pad's edge row). */
    public static final int STRONGBACK_OFFSET = 3;
    public static final int STRONGBACK_HEIGHT = 57;
    /** Strongback block numbers carrying an umbilical arm, counted from 1 at the base. */
    public static final int[] UMBILICAL_BLOCKS = {10, 40, 52};

    private LaunchStructure() {}

    /** Pad variant property values. */
    public enum PadPart { CENTER, GRATE, EDGE }

    public interface Probe {
        /** dy relative to the vehicle block; the pad is at dy = -1. */
        boolean pad(int dx, int dy, int dz);

        boolean strongback(int dx, int dy, int dz);
    }

    /** Horizontal unit offsets for the strongback side: index 0..3 = north, south, west, east. */
    public static final int[][] SIDES = {{0, -1}, {0, 1}, {-1, 0}, {1, 0}};

    public static boolean padComplete(Probe probe) {
        for (int dx = -PAD_RADIUS; dx <= PAD_RADIUS; dx++) {
            for (int dz = -PAD_RADIUS; dz <= PAD_RADIUS; dz++) {
                if (!probe.pad(dx, -1, dz)) {
                    return false;
                }
            }
        }
        return true;
    }

    public static boolean strongbackComplete(Probe probe, int sx, int sz) {
        for (int dy = 0; dy < STRONGBACK_HEIGHT; dy++) {
            if (!probe.strongback(sx * STRONGBACK_OFFSET, dy, sz * STRONGBACK_OFFSET)) {
                return false;
            }
        }
        return true;
    }

    /** True when the full 7x7 pad is there and the 57-tall strongback stands on its edge on side {@code side}. */
    public static boolean valid(Probe probe, int side) {
        int[] s = SIDES[side];
        return padComplete(probe) && strongbackComplete(probe, s[0], s[1]);
    }

    /** First side (0..3) with a valid structure, or -1. */
    public static int validSide(Probe probe) {
        if (!padComplete(probe)) {
            return -1;
        }
        for (int side = 0; side < SIDES.length; side++) {
            int[] s = SIDES[side];
            if (strongbackComplete(probe, s[0], s[1])) {
                return side;
            }
        }
        return -1;
    }

    /**
     * Pad variant from the surrounding pad blocks (dx, dz relative to this pad block, same level):
     * EDGE when any horizontal neighbour is not pad; GRATE when every block within 2 (Chebyshev) is pad, i.e. the
     * 3x3 under the rocket on a 7x7; otherwise CENTER (the ring between).
     */
    public static PadPart padPart(java.util.function.BiPredicate<Integer, Integer> isPad) {
        if (!isPad.test(1, 0) || !isPad.test(-1, 0) || !isPad.test(0, 1) || !isPad.test(0, -1)) {
            return PadPart.EDGE;
        }
        int r = PAD_RADIUS - ROCKET_RADIUS; // 2
        for (int dx = -r; dx <= r; dx++) {
            for (int dz = -r; dz <= r; dz++) {
                if (!isPad.test(dx, dz)) {
                    return PadPart.CENTER;
                }
            }
        }
        return PadPart.GRATE;
    }

    /** Strongback part from its vertical neighbours. */
    public enum StrongbackPart { BASE, SEGMENT, TOP }

    public static StrongbackPart strongbackPart(boolean below, boolean above) {
        if (!below) return StrongbackPart.BASE;
        if (!above) return StrongbackPart.TOP;
        return StrongbackPart.SEGMENT;
    }

    /** Arm heights above the strongback base block (block 1 = dy 0). */
    public static int armDy(int index) {
        return UMBILICAL_BLOCKS[index] - 1;
    }
}
