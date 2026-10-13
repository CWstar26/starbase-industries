package com.chazweimer.spacexworks.stand;

/** Locked controller test programs (question 1) and the 30-second rule (question 2). */
public final class TestProgram {
    private TestProgram() {}

    public static final int MIN_DURATION = 5;
    public static final int MAX_DURATION = 60;
    public static final int MIN_THROTTLE = 40;
    public static final int MAX_THROTTLE = 100;
    /** Tests at least this long apply the existing efficiency roll and count as passed. */
    public static final int ROLL_MIN_SECONDS = 30;

    /**
     * Propellant per engine per second at 100% throttle (question 17, locked by Chaz).
     * Derivation: 377,300 mB stage 1 / (9 engines x 157 s to MECO) = 267 mB/s.
     * Draw is 267 x throttle per second; split about 62% LOX / 38% RP-1 (the stage 1 tank split).
     */
    public static final int PROPELLANT_MB_PER_SECOND = 267;
    /** LOX share of the draw, percent (question 17). RP-1 is the remainder. */
    public static final int LOX_PERCENT = 62;

    public enum Preset {
        IGNITION(10, 100, 100),
        ACCEPTANCE(30, 100, 100),
        SWEEP(20, 60, 100);

        public final int seconds;
        public final int throttleStart;
        public final int throttleEnd;

        Preset(int seconds, int throttleStart, int throttleEnd) {
            this.seconds = seconds;
            this.throttleStart = throttleStart;
            this.throttleEnd = throttleEnd;
        }
    }

    public static int clampDuration(int seconds) {
        return Math.max(MIN_DURATION, Math.min(MAX_DURATION, seconds));
    }

    public static int clampThrottle(int percent) {
        return Math.max(MIN_THROTTLE, Math.min(MAX_THROTTLE, percent));
    }

    public static boolean appliesRoll(int seconds) {
        return seconds >= ROLL_MIN_SECONDS;
    }

    /** Throttle at {@code elapsedTicks} of a {@code seconds}-long test, ramping linearly from start to end. */
    public static int throttleAt(int seconds, int start, int end, long elapsedTicks) {
        long total = (long) seconds * 20L;
        if (total <= 0 || start == end) {
            return end;
        }
        long t = Math.max(0L, Math.min(total, elapsedTicks));
        return (int) Math.round(start + (end - start) * (double) t / total);
    }

    /** Total propellant for a whole test at 100% throttle. */
    public static int propellantFor(int seconds) {
        return propellantFor(seconds, 100, 100);
    }

    /** Total propellant for a whole test ramping linearly from {@code start}% to {@code end}% throttle. */
    public static int propellantFor(int seconds, int start, int end) {
        return propellantDrawnBy(seconds, start, end, (long) seconds * 20L);
    }

    /**
     * Cumulative propellant drawn after {@code elapsedTicks}: 267 x throttle integrated over time.
     * The controller draws the difference each tick, so the test draws as it runs.
     */
    public static int propellantDrawnBy(int seconds, int start, int end, long elapsedTicks) {
        long total = (long) seconds * 20L;
        if (total <= 0) {
            return 0;
        }
        double s = Math.max(0L, Math.min(total, elapsedTicks)) / 20.0D;
        double throttleSeconds = s * start + (end - start) * s * s / (2.0D * seconds); // percent x seconds
        return (int) Math.round(PROPELLANT_MB_PER_SECOND * throttleSeconds / 100.0D);
    }

    /** LOX part of a propellant amount (about 62%). */
    public static int loxPart(int mB) {
        return (int) Math.round(mB * LOX_PERCENT / 100.0D);
    }

    /** RP-1 part of a propellant amount (about 38%). */
    public static int rp1Part(int mB) {
        return mB - loxPart(mB);
    }

    /** Slider position (0..range) to value. */
    public static int sliderValue(int min, int max, int pos, int range) {
        if (range <= 0) {
            return min;
        }
        int p = Math.max(0, Math.min(range, pos));
        return min + Math.round((max - min) * (float) p / range);
    }

    public static int sliderPos(int min, int max, int value, int range) {
        if (max <= min) {
            return 0;
        }
        return Math.round((Math.max(min, Math.min(max, value)) - min) * (float) range / (max - min));
    }
}
