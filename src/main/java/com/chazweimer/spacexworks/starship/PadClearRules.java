package com.chazweimer.spacexworks.starship;

import java.util.List;

/** What the Pad B fabricator may clear, and how it reports blocks that still stop it. */
final class PadClearRules {
    static final int MAX_LISTED = 5;

    private PadClearRules() {}

    /** Every breakable block and every fluid block can be cleared, except blocks with a block entity. */
    static boolean canClear(boolean blockEntity, float destroySpeed, boolean fluid) {
        if (blockEntity) return false;
        if (fluid) return true;
        return destroySpeed >= 0;
    }

    static String blocker(String name, int x, int y, int z) {
        return name + " at (" + x + ", " + y + ", " + z + ")";
    }

    static String message(String segment, int count, List<String> listed, String unbreakableAt) {
        if (count == 0) return null;
        StringBuilder sb = new StringBuilder();
        if (unbreakableAt != null) {
            sb.append("the ").append(segment).append(" would hit bedrock or another unbreakable block at ")
                    .append(unbreakableAt).append(". Build the fabricator higher. ");
        }
        sb.append(count).append(count == 1 ? " block" : " blocks").append(" in the way of ").append(segment).append(": ");
        int n = Math.min(MAX_LISTED, listed.size());
        for (int i = 0; i < n; i++) {
            if (i > 0) sb.append("; ");
            sb.append(listed.get(i));
        }
        if (count > n) sb.append("; and ").append(count - n).append(" more");
        sb.append(unbreakableAt == null
                ? ". Remove the highlighted blocks and try again."
                : ".");
        return sb.toString();
    }

    /** Outline points of one block: 8 corners and 12 edge midpoints. Each point is an offset from the block corner. */
    static List<double[]> outline(boolean full) {
        List<double[]> out = new java.util.ArrayList<>();
        double lo = -0.02, hi = 1.02, mid = 0.5;
        for (int a = 0; a <= 2; a++) {
            for (int b = 0; b <= 2; b++) {
                for (int c = 0; c <= 2; c++) {
                    int mids = (a == 1 ? 1 : 0) + (b == 1 ? 1 : 0) + (c == 1 ? 1 : 0);
                    if (mids == 0 || (full && mids == 1)) {
                        out.add(new double[] {a == 0 ? lo : a == 1 ? mid : hi,
                                b == 0 ? lo : b == 1 ? mid : hi,
                                c == 0 ? lo : c == 1 ? mid : hi});
                    }
                }
            }
        }
        return out;
    }
}
