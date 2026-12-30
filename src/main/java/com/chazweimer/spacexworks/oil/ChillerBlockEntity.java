package com.chazweimer.spacexworks.oil;

import com.chazweimer.spacexworks.propellant.PropellantId;
import com.chazweimer.spacexworks.registry.ModFluids;
import com.chazweimer.spacexworks.registry.ModOil;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;

/**
 * LN2 chiller: a single block. Every face accepts FE and fluids (propellant and liquid nitrogen go to their own
 * tanks) and lets pipes drain the chilled output, so any mod's pipes and cables work.
 */
public final class ChillerBlockEntity extends BlockEntity implements MenuProvider {
    final ChillerSpec.State state = new ChillerSpec.State();
    private ChillerSpec.Status status = ChillerSpec.Status.NO_PROPELLANT;

    public ChillerBlockEntity(BlockPos pos, BlockState state) {
        super(ModOil.CHILLER_BE.get(), pos, state);
    }

    public ChillerSpec.State state() { return state; }
    public ChillerSpec.Status status() { return status; }

    public static void serverTick(net.minecraft.world.level.Level level, BlockPos pos, BlockState s, ChillerBlockEntity be) {
        ChillerSpec.Status before = be.status;
        be.status = be.state.tick();
        if (be.status == ChillerSpec.Status.RUNNING || before != be.status) be.setChanged();
    }

    static Fluid fluid(PropellantId id) { return ModFluids.ALL.get(id).still().get(); }

    private static FluidStack stack(@Nullable PropellantId id, int amount) {
        return id == null || amount <= 0 ? FluidStack.EMPTY : new FluidStack(fluid(id), amount);
    }

    /** Tanks: 0 propellant in, 1 liquid nitrogen, 2 chilled output. Inserts are sorted by fluid; only the output drains. */
    private final IFluidHandler fluids = new IFluidHandler() {
        @Override public int getTanks() { return 3; }
        @Override public FluidStack getFluidInTank(int tank) {
            return switch (tank) {
                case 0 -> stack(state.inputId, state.input);
                case 1 -> state.ln2 > 0 ? new FluidStack(ModFluids.LIQUID_NITROGEN.still().get(), state.ln2) : FluidStack.EMPTY;
                case 2 -> stack(state.outputId, state.output);
                default -> FluidStack.EMPTY;
            };
        }
        @Override public int getTankCapacity(int tank) { return tank >= 0 && tank < 3 ? VanillaFixTuning.CHILLER_TANK_CAPACITY : 0; }
        @Override public boolean isFluidValid(int tank, FluidStack s) {
            if (tank == 1) return s.getFluid() == ModFluids.LIQUID_NITROGEN.still().get();
            if (tank == 0) return ChillerSpec.acceptsInput(PropellantId.fromFluid(s.getFluid()));
            return false;
        }
        @Override public int fill(FluidStack resource, FluidAction action) {
            if (resource.isEmpty()) return 0;
            int cap = VanillaFixTuning.CHILLER_TANK_CAPACITY;
            if (resource.getFluid() == ModFluids.LIQUID_NITROGEN.still().get()) {
                int n = Math.min(resource.getAmount(), cap - state.ln2);
                if (n > 0 && action.execute()) { state.ln2 += n; setChanged(); }
                return Math.max(0, n);
            }
            PropellantId id = PropellantId.fromFluid(resource.getFluid());
            if (!ChillerSpec.acceptsInput(id)) return 0;
            if (state.input > 0 && state.inputId != id) return 0;
            int n = Math.min(resource.getAmount(), cap - state.input);
            if (n > 0 && action.execute()) { state.input += n; state.inputId = id; setChanged(); }
            return Math.max(0, n);
        }
        @Override public FluidStack drain(FluidStack resource, FluidAction action) {
            if (resource.isEmpty() || state.outputId == null || resource.getFluid() != fluid(state.outputId)) return FluidStack.EMPTY;
            return drain(resource.getAmount(), action);
        }
        @Override public FluidStack drain(int maxDrain, FluidAction action) {
            if (maxDrain <= 0 || state.output <= 0 || state.outputId == null) return FluidStack.EMPTY;
            int n = Math.min(maxDrain, state.output);
            FluidStack out = new FluidStack(fluid(state.outputId), n);
            if (action.execute()) {
                state.output -= n;
                if (state.output == 0) state.outputId = null;
                setChanged();
            }
            return out;
        }
    };

    private final IEnergyStorage energyStorage = new IEnergyStorage() {
        @Override public int receiveEnergy(int toReceive, boolean simulate) {
            if (toReceive <= 0) return 0;
            int n = Math.min(toReceive, VanillaFixTuning.CHILLER_ENERGY_CAPACITY - state.energy);
            if (!simulate && n > 0) { state.energy += n; setChanged(); }
            return n;
        }
        @Override public int extractEnergy(int maxExtract, boolean simulate) { return 0; }
        @Override public int getEnergyStored() { return state.energy; }
        @Override public int getMaxEnergyStored() { return VanillaFixTuning.CHILLER_ENERGY_CAPACITY; }
        @Override public boolean canExtract() { return false; }
        @Override public boolean canReceive() { return true; }
    };

    public IFluidHandler fluidHandler() { return fluids; }
    public IEnergyStorage energyStorage() { return energyStorage; }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putInt("Energy", state.energy);
        tag.putInt("Input", state.input);
        tag.putInt("Ln2", state.ln2);
        tag.putInt("Output", state.output);
        if (state.inputId != null) tag.putString("InputId", state.inputId.path());
        if (state.outputId != null) tag.putString("OutputId", state.outputId.path());
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        int cap = VanillaFixTuning.CHILLER_TANK_CAPACITY;
        state.energy = Math.max(0, Math.min(VanillaFixTuning.CHILLER_ENERGY_CAPACITY, tag.getInt("Energy")));
        state.input = Math.max(0, Math.min(cap, tag.getInt("Input")));
        state.ln2 = Math.max(0, Math.min(cap, tag.getInt("Ln2")));
        state.output = Math.max(0, Math.min(cap, tag.getInt("Output")));
        state.inputId = id(tag.getString("InputId"));
        state.outputId = id(tag.getString("OutputId"));
        if (state.inputId == null) state.input = 0;
        if (state.outputId == null) state.output = 0;
    }

    @Nullable
    private static PropellantId id(String path) {
        for (PropellantId p : PropellantId.values()) if (p.path().equals(path)) return p;
        return null;
    }

    public static final int D_ENERGY = 0, D_INPUT = 1, D_LN2 = 2, D_OUTPUT = 3, D_STATUS = 4,
            D_INPUT_FLUID = 5, D_OUTPUT_FLUID = 6, D_COUNT = 7;

    final ContainerData data = new ContainerData() {
        @Override public int get(int i) {
            return switch (i) {
                case D_ENERGY -> state.energy;
                case D_INPUT -> state.input;
                case D_LN2 -> state.ln2;
                case D_OUTPUT -> state.output;
                case D_STATUS -> status.ordinal();
                case D_INPUT_FLUID -> state.inputId == null ? -1 : BuiltInRegistries.FLUID.getId(fluid(state.inputId));
                case D_OUTPUT_FLUID -> state.outputId == null ? -1 : BuiltInRegistries.FLUID.getId(fluid(state.outputId));
                default -> 0;
            };
        }
        @Override public void set(int i, int value) {}
        @Override public int getCount() { return D_COUNT; }
    };

    @Override public Component getDisplayName() { return Component.translatable("block.spacexworks.ln2_chiller"); }

    @Nullable @Override
    public AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) {
        return new ChillerMenu(id, inventory, this);
    }

    static Fluid empty() { return Fluids.EMPTY; }
}
