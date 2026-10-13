package com.chazweimer.spacexworks.merlin;

/**
 * Post-flight wear. The chance uses {@code flightCount} before it is incremented.
 * A hit subtracts 1, 2, or 3 points and never goes below {@link MerlinRolls#MIN_EFFICIENCY}.
 */
public final class MerlinWear {
    public record Result(int efficiency, int flightCount, boolean wore) {}

    private MerlinWear() {}

    public static int chancePercent(int flightCount) {
        if (flightCount <= 5) {
            return 5;
        }
        if (flightCount <= 15) {
            return 15;
        }
        return 30;
    }

    public static Result apply(int efficiency, int flightCount, MerlinRolls.Roll roll) {
        boolean wore = roll.nextInt(100) < chancePercent(flightCount);
        int next = efficiency;
        if (wore) {
            int loss = 1 + roll.nextInt(3);
            next = Math.max(MerlinRolls.MIN_EFFICIENCY, efficiency - loss);
        }
        return new Result(next, flightCount + 1, wore);
    }
}
