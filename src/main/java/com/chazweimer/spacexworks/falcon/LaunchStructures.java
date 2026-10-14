package com.chazweimer.spacexworks.falcon;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;

/** World adapter for {@link LaunchStructure} (A3). */
public final class LaunchStructures {
    private LaunchStructures() {}

    public static LaunchStructure.Probe probe(BlockGetter level, BlockPos vehicle) {
        return new LaunchStructure.Probe() {
            @Override
            public boolean pad(int dx, int dy, int dz) {
                return level.getBlockState(vehicle.offset(dx, dy, dz)).getBlock() instanceof LaunchPadBlock;
            }

            @Override
            public boolean strongback(int dx, int dy, int dz) {
                return level.getBlockState(vehicle.offset(dx, dy, dz)).getBlock() instanceof StrongbackBlock;
            }
        };
    }

    public static int side(Direction toStrongback) {
        return switch (toStrongback) {
            case NORTH -> 0;
            case SOUTH -> 1;
            case WEST -> 2;
            default -> 3;
        };
    }

    /** Full pad under {@code vehicle} and the 57-tall strongback on the {@code toStrongback} edge. */
    public static boolean valid(BlockGetter level, BlockPos vehicle, Direction toStrongback) {
        return toStrongback.getAxis().isHorizontal()
                && LaunchStructure.valid(probe(level, vehicle), side(toStrongback));
    }

    /** Direction from vehicle to a valid strongback, or null. */
    public static Direction validDirection(BlockGetter level, BlockPos vehicle) {
        int side = LaunchStructure.validSide(probe(level, vehicle));
        return switch (side) {
            case 0 -> Direction.NORTH;
            case 1 -> Direction.SOUTH;
            case 2 -> Direction.WEST;
            case 3 -> Direction.EAST;
            default -> null;
        };
    }
}
