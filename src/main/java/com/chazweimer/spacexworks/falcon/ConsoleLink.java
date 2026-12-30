package com.chazweimer.spacexworks.falcon;

/**
 * Wrench linking between a launch console and a strongback (Chaz, Oct 18: touch-linking removed entirely).
 * Pure rules and link state, no Minecraft classes.
 *
 * <p>Flow: right-click any strongback block with a wrench (item tag c:tools/wrench): its base is selected and stored on
 * the wrench stack. Then right-click any cell of a launch console with that wrench: the console links to that base and
 * the selection is cleared. Max link distance (Chaz, Dec 29; same dimension only): {@link #MAX_DISTANCE} blocks, Euclidean, between the
 * console's main cell and the strongback base.
 */
public final class ConsoleLink {
    private ConsoleLink() {}

    /** Locked max link distance in blocks (Euclidean, console main cell to strongback base). */
    public static final int MAX_DISTANCE = 128;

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
        TOO_FAR("message.spacexworks.wrench.too_far"),
        CONSOLE_SELECTED("message.spacexworks.wrench.console_selected"),
        ZONE_ASSIGNED("message.spacexworks.wrench.zone_assigned"),
        NO_CONSOLE_SELECTION("message.spacexworks.wrench.no_console_selection"),
        CONSOLE_OTHER_DIMENSION("message.spacexworks.wrench.console_other_dimension"),
        CONSOLE_MISSING("message.spacexworks.wrench.console_missing"),
        ZONE_TOO_FAR("message.spacexworks.wrench.zone_too_far");

        public final String key;

        Result(String key) {
            this.key = key;
        }

        public boolean ok() {
            return this == SELECTED || this == LINKED || this == CONSOLE_SELECTED || this == ZONE_ASSIGNED;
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

    /**
     * Landing zone range: the existing limit, not a new one. A landing zone block right-clicked by hand already binds
     * to the nearest loaded console within 64 blocks (LandingZoneBlock, ConsoleIndex.nearest, block distance); the
     * wrench assignment reuses the same 64. Recovery itself has no range limit.
     */
    public static final int LANDING_ZONE_RANGE = 64;

    public static boolean zoneInRange(int dx, int dy, int dz) {
        return (long) dx * dx + (long) dy * dy + (long) dz * dz <= (long) LANDING_ZONE_RANGE * LANDING_ZONE_RANGE;
    }

    /**
     * A wrench console click: with a strongback selection it links (as before); without one it selects the console
     * for landing zone assignment.
     */
    public static Result consoleClick(boolean hasStrongbackSelection) {
        return hasStrongbackSelection ? Result.LINKED : Result.CONSOLE_SELECTED;
    }

    /** Assigning a clicked landing zone to the wrench's console selection; checks in this order. dx/dy/dz: zone minus console main cell. */
    public static Result assign(boolean hasConsoleSelection, boolean sameDimension, boolean consolePresent,
                                int dx, int dy, int dz) {
        if (!hasConsoleSelection) return Result.NO_CONSOLE_SELECTION;
        if (!sameDimension) return Result.CONSOLE_OTHER_DIMENSION;
        if (!consolePresent) return Result.CONSOLE_MISSING;
        if (!zoneInRange(dx, dy, dz)) return Result.ZONE_TOO_FAR;
        return Result.ZONE_ASSIGNED;
    }

    /**
     * Recovery's landing origin (unchanged rule): the assigned landing zone when it is still a landing zone block,
     * otherwise the pad (the vehicle's launch position, or the console when that is unknown).
     */
    public static boolean landsOnZone(boolean assigned, boolean stillLandingZone) {
        return assigned && stillLandingZone;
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
