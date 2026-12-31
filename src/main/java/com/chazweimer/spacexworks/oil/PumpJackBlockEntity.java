package com.chazweimer.spacexworks.oil;

import com.chazweimer.spacexworks.processing.MachineHost;
import com.chazweimer.spacexworks.processing.ProcessControllerBlockEntity;
import com.chazweimer.spacexworks.processing.ProcessPortBlock;
import com.chazweimer.spacexworks.processing.ProcessPortBlockEntity;
import com.chazweimer.spacexworks.registry.ModFluids;
import com.chazweimer.spacexworks.registry.ModOil;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;

/**
 * Pump jack controller: a 3x3x4 multiblock, same layout as the processing towers (controller at the bottom centre
 * of the front, centre column empty, shared process ports may replace any shell block). It pumps crude oil from
 * the underground deposit below its footprint until the deposit runs dry.
 */
public final class PumpJackBlockEntity extends BlockEntity implements MenuProvider, MachineHost {
    private final PumpJackSpec.State state = new PumpJackSpec.State();
    private boolean formed;
    private boolean checked;
    private PumpJackSpec.Status status = PumpJackSpec.Status.UNFORMED;
    private final List<BlockPos> ports = new ArrayList<>();
    private String problem = "";
    /** Phase 4 (locked item 12), my choice: gas mode. The jack pumps natural gas instead of crude from the same deposit. */
    private boolean gasMode;
    @Nullable private OilDepositMath.Deposit deposit;
    private int depositRemaining = -1;

    public PumpJackBlockEntity(BlockPos pos, BlockState state) {
        super(ModOil.PUMP_JACK_BE.get(), pos, state);
    }

    public boolean isFormed() { return formed; }
    public PumpJackSpec.State state() { return state; }
    public PumpJackSpec.Status status() { return status; }
    public boolean gasMode() { return gasMode; }

    private net.minecraft.world.level.material.Fluid outputFluid() {
        return gasMode ? ModFluids.ALL.get(com.chazweimer.spacexworks.propellant.PropellantId.NATURAL_GAS).still().get()
                : ModFluids.CRUDE_OIL.still().get();
    }

    /** Switches oil/gas mode. Only while the output tank is empty, so the two fluids never mix. */
    public boolean toggleGasMode() {
        if (state.output > 0) return false;
        gasMode = !gasMode;
        setChanged();
        return true;
    }

    private Direction facing() { return getBlockState().getValue(PumpJackControllerBlock.FACING); }

    public static BlockPos world(BlockPos controller, Direction facing, int x, int y, int z) {
        return ProcessControllerBlockEntity.world(controller, facing, x, y, z);
    }

    /** The centre column of the footprint, at the controller's height. */
    public BlockPos centre() { return world(worldPosition, facing(), 1, 0, 1); }

    public boolean contains(BlockPos p) {
        BlockPos a = world(worldPosition, facing(), 0, 0, 0);
        BlockPos b = world(worldPosition, facing(), 2, VanillaFixTuning.PUMP_JACK_HEIGHT - 1, 2);
        return p.getX() >= Math.min(a.getX(), b.getX()) && p.getX() <= Math.max(a.getX(), b.getX())
                && p.getY() >= Math.min(a.getY(), b.getY()) && p.getY() <= Math.max(a.getY(), b.getY())
                && p.getZ() >= Math.min(a.getZ(), b.getZ()) && p.getZ() <= Math.max(a.getZ(), b.getZ());
    }

    private static boolean interior(int x, int y, int z) {
        return x == 1 && z == 1 && y > 0 && y < VanillaFixTuning.PUMP_JACK_HEIGHT - 1;
    }

    public static void serverTick(Level level, BlockPos pos, BlockState blockState, PumpJackBlockEntity be) {
        if (level.getGameTime() % 10 == 0 || !be.checked) {
            be.checked = true;
            be.revalidate();
        }
        if (level.getGameTime() % 20 == 0 || be.deposit == null) be.findDeposit();
        PumpJackSpec.Status before = be.status;
        int pumped = 0;
        if (be.formed && be.deposit != null && level instanceof ServerLevel server) {
            OilDeposits data = OilDeposits.get(server);
            be.depositRemaining = data.remaining(be.deposit);
            be.status = be.state.tick(true, be.depositRemaining);
            pumped = be.state.lastPumped;
            if (pumped > 0) {
                data.extract(be.deposit, pumped);
                be.depositRemaining = data.remaining(be.deposit);
            }
        } else {
            be.status = be.state.tick(be.formed, be.deposit == null ? -1 : be.depositRemaining);
        }
        if (pumped > 0 || before != be.status) be.setChanged();
    }

    private void findDeposit() {
        if (!(level instanceof ServerLevel server)) return;
        Optional<OilDepositMath.Deposit> d = OilDeposits.depositUnder(server, centre(), worldPosition.getY());
        deposit = d.orElse(null);
        depositRemaining = deposit == null ? -1 : OilDeposits.get(server).remaining(deposit);
    }

    @Nullable public OilDepositMath.Deposit deposit() { return deposit; }
    public int depositRemaining() { return depositRemaining; }

    public void revalidate() {
        if (level == null || level.isClientSide()) return;
        Direction facing = facing();
        List<BlockPos> found = new ArrayList<>();
        boolean ok = true;
        problem = "";
        outer:
        for (int y = 0; y < VanillaFixTuning.PUMP_JACK_HEIGHT; y++) {
            for (int z = 0; z < 3; z++) {
                for (int x = 0; x < 3; x++) {
                    BlockPos p = world(worldPosition, facing, x, y, z);
                    if (!level.isLoaded(p)) { ok = false; problem = "unloaded"; break outer; }
                    BlockState s = level.getBlockState(p);
                    boolean good;
                    if (interior(x, y, z)) {
                        good = s.isAir();
                    } else if (p.equals(worldPosition)) {
                        good = s.getBlock() instanceof PumpJackControllerBlock;
                    } else if (s.is(ModOil.PUMP_JACK_CASING.get())) {
                        good = true;
                    } else if (s.getBlock() instanceof ProcessPortBlock port
                            && port.kind() != ProcessPortBlock.Kind.FLUID_INPUT) {
                        good = true;
                        found.add(p);
                        if (level.getBlockEntity(p) instanceof ProcessPortBlockEntity portBe) {
                            MachineHost other = portBe.host();
                            if (other != null && other != this) { ok = false; problem = "shared"; break outer; }
                        }
                    } else {
                        good = false;
                    }
                    if (!good) {
                        ok = false;
                        problem = p.getX() + " " + p.getY() + " " + p.getZ();
                        break outer;
                    }
                }
            }
        }
        if (!ok) found.clear();
        for (BlockPos old : ports) {
            if (!found.contains(old) && level.isLoaded(old)
                    && level.getBlockEntity(old) instanceof ProcessPortBlockEntity port) port.unlink(worldPosition);
        }
        ports.clear();
        ports.addAll(found);
        for (BlockPos p : found) {
            if (level.getBlockEntity(p) instanceof ProcessPortBlockEntity port) port.link(worldPosition);
        }
        if (formed != ok) {
            formed = ok;
            setChanged();
            BlockState s = getBlockState();
            if (s.hasProperty(PumpJackControllerBlock.FORMED)) {
                level.setBlock(worldPosition, s.setValue(PumpJackControllerBlock.FORMED, ok), 3);
            }
        }
        if (!formed) status = PumpJackSpec.Status.UNFORMED;
        findDeposit();
    }

    void removed() {
        if (level != null && !level.isClientSide()) {
            for (BlockPos p : ports) {
                if (level.isLoaded(p) && level.getBlockEntity(p) instanceof ProcessPortBlockEntity port) port.unlink(worldPosition);
            }
        }
        ports.clear();
        formed = false;
    }

    @Override
    public void shellRemoved(BlockPos p) {
        if (level == null || level.isClientSide() || !formed) return;
        for (BlockPos port : ports) {
            if (!port.equals(p) && level.isLoaded(port)
                    && level.getBlockEntity(port) instanceof ProcessPortBlockEntity be) be.unlink(worldPosition);
        }
        ports.clear();
        formed = false;
        status = PumpJackSpec.Status.UNFORMED;
        setChanged();
        BlockState s = getBlockState();
        if (s.hasProperty(PumpJackControllerBlock.FORMED)) {
            level.setBlock(worldPosition, s.setValue(PumpJackControllerBlock.FORMED, false), 3);
        }
    }

    public Component problemMessage() {
        return Component.translatable("message.spacexworks.processing.unformed", "3x3x" + VanillaFixTuning.PUMP_JACK_HEIGHT, problem);
    }

    private boolean active() { return formed && !isRemoved(); }

    private final IFluidHandler noInput = new IFluidHandler() {
        @Override public int getTanks() { return 1; }
        @Override public FluidStack getFluidInTank(int tank) { return FluidStack.EMPTY; }
        @Override public int getTankCapacity(int tank) { return 0; }
        @Override public boolean isFluidValid(int tank, FluidStack stack) { return false; }
        @Override public int fill(FluidStack resource, FluidAction action) { return 0; }
        @Override public FluidStack drain(FluidStack resource, FluidAction action) { return FluidStack.EMPTY; }
        @Override public FluidStack drain(int maxDrain, FluidAction action) { return FluidStack.EMPTY; }
    };

    private final IFluidHandler outputHandler = new IFluidHandler() {
        @Override public int getTanks() { return 1; }
        @Override public FluidStack getFluidInTank(int tank) {
            return tank == 0 && state.output > 0 ? new FluidStack(outputFluid(), state.output) : FluidStack.EMPTY;
        }
        @Override public int getTankCapacity(int tank) { return tank == 0 ? VanillaFixTuning.PUMP_JACK_TANK_CAPACITY : 0; }
        @Override public boolean isFluidValid(int tank, FluidStack stack) { return false; }
        @Override public int fill(FluidStack resource, FluidAction action) { return 0; }
        @Override public FluidStack drain(FluidStack resource, FluidAction action) {
            if (resource.isEmpty() || resource.getFluid() != outputFluid()) return FluidStack.EMPTY;
            return drain(resource.getAmount(), action);
        }
        @Override public FluidStack drain(int maxDrain, FluidAction action) {
            if (!active() || maxDrain <= 0 || state.output <= 0) return FluidStack.EMPTY;
            int n = Math.min(maxDrain, state.output);
            if (action.execute()) {
                state.output -= n;
                setChanged();
            }
            return new FluidStack(outputFluid(), n);
        }
    };

    private final IEnergyStorage energyStorage = new IEnergyStorage() {
        @Override public int receiveEnergy(int toReceive, boolean simulate) {
            if (!active() || toReceive <= 0) return 0;
            int n = Math.min(toReceive, VanillaFixTuning.PUMP_JACK_ENERGY_CAPACITY - state.energy);
            if (!simulate && n > 0) { state.energy += n; setChanged(); }
            return n;
        }
        @Override public int extractEnergy(int maxExtract, boolean simulate) { return 0; }
        @Override public int getEnergyStored() { return state.energy; }
        @Override public int getMaxEnergyStored() { return VanillaFixTuning.PUMP_JACK_ENERGY_CAPACITY; }
        @Override public boolean canExtract() { return false; }
        @Override public boolean canReceive() { return true; }
    };

    @Override public IFluidHandler inputHandler() { return noInput; }
    @Override public IFluidHandler outputHandler() { return outputHandler; }
    @Override public IEnergyStorage energyStorage() { return energyStorage; }

    @Override
    public void openFromPort(ServerPlayer player) {
        PumpJackControllerBlock.open(level, worldPosition, player);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putInt("Energy", state.energy);
        tag.putInt("Progress", state.progress);
        tag.putInt("Output", state.output);
        tag.putBoolean("GasMode", gasMode);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        state.energy = Math.max(0, Math.min(VanillaFixTuning.PUMP_JACK_ENERGY_CAPACITY, tag.getInt("Energy")));
        state.progress = Math.max(0, tag.getInt("Progress")) % 1000;
        state.output = Math.max(0, Math.min(VanillaFixTuning.PUMP_JACK_TANK_CAPACITY, tag.getInt("Output")));
        gasMode = tag.getBoolean("GasMode");
    }

    // Container data is synced as shorts, so the deposit amount (up to 1,000,000) is split into two halves.
    public static final int D_ENERGY = 0, D_OUTPUT = 1, D_DEPOSIT_LO = 2, D_DEPOSIT_HI = 3, D_STATUS = 4,
            D_CAPACITY_LO = 5, D_CAPACITY_HI = 6, D_MODE = 7, D_COUNT = 8;

    public static int join(int lo, int hi) { return (hi << 15) | (lo & 0x7FFF); }

    final ContainerData data = new ContainerData() {
        @Override public int get(int i) {
            int rem = deposit == null ? -1 : Math.max(0, depositRemaining);
            int cap = deposit == null ? 0 : deposit.capacity();
            return switch (i) {
                case D_ENERGY -> state.energy;
                case D_OUTPUT -> state.output;
                case D_DEPOSIT_LO -> rem < 0 ? 0x7FFF : rem & 0x7FFF;
                case D_DEPOSIT_HI -> rem < 0 ? 0x7FFF : rem >> 15;
                case D_STATUS -> status.ordinal();
                case D_CAPACITY_LO -> cap & 0x7FFF;
                case D_CAPACITY_HI -> cap >> 15;
                case D_MODE -> gasMode ? 1 : 0;
                default -> 0;
            };
        }
        @Override public void set(int i, int value) {}
        @Override public int getCount() { return D_COUNT; }
    };

    @Override public Component getDisplayName() {
        return Component.translatable("block.spacexworks.pump_jack_controller");
    }

    @Nullable @Override
    public AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) {
        return new PumpJackMenu(id, inventory, this);
    }
}
