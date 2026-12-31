package com.chazweimer.spacexworks.fueling;

/**
 * Pure fueling-sequence rules (no Minecraft classes), so unit tests can cover every step and scrub.
 *
 * <p>Locked (Chaz, Dec 30): purge 20 s, chilldown 30 s, propellant load ~120 s, engine chill 10 s, then the existing
 * launch checklist and 10 s countdown. Scrubs (temperature, flow, pressure, LN2 shortage, propellant shortage) stop
 * the count and keep propellant loaded. Propellant loaded more than 10 minutes drops one grade.
 */
public final class FuelingSequence {
    private FuelingSequence() {}

    public enum Step {
        IDLE, PURGE, CHILLDOWN, LOAD, ENGINE_CHILL, READY;

        public boolean active() {
            return this == PURGE || this == CHILLDOWN || this == LOAD || this == ENGINE_CHILL;
        }

        public int lengthTicks() {
            return switch (this) {
                case PURGE -> Phase2Tuning.PURGE_TICKS;
                case CHILLDOWN -> Phase2Tuning.CHILLDOWN_TICKS;
                case LOAD -> Phase2Tuning.LOAD_TICKS;
                case ENGINE_CHILL -> Phase2Tuning.ENGINE_CHILL_TICKS;
                default -> 0;
            };
        }

        public Step next() {
            return switch (this) {
                case IDLE -> PURGE;
                case PURGE -> CHILLDOWN;
                case CHILLDOWN -> LOAD;
                case LOAD -> ENGINE_CHILL;
                case ENGINE_CHILL -> READY;
                case READY -> READY;
            };
        }

        public String label() {
            return switch (this) {
                case IDLE -> "idle";
                case PURGE -> "Purge";
                case CHILLDOWN -> "Chilldown";
                case LOAD -> "Propellant load";
                case ENGINE_CHILL -> "Engine chill";
                case READY -> "Loaded";
            };
        }
    }

    public enum Scrub {
        NONE, TEMPERATURE, FLOW, PRESSURE, LN2_SHORTAGE, PROPELLANT_SHORTAGE;

        public String label() {
            return switch (this) {
                case NONE -> "";
                case TEMPERATURE -> "temperature";
                case FLOW -> "flow";
                case PRESSURE -> "pressure";
                case LN2_SHORTAGE -> "LN2 shortage";
                case PROPELLANT_SHORTAGE -> "propellant shortage";
            };
        }
    }

    /** The countdown may only start once the fueling sequence has finished engine chill. */
    public static boolean countdownAllowed(Step step) {
        return step == Step.READY;
    }

    /** Seconds left in the current step, rounded up. */
    public static int secondsLeft(Step step, int ticksInStep) {
        int left = Math.max(0, step.lengthTicks() - ticksInStep);
        return (left + 19) / 20;
    }

    /**
     * Paced load: mB that should be aboard by the end of tick {@code ticksInStep} (1-based), for a rocket that
     * needed {@code needAtStart} mB when the load step began (or resumed).
     */
    public static int pacedTarget(int needAtStart, int ticksInStep) {
        if (needAtStart <= 0) return 0;
        long t = Math.max(0, Math.min(Phase2Tuning.LOAD_TICKS, ticksInStep));
        return (int) Math.min(needAtStart, (needAtStart * t + Phase2Tuning.LOAD_TICKS - 1) / Phase2Tuning.LOAD_TICKS);
    }

    /** LN2 owed by the end of tick {@code ticksInStep} of a step that uses {@code total} mB, drawn evenly. */
    public static int ln2Owed(int total, int ticksInStep, int stepTicks) {
        long t = Math.max(0, Math.min(stepTicks, ticksInStep));
        return (int) ((total * t + stepTicks - 1) / stepTicks);
    }

    /** Subcooling LN2 for {@code propellantMb}: 1 mB LN2 per 10 mB propellant, rounded up. */
    public static int subcoolLn2(int propellantMb) {
        if (propellantMb <= 0) return 0;
        return (propellantMb * Phase2Tuning.SUBCOOL_LN2_MB + Phase2Tuning.SUBCOOL_PROPELLANT_MB - 1)
                / Phase2Tuning.SUBCOOL_PROPELLANT_MB;
    }

    /** Warming: loaded more than 10 minutes ago and not yet dropped. */
    public static boolean warmed(long loadedAt, long now, boolean alreadyDropped) {
        return !alreadyDropped && loadedAt >= 0 && now - loadedAt > Phase2Tuning.WARM_TICKS;
    }

    /** One grade down: LATE -> MID -> EARLY; EARLY stays EARLY. Null stays null. */
    public static <T extends Enum<T>> T dropGrade(T tier, T[] values) {
        if (tier == null) return null;
        int o = tier.ordinal();
        return o <= 0 ? tier : values[o - 1];
    }
}
