package com.chazweimer.spacexworks.gigabay;

/** Pure Giga Bay math (no Minecraft classes) so it can be unit tested. */
public final class GigaBayMath {
    public static final int WIDTH = 9;
    public static final int HEIGHT = 18;
    /** Fixed Giga Bay energy buffer: 5,000,000 RF (Chaz direction #2). */
    public static final int BUFFER_CAPACITY = 5_000_000;

    public enum Zone { EDGE, FLOOR_ROOF, WALL, INSIDE }

    private GigaBayMath() {}

    /** Classify local coordinates (0..8, 0..17, 0..8). */
    public static Zone classify(int x, int y, int z) {
        boolean bx = x == 0 || x == WIDTH - 1;
        boolean by = y == 0 || y == HEIGHT - 1;
        boolean bz = z == 0 || z == WIDTH - 1;
        int faces = (bx ? 1 : 0) + (by ? 1 : 0) + (bz ? 1 : 0);
        if (faces >= 2) return Zone.EDGE;
        if (faces == 0) return Zone.INSIDE;
        return by ? Zone.FLOOR_ROOF : Zone.WALL;
    }

    /** Spreads energy evenly so the total over all ticks is exactly {@code energy}. */
    public static int energyForTick(int energy, int time, int tick) {
        long t = Math.max(1, time);
        return (int) (energy * (long) (tick + 1) / t - energy * (long) tick / t);
    }

    /** Team-approved serial format: per-world counter B1001, B1002, ... (number 1 = B1001). */
    public static String serial(int number) {
        return "B" + (1000 + number);
    }
}
