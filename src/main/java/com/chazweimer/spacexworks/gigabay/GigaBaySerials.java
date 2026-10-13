package com.chazweimer.spacexworks.gigabay;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

/** Per-world incrementing Falcon 9 serial counter (format is a placeholder pending Chaz). */
public final class GigaBaySerials extends SavedData {
    public static final String ID = "spacexworks_falcon_serials";
    private int next = 1;

    public static String format(int number) {
        return GigaBayMath.serial(number);
    }

    public static String nextSerial(ServerLevel level) {
        GigaBaySerials data = level.getServer().overworld().getDataStorage()
                .computeIfAbsent(new SavedData.Factory<>(GigaBaySerials::new, GigaBaySerials::load), ID);
        String serial = format(data.next++);
        data.setDirty();
        return serial;
    }

    public static GigaBaySerials load(CompoundTag tag, HolderLookup.Provider registries) {
        GigaBaySerials data = new GigaBaySerials();
        data.next = Math.max(1, tag.getInt("next"));
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putInt("next", next);
        return tag;
    }
}
