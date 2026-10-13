package com.chazweimer.spacexworks.falcon;

import com.chazweimer.spacexworks.merlin.MerlinRolls;
import com.chazweimer.spacexworks.stand.PropellantDraw;
import org.jetbrains.annotations.Nullable;

/**
 * Locked Q40/Q41: static fire is 5 s on the 9 sea-level engines, burns 12,015 mB (62/38 LOX/RP-1), uses one TEA-TEB,
 * and is not a flight (no flight count, no wear). It runs the locked per-engine failure check
 * ({@code FalconFlightMath.hit(chanceParts(FAILURE_PARTS, eff))}); a failed engine fails outright and scrubs.
 */
public final class StaticFire {
    private StaticFire() {}

    public static final int SECONDS = 5;
    public static final int TICKS = SECONDS * FlightTimeline.TICKS_PER_SECOND;
    public static final int PROPELLANT_MB = 12_015;
    public static final int ENGINES = 9;

    /** Failure decision (tests can force it). Returns failed positions (length 10) or null. */
    @FunctionalInterface
    public interface FailureCheck {
        @Nullable
        boolean[] failed(int[] efficiency, boolean[] present, MerlinRolls.Roll roll);
    }

    public static final FailureCheck LOCKED_CHECK = StaticFire::failedEngines;
    private static FailureCheck check = LOCKED_CHECK;

    public static FailureCheck check() {
        return check;
    }

    /** Null restores the locked check. */
    public static void setCheck(@Nullable FailureCheck next) {
        check = next == null ? LOCKED_CHECK : next;
    }

    /** Only the 9 sea-level engines fire; the MVac (slot 9) is never rolled. */
    @Nullable
    public static boolean[] failedEngines(int[] efficiency, boolean[] present, MerlinRolls.Roll roll) {
        boolean[] firing = new boolean[present.length];
        for (int i = 0; i < present.length && i < ENGINES; i++) {
            firing[i] = present[i];
        }
        return HoldDown.failedEngines(efficiency, firing, roll);
    }

    /** The propellant draw, or null if either fluid alone is short of its share. */
    @Nullable
    public static PropellantDraw draw(long lox, long rp1) {
        return PropellantDraw.plan(PROPELLANT_MB, lox, rp1);
    }
}
