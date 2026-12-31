package com.chazweimer.spacexworks.falcon;

import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import org.jetbrains.annotations.Nullable;

/** Loaded launch consoles, so a strongback can find its linked console without scanning the world. */
public final class ConsoleIndex {
    private static final Map<ServerLevel, Set<BlockPos>> CONSOLES = new WeakHashMap<>();

    private ConsoleIndex() {}

    /** Loaded launch consoles in this level (copy). */
    public static java.util.List<BlockPos> consoles(ServerLevel level) {
        Set<BlockPos> set = CONSOLES.get(level);
        return set == null ? java.util.List.of() : new java.util.ArrayList<>(set);
    }

    public static void add(ServerLevel level, BlockPos pos) {
        CONSOLES.computeIfAbsent(level, key -> new HashSet<>()).add(pos.immutable());
    }

    public static void remove(ServerLevel level, BlockPos pos) {
        Set<BlockPos> set = CONSOLES.get(level);
        if (set != null) {
            set.remove(pos);
        }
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
