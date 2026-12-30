package com.chazweimer.spacexworks.oil;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * Underground crude oil deposits. Where a deposit is and how much it holds is computed from the world seed
 * ({@link OilDepositMath}), so existing worlds get deposits without new world generation and nothing is placed in
 * the terrain. Only the amount already pumped is stored, in level saved data, once a deposit is tapped.
 */
public final class OilDeposits extends SavedData {
    public static final String ID = "spacexworks_oil_deposits";

    private final Map<Long, Integer> pumped = new HashMap<>();

    public OilDeposits() {}

    public static OilDeposits get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(new SavedData.Factory<>(OilDeposits::new, OilDeposits::load), ID);
    }

    public static OilDeposits load(CompoundTag tag, HolderLookup.Provider registries) {
        OilDeposits data = new OilDeposits();
        ListTag list = tag.getList("pumped", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            CompoundTag e = list.getCompound(i);
            data.pumped.put(e.getLong("chunk"), e.getInt("amount"));
        }
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        pumped.forEach((chunk, amount) -> {
            CompoundTag e = new CompoundTag();
            e.putLong("chunk", chunk);
            e.putInt("amount", amount);
            list.add(e);
        });
        tag.put("pumped", list);
        return tag;
    }

    public int remaining(OilDepositMath.Deposit d) {
        return Math.max(0, d.capacity() - pumped.getOrDefault(d.key(), 0));
    }

    /** Takes up to {@code amount} mB out of the deposit and returns how much was taken. */
    public int extract(OilDepositMath.Deposit d, int amount) {
        int taken = Math.min(amount, remaining(d));
        if (taken > 0) {
            pumped.merge(d.key(), taken, Integer::sum);
            setDirty();
        }
        return taken;
    }

    public static boolean hasDeposits(Level level) {
        return level.dimension() == Level.OVERWORLD;
    }

    /**
     * The deposit a pump jack whose 3x3 footprint is centred on {@code centre} (the middle column) sits over:
     * the deposit's column must be inside the footprint and the deposit must be below the jack's floor.
     */
    public static Optional<OilDepositMath.Deposit> depositUnder(ServerLevel level, BlockPos centre, int floorY) {
        if (!hasDeposits(level)) return Optional.empty();
        long seed = level.getSeed();
        OilDepositMath.Deposit best = null;
        for (int cx = (centre.getX() - 1) >> 4; cx <= (centre.getX() + 1) >> 4; cx++) {
            for (int cz = (centre.getZ() - 1) >> 4; cz <= (centre.getZ() + 1) >> 4; cz++) {
                OilDepositMath.Deposit d = OilDepositMath.depositInChunk(seed, cx, cz);
                if (d == null) continue;
                if (Math.abs(d.x() - centre.getX()) <= 1 && Math.abs(d.z() - centre.getZ()) <= 1 && d.y() < floorY) {
                    best = d;
                }
            }
        }
        return Optional.ofNullable(best);
    }

    /** Nearest deposit within {@code range} blocks (3D) of {@code from}. */
    public static Optional<OilDepositMath.Deposit> nearest(ServerLevel level, BlockPos from, int range) {
        if (!hasDeposits(level)) return Optional.empty();
        long seed = level.getSeed();
        OilDepositMath.Deposit best = null;
        double bestDist = Double.MAX_VALUE;
        for (int cx = (from.getX() - range) >> 4; cx <= (from.getX() + range) >> 4; cx++) {
            for (int cz = (from.getZ() - range) >> 4; cz <= (from.getZ() + range) >> 4; cz++) {
                OilDepositMath.Deposit d = OilDepositMath.depositInChunk(seed, cx, cz);
                if (d == null) continue;
                double dist = distance(d, from);
                if (dist <= range && dist < bestDist) {
                    best = d;
                    bestDist = dist;
                }
            }
        }
        return Optional.ofNullable(best);
    }

    public static double distance(OilDepositMath.Deposit d, BlockPos from) {
        double dx = d.x() - from.getX();
        double dy = d.y() - from.getY();
        double dz = d.z() - from.getZ();
        return Math.sqrt(dx * dx + dy * dy + dz * dz);
    }

    public static String direction(OilDepositMath.Deposit d, BlockPos from) {
        return OilDepositMath.direction(d, from.getX(), from.getZ());
    }

    public static BlockPos pos(OilDepositMath.Deposit d) { return new BlockPos(d.x(), d.y(), d.z()); }
}
