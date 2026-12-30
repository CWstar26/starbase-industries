package com.chazweimer.spacexworks.processing;

import com.chazweimer.spacexworks.propellant.PropellantId;
import com.chazweimer.spacexworks.registry.ModFluids;
import com.chazweimer.spacexworks.registry.ModProcessing;
import com.chazweimer.spacexworks.registry.ModTags;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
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
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;

public final class ProcessControllerBlockEntity extends BlockEntity implements MenuProvider, MachineHost {
    /**
     * Hook for a future nitrogen stage. No nitrogen is produced now. Called after each successful Air Separation
     * Unit tick with the amount of LOX produced; a later implementation may collect nitrogen here.
     */
    private static volatile BiConsumer<ProcessControllerBlockEntity, Integer> airByproductHook = (asu, lox) -> {};

    public static void setAirByproductHook(BiConsumer<ProcessControllerBlockEntity, Integer> hook) {
        airByproductHook = hook == null ? (asu, lox) -> {} : hook;
    }

    private final ProcessSpec spec;
    private final ProcessSpec.State state;
    private FluidStack inputTemplate = FluidStack.EMPTY;
    private boolean formed;
    private ProcessSpec.Status status = ProcessSpec.Status.UNFORMED;
    private final List<BlockPos> ports = new ArrayList<>();
    private String problem = "";
    /** Air Separation Unit only: false makes LOX, true makes liquid nitrogen. */
    private boolean nitrogenMode;
    public static final int BUTTON_TOGGLE_NITROGEN = 0;

    public ProcessControllerBlockEntity(BlockPos pos, BlockState blockState) {
        super(ModProcessing.CONTROLLER_BE.get(), pos, blockState);
        this.spec = ((ProcessControllerBlock) blockState.getBlock()).spec();
        this.state = new ProcessSpec.State(spec);
    }

    @Override
    public void openFromPort(net.minecraft.server.level.ServerPlayer player) {
        ProcessControllerBlock.open(level, worldPosition, player);
    }

    public ProcessSpec spec() { return spec; }
    public boolean isFormed() { return formed; }
    public ProcessSpec.State state() { return state; }
    public ProcessSpec.Status status() { return status; }

    public boolean isNitrogenMode() { return spec == ProcessSpec.AIR_SEPARATION && nitrogenMode; }

    /** Switches the ASU between LOX and liquid nitrogen. Refused while the output tank still holds the other product. */
    public boolean toggleNitrogenMode() {
        if (spec != ProcessSpec.AIR_SEPARATION) return false;
        if (state.output > 0) return false;
        nitrogenMode = !nitrogenMode;
        setChanged();
        return true;
    }

    private Fluid outputFluid() {
        if (isNitrogenMode()) return ModFluids.LIQUID_NITROGEN.still().get();
        PropellantId id = spec == ProcessSpec.REFINERY ? PropellantId.DENSIFIED_RP1_EARLY : PropellantId.DENSIFIED_LOX_EARLY;
        return ModFluids.ALL.get(id).still().get();
    }

    /** Local coordinates: x across the front, y up, z inward behind the controller. */
    public static BlockPos world(BlockPos controller, Direction facing, int x, int y, int z) {
        Direction inward = facing.getOpposite();
        Direction right = facing.getClockWise();
        return controller.relative(right, x - 1).relative(inward, z).above(y);
    }

    public static boolean acceptsFeedstock(FluidStack stack) {
        return !stack.isEmpty() && (stack.is(ModTags.REFINERY_FEEDSTOCK) || stack.is(ModTags.CRUDE_OIL));
    }

    public static void serverTick(Level level, BlockPos pos, BlockState blockState, ProcessControllerBlockEntity be) {
        if (level.getGameTime() % 10 == 0 || !be.checked) {
            be.checked = true;
            be.revalidate();
        }
        ProcessSpec.Status before = be.status;
        be.status = be.isNitrogenMode()
                ? be.state.tick(be.formed, com.chazweimer.spacexworks.oil.VanillaFixTuning.ASU_LN2_RF_PER_TICK,
                        com.chazweimer.spacexworks.oil.VanillaFixTuning.ASU_LN2_MB_PER_TICK)
                : be.state.tick(be.formed);
        if (be.status == ProcessSpec.Status.RUNNING) {
            if (be.state.input == 0) be.inputTemplate = FluidStack.EMPTY;
            if (be.spec == ProcessSpec.AIR_SEPARATION && !be.isNitrogenMode()) airByproductHook.accept(be, be.spec.outputPerTick);
            be.setChanged();
        }
        if (before != be.status) be.setChanged();
    }

    private boolean checked;

    private void updateShellVisuals(boolean formedNow) {
        Direction facing = getBlockState().getValue(ProcessControllerBlock.FACING);
        BlockPos a = world(worldPosition, facing, 0, 0, 0);
        BlockPos b = world(worldPosition, facing, 2, 0, 2);
        int minX = Math.min(a.getX(), b.getX()), maxX = Math.max(a.getX(), b.getX());
        int minZ = Math.min(a.getZ(), b.getZ()), maxZ = Math.max(a.getZ(), b.getZ());
        for (int y = 0; y < spec.height; y++) {
            for (int z = 0; z < 3; z++) {
                for (int x = 0; x < 3; x++) {
                    BlockPos p = world(worldPosition, facing, x, y, z);
                    if (!level.isLoaded(p)) continue;
                    BlockState s = level.getBlockState(p);
                    if (!s.is(ModProcessing.casing(spec).get())) continue;
                    ProcessShell.Shape shape = ProcessShell.Shape.PLAIN;
                    if (formedNow) {
                        boolean west = p.getX() == minX, east = p.getX() == maxX;
                        boolean north = p.getZ() == minZ, south = p.getZ() == maxZ;
                        if (north && west) shape = ProcessShell.Shape.NW;
                        else if (north && east) shape = ProcessShell.Shape.NE;
                        else if (south && east) shape = ProcessShell.Shape.SE;
                        else if (south && west) shape = ProcessShell.Shape.SW;
                        else shape = ProcessShell.Shape.FORMED;
                    }
                    if (s.getValue(ProcessShell.SHAPE) != shape) level.setBlock(p, s.setValue(ProcessShell.SHAPE, shape), 2);
                }
            }
        }
    }

    public void revalidate() {
        if (level == null || level.isClientSide()) return;
        BlockState controllerState = getBlockState();
        Direction facing = controllerState.getValue(ProcessControllerBlock.FACING);
        List<BlockPos> found = new ArrayList<>();
        boolean ok = true;
        problem = "";
        outer:
        for (int y = 0; y < spec.height; y++) {
            for (int z = 0; z < 3; z++) {
                for (int x = 0; x < 3; x++) {
                    BlockPos p = world(worldPosition, facing, x, y, z);
                    if (!level.isLoaded(p)) { ok = false; problem = "unloaded"; break outer; }
                    BlockState s = level.getBlockState(p);
                    ProcessSpec.Cell cell;
                    if (p.equals(worldPosition)) cell = ProcessSpec.Cell.CONTROLLER;
                    else if (s.is(ModProcessing.casing(spec).get())) cell = ProcessSpec.Cell.CASING;
                    else if (s.getBlock() instanceof ProcessPortBlock port) {
                        cell = switch (port.kind()) {
                            case FLUID_INPUT -> ProcessSpec.Cell.FLUID_INPUT;
                            case FLUID_OUTPUT -> ProcessSpec.Cell.FLUID_OUTPUT;
                            case ENERGY -> ProcessSpec.Cell.ENERGY;
                        };
                        found.add(p);
                        if (level.getBlockEntity(p) instanceof ProcessPortBlockEntity portBe) {
                            ProcessControllerBlockEntity other = portBe.controller();
                            if (other != null && other != this) { ok = false; problem = "shared"; break outer; }
                        }
                    } else if (s.isAir()) cell = ProcessSpec.Cell.EMPTY;
                    else cell = ProcessSpec.Cell.FOREIGN;
                    if (!spec.accepts(x, y, z, cell)) {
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
            updateShellVisuals(ok);
            if (controllerState.hasProperty(ProcessControllerBlock.FORMED)) {
                level.setBlock(worldPosition, controllerState.setValue(ProcessControllerBlock.FORMED, ok), 3);
            }
        }
        if (!formed) status = ProcessSpec.Status.UNFORMED;
    }

    void removed() {
        if (level != null && !level.isClientSide()) {
            if (formed) updateShellVisuals(false);
            for (BlockPos p : ports) {
                if (level.isLoaded(p) && level.getBlockEntity(p) instanceof ProcessPortBlockEntity port) port.unlink(worldPosition);
            }
        }
        ports.clear();
        formed = false;
    }

    /** A shell block was removed: stop immediately and invalidate the ports. */
    @Override public void shellRemoved(BlockPos p) {
        if (level == null || level.isClientSide()) return;
        if (!formed) return;
        for (BlockPos port : ports) {
            if (!port.equals(p) && level.isLoaded(port)
                    && level.getBlockEntity(port) instanceof ProcessPortBlockEntity be) be.unlink(worldPosition);
        }
        ports.clear();
        formed = false;
        status = ProcessSpec.Status.UNFORMED;
        setChanged();
        updateShellVisuals(false);
        BlockState s = getBlockState();
        if (s.hasProperty(ProcessControllerBlock.FORMED)) {
            level.setBlock(worldPosition, s.setValue(ProcessControllerBlock.FORMED, false), 3);
        }
    }

    public Component problemMessage() {
        String size = "3x3x" + spec.height;
        return Component.translatable("message.spacexworks.processing.unformed", size, problem);
    }

    private boolean active() { return formed && !isRemoved(); }

    private final IFluidHandler inputHandler = new IFluidHandler() {
        @Override public int getTanks() { return 1; }
        @Override public FluidStack getFluidInTank(int tank) {
            return tank == 0 && state.input > 0 ? inputTemplate.copyWithAmount(state.input) : FluidStack.EMPTY;
        }
        @Override public int getTankCapacity(int tank) { return tank == 0 ? ProcessSpec.TANK_CAPACITY : 0; }
        @Override public boolean isFluidValid(int tank, FluidStack stack) {
            return tank == 0 && active() && spec.needsInput() && acceptsFeedstock(stack)
                    && (state.input == 0 || FluidStack.isSameFluidSameComponents(inputTemplate, stack));
        }
        @Override public int fill(FluidStack resource, FluidAction action) {
            if (!isFluidValid(0, resource)) return 0;
            int n = Math.min(resource.getAmount(), ProcessSpec.TANK_CAPACITY - state.input);
            if (n > 0 && action.execute()) {
                inputTemplate = resource.copyWithAmount(1);
                state.input += n;
                setChanged();
            }
            return Math.max(0, n);
        }
        @Override public FluidStack drain(FluidStack resource, FluidAction action) { return FluidStack.EMPTY; }
        @Override public FluidStack drain(int maxDrain, FluidAction action) { return FluidStack.EMPTY; }
    };

    private final IFluidHandler outputHandler = new IFluidHandler() {
        @Override public int getTanks() { return 1; }
        @Override public FluidStack getFluidInTank(int tank) {
            return tank == 0 && state.output > 0 ? new FluidStack(outputFluid(), state.output) : FluidStack.EMPTY;
        }
        @Override public int getTankCapacity(int tank) { return tank == 0 ? ProcessSpec.TANK_CAPACITY : 0; }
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
            int n = Math.min(toReceive, ProcessSpec.ENERGY_CAPACITY - state.energy);
            if (!simulate && n > 0) { state.energy += n; setChanged(); }
            return n;
        }
        @Override public int extractEnergy(int maxExtract, boolean simulate) { return 0; }
        @Override public int getEnergyStored() { return state.energy; }
        @Override public int getMaxEnergyStored() { return ProcessSpec.ENERGY_CAPACITY; }
        @Override public boolean canExtract() { return false; }
        @Override public boolean canReceive() { return true; }
    };

    public IFluidHandler inputHandler() { return inputHandler; }
    public IFluidHandler outputHandler() { return outputHandler; }
    public IEnergyStorage energyStorage() { return energyStorage; }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putInt("Energy", state.energy);
        tag.putInt("Progress", state.progress);
        if (state.input > 0) tag.put("Input", inputTemplate.copyWithAmount(state.input).save(registries));
        tag.putInt("Output", state.output);
        if (nitrogenMode) tag.putBoolean("NitrogenMode", true);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        state.energy = Math.max(0, Math.min(ProcessSpec.ENERGY_CAPACITY, tag.getInt("Energy")));
        state.progress = Math.max(0, tag.getInt("Progress")) % ProcessSpec.CYCLE;
        FluidStack input = tag.contains("Input") ? FluidStack.parseOptional(registries, tag.getCompound("Input")) : FluidStack.EMPTY;
        state.input = Math.min(ProcessSpec.TANK_CAPACITY, input.isEmpty() ? 0 : input.getAmount());
        inputTemplate = input.isEmpty() ? FluidStack.EMPTY : input.copyWithAmount(1);
        state.output = Math.max(0, Math.min(ProcessSpec.TANK_CAPACITY, tag.getInt("Output")));
        nitrogenMode = tag.getBoolean("NitrogenMode");
    }

    public static final int D_ENERGY = 0, D_INPUT = 1, D_OUTPUT = 2, D_PROGRESS = 3, D_STATUS = 4,
            D_INPUT_FLUID = 5, D_OUTPUT_FLUID = 6, D_NITROGEN = 7, D_COUNT = 8;

    final ContainerData data = new ContainerData() {
        @Override public int get(int i) {
            return switch (i) {
                case D_ENERGY -> state.energy;
                case D_INPUT -> state.input;
                case D_OUTPUT -> state.output;
                case D_PROGRESS -> state.progress;
                case D_STATUS -> status.ordinal();
                case D_INPUT_FLUID -> state.input > 0 ? BuiltInRegistries.FLUID.getId(inputTemplate.getFluid()) : -1;
                case D_OUTPUT_FLUID -> BuiltInRegistries.FLUID.getId(outputFluid());
                case D_NITROGEN -> isNitrogenMode() ? 1 : 0;
                default -> 0;
            };
        }
        @Override public void set(int i, int value) {}
        @Override public int getCount() { return D_COUNT; }
    };

    @Override public Component getDisplayName() {
        return Component.translatable("block.spacexworks." + spec.path + "_controller");
    }

    @Nullable
    @Override public AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) {
        return new ProcessMenu(id, inventory, this);
    }

}
