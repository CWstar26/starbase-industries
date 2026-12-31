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

public final class StrongbackBlockEntity extends BlockEntity implements net.minecraft.world.MenuProvider {
    @Nullable
    private BlockPos vehiclePos;
    /** Number of Falcon 9 liftoffs from this launch pad (drives persistent pad soot stages). */
    private int padFlights;

    public StrongbackBlockEntity(BlockPos pos, BlockState state) {
        super(ModFalcon.STRONGBACK_BE.get(), pos, state);
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, StrongbackBlockEntity strongback) {
        strongback.fuel();
        if (level.getGameTime() % 20L == 0L && state.getValue(StrongbackBlock.PART) == StrongbackBlock.Part.BASE) {
            // The back face follows the pad: re-announce the ports when the pad direction changes.
            Direction now = StrongbackBlock.padDirection(level, pos);
            if (now != strongback.lastPad) {
                strongback.lastPad = now;
                invalidatePorts(level, pos);
            }
        }
    }

    @Nullable
    private Direction lastPad;

    /**
     * Power input buffer (5,000,000 RF). Each launch takes {@link LaunchPower#COST_RF} from it at liftoff; fueling and
     * static fires do not use it. External ports stay insert-only.
     */
    public static final int POWER_CAPACITY = com.chazweimer.spacexworks.gigabay.GigaBayMath.BUFFER_CAPACITY;

    private final class PowerStorage extends net.neoforged.neoforge.energy.EnergyStorage implements LaunchPower.Buffer {
        PowerStorage() {
            super(POWER_CAPACITY, POWER_CAPACITY, 0);
        }

        @Override
        public int receiveEnergy(int amount, boolean simulate) {
            int got = super.receiveEnergy(amount, simulate);
            if (got > 0 && !simulate) setChanged();
            return got;
        }

        @Override
        public int stored() {
            return energy;
        }

        @Override
        public void set(int value) {
            energy = value;
            setChanged();
        }
    }

    private final PowerStorage power = new PowerStorage();

    public int energy() {
        return power.getEnergyStored();
    }

    /** Internal launch deduction; false (and no change) when there is not enough RF. */
    boolean consumeLaunchPower() {
        return LaunchPower.consume(power);
    }

    /** TEST SHORTCUT ONLY: fills the buffer for the operator-only /spacexworks_test launch command. */
    void fillPowerForTest() {
        power.receiveEnergy(POWER_CAPACITY, false);
    }

    public static void invalidatePorts(Level level, BlockPos base) {
        for (StrongbackPorts.Port port : StrongbackPorts.Port.values()) {
            level.invalidateCapabilities(base.above(StrongbackPorts.dy(port)));
        }
    }

    /** The port on this block's face {@code side} (back face of blocks 1/4/7), or null. A no-side query gets this block's port. */
    @Nullable
    public StrongbackPorts.Port portOn(@Nullable Direction side) {
        if (level == null) return null;
        BlockPos base = StrongbackBlock.base(level, worldPosition);
        StrongbackPorts.Port port = StrongbackPorts.portAt(worldPosition.getY() - base.getY());
        if (port == null) return null;
        Direction pad = StrongbackBlock.padDirection(level, base);
        if (pad == null) return null;
        return side == null || side == pad.getOpposite() ? port : null;
    }

    @Nullable
    private StrongbackBlockEntity baseEntity() {
        if (level == null) return null;
        return level.getBlockEntity(StrongbackBlock.base(level, worldPosition)) instanceof StrongbackBlockEntity b ? b : null;
    }

    /** Fluid capability: insert-only, LOX port takes LOX-family flight propellant only, RP-1 port RP-1-family only. */
    @Nullable
    public net.neoforged.neoforge.fluids.capability.IFluidHandler fluidPort(@Nullable Direction side) {
        StrongbackPorts.Port port = portOn(side);
        if (port != StrongbackPorts.Port.LOX && port != StrongbackPorts.Port.RP1) return null;
        return new PortFluid(port);
    }

    /** Energy capability on the power port: receive-only into the base's buffer. */
    @Nullable
    public net.neoforged.neoforge.energy.IEnergyStorage energyPort(@Nullable Direction side) {
        if (portOn(side) != StrongbackPorts.Port.POWER) return null;
        StrongbackBlockEntity base = baseEntity();
        return base == null ? null : base.power;
    }

    /**
     * Fueling through a port: mated rocket and umbilicals connected. Phase 2: only while the linked console is in the
     * propellant load step, so pipes pushing into the port cannot skip the purge and chilldown.
     */
    @Nullable
    FalconVehicleBlockEntity fuelTarget() {
        StrongbackBlockEntity base = baseEntity();
        if (base == null) return null;
        FalconVehicleBlockEntity vehicle = base.vehicle();
        LaunchConsoleBlockEntity console = base.console();
        return vehicle != null && console != null && console.umbilicalsConnected() && console.farmLoadOpen() ? vehicle : null;
    }

    private final class PortFluid implements net.neoforged.neoforge.fluids.capability.IFluidHandler {
        private final StrongbackPorts.Port port;

        PortFluid(StrongbackPorts.Port port) {
            this.port = port;
        }

        @Override
        public int getTanks() {
            return 1;
        }

        @Override
        public net.neoforged.neoforge.fluids.FluidStack getFluidInTank(int tank) {
            return net.neoforged.neoforge.fluids.FluidStack.EMPTY; // pass-through: the propellant lives in the rocket
        }

        @Override
        public int getTankCapacity(int tank) {
            FalconVehicleBlockEntity v = fuelTarget();
            return v == null ? 0 : v.portRoom(port == StrongbackPorts.Port.LOX);
        }

        @Override
        public boolean isFluidValid(int tank, net.neoforged.neoforge.fluids.FluidStack stack) {
            com.chazweimer.spacexworks.propellant.PropellantId id =
                    stack.isEmpty() ? null : com.chazweimer.spacexworks.propellant.PropellantId.fromFluid(stack.getFluid());
            return id != null && StrongbackPorts.accepts(port, id.isFlightPropellant(), FalconVehicleBlockEntity.isLoxFamily(id));
        }

        @Override
        public int fill(net.neoforged.neoforge.fluids.FluidStack resource, FluidAction action) {
            if (!isFluidValid(0, resource)) return 0;
            FalconVehicleBlockEntity v = fuelTarget();
            if (v == null) return 0;
            return v.fillFromPort(com.chazweimer.spacexworks.propellant.PropellantId.fromFluid(resource.getFluid()),
                    resource.getAmount(), action.execute());
        }

        @Override
        public net.neoforged.neoforge.fluids.FluidStack drain(net.neoforged.neoforge.fluids.FluidStack resource, FluidAction action) {
            return net.neoforged.neoforge.fluids.FluidStack.EMPTY; // insert-only
        }

        @Override
        public net.neoforged.neoforge.fluids.FluidStack drain(int maxDrain, FluidAction action) {
            return net.neoforged.neoforge.fluids.FluidStack.EMPTY;
        }
    }

    /** Something on the far side of this port's back face offers the matching capability (a pipe or cable is attached). */
    public boolean portConnected(StrongbackPorts.Port port) {
        if (level == null) return false;
        BlockPos base = StrongbackBlock.base(level, worldPosition);
        Direction pad = StrongbackBlock.padDirection(level, base);
        if (pad == null) return false;
        Direction back = pad.getOpposite();
        BlockPos at = base.above(StrongbackPorts.dy(port));
        if (!(level.getBlockState(at).getBlock() instanceof StrongbackBlock)) return false;
        BlockPos outside = at.relative(back);
        return port == StrongbackPorts.Port.POWER
                ? level.getCapability(net.neoforged.neoforge.capabilities.Capabilities.EnergyStorage.BLOCK, outside, pad) != null
                : level.getCapability(net.neoforged.neoforge.capabilities.Capabilities.FluidHandler.BLOCK, outside, pad) != null;
    }

    @Override
    public net.minecraft.network.chat.Component getDisplayName() {
        return net.minecraft.network.chat.Component.translatable("gui.spacexworks.strongback");
    }

    @Override
    public net.minecraft.world.inventory.AbstractContainerMenu createMenu(int id, net.minecraft.world.entity.player.Inventory inventory,
                                                                         net.minecraft.world.entity.player.Player player) {
        return new StrongbackMenu(id, inventory, this);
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
        // Phase 2: the strongback no longer pulls propellant from tanks beside it. The Falcon is fueled from the
        // tank farm through fueling pumps and cryo pipes, driven by the launch console's fueling sequence.
    }

    @Nullable
    LaunchConsoleBlockEntity console() {
        if (level == null) {
            return null;
        }
        // Wrench link only (touch-linking removed): the console that stores this strongback's base.
        if (!(level instanceof net.minecraft.server.level.ServerLevel server)) {
            return null;
        }
        return ConsoleIndex.linkedTo(server, StrongbackBlock.base(level, worldPosition));
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (vehiclePos != null) {
            tag.putLong("Vehicle", vehiclePos.asLong());
        }
        if (power.getEnergyStored() > 0) {
            tag.put("Energy", power.serializeNBT(registries));
        }
        if (padFlights > 0) {
            tag.putInt("PadFlights", padFlights);
        }
    }

    public int padFlights() {
        return padFlights;
    }

    /** Records a liftoff from {@code padCenter} and updates the 7x7 launch pad's soot stage. */
    public int recordPadFlight(net.minecraft.server.level.ServerLevel server, BlockPos padCenter) {
        BlockState center = server.getBlockState(padCenter);
        int existingSoot = center.getBlock() instanceof LaunchPadBlock ? center.getValue(LaunchPadBlock.SOOT) : 0;
        boolean deluge = com.chazweimer.spacexworks.works.Deluge.tryFire(server, padCenter);
        padFlights = PadSoot.nextPadFlights(padFlights, existingSoot);
        setChanged();
        int stage = com.chazweimer.spacexworks.works.Phase3Tuning.delugeSootStage(PadSoot.stageForFlights(padFlights), deluge);
        LaunchPadBlock.applySoot(server, padCenter, stage);
        return stage;
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        vehiclePos = tag.contains("Vehicle") ? BlockPos.of(tag.getLong("Vehicle")) : null;
        if (tag.contains("Energy")) {
            power.deserializeNBT(registries, tag.get("Energy"));
        }
        padFlights = Math.max(0, tag.getInt("PadFlights"));
    }
}
