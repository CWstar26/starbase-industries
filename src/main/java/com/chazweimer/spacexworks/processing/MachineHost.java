package com.chazweimer.spacexworks.processing;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;

/** A multiblock controller that shared process ports (fluid in, fluid out, energy) can link to. */
public interface MachineHost {
    boolean isFormed();
    boolean isRemoved();
    BlockPos getBlockPos();
    IFluidHandler inputHandler();
    IFluidHandler outputHandler();
    IEnergyStorage energyStorage();
    void shellRemoved(BlockPos p);
    void openFromPort(ServerPlayer player);
}
