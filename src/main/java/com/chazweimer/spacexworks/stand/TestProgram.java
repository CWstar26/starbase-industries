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
     * TODO(Chaz): tests burn LOX and RP-1 (question 4, yes) but the RATE IS NOT LOCKED.
     * Kept at 0 so tests are not blocked on propellant; set the locked mB/second here once decided.
     */
    public static final int PROPELLANT_MB_PER_SECOND = 0;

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

    /** Propellant per test at the (unlocked) rate. */
    public static int propellantFor(int seconds) {
        return PROPELLANT_MB_PER_SECOND * seconds;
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
