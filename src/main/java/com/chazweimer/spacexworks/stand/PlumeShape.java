package com.chazweimer.spacexworks.stand;

/**
 * A5: pure geometry of the horizontal stand's test-fire plume (per art/A5_WIRING.md). Block-local units, with the
 * stand's FACING rotated to north, so the plume runs along -Z from the nozzle exit. Visual only: no test rule here.
 */
public final class PlumeShape {
    private PlumeShape() {}

    /** Nozzle exit, block-local: centre x 0.5, y 10 px, z -8 px (half a block past the north face). */
    public static final double NOZZLE_X = 0.5;
    public static final double NOZZLE_Y = 10.0 / 16.0;
    public static final double NOZZLE_Z = -0.5;
    /** Full-throttle length and widths, blocks. */
    public static final double LENGTH = 2.5;
    public static final double WIDTH_AT_NOZZLE = 0.9;
    public static final double WIDTH_AT_END = 1.5;
    /** Visual scale at the lowest and highest test throttle. */
    public static final double MIN_SCALE = 0.6;
    public static final double MAX_SCALE = 1.0;
    /** Per-tick length flicker, fraction. */
    public static final double JITTER = 0.05;

    /** Visual scale 0.6-1.0 for a throttle percent across the controller's 40-100 % range (clamped). */
    public static double scale(int throttlePercent) {
        int t = TestProgram.clampThrottle(throttlePercent);
        double f = (t - TestProgram.MIN_THROTTLE) / (double) (TestProgram.MAX_THROTTLE - TestProgram.MIN_THROTTLE);
        return MIN_SCALE + (MAX_SCALE - MIN_SCALE) * f;
    }

    /** Deterministic flicker in [-JITTER, +JITTER] from the game time. */
    public static double jitter(double time) {
        return JITTER * Math.sin(time * 2.3) * Math.cos(time * 0.7);
    }

    /** Plume length in blocks at this throttle and time. */
    public static double length(int throttlePercent, double time) {
        return LENGTH * scale(throttlePercent) * (1.0 + jitter(time));
    }

    /** Half width at the nozzle and at the far end, blocks. */
    public static double halfWidthAtNozzle(int throttlePercent) {
        return WIDTH_AT_NOZZLE * 0.5 * scale(throttlePercent);
    }

    public static double halfWidthAtEnd(int throttlePercent) {
        return WIDTH_AT_END * 0.5 * scale(throttlePercent);
    }

    /** Rotation about +Y (degrees, JOML convention) that turns the north-pointing layout to {@code facingYRot}
     *  (Direction.toYRot: south 0, west 90, north 180, east 270). */
    public static float yRotation(float facingYRot) {
        return 180.0F - facingYRot;
    }
}
