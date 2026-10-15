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

public final class GigaBayPortBlockEntity extends BlockEntity implements com.chazweimer.spacexworks.sideconfig.SideConfigHost {
    /** B1: per-face input/output/off, default input on every face. */
    private final com.chazweimer.spacexworks.sideconfig.SideConfig sideConfig = new com.chazweimer.spacexworks.sideconfig.SideConfig();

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

    @Override
    public com.chazweimer.spacexworks.sideconfig.SideConfig sideConfig() { return sideConfig; }

    private com.chazweimer.spacexworks.sideconfig.FaceMode mode(@Nullable Direction side) {
        return com.chazweimer.spacexworks.sideconfig.Gated.mode(sideConfig, side);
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
        return bay == null ? null : com.chazweimer.spacexworks.sideconfig.Gated.energy(bay.energyStorage(), port.mode(side));
    }

    /**
     * Same handler on every face, including DOWN, which NeoForge's hopper hook queries
     * (VanillaInventoryCodeHooks#getSourceItemHandler): inputs insert-only, output extract-only.
     */
    @Nullable
    public static IItemHandler items(GigaBayPortBlockEntity port, @Nullable Direction side) {
        if (!(port.getBlockState().getBlock() instanceof GigaBayPortBlock block) || block.kind() != GigaBayPortBlock.Kind.ITEM) return null;
        GigaBayControllerBlockEntity bay = port.formedController();
        return bay == null ? null : com.chazweimer.spacexworks.sideconfig.Gated.items(bay.portItems(), port.mode(side));
    }

    /**
     * Fluid port (Chaz: item, fluid and energy connections): standard Capabilities.FluidHandler.BLOCK on every face so
     * any pipe connects. No bay recipe uses fluid yet, so it is an honest empty connection: zero tanks, accepts nothing.
     */
    @Nullable
    public static net.neoforged.neoforge.fluids.capability.IFluidHandler fluids(GigaBayPortBlockEntity port, @Nullable Direction side) {
        if (!(port.getBlockState().getBlock() instanceof GigaBayPortBlock block) || block.kind() != GigaBayPortBlock.Kind.FLUID) return null;
        return port.formedController() == null ? null
                : com.chazweimer.spacexworks.sideconfig.Gated.fluids(
                        net.neoforged.neoforge.fluids.capability.templates.EmptyFluidHandler.INSTANCE, port.mode(side));
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (controller != null) tag.putLong("Controller", controller.asLong());
        com.chazweimer.spacexworks.sideconfig.SideConfigHost.save(sideConfig, tag);
    }

    /** Clients get the face modes for the side-config window. */
    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        com.chazweimer.spacexworks.sideconfig.SideConfigHost.save(sideConfig, tag);
        return tag;
    }

    @Nullable
    @Override
    public net.minecraft.network.protocol.Packet<net.minecraft.network.protocol.game.ClientGamePacketListener> getUpdatePacket() {
        return net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public void handleUpdateTag(CompoundTag tag, HolderLookup.Provider registries) {
        com.chazweimer.spacexworks.sideconfig.SideConfigHost.load(sideConfig, tag);
    }

    @Override
    public void onDataPacket(net.minecraft.network.Connection net, net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket pkt,
            HolderLookup.Provider registries) {
        com.chazweimer.spacexworks.sideconfig.SideConfigHost.load(sideConfig, pkt.getTag());
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        controller = tag.contains("Controller") ? BlockPos.of(tag.getLong("Controller")) : null;
        com.chazweimer.spacexworks.sideconfig.SideConfigHost.load(sideConfig, tag);
    }
}
