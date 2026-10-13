package com.chazweimer.spacexworks.falcon;

/** The locked 5-step launch checklist, plus the weather hold (idea 3). */
public final class LaunchChecklist {
    private LaunchChecklist() {}

    /** Step 1 (engines mounted) also requires a TEA-TEB cartridge in the console slot. Step 5 (clear pad) always passes. */
    public static boolean ready(boolean enginesMounted, boolean cartridge, boolean recoveryHardware,
            boolean umbilicals, boolean fullLoad) {
        boolean step1 = enginesMounted && cartridge;
        boolean step5 = true;
        return step1 && recoveryHardware && umbilicals && fullLoad && step5;
    }

    /** Idea 3: the weather step blocks launch in rain or thunder ("Weather NO-GO"). */
    public static boolean ready(boolean enginesMounted, boolean cartridge, boolean recoveryHardware,
            boolean umbilicals, boolean fullLoad, boolean weatherGo) {
        return weatherGo && ready(enginesMounted, cartridge, recoveryHardware, umbilicals, fullLoad);
    }

    /** Step names in order, matching the parameters of {@link #ready(boolean, boolean, boolean, boolean, boolean)}. */
    public static final String[] STEP_NAMES = {"Engines + TEA-TEB", "Recovery hardware", "Umbilicals", "Full load", "Clear pad"};

    /** Per-step pass state for the console display. Step 5 (clear pad) always passes. */
    public static boolean[] steps(boolean enginesMounted, boolean cartridge, boolean recoveryHardware,
            boolean umbilicals, boolean fullLoad) {
        return new boolean[] {enginesMounted && cartridge, recoveryHardware, umbilicals, fullLoad, true};
    }

    /** Weather is GO unless it is raining at the pad or thundering anywhere in the dimension. */
    public static boolean weatherGo(boolean rainingAtPad, boolean thundering) {
        return !rainingAtPad && !thundering;
    }
}
