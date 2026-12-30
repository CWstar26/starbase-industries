package com.chazweimer.spacexworks.processing;

import com.chazweimer.spacexworks.registry.ModProcessing;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

public final class ProcessPortBlockEntity extends BlockEntity {
    @Nullable private BlockPos controller;

    public ProcessPortBlockEntity(BlockPos pos, BlockState state) {
        super(ModProcessing.PORT_BE.get(), pos, state);
    }

    @Nullable
    public ProcessControllerBlockEntity controller() {
        MachineHost host = host();
        return host instanceof ProcessControllerBlockEntity be ? be : null;
    }

    /** The linked controller, a processing tower or a pump jack. */
    @Nullable
    public MachineHost host() {
        if (controller == null || level == null || isRemoved() || !level.isLoaded(controller)) return null;
        if (level.getBlockEntity(controller) instanceof MachineHost be && !be.isRemoved() && be.isFormed()) return be;
        return null;
    }

    public void link(BlockPos pos) {
        if (pos.equals(controller)) return;
        controller = pos.immutable();
        changed();
    }

    public void unlink(BlockPos pos) {
        if (!pos.equals(controller)) return;
        controller = null;
        changed();
    }

    private void changed() {
        setChanged();
        if (level != null) level.invalidateCapabilities(worldPosition);
    }

    @Override protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (controller != null) tag.putLong("Controller", controller.asLong());
    }

    @Override protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        controller = tag.contains("Controller") ? BlockPos.of(tag.getLong("Controller")) : null;
    }
}
