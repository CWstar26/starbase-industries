package com.chazweimer.spacexworks.sideconfig;

import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import org.jetbrains.annotations.Nullable;

/** A block entity with a side configuration: saved in its NBT, synced to clients, and read by its capabilities. */
public interface SideConfigHost {
    String TAG = "SideConfig";

    SideConfig sideConfig();

    /** The block's front as a face index, or -1 for blocks without a front (labelled by compass instead). */
    static int front(BlockState state) {
        if (state.hasProperty(BlockStateProperties.HORIZONTAL_FACING)) {
            return state.getValue(BlockStateProperties.HORIZONTAL_FACING).get3DDataValue();
        }
        return -1;
    }

    static void save(SideConfig config, CompoundTag tag) {
        tag.putIntArray(TAG, config.toArray());
    }

    static void load(SideConfig config, CompoundTag tag) {
        config.load(tag.contains(TAG) ? tag.getIntArray(TAG) : null);
    }

    /** Server: cycle one face, save, resync the client copy and make neighbours re-query the capability. */
    static void cycle(BlockEntity be, SideConfig config, int face) {
        if (face < 0 || face >= SideConfig.FACES || be.getLevel() == null || be.getLevel().isClientSide()) {
            return;
        }
        config.cycle(face);
        be.setChanged();
        BlockState state = be.getBlockState();
        be.getLevel().sendBlockUpdated(be.getBlockPos(), state, state, Block.UPDATE_CLIENTS);
        be.getLevel().invalidateCapabilities(be.getBlockPos());
        // Neighbours (pipes, cables) re-check their connection.
        be.getLevel().updateNeighborsAt(be.getBlockPos(), state.getBlock());
    }

    static FaceMode mode(SideConfig config, @Nullable Direction side) {
        return Gated.mode(config, side);
    }
}
