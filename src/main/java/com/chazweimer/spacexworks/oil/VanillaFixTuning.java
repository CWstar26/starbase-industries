package com.chazweimer.spacexworks.oil;

/**
 * Every number of the vanilla fix (crude oil deposits, pump jack, survey tool, ASU liquid nitrogen,
 * LN2 chiller). The gameplay numbers are locked by Chaz (Dec 30, 2026); values marked "my choice" are not locked.
 */
public final class VanillaFixTuning {
    private VanillaFixTuning() {}

    // ---- Oil deposits (locked: below Y 0, about 1 per 8 chunks, 250,000-1,000,000 mB crude each) ----
    /** One deposit per region of this many chunks (4 x 2 = 8). */
    public static final int DEPOSIT_REGION_CHUNKS_X = 4;
    public static final int DEPOSIT_REGION_CHUNKS_Z = 2;
    /** Deposits sit strictly below this Y. */
    public static final int DEPOSIT_MAX_Y = -1;
    /** Lowest deposit Y. */
    public static final int DEPOSIT_MIN_Y = -56;
    public static final int DEPOSIT_MIN_MB = 250_000;
    public static final int DEPOSIT_MAX_MB = 1_000_000;

    // ---- Pump jack (locked: 3x3x4 over a deposit, 100 RF/t, 20 mB/t, deposit depletes) ----
    public static final int PUMP_JACK_HEIGHT = 4;
    public static final int PUMP_JACK_RF_PER_TICK = 100;
    public static final int PUMP_JACK_MB_PER_TICK = 20;
    /** My choice, not locked: same buffers as the Refinery and ASU. */
    public static final int PUMP_JACK_ENERGY_CAPACITY = 20_000;
    public static final int PUMP_JACK_TANK_CAPACITY = 4_000;

    // ---- Survey tool (locked: nearest deposit within 64 blocks) ----
    public static final int SURVEY_RANGE = 64;

    // ---- ASU liquid nitrogen (locked: 400 RF/t, 10 mB/t LN2) ----
    public static final int ASU_LN2_RF_PER_TICK = 400;
    public static final int ASU_LN2_MB_PER_TICK = 10;

    // ---- LN2 chiller (locked: single block, 100 RF/t, 1 mB LN2 per 10 mB propellant, one grade per pass) ----
    public static final int CHILLER_RF_PER_TICK = 100;
    public static final int CHILLER_LN2_PER_BATCH = 1;
    public static final int CHILLER_PROPELLANT_PER_BATCH = 10;
    /** My choice, not locked: one batch per tick, so 10 mB/t propellant and 1 mB/t LN2. */
    public static final int CHILLER_BATCHES_PER_TICK = 1;
    /** My choice, not locked: same buffers as the other machines. */
    public static final int CHILLER_ENERGY_CAPACITY = 20_000;
    public static final int CHILLER_TANK_CAPACITY = 4_000;
}
