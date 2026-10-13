package com.chazweimer.spacexworks.falcon;

/** The locked 5-step launch checklist. */
public final class LaunchChecklist {
    private LaunchChecklist() {}

    /** Step 1 (engines mounted) also requires a TEA-TEB cartridge in the console slot. Step 5 (clear pad) always passes. */
    public static boolean ready(boolean enginesMounted, boolean cartridge, boolean recoveryHardware,
            boolean umbilicals, boolean fullLoad) {
        boolean step1 = enginesMounted && cartridge;
        boolean step5 = true;
        return step1 && recoveryHardware && umbilicals && fullLoad && step5;
    }
}
