package com.chazweimer.spacexworks.falcon;

/**
 * Wrench linking between a launch console and a strongback (Chaz, Oct 18: touch-linking removed entirely).
 * Pure rules and link state, no Minecraft classes.
 *
 * <p>Flow: right-click any strongback block with a wrench (item tag c:tools/wrench): its base is selected and stored on
 * the wrench stack. Then right-click any cell of a launch console with that wrench: the console links to that base and
 * the selection is cleared. Max link distance (chosen, not locked): {@link #MAX_DISTANCE} blocks, Euclidean, between the
 * console's main cell and the strongback base.
 */
public final class ConsoleLink {
    private ConsoleLink() {}

    /** Chosen max link distance in blocks (Euclidean, console main cell to strongback base). */
    public static final int MAX_DISTANCE = 32;

    public static boolean inRange(int dx, int dy, int dz) {
        return (long) dx * dx + (long) dy * dy + (long) dz * dz <= (long) MAX_DISTANCE * MAX_DISTANCE;
    }

    /** Whole blocks between the two positions, for messages. */
    public static int distance(int dx, int dy, int dz) {
        return (int) Math.round(Math.sqrt((double) dx * dx + (double) dy * dy + (double) dz * dz));
    }

    public enum Result {
        SELECTED("message.spacexworks.wrench.selected"),
        LINKED("message.spacexworks.wrench.linked"),
        NO_SELECTION("message.spacexworks.wrench.no_selection"),
        OTHER_DIMENSION("message.spacexworks.wrench.other_dimension"),
        STRONGBACK_MISSING("message.spacexworks.wrench.missing"),
        STRONGBACK_INCOMPLETE("message.spacexworks.wrench.incomplete"),
        TOO_FAR("message.spacexworks.wrench.too_far");

        public final String key;

        Result(String key) {
            this.key = key;
        }

        public boolean ok() {
            return this == SELECTED || this == LINKED;
        }
    }

    /** Selecting a strongback: only a complete one (full 7x7 pad + 57-tall column) can be selected. */
    public static Result select(boolean complete) {
        return complete ? Result.SELECTED : Result.STRONGBACK_INCOMPLETE;
    }

    /** Linking a console to the wrench's selection; checks in this order. dx/dy/dz: base minus console main cell. */
    public static Result link(boolean hasSelection, boolean sameDimension, boolean strongbackBase, boolean complete,
                              int dx, int dy, int dz) {
        if (!hasSelection) return Result.NO_SELECTION;
        if (!sameDimension) return Result.OTHER_DIMENSION;
        if (!strongbackBase) return Result.STRONGBACK_MISSING;
        if (!complete) return Result.STRONGBACK_INCOMPLETE;
        if (!inRange(dx, dy, dz)) return Result.TOO_FAR;
        return Result.LINKED;
    }

    /** The console's stored link (strongback base position). Relinking replaces it. */
    public static final class Link {
        private boolean present;
        private int x, y, z;

        public void set(int x, int y, int z) {
            this.present = true;
            this.x = x;
            this.y = y;
            this.z = z;
        }

        public void clear() {
            present = false;
        }

        public boolean present() {
            return present;
        }

        public int x() { return x; }
        public int y() { return y; }
        public int z() { return z; }

        /**
         * Validates on every lookup: a loaded position that no longer holds a strongback base clears the link.
         * An unloaded position keeps it (treated as not available right now). Returns whether the link is usable.
         */
        public boolean check(boolean loaded, boolean strongbackBase) {
            if (!present || !loaded) return false;
            if (!strongbackBase) {
                clear();
                return false;
            }
            return true;
        }

        /** NBT form: {x, y, z}; absent when unlinked. */
        public int[] encode() {
            return new int[] {x, y, z};
        }

        public void decode(int[] a) {
            if (a != null && a.length == 3) {
                set(a[0], a[1], a[2]);
            } else {
                clear();
            }
        }
    }
}
