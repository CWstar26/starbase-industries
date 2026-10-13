package com.chazweimer.spacexworks.falcon;

import com.chazweimer.spacexworks.merlin.MerlinType;
import net.minecraft.nbt.CompoundTag;
import org.jetbrains.annotations.Nullable;

/** One saved engine mount on a flight record. */
public final class MountedEngine {
    public static final int EMPTY = 0;
    public static final int NOMINAL = 1;
    public static final int DEGRADED = 2;
    public static final int SHUTDOWN = 3;
    public static final int FAILURE = 4;
    public static final int LOST = 5;

    public boolean present;
    public int efficiency;
    public int flightCount;
    /** Q43: flight count at last refurbishment, carried through the flight. */
    public int refurbishedAt;
    @Nullable
    public MerlinType type;
    public int code = EMPTY;

    public CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        tag.putBoolean("Present", present);
        tag.putInt("Efficiency", efficiency);
        tag.putInt("Flights", flightCount);
        tag.putInt("RefurbishedAt", refurbishedAt);
        if (type != null) {
            tag.putString("Type", type.id());
        }
        tag.putInt("Code", code);
        return tag;
    }

    public static MountedEngine load(CompoundTag tag) {
        MountedEngine engine = new MountedEngine();
        engine.present = tag.getBoolean("Present");
        engine.efficiency = tag.getInt("Efficiency");
        engine.flightCount = tag.getInt("Flights");
        engine.refurbishedAt = tag.getInt("RefurbishedAt");
        engine.type = MerlinType.byId(tag.getString("Type"));
        engine.code = tag.getInt("Code");
        if (engine.type == null) {
            engine.present = false;
        }
        return engine;
    }
}
