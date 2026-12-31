package com.chazweimer.spacexworks.fueling;

import com.chazweimer.spacexworks.registry.ModFueling;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.energy.IEnergyStorage;

/**
 * Fueling pump: single block on a cryo line. Moves up to 2,000 mB/t at 200 RF/t while the launch console runs a
 * fueling step. Energy on every face, so any mod's cables work. The pump itself stores no fluid; it moves fluid
 * from a tank farm tank through the line into the strongback.
 */
public final class FuelingPumpBlockEntity extends BlockEntity implements MenuProvider {
    public enum Status { IDLE, NO_POWER, PUMPING }

    private int energy;
    private int movedLastTick;
    private int movedTotal;
    private long lastPumpedTick = -100;
    private Status status = Status.IDLE;

    public FuelingPumpBlockEntity(BlockPos pos, BlockState state) {
        super(ModFueling.PUMP_BE.get(), pos, state);
    }

    public int energy() { return energy; }
    public Status status() { return status; }
    public int movedLastTick() { return movedLastTick; }

    public boolean hasPower() { return energy >= Phase2Tuning.PUMP_RF_PER_TICK; }

    /** Uses one tick of pump power. False when short. */
    public boolean usePower() {
        if (energy < Phase2Tuning.PUMP_RF_PER_TICK) return false;
        energy -= Phase2Tuning.PUMP_RF_PER_TICK;
        setChanged();
        return true;
    }

    public void noteMoved(int mb) {
        movedLastTick = mb;
        movedTotal += mb;
        if (level != null) lastPumpedTick = level.getGameTime();
        setChanged();
    }

    /** TEST SHORTCUT ONLY: fills the buffer. */
    public void testFillPumpPower() {
        energy = Phase2Tuning.PUMP_ENERGY_CAPACITY;
        setChanged();
    }

    public static void serverTick(Level level, BlockPos pos, BlockState s, FuelingPumpBlockEntity be) {
        Status before = be.status;
        boolean pumpedNow = level.getGameTime() - be.lastPumpedTick <= 2;
        if (!pumpedNow) be.movedLastTick = 0;
        be.status = pumpedNow ? Status.PUMPING : be.hasPower() ? Status.IDLE : Status.NO_POWER;
        if (before != be.status) be.setChanged();
    }

    private final IEnergyStorage energyStorage = new IEnergyStorage() {
        @Override public int receiveEnergy(int toReceive, boolean simulate) {
            if (toReceive <= 0) return 0;
            int n = Math.min(toReceive, Phase2Tuning.PUMP_ENERGY_CAPACITY - energy);
            if (!simulate && n > 0) { energy += n; setChanged(); }
            return n;
        }
        @Override public int extractEnergy(int maxExtract, boolean simulate) { return 0; }
        @Override public int getEnergyStored() { return energy; }
        @Override public int getMaxEnergyStored() { return Phase2Tuning.PUMP_ENERGY_CAPACITY; }
        @Override public boolean canExtract() { return false; }
        @Override public boolean canReceive() { return true; }
    };

    public IEnergyStorage energyStorage() { return energyStorage; }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putInt("Energy", energy);
        tag.putInt("MovedTotal", movedTotal);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        energy = Math.max(0, Math.min(Phase2Tuning.PUMP_ENERGY_CAPACITY, tag.getInt("Energy")));
        movedTotal = Math.max(0, tag.getInt("MovedTotal"));
    }

    public static final int D_ENERGY = 0, D_STATUS = 1, D_MOVED = 2, D_TOTAL = 3, D_COUNT = 4;

    final ContainerData data = new ContainerData() {
        @Override public int get(int i) {
            return switch (i) {
                case D_ENERGY -> energy;
                case D_STATUS -> status.ordinal();
                case D_MOVED -> movedLastTick;
                case D_TOTAL -> movedTotal;
                default -> 0;
            };
        }
        @Override public void set(int i, int value) {}
        @Override public int getCount() { return D_COUNT; }
    };

    @Override public Component getDisplayName() { return Component.translatable("block.spacexworks.fueling_pump"); }

    @Nullable @Override
    public AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) {
        return new FuelingPumpMenu(id, inventory, this);
    }
}
