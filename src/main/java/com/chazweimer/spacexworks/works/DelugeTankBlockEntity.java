package com.chazweimer.spacexworks.works;

import com.chazweimer.spacexworks.registry.ModFluids;
import com.chazweimer.spacexworks.registry.ModWorks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;

/**
 * Deluge water tank (locked 24a: 3x3x4, 100,000 mB). Also used by the deluge pressurizer, a single block that holds
 * liquid nitrogen (capacity my choice, not locked: 20,000 mB).
 */
public final class DelugeTankBlockEntity extends WorksBlockEntity {
    public static final int PRESSURIZER_LN2_CAPACITY = 20_000;
    private int fluid;

    public DelugeTankBlockEntity(BlockPos pos, BlockState state) {
        super(pos, state);
    }

    public boolean pressurizer() { return kind() == WorksKind.DELUGE_PRESSURIZER; }
    public int capacity() { return pressurizer() ? PRESSURIZER_LN2_CAPACITY : Phase3Tuning.DELUGE_TANK_CAPACITY; }
    public int fluid() { return fluid; }

    public int drainFluid(int amount) {
        int n = Math.max(0, Math.min(amount, fluid));
        fluid -= n;
        if (n > 0) setChanged();
        return n;
    }

    public int addFluid(int amount) {
        int n = Math.max(0, Math.min(amount, capacity() - fluid));
        fluid += n;
        if (n > 0) setChanged();
        return n;
    }

    private boolean accepts(FluidStack s) {
        return pressurizer() ? s.getFluid() == ModFluids.LIQUID_NITROGEN.still().get() : s.getFluid() == Fluids.WATER;
    }

    private final IFluidHandler handler = new IFluidHandler() {
        @Override public int getTanks() { return 1; }
        @Override public FluidStack getFluidInTank(int tank) {
            if (fluid <= 0) return FluidStack.EMPTY;
            return new FluidStack(pressurizer() ? ModFluids.LIQUID_NITROGEN.still().get() : Fluids.WATER, fluid);
        }
        @Override public int getTankCapacity(int tank) { return capacity(); }
        @Override public boolean isFluidValid(int tank, FluidStack stack) { return accepts(stack); }
        @Override public int fill(FluidStack resource, FluidAction action) {
            if (!isFormed() || resource.isEmpty() || !accepts(resource)) return 0;
            int n = Math.min(resource.getAmount(), capacity() - fluid);
            if (action.execute() && n > 0) { fluid += n; setChanged(); }
            return Math.max(0, n);
        }
        @Override public FluidStack drain(FluidStack resource, FluidAction action) {
            if (resource.isEmpty() || !accepts(resource)) return FluidStack.EMPTY;
            return drain(resource.getAmount(), action);
        }
        @Override public FluidStack drain(int maxDrain, FluidAction action) {
            int n = Math.min(maxDrain, fluid);
            if (n <= 0) return FluidStack.EMPTY;
            FluidStack out = new FluidStack(pressurizer() ? ModFluids.LIQUID_NITROGEN.still().get() : Fluids.WATER, n);
            if (action.execute()) { fluid -= n; setChanged(); }
            return out;
        }
    };

    public IFluidHandler delugeFluid() { return handler; }
    @Override protected IFluidHandler fluidInput() { return handler; }
    @Override protected IFluidHandler fluidOutput() { return handler; }

    @Override protected void tickMachine() {
        status = !isFormed() ? Status.UNFORMED : fluid > 0 ? Status.IDLE : Status.NO_INPUT;
    }

    @Override protected int extra() { return fluid; }
    @Override protected int extra2() { return capacity(); }

    @Override protected void saveExtra(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveExtra(tag, registries);
        tag.putInt("Fluid", fluid);
    }

    @Override protected void loadExtra(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadExtra(tag, registries);
        fluid = Math.max(0, Math.min(capacity(), tag.getInt("Fluid")));
    }
}
