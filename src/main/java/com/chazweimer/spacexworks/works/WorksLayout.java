package com.chazweimer.spacexworks.works;

/** Pure multiblock layout rules for Phase 3 machines, unit-tested without Minecraft. */
public final class WorksLayout {
    private WorksLayout() {}

    public enum Cell { CONTROLLER, CASING, ENERGY_PORT, FLUID_PORT, AIR, OTHER }

    /** Every cell of a solid box is shell; the controller cell must hold this machine's controller. */
    public static boolean accepts(WorksKind kind, int x, int y, int z, Cell cell) {
        if (x == kind.controllerX() && y == 0 && z == 0) return cell == Cell.CONTROLLER;
        return cell == Cell.CASING || cell == Cell.ENERGY_PORT || cell == Cell.FLUID_PORT;
    }

    public static int blocks(WorksKind kind) { return kind.width * kind.depth * kind.height; }

    /** Mission control display: a flat wall, depth 1, 3..7 wide and 2..4 tall. */
    public static boolean missionControlSizeOk(int width, int height) {
        return width >= Phase3Tuning.MISSION_CONTROL_MIN_WIDTH && width <= Phase3Tuning.MISSION_CONTROL_MAX_WIDTH
                && height >= Phase3Tuning.MISSION_CONTROL_MIN_HEIGHT && height <= Phase3Tuning.MISSION_CONTROL_MAX_HEIGHT;
    }

    /** Static fire site: tower top is booster height + 3 above the base. */
    public static int staticFireTowerHeight() {
        return Phase3Tuning.BOOSTER_HEIGHT_BLOCKS + Phase3Tuning.STATIC_FIRE_TOWER_CLEARANCE;
    }
}
