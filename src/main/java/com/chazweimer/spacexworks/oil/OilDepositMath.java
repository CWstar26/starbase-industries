package com.chazweimer.spacexworks.oil;

import javax.annotation.Nullable;

/** Pure deposit placement from the world seed (no Minecraft types, so unit tests can use it). */
public final class OilDepositMath {
    private OilDepositMath() {}

    /** A deposit: its centre block and its full size in mB. */
    public record Deposit(int x, int y, int z, int capacity) {
        public long key() { return ((long) (x >> 4) & 0xFFFFFFFFL) | (((long) (z >> 4) & 0xFFFFFFFFL) << 32); }
    }

    static long mix(long seed, int a, int b, long salt) {
        long h = seed ^ salt;
        h ^= (long) a * 0x9E3779B97F4A7C15L;
        h = Long.rotateLeft(h, 27) * 0x3C79AC492BA7B653L;
        h ^= (long) b * 0xC2B2AE3D27D4EB4FL;
        h ^= h >>> 33;
        h *= 0xFF51AFD7ED558CCDL;
        h ^= h >>> 33;
        h *= 0xC4CEB9FE1A85EC53L;
        h ^= h >>> 33;
        return h;
    }

    private static int pick(long h, int bound) {
        return (int) Math.floorMod(h, bound);
    }

    /** The deposit of the region that contains this chunk, if the region's deposit is in this chunk. */
    @Nullable
    public static Deposit depositInChunk(long seed, int chunkX, int chunkZ) {
        int rx = Math.floorDiv(chunkX, VanillaFixTuning.DEPOSIT_REGION_CHUNKS_X);
        int rz = Math.floorDiv(chunkZ, VanillaFixTuning.DEPOSIT_REGION_CHUNKS_Z);
        long h = mix(seed, rx, rz, 0x4F494C4445504F53L);
        int cells = VanillaFixTuning.DEPOSIT_REGION_CHUNKS_X * VanillaFixTuning.DEPOSIT_REGION_CHUNKS_Z;
        int cell = pick(h, cells);
        int cx = rx * VanillaFixTuning.DEPOSIT_REGION_CHUNKS_X + cell % VanillaFixTuning.DEPOSIT_REGION_CHUNKS_X;
        int cz = rz * VanillaFixTuning.DEPOSIT_REGION_CHUNKS_Z + cell / VanillaFixTuning.DEPOSIT_REGION_CHUNKS_X;
        if (cx != chunkX || cz != chunkZ) return null;
        long p = mix(seed, cx, cz, 0x504F534954494F4EL);
        int x = cx * 16 + pick(p, 16);
        int z = cz * 16 + pick(p >>> 8, 16);
        int span = VanillaFixTuning.DEPOSIT_MAX_Y - VanillaFixTuning.DEPOSIT_MIN_Y + 1;
        int y = VanillaFixTuning.DEPOSIT_MIN_Y + pick(p >>> 16, span);
        int range = VanillaFixTuning.DEPOSIT_MAX_MB - VanillaFixTuning.DEPOSIT_MIN_MB + 1;
        // Round to whole buckets so the numbers read nicely.
        int capacity = VanillaFixTuning.DEPOSIT_MIN_MB + pick(p >>> 24, range / 1000 + 1) * 1000;
        capacity = Math.min(capacity, VanillaFixTuning.DEPOSIT_MAX_MB);
        return new Deposit(x, y, z, capacity);
    }

    /** Compass direction from {@code from} to the deposit, as a translation key suffix. */
    public static String direction(Deposit d, int fromX, int fromZ) {
        double dx = d.x() - fromX;
        double dz = d.z() - fromZ;
        if (Math.abs(dx) < 1 && Math.abs(dz) < 1) return "here";
        double angle = Math.toDegrees(Math.atan2(dx, -dz)); // 0 = north, 90 = east
        if (angle < 0) angle += 360;
        String[] names = {"north", "north_east", "east", "south_east", "south", "south_west", "west", "north_west"};
        return names[(int) Math.floor((angle + 22.5) / 45.0) % 8];
    }
}
