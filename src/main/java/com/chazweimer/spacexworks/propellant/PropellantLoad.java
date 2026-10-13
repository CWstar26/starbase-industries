package com.chazweimer.spacexworks.propellant;

/**
 * Full Falcon 9 load for both stages, converted from published tank masses.
 *
 * <p>Masses are the Falcon 9 Block 5 figures cited on the vehicle's specification table:
 * stage 1 is 287,400 kg LOX and 123,500 kg RP-1, stage 2 is 75,200 kg LOX and 32,300 kg RP-1.
 * Combined oxidizer-to-fuel mass ratio is 362,600 / 155,800 = 2.327, inside the 2.3–2.4 band.
 * Volume uses 1,141 kg/m³ for LOX and 810 kg/m³ for RP-1. The four tank volumes are scaled
 * so they sum to {@link #TOTAL_MB}, with leftover millibuckets given to the largest remainders.
 */
public final class PropellantLoad {
    public static final int TOTAL_MB = 476_000;
    public static final int LOX_DENSITY_KG_PER_M3 = 1_141;
    public static final int RP1_DENSITY_KG_PER_M3 = 810;

    public static final int STAGE1_LOX_KG = 287_400;
    public static final int STAGE1_RP1_KG = 123_500;
    public static final int STAGE2_LOX_KG = 75_200;
    public static final int STAGE2_RP1_KG = 32_300;

    public static final int STAGE1_LOX_MB;
    public static final int STAGE1_RP1_MB;
    public static final int STAGE2_LOX_MB;
    public static final int STAGE2_RP1_MB;

    static {
        int[] split = largestRemainder(new long[] {
                (long) STAGE1_LOX_KG * RP1_DENSITY_KG_PER_M3,
                (long) STAGE1_RP1_KG * LOX_DENSITY_KG_PER_M3,
                (long) STAGE2_LOX_KG * RP1_DENSITY_KG_PER_M3,
                (long) STAGE2_RP1_KG * LOX_DENSITY_KG_PER_M3
        }, TOTAL_MB);
        STAGE1_LOX_MB = split[0];
        STAGE1_RP1_MB = split[1];
        STAGE2_LOX_MB = split[2];
        STAGE2_RP1_MB = split[3];
    }

    private PropellantLoad() {}

    public static int loxMb() {
        return STAGE1_LOX_MB + STAGE2_LOX_MB;
    }

    public static int rp1Mb() {
        return STAGE1_RP1_MB + STAGE2_RP1_MB;
    }

    public static int stage1Mb() {
        return STAGE1_LOX_MB + STAGE1_RP1_MB;
    }

    public static int stage2Mb() {
        return STAGE2_LOX_MB + STAGE2_RP1_MB;
    }

    static int[] largestRemainder(long[] weights, int total) {
        long sum = 0L;
        for (long weight : weights) {
            sum += weight;
        }
        int[] base = new int[weights.length];
        long[] remainder = new long[weights.length];
        int assigned = 0;
        for (int i = 0; i < weights.length; i++) {
            long product = weights[i] * total;
            base[i] = (int) (product / sum);
            remainder[i] = product % sum;
            assigned += base[i];
        }
        int left = total - assigned;
        while (left > 0) {
            int best = 0;
            for (int i = 1; i < weights.length; i++) {
                if (remainder[i] > remainder[best]) {
                    best = i;
                }
            }
            base[best]++;
            remainder[best] = -1L;
            left--;
        }
        return base;
    }
}
