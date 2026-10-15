package com.chazweimer.spacexworks.sideconfig;

import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.items.IItemHandler;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/** Item, fluid and energy views of a handler gated by one face's mode (decisions in {@link SideGate}). */
public final class Gated {
    private Gated() {}

    public static FaceMode mode(SideConfig config, @Nullable Direction side) {
        return config.get(side == null ? SideConfig.NO_SIDE : side.get3DDataValue());
    }

    @Nullable
    public static IItemHandler items(@Nullable IItemHandler handler, FaceMode mode) {
        return handler == null ? null : SideGate.expose(mode, () -> new Items(handler, mode));
    }

    @Nullable
    public static IFluidHandler fluids(@Nullable IFluidHandler handler, FaceMode mode) {
        return handler == null ? null : SideGate.expose(mode, () -> new Fluids(handler, mode));
    }

    @Nullable
    public static IEnergyStorage energy(@Nullable IEnergyStorage handler, FaceMode mode) {
        return handler == null ? null : SideGate.expose(mode, () -> new Energy(handler, mode));
    }

    private record Items(IItemHandler h, FaceMode mode) implements IItemHandler {
        @Override public int getSlots() { return h.getSlots(); }
        @Override public @NotNull ItemStack getStackInSlot(int slot) { return h.getStackInSlot(slot); }
        @Override public @NotNull ItemStack insertItem(int slot, @NotNull ItemStack stack, boolean simulate) {
            return SideGate.insert(mode, stack, () -> h.insertItem(slot, stack, simulate));
        }
        @Override public @NotNull ItemStack extractItem(int slot, int amount, boolean simulate) {
            return SideGate.extract(mode, ItemStack.EMPTY, () -> h.extractItem(slot, amount, simulate));
        }
        @Override public int getSlotLimit(int slot) { return h.getSlotLimit(slot); }
        @Override public boolean isItemValid(int slot, @NotNull ItemStack stack) {
            return SideGate.canInsert(mode, () -> h.isItemValid(slot, stack));
        }
    }

    private record Fluids(IFluidHandler h, FaceMode mode) implements IFluidHandler {
        @Override public int getTanks() { return h.getTanks(); }
        @Override public @NotNull FluidStack getFluidInTank(int tank) { return h.getFluidInTank(tank); }
        @Override public int getTankCapacity(int tank) { return h.getTankCapacity(tank); }
        @Override public boolean isFluidValid(int tank, @NotNull FluidStack stack) {
            return SideGate.canInsert(mode, () -> h.isFluidValid(tank, stack));
        }
        @Override public int fill(FluidStack resource, FluidAction action) {
            return SideGate.insertAmount(mode, () -> h.fill(resource, action));
        }
        @Override public @NotNull FluidStack drain(FluidStack resource, FluidAction action) {
            return SideGate.extract(mode, FluidStack.EMPTY, () -> h.drain(resource, action));
        }
        @Override public @NotNull FluidStack drain(int maxDrain, FluidAction action) {
            return SideGate.extract(mode, FluidStack.EMPTY, () -> h.drain(maxDrain, action));
        }
    }

    private record Energy(IEnergyStorage h, FaceMode mode) implements IEnergyStorage {
        @Override public int receiveEnergy(int toReceive, boolean simulate) {
            return SideGate.insertAmount(mode, () -> h.receiveEnergy(toReceive, simulate));
        }
        @Override public int extractEnergy(int toExtract, boolean simulate) {
            return SideGate.extractAmount(mode, () -> h.extractEnergy(toExtract, simulate));
        }
        @Override public int getEnergyStored() { return h.getEnergyStored(); }
        @Override public int getMaxEnergyStored() { return h.getMaxEnergyStored(); }
        @Override public boolean canExtract() { return SideGate.canExtract(mode, h::canExtract); }
        @Override public boolean canReceive() { return SideGate.canInsert(mode, h::canReceive); }
    }
}
