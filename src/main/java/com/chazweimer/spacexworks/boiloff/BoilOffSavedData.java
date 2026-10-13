package com.chazweimer.spacexworks.boiloff;

import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

/** Fractional millibuckets that have not yet reached 1 mB, kept per tank position and fluid. */
public final class BoilOffSavedData extends SavedData {
    public static final String ID = "spacexworks_boiloff";

    private final Map<Long, Map<String, Integer>> remainders = new HashMap<>();

    public BoilOffSavedData() {}

    public static BoilOffSavedData get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(new SavedData.Factory<>(BoilOffSavedData::new, BoilOffSavedData::load), ID);
    }

    public static BoilOffSavedData load(CompoundTag tag, HolderLookup.Provider registries) {
        BoilOffSavedData data = new BoilOffSavedData();
        ListTag entries = tag.getList("entries", Tag.TAG_COMPOUND);
        for (int i = 0; i < entries.size(); i++) {
            CompoundTag entry = entries.getCompound(i);
            long pos = entry.getLong("pos");
            String fluid = entry.getString("fluid");
            int remainder = entry.getInt("remainder");
            if (remainder > 0 && !fluid.isEmpty()) {
                data.remainders.computeIfAbsent(pos, key -> new HashMap<>()).put(fluid, remainder);
            }
        }
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag entries = new ListTag();
        remainders.forEach((pos, fluids) -> fluids.forEach((fluid, remainder) -> {
            if (remainder <= 0) {
                return;
            }
            CompoundTag entry = new CompoundTag();
            entry.putLong("pos", pos);
            entry.putString("fluid", fluid);
            entry.putInt("remainder", remainder);
            entries.add(entry);
        }));
        tag.put("entries", entries);
        return tag;
    }

    public int remainder(BlockPos pos, String fluidId) {
        Map<String, Integer> fluids = remainders.get(pos.asLong());
        if (fluids == null) {
            return 0;
        }
        return fluids.getOrDefault(fluidId, 0);
    }

    public void setRemainder(BlockPos pos, String fluidId, int remainder) {
        long key = pos.asLong();
        if (remainder <= 0) {
            Map<String, Integer> fluids = remainders.get(key);
            if (fluids == null) {
                return;
            }
            if (fluids.remove(fluidId) != null) {
                if (fluids.isEmpty()) {
                    remainders.remove(key);
                }
                setDirty();
            }
            return;
        }
        Map<String, Integer> fluids = remainders.computeIfAbsent(key, ignored -> new HashMap<>());
        Integer previous = fluids.put(fluidId, remainder);
        if (previous == null || previous != remainder) {
            setDirty();
        }
    }

    public void clearPos(BlockPos pos) {
        if (remainders.remove(pos.asLong()) != null) {
            setDirty();
        }
    }

    public void retain(BlockPos pos, java.util.Set<String> present) {
        Map<String, Integer> fluids = remainders.get(pos.asLong());
        if (fluids == null) {
            return;
        }
        boolean changed = fluids.keySet().retainAll(present);
        if (fluids.isEmpty()) {
            remainders.remove(pos.asLong());
            changed = true;
        }
        if (changed) {
            setDirty();
        }
    }
}
