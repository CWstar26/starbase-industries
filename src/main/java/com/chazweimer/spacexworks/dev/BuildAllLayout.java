package com.chazweimer.spacexworks.dev;

import com.chazweimer.spacexworks.falcon.LaunchStructure;
import com.chazweimer.spacexworks.gigabay.GigaBayMath;

import java.util.ArrayList;
import java.util.List;

/**
 * /spacexworks_test buildall: where each block of the full test setup goes, in the player's frame
 * (right, up, forward; up 0 = the player's feet level, so everything stands on the ground they stand on).
 * Pure (no Minecraft classes) and built only from the locked structure definitions:
 * {@link GigaBayMath#classify} for the Giga Bay and {@link LaunchStructure} for the pad and strongback.
 * Left to right: Giga Bay, launch pad + strongback (straight ahead), vertical test stand, horizontal test stand.
 */
public final class BuildAllLayout {
    private BuildAllLayout() {}

    public enum Kind { BAY_FRAME, BAY_CASING, BAY_CONTROLLER, BAY_ENERGY_PORT, BAY_ITEM_PORT, BAY_FLUID_PORT, PAD, STRONGBACK, TEST_STAND, HORIZONTAL_TEST_STAND }

    public record Placement(Kind kind, int right, int up, int forward) {}

    /** Inclusive box in the player's frame; every block in it must be free before anything is built. */
    public record Box(String name, int r0, int u0, int f0, int r1, int u1, int f1) {
        public boolean contains(int r, int u, int f) {
            return r >= r0 && r <= r1 && u >= u0 && u <= u1 && f >= f0 && f <= f1;
        }

        public boolean overlaps(Box o) {
            return r0 <= o.r1 && o.r0 <= r1 && u0 <= o.u1 && o.u0 <= u1 && f0 <= o.f1 && o.f0 <= f1;
        }
    }

    /** First row of the setup, blocks in front of the player. */
    public static final int FRONT = 3;
    /** Gap between neighbouring structures. */
    public static final int GAP = 2;

    public static final int BAY_W = GigaBayMath.WIDTH, BAY_H = GigaBayMath.HEIGHT;
    public static final int PAD = LaunchStructure.PAD_SIZE, PAD_R = LaunchStructure.PAD_RADIUS;
    /** The pad is centred straight ahead; the strongback stands on its far edge row (facing the player across the pad). */
    public static final int PAD_CENTRE_R = 0, PAD_CENTRE_F = FRONT + PAD_R;
    public static final int BAY_R0 = PAD_CENTRE_R - PAD_R - GAP - BAY_W;
    /** Test stands each get a 3x3 plot: the horizontal stand's model overhangs its block by up to one block. */
    public static final int STAND_PLOT = 3;
    public static final int VERTICAL_R = PAD_CENTRE_R + PAD_R + GAP + 1 + STAND_PLOT / 2;
    public static final int HORIZONTAL_R = VERTICAL_R + STAND_PLOT + GAP;
    public static final int STAND_F = FRONT + 1;
    /** Controller and ports: on the Giga Bay's front wall (the face toward the player), one block up. Bay-local x. */
    public static final int CONTROLLER_X = 4, ENERGY_PORT_X = 2, ITEM_PORT_X = 3, FLUID_PORT_X = 5, PORT_Y = 1;

    public static List<Box> boxes() {
        return List.of(
                new Box("Giga Bay", BAY_R0, 0, FRONT, BAY_R0 + BAY_W - 1, BAY_H - 1, FRONT + BAY_W - 1),
                // the pad, the strongback and the rocket's space above the pad
                new Box("launch pad", PAD_CENTRE_R - PAD_R, 0, FRONT, PAD_CENTRE_R + PAD_R, LaunchStructure.STRONGBACK_HEIGHT, FRONT + PAD - 1),
                new Box("vertical test stand", VERTICAL_R - 1, 0, STAND_F - 1, VERTICAL_R + 1, 1, STAND_F + 1),
                new Box("horizontal test stand", HORIZONTAL_R - 1, 0, STAND_F - 1, HORIZONTAL_R + 1, 1, STAND_F + 1));
    }

    public static List<Placement> placements() {
        List<Placement> out = new ArrayList<>();
        for (int y = 0; y < BAY_H; y++) {
            for (int x = 0; x < BAY_W; x++) {
                for (int z = 0; z < BAY_W; z++) {
                    Kind k = switch (GigaBayMath.classify(x, y, z)) {
                        case EDGE -> Kind.BAY_FRAME;
                        case FLOOR_ROOF -> Kind.BAY_CASING;
                        case WALL -> wallKind(x, y, z);
                        case INSIDE -> null;
                    };
                    if (k != null) out.add(new Placement(k, BAY_R0 + x, y, FRONT + z));
                }
            }
        }
        for (int dr = -PAD_R; dr <= PAD_R; dr++) {
            for (int df = -PAD_R; df <= PAD_R; df++) {
                out.add(new Placement(Kind.PAD, PAD_CENTRE_R + dr, 0, PAD_CENTRE_F + df));
            }
        }
        // Vehicle block would sit at up 1 over the pad centre; strongback dy 0..56 relative to it, on the far edge.
        for (int dy = 0; dy < LaunchStructure.STRONGBACK_HEIGHT; dy++) {
            out.add(new Placement(Kind.STRONGBACK, PAD_CENTRE_R, 1 + dy, PAD_CENTRE_F + LaunchStructure.STRONGBACK_OFFSET));
        }
        out.add(new Placement(Kind.TEST_STAND, VERTICAL_R, 0, STAND_F));
        out.add(new Placement(Kind.HORIZONTAL_TEST_STAND, HORIZONTAL_R, 0, STAND_F));
        return out;
    }

    private static Kind wallKind(int x, int y, int z) {
        if (z == 0 && y == PORT_Y) {
            if (x == CONTROLLER_X) return Kind.BAY_CONTROLLER;
            if (x == ENERGY_PORT_X) return Kind.BAY_ENERGY_PORT;
            if (x == ITEM_PORT_X) return Kind.BAY_ITEM_PORT;
            if (x == FLUID_PORT_X) return Kind.BAY_FLUID_PORT;
        }
        return Kind.BAY_CASING;
    }
}
