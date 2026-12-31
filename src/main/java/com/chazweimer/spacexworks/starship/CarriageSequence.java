package com.chazweimer.spacexworks.starship;

/**
 * Chopstick carriage auto-raise between the two tower catches (Chaz, Dec 30, 9:59 PM, locked: after the booster is
 * caught and set down on the OLM, the carriage moves up on its own to the ship catch height during the ship's 60 s
 * hold and opens its arms, so a full flight needs no manual step; if the booster catch failed, the carriage stays).
 *
 * <p>Pure state machine so it can be unit tested. The pad block entity owns one and ticks it every server tick.
 */
public final class CarriageSequence {
    /**
     * My choice, not locked: carriage speed, 1 block every 4 ticks (5 blocks/s). From the booster catch (+92) to the
     * ship catch (+140) is 48 blocks, about 9.6 s, well inside the ship's 60 s hold.
     */
    public static final int TICKS_PER_BLOCK = 4;
    public static final int ARM_OPEN = 0;

    private boolean moving;
    private int target = PadLayout.SHIP_CATCH_Y;
    private int timer;

    public boolean moving() { return moving; }
    public int target() { return target; }

    /** Starts the rise to the ship catch height. Returns false (and stays idle) if already there. */
    public boolean start(int currentY) {
        target = PadLayout.SHIP_CATCH_Y;
        timer = 0;
        moving = currentY != target;
        return moving;
    }

    public void cancel() {
        moving = false;
        timer = 0;
    }

    /**
     * One server tick. Returns the new carriage Y if it moved this tick, otherwise {@link Integer#MIN_VALUE}.
     * Stops on arrival.
     */
    public int tick(int currentY) {
        if (!moving) return Integer.MIN_VALUE;
        if (currentY == target) {
            moving = false;
            return Integer.MIN_VALUE;
        }
        if (++timer < TICKS_PER_BLOCK) return Integer.MIN_VALUE;
        timer = 0;
        int next = currentY < target ? currentY + 1 : currentY - 1;
        if (next == target) moving = false;
        return next;
    }

    public void save(net.minecraft.nbt.CompoundTag tag) {
        tag.putBoolean("AutoRaise", moving);
        tag.putInt("AutoRaiseTimer", timer);
    }

    public void load(net.minecraft.nbt.CompoundTag tag) {
        moving = tag.getBoolean("AutoRaise");
        timer = tag.getInt("AutoRaiseTimer");
        target = PadLayout.SHIP_CATCH_Y;
    }
}
