package com.chazweimer.spacexworks.stand;

/** Locked link rule: a controller is placed within 64 blocks of the stand it was linked to. */
public final class ControllerLink {
    private ControllerLink() {}

    public static final int MAX_DISTANCE = 64;

    public static boolean inRange(int sx, int sy, int sz, int cx, int cy, int cz) {
        long dx = sx - cx;
        long dy = sy - cy;
        long dz = sz - cz;
        return dx * dx + dy * dy + dz * dz <= (long) MAX_DISTANCE * MAX_DISTANCE;
    }
}
