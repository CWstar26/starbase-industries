package com.chazweimer.spacexworks.falcon;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

/** Idea 2: world flight log SavedData (every launch: booster serial, in-game day, landed or lost). */
public final class FlightLog extends SavedData {
    public static final String ID = "spacexworks_flight_log";
    /** Entries shown by /spacexworks flightlog. // PENDING CHAZ (display not specified; new question). */
    public static final int CHAT_ENTRIES = 10;

    private final FlightLogBook book = new FlightLogBook();

    public FlightLogBook book() {
        return book;
    }

    public static FlightLog get(ServerLevel level) {
        return level.getServer().overworld().getDataStorage()
                .computeIfAbsent(new SavedData.Factory<>(FlightLog::new, FlightLog::load), ID);
    }

    public static void record(ServerLevel level, String serial, FlightLogBook.Outcome outcome) {
        FlightLog log = get(level);
        log.book.add(serial, FlightLogBook.day(level.getDayTime()), outcome);
        log.setDirty();
    }

    public static FlightLog load(CompoundTag tag, HolderLookup.Provider registries) {
        FlightLog log = new FlightLog();
        ListTag list = tag.getList("Entries", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            CompoundTag e = list.getCompound(i);
            log.book.restore(new FlightLogBook.Entry(e.getInt("Flight"), e.getString("Serial"), e.getLong("Day"),
                    FlightLogBook.outcome(e.getString("Outcome"))));
        }
        return log;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        for (FlightLogBook.Entry entry : book.entries()) {
            CompoundTag e = new CompoundTag();
            e.putInt("Flight", entry.flight());
            e.putString("Serial", entry.serial());
            e.putLong("Day", entry.day());
            e.putString("Outcome", entry.outcome().name());
            list.add(e);
        }
        tag.put("Entries", list);
        return tag;
    }
}
