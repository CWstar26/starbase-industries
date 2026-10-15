package com.chazweimer.spacexworks.gigabay;

import java.util.ArrayList;
import java.util.Collection;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * vis-5: the Giga Bay layout around a placed controller and the inventory maths for the survival auto-build.
 * Pure (no Minecraft classes). Bay-local coordinates: x along the front wall (left to right as seen by the player
 * facing the controller), y up, z inward from the front wall (z 0). Zones come from {@link GigaBayMath#classify};
 * the controller sits in the middle of the front wall one block up, energy and item ports to its left, fluid to its right
 * (the same layout /spacexworks_test buildall uses).
 */
public final class GigaBayAutoBuild {
    private GigaBayAutoBuild() {}

    public static final int WIDTH = GigaBayMath.WIDTH, HEIGHT = GigaBayMath.HEIGHT;
    public static final int CONTROLLER_X = WIDTH / 2, PORT_Y = 1, ENERGY_PORT_X = CONTROLLER_X - 2,
            ITEM_PORT_X = CONTROLLER_X - 1, FLUID_PORT_X = CONTROLLER_X + 1;

    /** Blocks the build places (the controller is already there). Order = the order the missing list is reported in. */
    public enum Part { FRAME, CASING, ENERGY_PORT, ITEM_PORT, FLUID_PORT }

    public record Step(Part part, int x, int y, int z) {}

    /** Inside cell that must end up empty (replaceable blocks there are cleared, free). */
    public record Cell(int x, int y, int z) {}

    /** Every block of the formed bay except the controller, bottom layer first (one block per tick). */
    public static List<Step> steps() {
        List<Step> out = new ArrayList<>();
        for (int y = 0; y < HEIGHT; y++) {
            for (int z = 0; z < WIDTH; z++) {
                for (int x = 0; x < WIDTH; x++) {
                    Part p = partAt(x, y, z);
                    if (p != null) out.add(new Step(p, x, y, z));
                }
            }
        }
        return out;
    }

    public static List<Cell> inside() {
        List<Cell> out = new ArrayList<>();
        for (int y = 0; y < HEIGHT; y++)
            for (int z = 0; z < WIDTH; z++)
                for (int x = 0; x < WIDTH; x++)
                    if (GigaBayMath.classify(x, y, z) == GigaBayMath.Zone.INSIDE) out.add(new Cell(x, y, z));
        return out;
    }

    public static boolean isController(int x, int y, int z) {
        return x == CONTROLLER_X && y == PORT_Y && z == 0;
    }

    /** What goes at a bay-local position: null for the controller's own spot and the hollow inside. */
    public static Part partAt(int x, int y, int z) {
        if (isController(x, y, z)) return null;
        return switch (GigaBayMath.classify(x, y, z)) {
            case EDGE -> Part.FRAME;
            case FLOOR_ROOF -> Part.CASING;
            case INSIDE -> null;
            case WALL -> {
                if (z == 0 && y == PORT_Y) {
                    if (x == ENERGY_PORT_X) yield Part.ENERGY_PORT;
                    if (x == ITEM_PORT_X) yield Part.ITEM_PORT;
                    if (x == FLUID_PORT_X) yield Part.FLUID_PORT;
                }
                yield Part.CASING;
            }
        };
    }

    /** Blocks needed for the steps still to place (positions already correct are left out by the caller: not charged). */
    public static Map<Part, Integer> required(Collection<Step> toPlace) {
        Map<Part, Integer> out = new EnumMap<>(Part.class);
        for (Step s : toPlace) out.merge(s.part(), 1, Integer::sum);
        return out;
    }

    /** Shortfall per part, in {@link Part} order; empty when the player carries enough of everything. */
    public static Map<Part, Integer> missing(Map<Part, Integer> required, Map<Part, Integer> have) {
        Map<Part, Integer> out = new LinkedHashMap<>();
        for (Part p : Part.values()) {
            int short_ = required.getOrDefault(p, 0) - have.getOrDefault(p, 0);
            if (short_ > 0) out.put(p, short_);
        }
        return out;
    }

    /**
     * The start decision. Creative: always starts and takes nothing. Survival: starts only with nothing missing and then
     * takes exactly what is required; when anything is short it takes nothing at all.
     */
    public record Plan(boolean start, Map<Part, Integer> missing, Map<Part, Integer> take) {}

    public static Plan plan(Map<Part, Integer> required, Map<Part, Integer> have, boolean creative) {
        if (creative) return new Plan(true, Map.of(), Map.of());
        Map<Part, Integer> miss = missing(required, have);
        if (!miss.isEmpty()) return new Plan(false, miss, Map.of());
        Map<Part, Integer> take = new EnumMap<>(Part.class);
        required.forEach((p, n) -> { if (n > 0) take.put(p, n); });
        return new Plan(true, Map.of(), take);
    }

    /** "12 Giga Bay Frame, 3 Giga Bay Casing" from a missing map and display names per part. */
    public static String describe(Map<Part, Integer> missing, Map<Part, String> names) {
        StringBuilder sb = new StringBuilder();
        for (Map.Entry<Part, Integer> e : missing.entrySet()) {
            if (sb.length() > 0) sb.append(", ");
            sb.append(e.getValue()).append(' ').append(names.getOrDefault(e.getKey(), e.getKey().name()));
        }
        return sb.toString();
    }

    /** What the auto-build does at one shell position. */
    public enum Action { SKIP, PLACE, DIG_AND_PLACE, BLOCKED }

    /** Facts about the block at a position (filled in from the world by GigaBayBuilder). */
    public record Found(boolean air, boolean replaceable, boolean correct, boolean blockEntity, boolean fluid,
                        boolean unbreakable, boolean ore, boolean terrain) {}

    /** The bottom layer (bay y 0, one block below the controller) is the only one that may go into the ground. */
    public static final int DIG_LAYER = 0;

    /**
     * vis-5 ground rule. Already correct: skipped (not charged). Fluids (incl. waterlogged): refused anywhere.
     * Air or replaceable: placed. Ordinary terrain (dirt/stone/sand/gravel/shovel terrain) in the bottom layer only:
     * dug out (drops as if mined; none in creative) and placed. Block entities, ores, unbreakable blocks, and anything
     * solid above the bottom layer: refused.
     */
    public static Action action(int y, Found f) {
        if (f.correct()) return Action.SKIP;
        if (f.fluid()) return Action.BLOCKED;
        if (f.air() || (f.replaceable() && !f.blockEntity())) return Action.PLACE;
        if (y == DIG_LAYER && f.terrain() && !f.blockEntity() && !f.unbreakable() && !f.ore()) return Action.DIG_AND_PLACE;
        return Action.BLOCKED;
    }
}
