package com.chazweimer.spacexworks.sideconfig;

/**
 * Faces named relative to the block's front. Left and right are as seen by a player standing in front of the
 * block looking at its front face (the side-config cross in art/GUI_ATLAS.md: left | front | right | back).
 */
public enum RelativeFace {
    TOP("U", "Top"),
    LEFT("L", "Left"),
    FRONT("F", "Front"),
    RIGHT("R", "Right"),
    BACK("B", "Back"),
    BOTTOM("D", "Bottom");

    private final String letter;
    private final String label;

    RelativeFace(String letter, String label) {
        this.letter = letter;
        this.label = label;
    }

    public String letter() {
        return letter;
    }

    public String label() {
        return label;
    }

    /**
     * Absolute face index (SideConfig.DOWN..EAST) of this relative face for a block whose front is the horizontal
     * face {@code front} (NORTH, SOUTH, WEST or EAST).
     */
    public int toAbsolute(int front) {
        return switch (this) {
            case TOP -> SideConfig.UP;
            case BOTTOM -> SideConfig.DOWN;
            case FRONT -> front;
            case BACK -> opposite(front);
            case LEFT -> clockwise(front);   // the viewer faces the block, so their left is the front turned clockwise
            case RIGHT -> opposite(clockwise(front));
        };
    }

    /** Clockwise seen from above: north -> east -> south -> west. */
    static int clockwise(int horizontal) {
        return switch (horizontal) {
            case SideConfig.NORTH -> SideConfig.EAST;
            case SideConfig.EAST -> SideConfig.SOUTH;
            case SideConfig.SOUTH -> SideConfig.WEST;
            case SideConfig.WEST -> SideConfig.NORTH;
            default -> throw new IllegalArgumentException("not horizontal: " + horizontal);
        };
    }

    static int opposite(int face) {
        return switch (face) {
            case SideConfig.DOWN -> SideConfig.UP;
            case SideConfig.UP -> SideConfig.DOWN;
            case SideConfig.NORTH -> SideConfig.SOUTH;
            case SideConfig.SOUTH -> SideConfig.NORTH;
            case SideConfig.WEST -> SideConfig.EAST;
            case SideConfig.EAST -> SideConfig.WEST;
            default -> throw new IllegalArgumentException("bad face: " + face);
        };
    }

    /** Compass letter of an absolute face, for blocks that have no front. */
    public static String compassLetter(int face) {
        return switch (face) {
            case SideConfig.DOWN -> "D";
            case SideConfig.UP -> "U";
            case SideConfig.NORTH -> "N";
            case SideConfig.SOUTH -> "S";
            case SideConfig.WEST -> "W";
            case SideConfig.EAST -> "E";
            default -> "?";
        };
    }

    public static String compassLabel(int face) {
        return switch (face) {
            case SideConfig.DOWN -> "Bottom";
            case SideConfig.UP -> "Top";
            case SideConfig.NORTH -> "North";
            case SideConfig.SOUTH -> "South";
            case SideConfig.WEST -> "West";
            case SideConfig.EAST -> "East";
            default -> "?";
        };
    }
}
