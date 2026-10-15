package com.chazweimer.spacexworks.falcon;

import java.util.ArrayList;
import java.util.List;

/** TEST SHORTCUT `/spacexworks_test launch`: what still blocks the locked checklist, in checklist order (pure). */
public final class LaunchShortcut {
    private LaunchShortcut() {}

    public static final String PREFIX = "TEST SHORTCUT: launch not started: ";

    public static List<String> missing(boolean enginesMounted, boolean cartridge, boolean recoveryGo, boolean umbilicals,
                                       boolean fullLoad, boolean weatherGo, boolean record, boolean flightOpen,
                                       boolean staticFireRunning, boolean countdownRunning) {
        List<String> out = new ArrayList<>();
        if (countdownRunning) out.add("countdown already running");
        if (flightOpen) out.add("a flight is in progress");
        if (staticFireRunning) out.add("static fire running");
        if (record) out.add("previous flight/scrub record not cleared");
        if (!enginesMounted) out.add("engines (9 sea-level + MVac, none failed or due refurbish)");
        if (!cartridge) out.add("TEA-TEB");
        if (!recoveryGo) out.add("recovery hardware (4 grid fins + 4 landing legs)");
        if (!umbilicals) out.add("umbilicals");
        if (!fullLoad) out.add("full load");
        if (!weatherGo) out.add("weather NO-GO");
        return out;
    }

    public static String refusal(List<String> missing) {
        return PREFIX + (missing.isEmpty() ? "unknown" : String.join(", ", missing));
    }
}
