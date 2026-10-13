package com.chazweimer.spacexworks.gigabay;

import com.chazweimer.spacexworks.registry.ModGigaBay;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/**
 * Locked Giga Bay layout: 9x9 footprint, 18 tall. Frame on all 12 edges, casing on floor/roof faces,
 * casing or glass on wall faces, hollow inside. Controller and ports go on wall faces only (not edges).
 */
public final class GigaBayStructure {
    public static final int WIDTH = GigaBayMath.WIDTH;
    public static final int HEIGHT = GigaBayMath.HEIGHT;

    public record Result(BlockPos min, List<BlockPos> energyPorts, List<BlockPos> itemPorts, List<BlockPos> fluidPorts) {}

    private GigaBayStructure() {}

    /** Try every horizontal inward direction from the controller; returns the formed layout or null. */
    @Nullable
    public static Result find(Level level, BlockPos controller) {
        for (Direction inward : Direction.Plane.HORIZONTAL) {
            Result result = tryInward(level, controller, inward);
            if (result != null) return result;
        }
        return null;
    }

    @Nullable
    private static Result tryInward(Level level, BlockPos controller, Direction inward) {
        if (!level.getBlockState(controller.relative(inward)).isAir()) return null;
        Direction side = inward.getClockWise();
        BlockPos start = null;
        for (int i = 1; i < WIDTH; i++) {
            BlockPos p = controller.relative(side.getOpposite(), i);
            if (level.getBlockState(p).is(ModGigaBay.FRAME.get())) { start = p; break; }
        }
        if (start == null) return null;
        int bottom = Integer.MIN_VALUE;
        for (int i = 1; i < HEIGHT; i++) {
            BlockPos p = controller.below(i);
            if (level.getBlockState(p).is(ModGigaBay.FRAME.get())) { bottom = p.getY(); break; }
        }
        if (bottom == Integer.MIN_VALUE) return null;
        BlockPos a = new BlockPos(start.getX(), bottom, start.getZ());
        BlockPos b = a.relative(side, WIDTH - 1).relative(inward, WIDTH - 1).above(HEIGHT - 1);
        BlockPos min = new BlockPos(Math.min(a.getX(), b.getX()), a.getY(), Math.min(a.getZ(), b.getZ()));
        return validate(level, min, controller);
    }

    @Nullable
    public static Result validate(Level level, BlockPos min, BlockPos controller) {
        List<BlockPos> energy = new ArrayList<>();
        List<BlockPos> items = new ArrayList<>();
        List<BlockPos> fluids = new ArrayList<>();
        int controllers = 0;
        for (int y = 0; y < HEIGHT; y++) {
            for (int x = 0; x < WIDTH; x++) {
                for (int z = 0; z < WIDTH; z++) {
                    BlockPos pos = min.offset(x, y, z);
                    BlockState state = level.getBlockState(pos);
                    switch (GigaBayMath.classify(x, y, z)) {
                        case EDGE -> { if (!state.is(ModGigaBay.FRAME.get())) return null; }
                        case FLOOR_ROOF -> { if (!state.is(ModGigaBay.CASING.get())) return null; }
                        case INSIDE -> { if (!state.isAir()) return null; }
                        case WALL -> {
                            if (state.is(ModGigaBay.CASING.get()) || state.is(ModGigaBay.GLASS.get())) break;
                            if (state.is(ModGigaBay.CONTROLLER.get())) {
                                if (!pos.equals(controller)) return null;
                                controllers++;
                            } else if (state.is(ModGigaBay.ENERGY_PORT.get())) {
                                energy.add(pos.immutable());
                            } else if (state.is(ModGigaBay.ITEM_PORT.get())) {
                                items.add(pos.immutable());
                            } else if (state.is(ModGigaBay.FLUID_PORT.get())) {
                                fluids.add(pos.immutable());
                            } else {
                                return null;
                            }
                        }
                    }
                }
            }
        }
        if (controllers != 1 || energy.isEmpty() || items.isEmpty()) return null;
        return new Result(min, List.copyOf(energy), List.copyOf(items), List.copyOf(fluids));
    }
}
