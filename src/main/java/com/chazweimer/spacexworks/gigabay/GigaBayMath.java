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

    /** Full-power draw per tick: the recipe's RF spread over its ticks (3,000,000 / 1,200 = 2,500), rounded up. */
    public static int fullRate(int energy, int time) {
        if (energy <= 0) return 0;
        long t = Math.max(1, time);
        return (int) ((energy + t - 1) / t);
    }

    /**
     * Throttle (Chaz lock): RF taken this tick = min(available, full rate, RF still owed). Progress is the RF
     * spent so far, so a short tick advances by taken / full rate of a tick and nothing is ever lost.
     */
    public static int throttleTake(int available, int energy, int time, int spent) {
        return Math.max(0, Math.min(Math.min(available, fullRate(energy, time)), energy - spent));
    }

    /** Progress in full-power ticks for display (arrow, percent): spent * time / energy. */
    public static int progressTicks(int spent, int energy, int time) {
        if (energy <= 0) return 0;
        return (int) Math.min(time, (long) spent * time / energy);
    }

    /** Team-approved serial format: per-world counter B1001, B1002, ... (number 1 = B1001). */
    public static String serial(int number) {
        return "B" + (1000 + number);
    }

    /** Q37: a port insert goes to the refurbish slot when it is a worn engine (has flown) and the slot is empty. */
    public static boolean steerToRefurbish(boolean engineWithStats, int flightCount, boolean refurbishSlotEmpty) {
        return engineWithStats && flightCount > 0 && refurbishSlotEmpty;
    }

    /**
     * Recipe priority: when several bay recipes match (extra items never block a match), the one with the most
     * ingredients wins. {@code weights} are total ingredient counts; ties keep the first. -1 when empty.
     */
    public static int mostIngredients(int[] weights) {
        int best = -1;
        for (int i = 0; i < weights.length; i++) {
            if (best < 0 || weights[i] > weights[best]) {
                best = i;
            }
        }
        return best;
    }
}
