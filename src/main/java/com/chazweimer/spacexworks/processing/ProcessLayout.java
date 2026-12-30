package com.chazweimer.spacexworks.processing;

/** Controller GUI geometry, shared with layout tests. */
public final class ProcessLayout {
    public static final int WIDTH = 240, HEIGHT = 154;
    public static final int LEFT = 10, RIGHT = WIDTH - 10;
    public static final int TITLE_Y = 7;
    public static final int BAR_HEIGHT = 7;
    public static final int STATUS_Y = 137;

    private ProcessLayout() {}

    public static int textY(int row) { return 23 + row * 28; }
    public static int barY(int row) { return textY(row) + 12; }
}
