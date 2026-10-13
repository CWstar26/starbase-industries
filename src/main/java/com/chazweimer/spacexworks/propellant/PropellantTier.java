package com.chazweimer.spacexworks.propellant;

import java.util.Locale;

/**
 * Locked tier stats. Boil-off numerators are parts of {@link BoilOffMath#DENOMINATOR}
 * removed from the current amount at each 5-minute check, which is the hourly rate divided by 12.
 */
public enum PropellantTier {
    EARLY(85, 1_000, 32, "8"),
    MID(95, 1_120, 12, "3"),
    LATE(100, 1_220, 2, "0.5");

    private final int yieldPercent;
    private final int multiplierThousandths;
    private final int boilNumerator;
    private final String boilOffPercentPerHour;

    PropellantTier(int yieldPercent, int multiplierThousandths, int boilNumerator, String boilOffPercentPerHour) {
        this.yieldPercent = yieldPercent;
        this.multiplierThousandths = multiplierThousandths;
        this.boilNumerator = boilNumerator;
        this.boilOffPercentPerHour = boilOffPercentPerHour;
    }

    public int yieldPercent() {
        return yieldPercent;
    }

    /** 1.00×, 1.12×, and 1.22× stored as thousandths so later systems can stay on integers. */
    public int multiplierThousandths() {
        return multiplierThousandths;
    }

    public String multiplierText() {
        return String.format(Locale.ROOT, "%.2f", multiplierThousandths / 1000.0);
    }

    public int boilNumerator() {
        return boilNumerator;
    }

    public int insulatedNumerator() {
        return boilNumerator / 2;
    }

    public String boilOffPercentPerHour() {
        return boilOffPercentPerHour;
    }
}
