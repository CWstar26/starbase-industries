package com.chazweimer.spacexworks.falcon;

/** Launch console text layout: the status text must end above the button rows at any text length. */
public final class ConsoleLayout {
    private ConsoleLayout() {}

    public static final int TEXT_TOP = 5;
    public static final int LINE_HEIGHT = 9;
    /** First button row (Umbilicals / Countdown). */
    public static final int BUTTONS_TOP = 168;
    /** Bottom of the text area (2 px gap above the buttons). */
    public static final int TEXT_BOTTOM = BUTTONS_TOP - 2;

    /**
     * Worst case: title+mated 1, 5 checklist steps, weather/countdown 1, flight 1, LOX 1, RP-1 1, altitude 1,
     * failure reasons 2 (wrapped), remaining/recovery 2 (wrapped), engines 2 (wrapped).
     */
    public static final int MAX_LINES = 17;

    public static boolean fits(int lines) {
        return TEXT_TOP + lines * LINE_HEIGHT <= TEXT_BOTTOM;
    }

    /** One short line for the failure reasons, so all three fit in at most two wrapped lines. */
    public static String reasons(int flags) {
        StringBuilder out = new StringBuilder();
        if ((flags & FalconFlightMath.REASON_EFFICIENCY) != 0) out.append("efficiency <80%");
        if ((flags & FalconFlightMath.REASON_ENGINES) != 0) out.append(out.length() > 0 ? ", " : "").append("too many engine failures");
        if ((flags & FalconFlightMath.REASON_HARDWARE) != 0) out.append(out.length() > 0 ? ", " : "").append("no recovery hardware");
        return out.length() == 0 ? "" : "Failed: " + out;
    }
}
