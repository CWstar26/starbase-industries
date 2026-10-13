package com.chazweimer.spacexworks.falcon;

import com.chazweimer.spacexworks.registry.ModFalcon;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

public final class StrongbackBlockEntity extends BlockEntity {
    @Nullable
    private BlockPos vehiclePos;

    public StrongbackBlockEntity(BlockPos pos, BlockState state) {
        super(ModFalcon.STRONGBACK_BE.get(), pos, state);
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, StrongbackBlockEntity strongback) {
        strongback.fuel();
    }

    public boolean link(BlockPos vehicle) {
        if (vehiclePos != null && !vehiclePos.equals(vehicle)) {
            return false;
        }
        vehiclePos = vehicle.immutable();
        setChanged();
        return true;
    }

    public void unlink(BlockPos vehicle) {
        if (vehicle.equals(vehiclePos)) {
            vehiclePos = null;
            setChanged();
        }
    }

    @Nullable
    public FalconVehicleBlockEntity vehicle() {
        if (level == null || vehiclePos == null || !level.isLoaded(vehiclePos)) {
            return null;
        }
        if (level.getBlockEntity(vehiclePos) instanceof FalconVehicleBlockEntity vehicle && vehicle.isMatedTo(worldPosition)) {
            return vehicle;
        }
        vehiclePos = null;
        setChanged();
        return null;
    }

    private void fuel() {
        FalconVehicleBlockEntity vehicle = vehicle();
        if (vehicle == null || level == null) {
            return;
        }
        LaunchConsoleBlockEntity console = console();
        if (console == null || !console.umbilicalsConnected()) {
            return;
        }
        vehicle.pullPropellant(level, worldPosition);
    }

    @Nullable
    private LaunchConsoleBlockEntity console() {
        if (level == null) {
            return null;
        }
        for (Direction direction : new Direction[] {Direction.NORTH, Direction.SOUTH, Direction.EAST, Direction.WEST}) {
            if (level.getBlockEntity(worldPosition.relative(direction)) instanceof LaunchConsoleBlockEntity console) {
                return console;
            }
        }
        return null;
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (vehiclePos != null) {
            tag.putLong("Vehicle", vehiclePos.asLong());
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        vehiclePos = tag.contains("Vehicle") ? BlockPos.of(tag.getLong("Vehicle")) : null;
    }
}
