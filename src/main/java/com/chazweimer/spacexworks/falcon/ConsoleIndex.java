package com.chazweimer.spacexworks.falcon;

import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import org.jetbrains.annotations.Nullable;

/** Loaded launch consoles, so a landing zone can bind without scanning the world. */
public final class ConsoleIndex {
    private static final Map<ServerLevel, Set<BlockPos>> CONSOLES = new WeakHashMap<>();

    private ConsoleIndex() {}

    public static void add(ServerLevel level, BlockPos pos) {
        CONSOLES.computeIfAbsent(level, key -> new HashSet<>()).add(pos.immutable());
    }

    public static void remove(ServerLevel level, BlockPos pos) {
        Set<BlockPos> set = CONSOLES.get(level);
        if (set != null) {
            set.remove(pos);
        }
    }

    @Nullable
    public static LaunchConsoleBlockEntity nearest(ServerLevel level, BlockPos from, int blocks) {
        Set<BlockPos> set = CONSOLES.get(level);
        if (set == null) {
            return null;
        }
        double max = (double) blocks * blocks;
        LaunchConsoleBlockEntity best = null;
        double bestDistance = Double.MAX_VALUE;
        for (BlockPos pos : set) {
            double distance = pos.distSqr(from);
            if (distance <= max && distance < bestDistance
                    && level.getBlockEntity(pos) instanceof LaunchConsoleBlockEntity console) {
                best = console;
                bestDistance = distance;
            }
        }
        return best;
    }

    /**
     * The loaded console wrench-linked to the strongback base {@code base}, or null. Linked consoles sit within
     * {@link ConsoleLink#MAX_DISTANCE} of their base; if several are linked to one base, the nearest wins.
     */
    @Nullable
    public static LaunchConsoleBlockEntity linkedTo(ServerLevel level, BlockPos base) {
        Set<BlockPos> set = CONSOLES.get(level);
        if (set == null) {
            return null;
        }
        double max = (double) ConsoleLink.MAX_DISTANCE * ConsoleLink.MAX_DISTANCE;
        LaunchConsoleBlockEntity best = null;
        double bestDistance = Double.MAX_VALUE;
        for (BlockPos pos : set) {
            double distance = pos.distSqr(base);
            if (distance <= max && distance < bestDistance
                    && level.getBlockEntity(pos) instanceof LaunchConsoleBlockEntity console
                    && base.equals(console.linkedBase())) {
                best = console;
                bestDistance = distance;
            }
        }
        return best;
    }
}
