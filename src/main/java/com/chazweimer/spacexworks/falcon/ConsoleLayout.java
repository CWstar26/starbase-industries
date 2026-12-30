package com.chazweimer.spacexworks.falcon;

/** Launch console text layout: the status text must end above the button rows at any text length. */
public final class ConsoleLayout {
    private ConsoleLayout() {}

    public static final int TEXT_TOP = 5;
    /** 8 px line step (Minecraft default bitmap glyphs are 7 px tall + 1 px descender, no overlap). */
    public static final int LINE_HEIGHT = 8;
    /** Panel text width inside the 176 px screen with 8 px margins on each side. */
    public static final int PANEL_TEXT_WIDTH = 160;
    /** First button row (Umbilicals / Countdown). */
    public static final int BUTTONS_TOP = 168;
    /** Bottom of the text area (2 px gap above the buttons). */
    public static final int TEXT_BOTTOM = BUTTONS_TOP - 2;

    /**
     * Worst case: title+mated 1, 5 checklist steps, weather/countdown 1, flight 1, LOX 1, RP-1 1, altitude/velocity 1,
     * failure reasons 3 (wrapped), remaining/recovery 1, engines 2 (wrapped), landing zone 2 (wrapped at extreme coords).
     */
    public static final int MAX_LINES = 19;

    public static boolean fits(int lines) {
        return TEXT_TOP + lines * LINE_HEIGHT <= TEXT_BOTTOM;
    }

    /** Compact altitude/velocity line that stays within the 160 px panel at worst-case values. */
    public static String altitudeLine(int altitude, int velocity) {
        return "Alt: " + altitude + "  Vel: " + velocity + " m/s";
    }

    /** Compact remaining/recovery line that stays on a single line at worst-case values. */
    public static String remainingLine(int remaining, String recovery) {
        return "Rem: " + (remaining < 0 ? "-" : remaining + "%") + "  Rec: " + recovery;
    }

    /** One short line for the failure reasons; wraps cleanly within 3 lines at 160 px. */
    public static String reasons(int flags) {
        StringBuilder out = new StringBuilder();
        if ((flags & FalconFlightMath.REASON_EFFICIENCY) != 0) out.append("efficiency <80%");
        if ((flags & FalconFlightMath.REASON_ENGINES) != 0) out.append(out.length() > 0 ? ", " : "").append("too many engine failures");
        if ((flags & FalconFlightMath.REASON_HARDWARE) != 0) out.append(out.length() > 0 ? ", " : "").append("no recovery hardware");
        return out.length() == 0 ? "" : "Failed: " + out;
    }

    /** Default Minecraft bitmap font width in pixels (ASCII), for layout unit tests. */
    public static int asciiWidth(String text) {
        int w = 0;
        for (int i = 0; i < text.length(); i++) {
            w += switch (text.charAt(i)) {
                case 'i', '!', '.', ',', ':', ';', '|' -> 2;
                case 'l', '\'' -> 3;
                case 'I', 't', ' ', '[', ']' -> 4;
                case 'f', 'k', '(', ')', '{', '}' -> 5;
                default -> 6;
            };
        }
        return w;
    }

    /** Word-wrapped line count at {@code maxWidth} px using {@link #asciiWidth(String)}. */
    public static int wrappedLineCount(String text, int maxWidth) {
        if (text.isEmpty()) return 0;
        int lines = 1;
        int lineW = 0;
        for (String word : text.split(" ")) {
            int ww = asciiWidth(word);
            if (lineW == 0) {
                lineW = ww;
            } else if (lineW + 4 + ww <= maxWidth) {
                lineW += 4 + ww;
            } else {
                lines++;
                lineW = ww;
            }
        }
        return lines;
    }
}
