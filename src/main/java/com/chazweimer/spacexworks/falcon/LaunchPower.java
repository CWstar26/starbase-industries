package com.chazweimer.spacexworks.falcon;

import java.util.Locale;

/** Launch power cost (Chaz, Dec 29): 5,000,000 RF from the strongback buffer, all or nothing. */
public final class LaunchPower {
    private LaunchPower() {}

    public static final int COST_RF = 5_000_000;
    public static final String REFUSED = "message.spacexworks.launch_no_power";

    interface Buffer {
        int stored();
        void set(int energy);
    }

    public static boolean enough(int stored) {
        return stored >= COST_RF;
    }

    /** Deducts the whole launch cost, or changes nothing and returns false when the buffer is short. */
    static boolean consume(Buffer buffer) {
        int stored = buffer.stored();
        if (!enough(stored)) {
            return false;
        }
        buffer.set(stored - COST_RF);
        return true;
    }

    public static String format(int energy) {
        return String.format(Locale.ROOT, "%,d", energy);
    }
}
