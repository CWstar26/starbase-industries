package com.chazweimer.spacexworks.falcon;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Idea 2: pure flight log contents (no Minecraft types), wrapped by the FlightLog SavedData. */
public final class FlightLogBook {
    /** SCRUBBED = pad abort (Q34): logged, never counted as a booster flight. */
    /** EXPENDED (Q49) = expendable booster after a good ascent: a successful mission, not a loss. */
    public enum Outcome {
        LANDED, LOST, SCRUBBED, EXPENDED;

        /** Q49: a landed booster or an expended one after a good ascent completed the mission. */
        public boolean missionSuccess() {
            return this == LANDED || this == EXPENDED;
        }
    }

    public record Entry(int flight, String serial, long day, Outcome outcome) {
        public String line() {
            return "#" + flight + "  " + (serial.isEmpty() ? "(no serial)" : serial) + "  Day " + day + "  "
                    + switch (outcome) {
                        case LANDED -> "Landed";
                        case LOST -> "Lost";
                        case SCRUBBED -> "Scrubbed (pad abort)";
                        case EXPENDED -> "Expended";
                    };
        }
    }

    private final List<Entry> entries = new ArrayList<>();

    /** In-game day number, 1-based (day 1 is the world's first day). */
    public static long day(long dayTime) {
        return Math.max(0L, dayTime) / 24000L + 1L;
    }

    public static Outcome outcome(String name) {
        try {
            return Outcome.valueOf(name);
        } catch (IllegalArgumentException ex) {
            return Outcome.LOST;
        }
    }

    public Entry add(String serial, long day, Outcome outcome) {
        Entry entry = new Entry(entries.size() + 1, serial == null ? "" : serial, day, outcome);
        entries.add(entry);
        return entry;
    }

    /** Restores a saved entry as-is. */
    public void restore(Entry entry) {
        entries.add(entry);
    }

    public List<Entry> entries() {
        return Collections.unmodifiableList(entries);
    }

    /** The newest {@code count} entries, oldest first. */
    public List<Entry> last(int count) {
        int from = Math.max(0, entries.size() - Math.max(0, count));
        return entries().subList(from, entries.size());
    }
}
