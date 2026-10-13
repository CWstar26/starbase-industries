package com.chazweimer.spacexworks.falcon;

import com.chazweimer.spacexworks.merlin.MerlinRolls;
import com.chazweimer.spacexworks.propellant.PropellantTier;

/**
 * Flight and recovery rolls. Chances are parts per 10,000.
 * Tier bonus is {@code (lowestMultiplierThousandths - 1000) / 100} points added to average efficiency.
 * A successful ascent reports a uniform remaining propellant percent from 5 through 25.
 */
public final class FalconFlightMath {
    public static final int DEGRADED_PARTS = 400;
    public static final int SHUTDOWN_PARTS = 150;
    public static final int FAILURE_PARTS = 50;
    public static final int ORBIT_EFFICIENCY = 80;
    public static final int MAX_FAILED_ENGINES = 2;
    public static final int REASON_EFFICIENCY = 1;
    public static final int REASON_ENGINES = 2;
    public static final int REASON_HARDWARE = 4;

    private FalconFlightMath() {}

    public static int chanceParts(int baseParts, int efficiency) {
        int reduction = Math.max(0, efficiency - 75) * 2;
        return Math.max(0, baseParts - reduction);
    }

    public static boolean hit(int parts, MerlinRolls.Roll roll) {
        return parts > 0 && roll.nextInt(10000) < parts;
    }

    public static int averageEfficiency(int[] efficiency, boolean[] present) {
        int count = 0;
        int sum = 0;
        for (int i = 0; i < efficiency.length; i++) {
            if (present[i]) {
                count++;
                sum += efficiency[i];
            }
        }
        return count == 0 ? 0 : sum / count;
    }

    public static int lowestEfficiency(int[] efficiency, boolean[] present) {
        int lowest = Integer.MAX_VALUE;
        boolean any = false;
        for (int i = 0; i < efficiency.length; i++) {
            if (present[i]) {
                any = true;
                lowest = Math.min(lowest, efficiency[i]);
            }
        }
        return any ? lowest : 0;
    }

    public static boolean recoveryHardware(boolean gridFins, boolean landingLegs) {
        return gridFins && landingLegs;
    }

    public static PropellantTier lowerTier(PropellantTier current, PropellantTier incoming) {
        if (incoming == null) {
            return current;
        }
        if (current == null || incoming.ordinal() < current.ordinal()) {
            return incoming;
        }
        return current;
    }

    public static int tierBonus(PropellantTier lox, PropellantTier rp1) {
        if (lox == null || rp1 == null) {
            return 0;
        }
        int lowest = Math.min(lox.multiplierThousandths(), rp1.multiplierThousandths());
        return (lowest - 1000) / 100;
    }

    public static Simulation simulate(
            int[] efficiency,
            boolean[] present,
            boolean recoveryHardware,
            PropellantTier lox,
            PropellantTier rp1,
            MerlinRolls.Roll roll
    ) {
        int length = efficiency.length;
        boolean[] degraded = new boolean[length];
        boolean[] shutdown = new boolean[length];
        boolean[] failed = new boolean[length];
        int failedCount = 0;
        for (int i = 0; i < length; i++) {
            if (!present[i]) {
                continue;
            }
            degraded[i] = hit(chanceParts(DEGRADED_PARTS, efficiency[i]), roll);
            shutdown[i] = hit(chanceParts(SHUTDOWN_PARTS, efficiency[i]), roll);
            failed[i] = hit(chanceParts(FAILURE_PARTS, efficiency[i]), roll);
            if (failed[i]) {
                failedCount++;
            }
        }
        int average = averageEfficiency(efficiency, present);
        int lowest = lowestEfficiency(efficiency, present);
        int bonus = tierBonus(lox, rp1);
        int reasons = 0;
        if (average + bonus < ORBIT_EFFICIENCY) {
            reasons |= REASON_EFFICIENCY;
        }
        if (failedCount > MAX_FAILED_ENGINES) {
            reasons |= REASON_ENGINES;
        }
        if (!recoveryHardware) {
            reasons |= REASON_HARDWARE;
        }
        boolean orbit = reasons == 0;
        int remaining = orbit ? 5 + roll.nextInt(21) : 0;
        return new Simulation(orbit, reasons, remaining, average, lowest, failedCount, bonus, degraded, shutdown, failed);
    }

    public static int recoveryThreshold(int remainingPercent, int averageEfficiency) {
        int threshold = remainingPercent * 60 + averageEfficiency * 40;
        if (threshold < 0) {
            return 0;
        }
        return Math.min(10000, threshold);
    }

    public static boolean recoverySucceeds(int remainingPercent, int averageEfficiency, MerlinRolls.Roll roll) {
        return roll.nextInt(10000) < recoveryThreshold(remainingPercent, averageEfficiency);
    }

    public static int destroyCount(int presentEngines, MerlinRolls.Roll roll) {
        if (presentEngines <= 0) {
            return 0;
        }
        int percent = 30 + roll.nextInt(31);
        int count = (int) Math.round(presentEngines * (percent / 100.0));
        return Math.min(presentEngines, count);
    }

    public static boolean[] destructionMask(boolean[] present, MerlinRolls.Roll roll) {
        int length = present.length;
        int[] indexes = new int[length];
        int count = 0;
        for (int i = 0; i < length; i++) {
            if (present[i]) {
                indexes[count++] = i;
            }
        }
        int destroy = destroyCount(count, roll);
        for (int i = 0; i < destroy; i++) {
            int swap = i + roll.nextInt(count - i);
            int temp = indexes[i];
            indexes[i] = indexes[swap];
            indexes[swap] = temp;
        }
        boolean[] mask = new boolean[length];
        for (int i = 0; i < destroy; i++) {
            mask[indexes[i]] = true;
        }
        return mask;
    }

    /** Extra landing damage after the normal wear roll. The wear floor does not apply. */
    public static int extraEfficiencyLoss(MerlinRolls.Roll roll) {
        return 5 + roll.nextInt(11);
    }

    public static int applyExtraLoss(int efficiency, MerlinRolls.Roll roll) {
        return Math.max(0, efficiency - extraEfficiencyLoss(roll));
    }

    public record Simulation(
            boolean orbit,
            int reasons,
            int remainingPercent,
            int average,
            int lowest,
            int failedCount,
            int tierBonus,
            boolean[] degraded,
            boolean[] earlyShutdown,
            boolean[] failed
    ) {}
}
