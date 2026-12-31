package com.chazweimer.spacexworks.starship;

/**
 * Phase 4 Starship numbers.
 *
 * <p>Locked (Chaz, Dec 30): 33 Raptors on Super Heavy, 6 on the ship; full stack about 6,400,000 mB
 * (booster about 4,500,000, ship about 1,900,000); launch 10,000,000 RF; scale 0.81 blocks/m:
 * Super Heavy 59 blocks, ship 42 blocks, stack 101 blocks, 7 blocks wide.
 *
 * <p>My choice, not locked: the CH4/LOX split. Raptor mixture ratio about 3.6 kg LOX per kg CH4, with the
 * subcooled densities from Chaz's propellant-loading reference (LOX 1,233 kg/m3, CH4 451 kg/m3), gives
 * about 56.84% LOX and 43.16% CH4 by volume.
 */
public final class StarshipSpec {
    private StarshipSpec() {}

    /**
     * THE scale constant. Was 0.81 blocks/m (Dec 30, 7:13 AM). Chaz locked 1:1 at 8:13 PM Dec 30: 9 wide, booster 72, ship 52, stack 124. Earlier tower design uses
     * 1 block = 1 m; if he switches, change only this line to 1.0: 9 wide, booster 72, ship 52, stack 124.
     */
    public static final double BLOCKS_PER_METER = 1.0;
    public static final double DIAMETER_M = 9.0;
    public static final double BOOSTER_HEIGHT_M = 72.3;
    public static final double SHIP_HEIGHT_M = 52.1;

    public static final int WIDTH = (int) Math.round(DIAMETER_M * BLOCKS_PER_METER);
    public static final int BOOSTER_HEIGHT = (int) Math.round(BOOSTER_HEIGHT_M * BLOCKS_PER_METER);
    public static final int SHIP_HEIGHT = (int) Math.round(SHIP_HEIGHT_M * BLOCKS_PER_METER);
    public static final int STACK_HEIGHT = BOOSTER_HEIGHT + SHIP_HEIGHT;

    public static final int BOOSTER_ENGINES = 33;
    public static final int SHIP_ENGINES = 6;

    public static final int BOOSTER_PROPELLANT_MB = 4_500_000;
    public static final int SHIP_PROPELLANT_MB = 1_900_000;
    public static final int STACK_PROPELLANT_MB = BOOSTER_PROPELLANT_MB + SHIP_PROPELLANT_MB;

    public static final int MIX_LOX_KG_PER_10 = 36;
    public static final int LOX_DENSITY = 1233;
    public static final int CH4_DENSITY = 451;

    public static final int LAUNCH_RF = 10_000_000;

    /** LOX share of a propellant volume, by the ratio above. */
    public static int loxShare(int totalMb) {
        double loxVol = (MIX_LOX_KG_PER_10 / 10.0) / LOX_DENSITY;
        double ch4Vol = 1.0 / CH4_DENSITY;
        return (int) Math.round(totalMb * loxVol / (loxVol + ch4Vol));
    }

    public static int ch4Share(int totalMb) {
        return totalMb - loxShare(totalMb);
    }

    public static int enginesFor(boolean ship) {
        return ship ? SHIP_ENGINES : BOOSTER_ENGINES;
    }

    public static int propellantFor(boolean ship) {
        return ship ? SHIP_PROPELLANT_MB : BOOSTER_PROPELLANT_MB;
    }
}
