package com.chazweimer.spacexworks.works;

/**
 * Phase 3 numbers. Locked values are Chaz's "defaults" of Dec 30, 2026 (Mod Group, 7:03-7:11 AM).
 * Everything marked "My choice, not locked" was picked by Mod Builder and can be changed by Chaz.
 */
public final class Phase3Tuning {
    private Phase3Tuning() {}

    public static final int TICKS_PER_SECOND = 20;

    // ---- Steel Forge (locked: 3x3x3, 2 iron + 1 coal -> 1 steel ingot, 10 s, 100 RF/t) ----
    public static final int STEEL_FORGE_RF_PER_TICK = 100;
    public static final int STEEL_FORGE_SECONDS = 10;

    // ---- Rolling Mill (locked: 3x2x2, 5 s, 80 RF/t, ingots -> plates/rods) ----
    public static final int ROLLING_MILL_RF_PER_TICK = 80;
    public static final int ROLLING_MILL_SECONDS = 5;

    // ---- Ground Support Generator (locked: 3x3x3, coal or any c:/vanilla furnace fuel, 400 RF/t) ----
    public static final int GENERATOR_RF_PER_TICK = 400;

    // ---- Precision Machining Center (locked: 3x3x2, 15 s, 150 RF/t) ----
    public static final int MACHINING_RF_PER_TICK = 150;
    public static final int MACHINING_SECONDS = 15;

    // ---- Engine Assembly Bay (locked: 5x5x4, Merlin 60 s, Raptor 120 s, 300 RF/t) ----
    public static final int ENGINE_BAY_RF_PER_TICK = 300;
    public static final int ENGINE_BAY_MERLIN_SECONDS = 60;
    public static final int ENGINE_BAY_RAPTOR_SECONDS = 120;

    // ---- 3D Printer (locked: 1 block, 30 s, 200 RF/t, reusable template) ----
    public static final int PRINTER_RF_PER_TICK = 200;
    public static final int PRINTER_SECONDS = 30;

    // ---- Ignition Chemistry Lab (locked: 2x2x2, 1 TEA-TEB per 20 s, 120 RF/t) ----
    public static final int CHEM_LAB_RF_PER_TICK = 120;
    public static final int CHEM_LAB_SECONDS = 20;

    // ---- Recovery station (locked: 5x5x3, 50 RF/t standby; refurbishment stays in the Giga Bay) ----
    public static final int RECOVERY_RF_PER_TICK = 50;

    // ---- Fairing station (locked: 3x3x2, 60 s, 150 RF/t) ----
    public static final int FAIRING_RF_PER_TICK = 150;
    public static final int FAIRING_SECONDS = 60;

    // ---- Avionics bench (locked: 1 block, 30 s, 80 RF/t) ----
    public static final int AVIONICS_RF_PER_TICK = 80;
    public static final int AVIONICS_SECONDS = 30;

    // ---- Telemetry station (locked: 2x2x4, 60 RF/t, 512-block range) ----
    public static final int TELEMETRY_RF_PER_TICK = 60;
    public static final int TELEMETRY_RANGE = 512;

    // ---- Payload bay (locked: 5x5x5, 30 s, 200 RF/t) ----
    public static final int PAYLOAD_RF_PER_TICK = 200;
    public static final int PAYLOAD_SECONDS = 30;

    // ---- Static fire site (locked: 7x7 base, tower at booster height + 3) ----
    public static final int STATIC_FIRE_BASE = 7;
    public static final int STATIC_FIRE_TOWER_CLEARANCE = 3;
    /**
     * My choice, not locked: booster height from the rocket layout. The interstage sits at model y 13, times the
     * layout scale 3 = 39 blocks, so the tower is 39 + 3 = 42 blocks above the base.
     */
    public static final int BOOSTER_HEIGHT_BLOCKS = 39;
    public static final int STATIC_FIRE_TOWER_HEIGHT = BOOSTER_HEIGHT_BLOCKS + STATIC_FIRE_TOWER_CLEARANCE;

    // ---- Mission control display (locked: 3x1x2 up to 7x1x4, wrench link up to 128 blocks, 20 RF/t) ----
    public static final int MISSION_CONTROL_RF_PER_TICK = 20;
    public static final int MISSION_CONTROL_LINK_RANGE = 128;
    public static final int MISSION_CONTROL_MIN_WIDTH = 3, MISSION_CONTROL_MAX_WIDTH = 7;
    public static final int MISSION_CONTROL_MIN_HEIGHT = 2, MISSION_CONTROL_MAX_HEIGHT = 4;

    // ---- Deluge (locked 24a-d) ----
    public static final int DELUGE_TANK_CAPACITY = 100_000;
    public static final int DELUGE_WATER_PER_LAUNCH = 50_000;
    public static final int DELUGE_LN2_PER_LAUNCH = 5_000;

    /** Soot stage after a launch: one stage lower when the deluge fired (locked 24d). */
    public static int delugeSootStage(int stage, boolean delugeFired) {
        return delugeFired ? Math.max(0, stage - 1) : stage;
    }

    // ---- My choice, not locked: buffers ----
    /** Same 20,000 RF buffer as the Refinery, ASU, pump jack and chiller. */
    public static final int ENERGY_CAPACITY = 20_000;
    /** Generator buffer, same size. */
    public static final int GENERATOR_ENERGY_CAPACITY = 20_000;
    /** Generator pushes up to this much RF per tick to each adjacent block or port. */
    public static final int GENERATOR_PUSH_PER_SIDE = 400;
    /** Deluge: tanks and pressurizers count when within this many blocks of the deluge plate. */
    public static final int DELUGE_RANGE = 32;
}
