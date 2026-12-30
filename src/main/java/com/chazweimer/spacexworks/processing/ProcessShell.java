package com.chazweimer.spacexworks.processing;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;

/** A casing; formed towers trim their corners into an octagonal column. Removing a casing stops its tower at once. */
public final class ProcessShell extends Block {
    public enum Shape implements StringRepresentable {
        PLAIN, FORMED, NW, NE, SE, SW;
        @Override public String getSerializedName() { return name().toLowerCase(java.util.Locale.ROOT); }
    }
    public static final EnumProperty<Shape> SHAPE = EnumProperty.create("shape", Shape.class);

    public ProcessShell(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(SHAPE, Shape.PLAIN));
    }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) { b.add(SHAPE); }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState next, boolean moved) {
        if (!state.is(next.getBlock()) && !level.isClientSide()) removed(level, pos);
        super.onRemove(state, level, pos, next, moved);
    }

    static void removed(Level level, BlockPos pos) {
        int maxHeight = 0;
        for (ProcessSpec spec : ProcessSpec.values()) maxHeight = Math.max(maxHeight, spec.height);
        for (int y = 0; y < maxHeight; y++) {
            for (int x = -2; x <= 2; x++) {
                for (int z = -2; z <= 2; z++) {
                    BlockPos p = pos.offset(x, -y, z);
                    if (!level.isLoaded(p)) continue;
                    BlockState s = level.getBlockState(p);
                    if (s.getBlock() instanceof ProcessControllerBlock controller
                            && level.getBlockEntity(p) instanceof ProcessControllerBlockEntity be && be.isFormed()) {
                        Direction facing = s.getValue(ProcessControllerBlock.FACING);
                        ProcessSpec spec = controller.spec();
                        BlockPos a = ProcessControllerBlockEntity.world(p, facing, 0, 0, 0);
                        BlockPos b = ProcessControllerBlockEntity.world(p, facing, 2, spec.height - 1, 2);
                        if (pos.getX() >= Math.min(a.getX(), b.getX()) && pos.getX() <= Math.max(a.getX(), b.getX())
                                && pos.getY() >= Math.min(a.getY(), b.getY()) && pos.getY() <= Math.max(a.getY(), b.getY())
                                && pos.getZ() >= Math.min(a.getZ(), b.getZ()) && pos.getZ() <= Math.max(a.getZ(), b.getZ())) {
                            be.shellRemoved(pos);
                        }
                    }
                }
            }
        }
    }
}
