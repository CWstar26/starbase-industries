package com.chazweimer.spacexworks.fueling;

/**
 * Phase 2 (ground fueling / tank farm) numbers in one place.
 * Locked by Chaz, Dec 30, 2026 ("defaults"), unless marked "my choice, not locked".
 */
public final class Phase2Tuning {
    private Phase2Tuning() {}

    // ---- Propellant storage tank (locked: 3x3x4 multiblock, 1,000,000 mB of one fluid) ----
    public static final int TANK_HEIGHT = 4;
    public static final int TANK_CAPACITY_MB = 1_000_000;

    // ---- Fueling pump (locked: 2,000 mB/t at 200 RF/t) ----
    public static final int PUMP_MB_PER_TICK = 2_000;
    public static final int PUMP_RF_PER_TICK = 200;
    /** My choice, not locked: 1,000,000 RF, so one full charge covers a whole 3-minute fueling sequence at 200 RF/t. */
    public static final int PUMP_ENERGY_CAPACITY = 1_000_000;

    // ---- Cryo pipe (locked: carries fluid up to 64 blocks) ----
    public static final int PIPE_RANGE_BLOCKS = 64;

    // ---- LN2 use (locked: purge 5,000 mB, chilldown 10,000 mB, subcool 1 mB LN2 per 10 mB propellant) ----
    public static final int PURGE_LN2_MB = 5_000;
    public static final int CHILLDOWN_LN2_MB = 10_000;
    public static final int SUBCOOL_LN2_MB = 1;
    public static final int SUBCOOL_PROPELLANT_MB = 10;

    // ---- Sequence (locked: purge 20 s, chilldown 30 s, load ~120 s, engine chill 10 s, then checklist + 10 s countdown) ----
    public static final int PURGE_TICKS = 20 * 20;
    public static final int CHILLDOWN_TICKS = 30 * 20;
    public static final int LOAD_TICKS = 120 * 20;
    public static final int ENGINE_CHILL_TICKS = 10 * 20;

    // ---- Warming (locked: propellant loaded more than 10 minutes drops one grade) ----
    public static final int WARM_TICKS = 10 * 60 * 20;

    // ---- My choices, not locked ----
    /** Load step is paced to LOAD_TICKS: per tick budget = ceil(full load / LOAD_TICKS), split LOX/RP-1 by need. */
    public static final boolean PACED_LOAD = true;
    /** Pressure scrub: a line's pump short of 200 RF for this many ticks in a row. */
    public static final int PRESSURE_GRACE_TICKS = 40;
    /** Flow scrub: a propellant line broken (no path with a pump) for this many ticks in a row. */
    public static final int FLOW_GRACE_TICKS = 20;
    /** Temperature scrub: LN2 line broken or its pump unpowered during chilldown / engine chill for this many ticks. */
    public static final int TEMPERATURE_GRACE_TICKS = 40;
    /** LN2 for purge and chilldown is drawn evenly across the step. */
    public static final boolean LN2_DRAWN_EVENLY = true;
}
