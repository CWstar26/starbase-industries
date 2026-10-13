package com.chazweimer.spacexworks.falcon;

/**
 * The single place for Falcon 9 flight times, in seconds from liftoff (T+0 = countdown reaches zero).
 *
 * APPROXIMATE DEFAULTS, PENDING CHAZ'S QUESTION 14. Values follow a typical return-to-launch-site
 * Falcon 9 booster flight from general knowledge and have not been checked against a specific webcast.
 * Change them here only; nothing else hard-codes a flight time.
 */
public final class FlightTimeline {
    private FlightTimeline() {}

    public static final int TICKS_PER_SECOND = 20;

    /** Approximate default (question 14): maximum aerodynamic pressure. */
    public static final int MAX_Q = 72;
    /** Approximate default (question 14): main engine cutoff, a few seconds before separation. */
    public static final int MECO = 157;
    /** Approximate default (question 14): stage separation. */
    public static final int STAGE_SEP = 160;
    /** Approximate default (question 14): boostback burn starts right after separation. */
    public static final int BOOSTBACK_START = 165;
    /** Approximate default (question 14): entry burn. */
    public static final int ENTRY_BURN = 390;
    /** Approximate default (question 14): booster reappears above the pad and starts the visible landing burn. */
    public static final int LANDING_BURN_VISIBLE = 480;

    /** Visible landing burn: the booster starts this many blocks above its landing spot. */
    public static final double LANDING_BURN_HEIGHT = 64.0D;
    /** Visible landing burn length in ticks (6 s), so touchdown is about T+486. */
    public static final int LANDING_BURN_TICKS = 120;
    /** Locked Q42: the landing legs deploy during the last 2 s of the landing burn. */
    public static final int LEG_DEPLOY_TICKS = 2 * TICKS_PER_SECOND;
    /** Leg hinge angle about X: 0 folded, -120 deployed. */
    public static final float LEG_FOLDED = 0.0F;
    public static final float LEG_DEPLOYED = -120.0F;

    /** Leg deploy progress 0..1 after {@code age} ticks of landing burn: 0 until the last 2 s, then linear to 1. */
    public static float legDeploy(int age) {
        int start = LANDING_BURN_TICKS - LEG_DEPLOY_TICKS;
        if (age <= start) {
            return 0.0F;
        }
        return Math.min(1.0F, (age - start) / (float) LEG_DEPLOY_TICKS);
    }

    /** Leg angle for a deploy progress, interpolated between two ticks by {@code partialTick}. */
    public static float legAngle(float previous, float current, float partialTick) {
        float p = previous + (current - previous) * Math.max(0.0F, Math.min(1.0F, partialTick));
        p = Math.max(0.0F, Math.min(1.0F, p));
        return LEG_FOLDED + (LEG_DEPLOYED - LEG_FOLDED) * p;
    }

    /** Off-screen milestones in order. The last one starts the visible landing burn. */
    public enum Milestone {
        MAX_Q(FlightTimeline.MAX_Q, "max_q"),
        MECO(FlightTimeline.MECO, "meco"),
        STAGE_SEP(FlightTimeline.STAGE_SEP, "stage_sep"),
        BOOSTBACK(FlightTimeline.BOOSTBACK_START, "boostback"),
        ENTRY_BURN(FlightTimeline.ENTRY_BURN, "entry_burn"),
        LANDING_BURN(FlightTimeline.LANDING_BURN_VISIBLE, "landing_burn");

        public final int seconds;
        public final String key;

        Milestone(int seconds, String key) {
            this.seconds = seconds;
            this.key = key;
        }

        public long ticks() {
            return (long) seconds * TICKS_PER_SECOND;
        }

        public String messageKey() {
            return "message.spacexworks.milestone." + key;
        }
    }

    /** Test-shortcut speed range. 1 is real time. */
    public static final int MIN_SCALE = 1;
    public static final int MAX_SCALE = 120;

    public static int clampScale(int scale) {
        return Math.max(MIN_SCALE, Math.min(MAX_SCALE, scale));
    }

    /**
     * Flight clock advance for one console tick. {@code gameTicksElapsed} is the game-time gap since the
     * console last ticked (1 normally, larger after its chunk was unloaded), so the clock catches up.
     */
    public static long advance(long flightTicks, long gameTicksElapsed, int scale) {
        if (gameTicksElapsed <= 0) {
            return flightTicks;
        }
        return flightTicks + gameTicksElapsed * clampScale(scale);
    }

    /** Index of the first milestone not yet reached at {@code flightTicks}; {@code values().length} if all passed. */
    public static int reachedCount(long flightTicks) {
        int n = 0;
        for (Milestone m : Milestone.values()) {
            if (flightTicks >= m.ticks()) {
                n++;
            }
        }
        return n;
    }

    /** Whole seconds since liftoff. */
    public static int seconds(long flightTicks) {
        return (int) Math.min(Integer.MAX_VALUE, Math.max(0L, flightTicks) / TICKS_PER_SECOND);
    }

    /** T+m:ss label. */
    public static String clock(int seconds) {
        return String.format("T+%d:%02d", seconds / 60, seconds % 60);
    }

    /** Landing-burn start speed (blocks/tick) so a constant deceleration stops exactly at the spot. */
    public static double landingStartSpeed() {
        return 2.0D * LANDING_BURN_HEIGHT / LANDING_BURN_TICKS;
    }

    public static double landingDecel() {
        return landingStartSpeed() / LANDING_BURN_TICKS;
    }

    /** Height above the spot after {@code age} ticks of landing burn. */
    public static double landingHeight(int age) {
        int t = Math.max(0, Math.min(age, LANDING_BURN_TICKS));
        double v0 = landingStartSpeed();
        return Math.max(0.0D, LANDING_BURN_HEIGHT - (v0 * t - 0.5D * landingDecel() * t * t));
    }
}
