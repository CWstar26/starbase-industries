package com.chazweimer.spacexworks.stand;

/**
 * Splits a propellant draw between LOX and RP-1 (Q4 locked: stand draws from its own tank and connected tanks).
 * Aims for about {@link TestProgram#LOX_PERCENT}% LOX when both are available, but the split is not enforced:
 * any shortfall in one fluid is made up from the other.
 */
public final class PropellantDraw {
    public final int lox;
    public final int rp1;

    private PropellantDraw(int lox, int rp1) {
        this.lox = lox;
        this.rp1 = rp1;
    }

    /** @return the planned split, or null when the two fluids together hold less than {@code mB}. */
    public static PropellantDraw plan(int mB, long availableLox, long availableRp1) {
        if (mB <= 0) {
            return new PropellantDraw(0, 0);
        }
        long aLox = Math.max(0L, availableLox);
        long aRp1 = Math.max(0L, availableRp1);
        if (aLox + aRp1 < mB) {
            return null;
        }
        int lox = (int) Math.min(aLox, TestProgram.loxPart(mB));
        int rp1 = (int) Math.min(aRp1, mB - lox);
        lox = mB - rp1; // top up from LOX if RP-1 was short
        return new PropellantDraw(lox, rp1);
    }
}
