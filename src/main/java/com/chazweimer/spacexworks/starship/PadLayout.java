package com.chazweimer.spacexworks.starship;

import java.util.ArrayList;
import java.util.List;

/**
 * Starbase Pad B / Mechazilla layout (Chaz, Dec 30, 8:12 PM, ref-starbase-padB-tower.md) with the 8:13 PM locks:
 * trench and OLM 27x27 (X/Z -13..+13), chopstick arms 27 blocks, carriage range Y +85..+148.
 * 1 block = 1 m. Coordinates are relative to the origin: pad grade at the bore centre.
 *
 * <p>My choice, not locked: the design centres both the tower (13x13) and the bore (11x11) on (0,0), which would put
 * the tower inside the bore. The tower is placed on the north side of the OLM, its south face against the mount's
 * north edge (tower centre Z = -20), so the 27-block arms reach south over the bore.
 */
public final class PadLayout {
    private PadLayout() {}

    public static final int PAD_HALF = 13;
    public static final int BORE_HALF = 5;
    public static final int TRENCH_BOTTOM = -14;
    public static final int OLM_TOP = 20;
    public static final int TOWER_HALF = 6;
    public static final int TOWER_CENTER_Z = -(PAD_HALF + 1 + TOWER_HALF);
    public static final int MODULE_HEIGHT = 16;
    public static final int MODULES = 8;
    public static final int TOWER_BOTTOM = 20;
    public static final int TOWER_TOP = TOWER_BOTTOM + MODULES * MODULE_HEIGHT;
    public static final int CROWN_TOP = 164;
    public static final int MAST_TOP = 167;
    public static final int CARRIAGE_MIN = 85;
    public static final int CARRIAGE_MAX = 148;
    public static final int ARM_LENGTH = 27;
    public static final int CLAMP_SOCKETS = 20;
    /** Booster top on the mount: OLM top + booster height. */
    public static int boosterCatchY() { return OLM_TOP + StarshipSpec.BOOSTER_HEIGHT; }
    /** Ship catch / stacking height: near +140 (locked "near +140"). */
    public static final int SHIP_CATCH_Y = 140;

    public enum Segment {
        TRENCH_PIT("trench_pit"), OLM_MOUNT("olm_mount"),
        TOWER_MODULE_1("tower_module_1"), TOWER_MODULE_2("tower_module_2"), TOWER_MODULE_3("tower_module_3"),
        TOWER_MODULE_4("tower_module_4"), TOWER_MODULE_5("tower_module_5"), TOWER_MODULE_6("tower_module_6"),
        TOWER_MODULE_7("tower_module_7"), TOWER_MODULE_8("tower_module_8"),
        TOWER_CROWN("tower_crown"), LIGHTNING_MAST("lightning_mast"), CHOPSTICK_CARRIAGE("chopstick_carriage");

        public final String id;
        Segment(String id) { this.id = id; }
    }

    public enum Role { TRENCH_LINING, SUPPORT_PERIMETER, FLAME_DIVERTER, MOUNT_DECK_FRAME, CLAMP_SOCKET, BORE_LINING,
        CORNER_COLUMN, GUIDE_RAIL, TRUSS_BRACE, CROWN_FASCIA, HOIST_FRAME, MAST_TIP, CARRIAGE, ARM }

    public record Voxel(int x, int y, int z, Role role) {}

    /** Bottom-up placement order. The carriage comes last, after the tower modules. */
    public static final List<Segment> ORDER = List.of(Segment.values());

    public static List<Voxel> voxels(Segment s) {
        List<Voxel> out = new ArrayList<>();
        switch (s) {
            case TRENCH_PIT -> trench(out);
            case OLM_MOUNT -> olm(out);
            case TOWER_CROWN -> crown(out);
            case LIGHTNING_MAST -> {
                for (int y = CROWN_TOP; y < MAST_TOP; y++) out.add(new Voxel(0, y, TOWER_CENTER_Z, Role.MAST_TIP));
            }
            case CHOPSTICK_CARRIAGE -> { }
            default -> module(out, s.ordinal() - Segment.TOWER_MODULE_1.ordinal());
        }
        return out;
    }

    private static boolean inPad(int x, int z) { return Math.abs(x) <= PAD_HALF && Math.abs(z) <= PAD_HALF; }
    public static boolean inBore(int x, int z) { return Math.abs(x) <= BORE_HALF && Math.abs(z) <= BORE_HALF; }

    /** Locked 9:12 PM: open flame trench, 11 wide, runs this many blocks south out of the pit (away from the tower). */
    public static final int FLAME_TRENCH_LENGTH = 30;
    public static final int FLAME_TRENCH_START_Z = PAD_HALF + 1;
    public static final int FLAME_TRENCH_END_Z = PAD_HALF + FLAME_TRENCH_LENGTH;

    /** Floor block Y of the exit trench at distance i (0 = first block south of the pit, 29 = far end). */
    public static int flameTrenchFloorY(int i) {
        // Pit floor is Y -14. Far end floor is Y -1, whose top face is grade Y 0.
        return TRENCH_BOTTOM + (int) Math.round(i * 13.0 / (FLAME_TRENCH_LENGTH - 1));
    }

    private static boolean flameTrenchMouth(int x, int z) {
        return z == PAD_HALF && Math.abs(x) <= BORE_HALF;
    }

    private static void trench(List<Voxel> out) {
        for (int y = TRENCH_BOTTOM; y < 0; y++) {
            for (int x = -PAD_HALF; x <= PAD_HALF; x++) {
                for (int z = -PAD_HALF; z <= PAD_HALF; z++) {
                    boolean edge = Math.abs(x) == PAD_HALF || Math.abs(z) == PAD_HALF;
                    if (y == TRENCH_BOTTOM) {
                        // floor: flame diverter under the bore, lining elsewhere
                        out.add(new Voxel(x, y, z, inBore(x, z) ? Role.FLAME_DIVERTER : Role.TRENCH_LINING));
                    } else if (flameTrenchMouth(x, z)) {
                        // south wall opens into the exit trench, 11 wide
                    } else if (edge) {
                        out.add(new Voxel(x, y, z, Role.SUPPORT_PERIMETER));
                    } else if (Math.abs(x) == BORE_HALF + 1 && Math.abs(z) <= BORE_HALF + 1
                            || Math.abs(z) == BORE_HALF + 1 && Math.abs(x) <= BORE_HALF + 1) {
                        out.add(new Voxel(x, y, z, Role.TRENCH_LINING));
                    }
                }
            }
        }
        flameTrench(out);
    }

    /** Exit trench south of the pit: floor slopes up to grade, walls lined, open to the sky. */
    private static void flameTrench(List<Voxel> out) {
        for (int i = 0; i < FLAME_TRENCH_LENGTH; i++) {
            int z = FLAME_TRENCH_START_Z + i;
            int floor = flameTrenchFloorY(i);
            for (int x = -BORE_HALF; x <= BORE_HALF; x++) {
                out.add(new Voxel(x, floor, z, Role.FLAME_DIVERTER));
            }
            for (int y = floor; y < 0; y++) {
                out.add(new Voxel(-BORE_HALF - 1, y, z, Role.TRENCH_LINING));
                out.add(new Voxel(BORE_HALF + 1, y, z, Role.TRENCH_LINING));
            }
        }
        // far end wall, so the slope stops at grade
        int endFloor = flameTrenchFloorY(FLAME_TRENCH_LENGTH - 1);
        for (int x = -BORE_HALF; x <= BORE_HALF; x++) {
            for (int y = endFloor + 1; y < 0; y++) {
                out.add(new Voxel(x, y, FLAME_TRENCH_END_Z + 1, Role.TRENCH_LINING));
            }
        }
    }

    /** Air volume of the exit trench and the pit mouth: cleared when the trench pit is built, checked by validation. */
    public static List<int[]> flameTrenchAir() {
        List<int[]> out = new ArrayList<>();
        for (int y = TRENCH_BOTTOM + 1; y < 0; y++) {
            for (int x = -BORE_HALF; x <= BORE_HALF; x++) out.add(new int[] {x, y, PAD_HALF});
        }
        for (int i = 0; i < FLAME_TRENCH_LENGTH; i++) {
            int z = FLAME_TRENCH_START_Z + i;
            int floor = flameTrenchFloorY(i);
            for (int y = floor + 1; y < 0; y++) {
                for (int x = -BORE_HALF; x <= BORE_HALF; x++) out.add(new int[] {x, y, z});
            }
        }
        return out;
    }

    /**
     * Air volume inside the trench pit (everything within the 27x27 walls, above the floor and below grade, that is
     * not a lining voxel). Cleared of diggable terrain when the trench pit is built, checked by validation.
     */
    public static List<int[]> pitAir() {
        java.util.Set<Long> solid = new java.util.HashSet<>();
        for (Voxel v : voxels(Segment.TRENCH_PIT)) solid.add(key(v.x(), v.y(), v.z()));
        List<int[]> out = new ArrayList<>();
        for (int y = TRENCH_BOTTOM + 1; y < 0; y++) {
            for (int x = -PAD_HALF; x <= PAD_HALF; x++) {
                for (int z = -PAD_HALF; z <= PAD_HALF; z++) {
                    if (!solid.contains(key(x, y, z))) out.add(new int[] {x, y, z});
                }
            }
        }
        return out;
    }

    /**
     * Open space above grade that belongs to a segment: the inside of the OLM (including its bore) for the mount,
     * and the space directly above the exit trench, up to the mount deck height, for the trench pit.
     */
    public static List<int[]> aboveGradeAir(Segment s) {
        List<int[]> out = new ArrayList<>();
        if (s == Segment.OLM_MOUNT) {
            java.util.Set<Long> solid = new java.util.HashSet<>();
            for (Voxel v : voxels(s)) solid.add(key(v.x(), v.y(), v.z()));
            for (int y = 0; y < OLM_TOP; y++) {
                int half = olmHalfAt(y);
                for (int x = -half; x <= half; x++) {
                    for (int z = -half; z <= half; z++) {
                        if (!solid.contains(key(x, y, z))) out.add(new int[] {x, y, z});
                    }
                }
            }
        } else if (s == Segment.TRENCH_PIT) {
            for (int z = FLAME_TRENCH_START_Z; z <= FLAME_TRENCH_END_Z; z++) {
                for (int x = -BORE_HALF; x <= BORE_HALF; x++) {
                    for (int y = 0; y < OLM_TOP; y++) out.add(new int[] {x, y, z});
                }
            }
        }
        return out;
    }

    private static long key(int x, int y, int z) {
        return ((long) (x + 512) << 40) | ((long) (y + 512) << 20) | (z + 512);
    }

    /**
     * Locked 9:12 PM: pyramidal OLM. 27x27 at the base (Y 0), sloped sides, four corner legs.
     * Top deck stays at +20 and stays wide enough for the bore lining and the 20 clamp sockets.
     * My choice, not locked: the top deck half-extent is 8 (17x17), slope linear from 13 at Y 0.
     */
    public static final int OLM_TOP_HALF = 8;

    public static int olmHalfAt(int y) {
        return PAD_HALF - (int) Math.round(y * (PAD_HALF - OLM_TOP_HALF) / (double) (OLM_TOP - 1));
    }

    private static boolean cornerLeg(int x, int z, int half) {
        return Math.abs(x) >= half - 1 && Math.abs(z) >= half - 1 && Math.abs(x) <= PAD_HALF && Math.abs(z) <= PAD_HALF;
    }

    private static void olm(List<Voxel> out) {
        for (int y = 0; y < OLM_TOP; y++) {
            int half = olmHalfAt(y);
            for (int x = -PAD_HALF; x <= PAD_HALF; x++) {
                for (int z = -PAD_HALF; z <= PAD_HALF; z++) {
                    if (inBore(x, z)) continue;
                    boolean boreEdge = (Math.abs(x) == BORE_HALF + 1 && Math.abs(z) <= BORE_HALF + 1)
                            || (Math.abs(z) == BORE_HALF + 1 && Math.abs(x) <= BORE_HALF + 1);
                    boolean deck = y == OLM_TOP - 1 && Math.abs(x) <= half && Math.abs(z) <= half;
                    boolean shell = Math.abs(x) <= half && Math.abs(z) <= half
                            && (Math.abs(x) == half || Math.abs(z) == half);
                    boolean leg = cornerLeg(x, z, PAD_HALF);
                    if (boreEdge) out.add(new Voxel(x, y, z, Role.BORE_LINING));
                    else if (deck || shell || leg) out.add(new Voxel(x, y, z, Role.MOUNT_DECK_FRAME));
                }
            }
        }
        // 20 clamp sockets radial around the bore, on the top deck layer.
        for (int[] c : clampSockets()) out.add(new Voxel(c[0], OLM_TOP - 1, c[1], Role.CLAMP_SOCKET));
    }

    /** 20 sockets around the 11x11 bore: 5 per side. */
    public static List<int[]> clampSockets() {
        List<int[]> out = new ArrayList<>();
        int r = BORE_HALF + 1;
        for (int i = -4; i <= 4; i += 2) {
            out.add(new int[] {i, -r});
            out.add(new int[] {i, r});
            out.add(new int[] {-r, i});
            out.add(new int[] {r, i});
        }
        return out;
    }

    private static boolean towerCorner(int x, int z) {
        return Math.abs(x) == TOWER_HALF && Math.abs(z - TOWER_CENTER_Z) == TOWER_HALF;
    }

    private static void module(List<Voxel> out, int index) {
        int y0 = TOWER_BOTTOM + index * MODULE_HEIGHT;
        for (int y = y0; y < y0 + MODULE_HEIGHT; y++) {
            for (int x = -TOWER_HALF; x <= TOWER_HALF; x++) {
                for (int dz = -TOWER_HALF; dz <= TOWER_HALF; dz++) {
                    int z = TOWER_CENTER_Z + dz;
                    if (towerCorner(x, z)) {
                        out.add(new Voxel(x, y, z, Role.CORNER_COLUMN));
                    } else if ((Math.abs(x) == TOWER_HALF || Math.abs(dz) == TOWER_HALF)
                            && (x == 0 || dz == 0)) {
                        // guide rails in the middle of each of the 4 faces, continuous up the tower
                        out.add(new Voxel(x, y, z, Role.GUIDE_RAIL));
                    }
                }
            }
            // truss braces: 3 bays per 16-block module, horizontal rings on the faces
            int local = y - y0;
            if (local == 0 || local == 5 || local == 10 || local == 15) {
                for (int x = -TOWER_HALF; x <= TOWER_HALF; x++) {
                    for (int dz = -TOWER_HALF; dz <= TOWER_HALF; dz++) {
                        int z = TOWER_CENTER_Z + dz;
                        boolean face = Math.abs(x) == TOWER_HALF || Math.abs(dz) == TOWER_HALF;
                        if (face && !towerCorner(x, z) && !(x == 0 || dz == 0)) {
                            out.add(new Voxel(x, y, z, Role.TRUSS_BRACE));
                        }
                    }
                }
            }
        }
    }

    private static void crown(List<Voxel> out) {
        for (int y = TOWER_TOP; y < CROWN_TOP; y++) {
            for (int x = -TOWER_HALF; x <= TOWER_HALF; x++) {
                for (int dz = -TOWER_HALF; dz <= TOWER_HALF; dz++) {
                    int z = TOWER_CENTER_Z + dz;
                    boolean face = Math.abs(x) == TOWER_HALF || Math.abs(dz) == TOWER_HALF;
                    if (y == TOWER_TOP || y == CROWN_TOP - 1) {
                        // roof frame; hoist aperture: open central shaft (|x|<=2 and |dz|<=2) stays open
                        if (!(Math.abs(x) <= 2 && Math.abs(dz) <= 2)) out.add(new Voxel(x, y, z, Role.HOIST_FRAME));
                    } else if (face) {
                        out.add(new Voxel(x, y, z, Role.CROWN_FASCIA));
                    }
                }
            }
        }
        // cantilevered overhang on the pad side (south face), 4 blocks
        for (int x = -TOWER_HALF; x <= TOWER_HALF; x++) {
            for (int i = 1; i <= 4; i++) {
                out.add(new Voxel(x, CROWN_TOP - 1, TOWER_CENTER_Z + TOWER_HALF + i, Role.CROWN_FASCIA));
            }
        }
    }
}
