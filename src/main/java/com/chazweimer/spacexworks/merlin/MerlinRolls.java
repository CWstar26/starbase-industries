package com.chazweimer.spacexworks.merlin;

/**
 * Fresh-test and refurbishment efficiency rolls.
 * Bands are inclusive. A value below 75 is still grade Poor.
 */
public final class MerlinRolls {
    public static final int MIN_EFFICIENCY = 50;
    public static final int MAX_EFFICIENCY = 100;

    @FunctionalInterface
    public interface Roll {
        int nextInt(int bound);
    }

    private MerlinRolls() {}

    public static int rollFreshEfficiency(Roll roll) {
        int band = roll.nextInt(100);
        if (band < 15) {
            return 75 + roll.nextInt(10);
        }
        if (band < 65) {
            return 85 + roll.nextInt(8);
        }
        if (band < 90) {
            return 93 + roll.nextInt(5);
        }
        return 98 + roll.nextInt(3);
    }

    public static int rollRefurbEfficiency(int oldEfficiency, Roll roll) {
        int rolled = rollFreshEfficiency(roll);
        return Math.min(MAX_EFFICIENCY, Math.max(rolled, oldEfficiency + 5));
    }

    public static String gradeName(int efficiency) {
        if (efficiency >= 98) {
            return "Excellent";
        }
        if (efficiency >= 93) {
            return "Good";
        }
        if (efficiency >= 85) {
            return "Standard";
        }
        return "Poor";
    }
}
