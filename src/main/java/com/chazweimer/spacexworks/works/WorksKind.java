package com.chazweimer.spacexworks.works;

/**
 * Phase 3 machines. Sizes are width x depth x height (locked). The controller sits at the bottom centre of the
 * front face (for even widths, the left of the two centre blocks). Multiblocks are solid boxes of their own casing;
 * the shared process ports (energy, fluid in, fluid out) may replace any casing block. My choice, not locked.
 */
public enum WorksKind {
    STEEL_FORGE("steel_forge", 3, 3, 3, Phase3Tuning.STEEL_FORGE_RF_PER_TICK, Role.PROCESS),
    ROLLING_MILL("rolling_mill", 3, 2, 2, Phase3Tuning.ROLLING_MILL_RF_PER_TICK, Role.PROCESS),
    GENERATOR("ground_support_generator", 3, 3, 3, Phase3Tuning.GENERATOR_RF_PER_TICK, Role.GENERATOR),
    MACHINING_CENTER("precision_machining_center", 3, 3, 2, Phase3Tuning.MACHINING_RF_PER_TICK, Role.PROCESS),
    ENGINE_BAY("engine_assembly_bay", 5, 5, 4, Phase3Tuning.ENGINE_BAY_RF_PER_TICK, Role.PROCESS),
    PRINTER_3D("printer_3d", 1, 1, 1, Phase3Tuning.PRINTER_RF_PER_TICK, Role.PROCESS),
    CHEM_LAB("ignition_chem_lab", 2, 2, 2, Phase3Tuning.CHEM_LAB_RF_PER_TICK, Role.PROCESS),
    RECOVERY_STATION("recovery_station", 5, 5, 3, Phase3Tuning.RECOVERY_RF_PER_TICK, Role.STANDBY),
    FAIRING_STATION("fairing_station", 3, 3, 2, Phase3Tuning.FAIRING_RF_PER_TICK, Role.PROCESS),
    AVIONICS_BENCH("avionics_bench", 1, 1, 1, Phase3Tuning.AVIONICS_RF_PER_TICK, Role.PROCESS),
    TELEMETRY("telemetry_station", 2, 2, 4, Phase3Tuning.TELEMETRY_RF_PER_TICK, Role.TELEMETRY),
    PAYLOAD_BAY("payload_bay", 5, 5, 5, Phase3Tuning.PAYLOAD_RF_PER_TICK, Role.PROCESS),
    STATIC_FIRE_SITE("static_fire_site", 7, 7, 1, 0, Role.STATIC_FIRE),
    MISSION_CONTROL("mission_control_display", 3, 1, 2, Phase3Tuning.MISSION_CONTROL_RF_PER_TICK, Role.DISPLAY),
    DELUGE_TANK("deluge_water_tank", 3, 3, 4, 0, Role.TANK),
    DELUGE_PRESSURIZER("deluge_pressurizer", 1, 1, 1, 0, Role.TANK);

    public enum Role { PROCESS, GENERATOR, STANDBY, TELEMETRY, STATIC_FIRE, DISPLAY, TANK }

    public final String path;
    public final int width, depth, height, rfPerTick;
    public final Role role;

    WorksKind(String path, int width, int depth, int height, int rfPerTick, Role role) {
        this.path = path;
        this.width = width;
        this.depth = depth;
        this.height = height;
        this.rfPerTick = rfPerTick;
        this.role = role;
    }

    public boolean singleBlock() { return width == 1 && depth == 1 && height == 1; }
    public boolean multiblock() { return !singleBlock(); }
    public String controllerPath() { return singleBlock() ? path : path + "_controller"; }
    public String casingPath() { return path + "_casing"; }
    public int controllerX() { return (width - 1) / 2; }

    public String sizeText() {
        if (this == STATIC_FIRE_SITE) return "7x7 base + " + Phase3Tuning.STATIC_FIRE_TOWER_HEIGHT + "-block tower";
        if (this == MISSION_CONTROL) return "3x1x2 to 7x1x4";
        return width + "x" + depth + "x" + height;
    }

    public static WorksKind byOrdinal(int i) {
        WorksKind[] all = values();
        return all[Math.max(0, Math.min(all.length - 1, i))];
    }
}
