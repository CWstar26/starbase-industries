package com.chazweimer.spacexworks.falcon;

import net.minecraft.util.StringRepresentable;

/** The four cells of the 2x2 launch console; offsets in {@link ConsoleMultiblock#CELLS} order. MAIN renders the model. */
public enum ConsolePart implements StringRepresentable {
    MAIN(0, 0), RIGHT(1, 0), TOP_LEFT(0, 1), TOP_RIGHT(1, 1);

    public final int dx, dy;

    ConsolePart(int dx, int dy) {
        this.dx = dx;
        this.dy = dy;
    }

    public boolean bottom() {
        return ConsoleMultiblock.isBottom(dy);
    }

    @Override
    public String getSerializedName() {
        return name().toLowerCase(java.util.Locale.ROOT);
    }
}
