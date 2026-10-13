package com.chazweimer.spacexworks.gigabay;

import com.chazweimer.spacexworks.registry.ModGigaBay;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.items.IItemHandler;
import org.jetbrains.annotations.Nullable;

public final class GigaBayPortBlockEntity extends BlockEntity {
    @Nullable
    private BlockPos controller;

    public GigaBayPortBlockEntity(BlockPos pos, BlockState state) {
        super(ModGigaBay.PORT_BE.get(), pos, state);
    }

    void link(@Nullable BlockPos controllerPos) {
        if (java.util.Objects.equals(controller, controllerPos)) return;
        controller = controllerPos;
        setChanged();
        if (level != null) level.invalidateCapabilities(worldPosition);
    }

    @Nullable
    private GigaBayControllerBlockEntity formedController() {
        if (controller == null || level == null || !level.isLoaded(controller)) return null;
        if (level.getBlockEntity(controller) instanceof GigaBayControllerBlockEntity bay && bay.isFormed()) return bay;
        return null;
    }

    /**
     * Standard NeoForge capability (Capabilities.EnergyStorage.BLOCK), exposed on every face and for a null side,
     * so any cable that speaks the NeoForge energy API (Mekanism, Create, AE2, Refined Storage, ...) connects.
     */
    @Nullable
    public static IEnergyStorage energy(GigaBayPortBlockEntity port, @Nullable Direction side) {
        if (!(port.getBlockState().getBlock() instanceof GigaBayPortBlock block) || block.kind() != GigaBayPortBlock.Kind.ENERGY) return null;
        GigaBayControllerBlockEntity bay = port.formedController();
        return bay == null ? null : bay.energyStorage();
    }

    /**
     * Same handler on every face, including DOWN, which NeoForge's hopper hook queries
     * (VanillaInventoryCodeHooks#getSourceItemHandler): inputs insert-only, output extract-only.
     */
    @Nullable
    public static IItemHandler items(GigaBayPortBlockEntity port, @Nullable Direction side) {
        if (!(port.getBlockState().getBlock() instanceof GigaBayPortBlock block) || block.kind() != GigaBayPortBlock.Kind.ITEM) return null;
        GigaBayControllerBlockEntity bay = port.formedController();
        return bay == null ? null : bay.portItems();
    }

    /**
     * Fluid port (Chaz: item, fluid and energy connections): standard Capabilities.FluidHandler.BLOCK on every face so
     * any pipe connects. No bay recipe uses fluid yet, so it is an honest empty connection: zero tanks, accepts nothing.
     */
    @Nullable
    public static net.neoforged.neoforge.fluids.capability.IFluidHandler fluids(GigaBayPortBlockEntity port, @Nullable Direction side) {
        if (!(port.getBlockState().getBlock() instanceof GigaBayPortBlock block) || block.kind() != GigaBayPortBlock.Kind.FLUID) return null;
        return port.formedController() == null ? null
                : net.neoforged.neoforge.fluids.capability.templates.EmptyFluidHandler.INSTANCE;
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (controller != null) tag.putLong("Controller", controller.asLong());
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        controller = tag.contains("Controller") ? BlockPos.of(tag.getLong("Controller")) : null;
    }
}
