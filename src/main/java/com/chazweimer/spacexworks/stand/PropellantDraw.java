package com.chazweimer.spacexworks.stand;

/**
 * Splits a propellant draw between LOX and RP-1 (locked: both fluids in the {@link TestProgram#LOX_PERCENT}/
 * remainder split; no fluid substitutes for the other).
 */
public final class PropellantDraw {
    public final int lox;
    public final int rp1;

    private PropellantDraw(int lox, int rp1) {
        this.lox = lox;
        this.rp1 = rp1;
    }

    /** @return the exact 62/38 split of {@code mB}, or null unless each fluid alone covers its share. */
    public static PropellantDraw plan(int mB, long availableLox, long availableRp1) {
        if (mB <= 0) {
            return new PropellantDraw(0, 0);
        }
        int lox = TestProgram.loxPart(mB);
        int rp1 = TestProgram.rp1Part(mB);
        if (availableLox < lox || availableRp1 < rp1) {
            return null;
        }
        return new PropellantDraw(lox, rp1);
    }

    /**
     * The part of a running test's draw between {@code drawnBefore} and {@code drawnAfter} total mB, using the
     * split of the running totals so the per-tick pieces add up exactly to the start check's split.
     */
    public static PropellantDraw step(int drawnBefore, int drawnAfter) {
        int before = Math.max(0, drawnBefore);
        int after = Math.max(before, drawnAfter);
        return new PropellantDraw(TestProgram.loxPart(after) - TestProgram.loxPart(before),
                TestProgram.rp1Part(after) - TestProgram.rp1Part(before));
    }
}
