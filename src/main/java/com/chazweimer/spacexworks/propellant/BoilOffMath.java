package com.chazweimer.spacexworks.propellant;

/**
 * One boil-off check removes {@code (amount * numerator + remainder) / 4800} mB.
 * 4800 is the common denominator of the tier rates over a 5-minute slice of an hour.
 */
public final class BoilOffMath {
    public static final int DENOMINATOR = 4_800;
    /** 5 minutes at 20 ticks per second. Uses game ticks, so a lagging server does not speed it up. */
    public static final int TICKS_PER_CHECK = 20 * 60 * 5;
    public static final int SCAN_INTERVAL_TICKS = 10;
    public static final int CHUNKS_PER_SCAN = 4;

    public record Step(int drained, int remainder) {}

    private BoilOffMath() {}

    public static Step step(int amount, int remainder, int numerator) {
        if (amount <= 0 || numerator <= 0) {
            return new Step(0, 0);
        }
        int safeRemainder = Math.max(0, remainder);
        long scaled = (long) amount * numerator + safeRemainder;
        long drained = scaled / DENOMINATOR;
        if (drained > amount) {
            drained = amount;
        }
        int nextRemainder = drained == amount ? 0 : (int) (scaled % DENOMINATOR);
        return new Step((int) drained, nextRemainder);
    }
}
