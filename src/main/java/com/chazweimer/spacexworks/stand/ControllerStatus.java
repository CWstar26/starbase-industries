package com.chazweimer.spacexworks.stand;

/** Controller status codes and start rules (no Minecraft types, so unit-testable). */
public final class ControllerStatus {
    private ControllerStatus() {}

    public static final int STATUS_IDLE = 0;
    public static final int STATUS_RUNNING = 1;
    public static final int STATUS_PASSED = 2;
    public static final int STATUS_SHORT = 3;
    public static final int STATUS_LOST = 4;
    public static final int STATUS_NOT_LINKED = 5;
    public static final int STATUS_NO_ENGINE = 6;
    public static final int STATUS_NO_CARTRIDGE = 7;
    public static final int STATUS_OUTPUT_FULL = 8;
    public static final int STATUS_ABORTED = 9;
    public static final int STATUS_NO_PROPELLANT = 10;
    /** Short test on an already-tested engine: readout shows its current efficiency (result), nothing changed. */
    public static final int STATUS_SHORT_TESTED = 11;

    /** Outcome of a test shorter than 30 s: never explodes, never changes efficiency, only reports. */
    public static int shortTestStatus(boolean engineTested) {
        return engineTested ? STATUS_SHORT_TESTED : STATUS_SHORT;
    }

    /** Start rules: linked stand, engine loaded, TEA-TEB present; a rolled test also needs the stand's output free. */
    public static int startCheck(boolean linked, boolean engine, boolean cartridge, boolean outputEmpty, int seconds) {
        if (!linked) {
            return STATUS_NOT_LINKED;
        }
        if (!engine) {
            return STATUS_NO_ENGINE;
        }
        if (!cartridge) {
            return STATUS_NO_CARTRIDGE;
        }
        if (TestProgram.appliesRoll(seconds) && !outputEmpty) {
            return STATUS_OUTPUT_FULL;
        }
        return STATUS_RUNNING;
    }
}
