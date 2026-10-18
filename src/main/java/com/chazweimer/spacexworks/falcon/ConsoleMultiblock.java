package com.chazweimer.spacexworks.falcon;

import java.util.ArrayList;
import java.util.List;

/**
 * 2x2 launch console (Chaz's Blockbench model models/block/launch_console_2x2.json): pure geometry and rules,
 * no Minecraft classes.
 *
 * <p>Model frame: x 0..32 (two cells wide), y 0..32 (two cells tall), z 2..26. The desk is at +z, so the unrotated
 * model faces SOUTH; it is rendered from the main cell, which is model cell (0,0). Seen from the front, the main cell
 * is the bottom-left one and the console extends to the viewer's right and up. The desk sticks out 10 px (z 16..26)
 * past the front of the cells.
 *
 * <p>Facing (the direction the front faces, toward whoever placed it) maps to blockstate y-rotation in quarter turns:
 * south 0, west 1, north 2, east 3 (the same order as Direction.get2DDataValue()).
 */
public final class ConsoleMultiblock {
    private ConsoleMultiblock() {}

    public static final int WIDTH = 2, HEIGHT = 2;
    /** Desk overhang past the front face of the cells, in pixels (model z 26 - 16). */
    public static final int FRONT_OVERHANG_PX = 10;

    /** Element boxes of launch_console_2x2.json in model pixels: {x1, y1, z1, x2, y2, z2}. Must match the model (tested). */
    static final double[][] MODEL_BOXES = {
            {2, 0, 8, 30, 6, 17}, // base
            {4, 1, 16, 28, 5, 19}, // base_front
            {0, 0, 14, 4, 7, 24}, // vent_left
            {0, 1, 22, 4, 6, 25}, // vent_left_grille
            {28, 0, 14, 32, 7, 24}, // vent_right
            {28, 1, 22, 32, 6, 25}, // vent_right_grille
            {1, 6, 5, 31, 14, 14}, // deck_rear
            {1, 6, 13, 31, 11, 20}, // deck_mid
            {1, 6, 19, 31, 8, 26}, // deck_front
            {2, 10, 14, 14, 12, 24}, // keypad
            {15, 10, 15, 18, 12, 19}, // toggle_base_a
            {15, 12, 16, 18, 16, 18}, // toggle_lever_a
            {19, 10, 15, 21, 12, 19}, // toggle_base_b
            {19, 12, 16, 21, 16, 18}, // toggle_lever_b
            {22, 9, 14, 31, 13, 23}, // purple
            {23, 12, 15, 30, 14, 19}, // mesh
            {24, 10, 22, 29, 12.5, 24}, // red_button
            {2, 15, 2, 30, 30, 7}, // screen_shell
            {0, 28, 7, 32, 32, 12}, // bezel_top
            {0, 14, 7, 32, 18, 12}, // bezel_bottom
            {0, 18, 7, 4, 28, 12}, // bezel_left
            {28, 18, 7, 32, 28, 12}, // bezel_right
            {4, 18, 6, 28, 28, 9}, // screen
            {0, 9, 4, 3, 18, 9}, // cheek_left
            {29, 9, 4, 32, 18, 9}, // cheek_right
            {3, 13, 8, 29, 16, 14}, // chin
            {3, 11, 15, 5, 14, 17}, // button_0
            {6, 11, 15, 8, 14, 17}, // button_1
            {9, 11, 15, 11, 14, 17}, // button_2
            {3, 11, 18, 5, 14, 20}, // button_3
            {6, 11, 18, 8, 14, 20}, // button_4
            {9, 11, 18, 11, 14, 20}, // button_5
            {3, 11, 21, 5, 14, 23}, // button_6
            {6, 11, 21, 8, 14, 23}, // button_7
            {9, 11, 21, 11, 14, 23}, // button_8
    };

    /** Cell offsets (dx to the viewer's right, dy up) of the four cells; index 0 is the main cell. */
    public static final int[][] CELLS = {{0, 0}, {1, 0}, {0, 1}, {1, 1}};

    public static boolean isMain(int dx, int dy) {
        return dx == 0 && dy == 0;
    }

    /** Bottom cells (the main cell and the one to its right) are the ones that link to the strongback and read redstone. */
    public static boolean isBottom(int dy) {
        return dy == 0;
    }

    /** Model boxes inside cell (dx, dy), clipped to that cell's x/y column and moved to cell-local pixels (z unclipped). */
    public static List<double[]> cellBoxes(int dx, int dy) {
        List<double[]> out = new ArrayList<>();
        double x0 = dx * 16.0, y0 = dy * 16.0;
        for (double[] b : MODEL_BOXES) {
            double ax = Math.max(b[0], x0), bx = Math.min(b[3], x0 + 16);
            double ay = Math.max(b[1], y0), by = Math.min(b[4], y0 + 16);
            if (bx - ax <= 0 || by - ay <= 0 || b[5] - b[2] <= 0) {
                continue;
            }
            out.add(new double[] {ax - x0, ay - y0, b[2], bx - x0, by - y0, b[5]});
        }
        return out;
    }

    /** Rotates a cell-local box by quarter turns clockwise seen from above (blockstate y = 90 * turns), about the cell centre. */
    public static double[] rotate(double[] b, int turns) {
        double x1 = b[0], z1 = b[2], x2 = b[3], z2 = b[5];
        for (int i = 0; i < Math.floorMod(turns, 4); i++) {
            // (x, z) -> (16 - z, x): north side goes to east, south (the front) goes to west.
            double nx1 = 16 - z2, nx2 = 16 - z1, nz1 = x1, nz2 = x2;
            x1 = nx1; x2 = nx2; z1 = nz1; z2 = nz2;
        }
        return new double[] {x1, b[1], z1, x2, b[4], z2};
    }

    /** Outline and collision boxes of cell (dx, dy) for a console facing {@code turns} (south 0, west 1, north 2, east 3). */
    public static List<double[]> shape(int dx, int dy, int turns) {
        List<double[]> out = new ArrayList<>();
        for (double[] b : cellBoxes(dx, dy)) {
            out.add(rotate(b, turns));
        }
        return out;
    }

    /** Why a placement is refused, given which of the three non-main cells are free (index 1..3 of {@link #CELLS}), or null. */
    public static String refusal(boolean rightFree, boolean topLeftFree, boolean topRightFree, boolean inWorld) {
        if (!inWorld) return "message.spacexworks.console.no_room_height";
        if (!rightFree || !topLeftFree || !topRightFree) return "message.spacexworks.console.no_room";
        return null;
    }

    /**
     * Breaking rule: whichever cell goes, every other cell goes too and exactly one console item drops (the main cell's
     * loot; the other cells drop nothing). Returns true when breaking cell (dx, dy) must break the main cell with drops.
     */
    public static boolean breakingDropsViaMain(int dx, int dy, boolean creative) {
        return !isMain(dx, dy) && !creative;
    }
}
