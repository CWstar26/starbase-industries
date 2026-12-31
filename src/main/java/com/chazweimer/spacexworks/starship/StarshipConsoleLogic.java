package com.chazweimer.spacexworks.starship;

import com.chazweimer.spacexworks.fueling.FuelingSequence;

/**
 * Pure display logic for the Starship launch console screen: sequence checklist states, the T-minus clock,
 * easing and frame-rate independent smoothing. No Minecraft client classes, so it is unit tested directly.
 */
public final class StarshipConsoleLogic {
    private StarshipConsoleLogic() {}

    public enum Light { PENDING, ACTIVE, DONE, SCRUB }

    /** Checklist rows, in order. The first four are the fueling steps; the last is the 10 s launch countdown. */
    public static final String[] ROWS = {"Purge", "Chilldown", "Prop. load", "Engine chill", "Countdown"};
    public static final int[] ROW_SECONDS = {20, 30, 120, 10, 10};

    public static final int STEP_IDLE = 0;
    public static final int STEP_PURGE = 1;
    public static final int STEP_CHILLDOWN = 2;
    public static final int STEP_LOAD = 3;
    public static final int STEP_ENGINE_CHILL = 4;
    public static final int STEP_READY = 5;

    /**
     * State of checklist row {@code row}.
     *
     * @param step        fueling step ordinal (0 idle .. 5 ready)
     * @param scrubStep   step ordinal that was running when the last scrub happened, or 0 if none
     * @param countdown   launch countdown ticks left, or -1 when no countdown runs
     * @param inFlight    a Starship flight from this pad is in the air
     */
    public static Light rowState(int row, int step, int scrubStep, int countdown, boolean inFlight) {
        if (row < 0 || row >= ROWS.length) throw new IllegalArgumentException("row " + row);
        if (row == 4) {
            if (inFlight) return Light.DONE;
            if (countdown >= 0) return Light.ACTIVE;
            return Light.PENDING;
        }
        int rowStep = row + 1; // PURGE..ENGINE_CHILL
        if (inFlight) return Light.DONE;
        if (step == STEP_READY || countdown >= 0) return Light.DONE;
        if (step == STEP_IDLE) {
            if (scrubStep >= STEP_PURGE && scrubStep <= STEP_ENGINE_CHILL) {
                if (rowStep < scrubStep) return Light.DONE;
                if (rowStep == scrubStep) return Light.SCRUB;
            }
            return Light.PENDING;
        }
        if (rowStep < step) return Light.DONE;
        if (rowStep == step) return Light.ACTIVE;
        return Light.PENDING;
    }

    /** Progress 0..1 through a checklist row, for the active row's small progress bar. */
    public static float rowProgress(int row, int step, int ticksInStep, int countdown) {
        if (row == 4) {
            if (countdown < 0) return 0f;
            return clamp01(1f - countdown / 200f);
        }
        if (step != row + 1) return step == STEP_READY || step > row + 1 ? 1f : 0f;
        int len = FuelingSequence.Step.values()[step].lengthTicks();
        return len <= 0 ? 0f : clamp01(ticksInStep / (float) len);
    }

    /**
     * Seconds shown on the T-minus clock. During the countdown it is the countdown itself; while fueling runs it is
     * the time left in the running step plus every later step, plus the 10 s countdown. -1 when nothing runs.
     */
    public static int tMinusSeconds(int step, int ticksInStep, int countdown) {
        if (countdown >= 0) return (countdown + 19) / 20;
        if (step < STEP_PURGE || step > STEP_ENGINE_CHILL) return -1;
        int left = Math.max(0, FuelingSequence.Step.values()[step].lengthTicks() - ticksInStep);
        int secs = (left + 19) / 20;
        for (int s = step + 1; s <= STEP_ENGINE_CHILL; s++) {
            secs += FuelingSequence.Step.values()[s].lengthTicks() / 20;
        }
        return secs + 10;
    }

    /** "T-MM:SS" for a seconds value, or "T--:--" when negative. */
    public static String clock(int seconds) {
        if (seconds < 0) return "T--:--";
        return String.format(java.util.Locale.ROOT, "T-%02d:%02d", seconds / 60, seconds % 60);
    }

    public static float clamp01(float v) {
        return v < 0f ? 0f : v > 1f ? 1f : v;
    }

    public static float easeOutCubic(float t) {
        t = clamp01(t);
        float u = 1f - t;
        return 1f - u * u * u;
    }

    public static float easeInOutQuad(float t) {
        t = clamp01(t);
        return t < 0.5f ? 2f * t * t : 1f - (float) Math.pow(-2f * t + 2f, 2f) / 2f;
    }

    /** Moves {@code value} toward {@code target} with exponential smoothing; {@code dt} in seconds, {@code k} rate. */
    public static float approach(float value, float target, float dt, float k) {
        if (dt <= 0f) return value;
        float a = 1f - (float) Math.exp(-dt * k);
        return value + (target - value) * a;
    }

    /** Staggered fade-in progress for panel {@code index}: starts {@code stagger} s after {@code start}, lasts {@code dur} s. */
    public static float staggered(float seconds, int index, float start, float stagger, float dur) {
        return easeOutCubic((seconds - start - index * stagger) / dur);
    }

    /** Percent 0..100 of {@code value} of {@code max}. */
    public static int percent(long value, long max) {
        if (max <= 0) return 0;
        return (int) Math.max(0, Math.min(100, Math.round(value * 100.0 / max)));
    }

    public static int scrubCode(String reason) {
        if (reason == null || reason.isEmpty()) return 0;
        return switch (reason) {
            case "temperature" -> 1;
            case "flow" -> 2;
            case "pressure" -> 3;
            case "LN2 shortage" -> 4;
            case "propellant shortage" -> 5;
            default -> 6;
        };
    }

    public static String scrubLabel(int code) {
        return switch (code) {
            case 0 -> "";
            case 1 -> "temperature";
            case 2 -> "flow";
            case 3 -> "pressure";
            case 4 -> "LN2 shortage";
            case 5 -> "propellant shortage";
            default -> "scrub";
        };
    }
}
