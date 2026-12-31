package com.chazweimer.spacexworks.fueling;

import com.chazweimer.spacexworks.processing.MachineHost;
import com.chazweimer.spacexworks.processing.ProcessPortBlock;
import com.chazweimer.spacexworks.processing.ProcessPortBlockEntity;
import com.chazweimer.spacexworks.propellant.PropellantId;
import com.chazweimer.spacexworks.registry.ModFluids;
import com.chazweimer.spacexworks.registry.ModFueling;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;

/**
 * Propellant storage tank controller: 3x3x4 multiblock, same layout as the pump jack (controller at the bottom
 * centre of the front, centre column empty). Holds 1,000,000 mB of one fluid: RP-1 or LOX of any grade, LN2, or (Phase 4) liquid methane or natural gas.
 * Shared process fluid ports (input or output) may replace any shell block; both kinds fill and drain the tank,
 * and buckets work on them too. Any mod's pipes work.
 */
public final class TankFarmBlockEntity extends BlockEntity implements MenuProvider, MachineHost {
    private boolean formed;
    private boolean checked;
    private final List<BlockPos> ports = new ArrayList<>();
    private String problem = "";
    private Fluid fluid = Fluids.EMPTY;
    private int amount;

    public TankFarmBlockEntity(BlockPos pos, BlockState state) {
        super(ModFueling.TANK_BE.get(), pos, state);
    }

    public boolean isFormed() { return formed; }
    public Fluid fluid() { return fluid; }
    public int amount() { return amount; }

    private Direction facing() { return getBlockState().getValue(TankFarmControllerBlock.FACING); }

    public static BlockPos world(BlockPos controller, Direction facing, int x, int y, int z) {
        return com.chazweimer.spacexworks.processing.ProcessControllerBlockEntity.world(controller, facing, x, y, z);
    }

    public boolean contains(BlockPos p) {
        BlockPos a = world(worldPosition, facing(), 0, 0, 0);
        BlockPos b = world(worldPosition, facing(), 2, Phase2Tuning.TANK_HEIGHT - 1, 2);
        return p.getX() >= Math.min(a.getX(), b.getX()) && p.getX() <= Math.max(a.getX(), b.getX())
                && p.getY() >= Math.min(a.getY(), b.getY()) && p.getY() <= Math.max(a.getY(), b.getY())
                && p.getZ() >= Math.min(a.getZ(), b.getZ()) && p.getZ() <= Math.max(a.getZ(), b.getZ());
    }

    private static boolean interior(int x, int y, int z) {
        return x == 1 && z == 1 && y > 0 && y < Phase2Tuning.TANK_HEIGHT - 1;
    }

    public static void serverTick(Level level, BlockPos pos, BlockState blockState, TankFarmBlockEntity be) {
        if (level.getGameTime() % 10 == 0 || !be.checked) {
            be.checked = true;
            be.revalidate();
        }
    }

    public void revalidate() {
        if (level == null || level.isClientSide()) return;
        Direction facing = facing();
        List<BlockPos> found = new ArrayList<>();
        boolean ok = true;
        problem = "";
        outer:
        for (int y = 0; y < Phase2Tuning.TANK_HEIGHT; y++) {
            for (int z = 0; z < 3; z++) {
                for (int x = 0; x < 3; x++) {
                    BlockPos p = world(worldPosition, facing, x, y, z);
                    if (!level.isLoaded(p)) { ok = false; problem = "unloaded"; break outer; }
                    BlockState s = level.getBlockState(p);
                    boolean good;
                    if (interior(x, y, z)) {
                        good = s.isAir();
                    } else if (p.equals(worldPosition)) {
                        good = s.getBlock() instanceof TankFarmControllerBlock;
                    } else if (s.is(ModFueling.TANK_CASING.get())) {
                        good = true;
                    } else if (s.getBlock() instanceof ProcessPortBlock port && port.kind() != ProcessPortBlock.Kind.ENERGY) {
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
            if (s.hasProperty(TankFarmControllerBlock.FORMED)) {
                level.setBlock(worldPosition, s.setValue(TankFarmControllerBlock.FORMED, ok), 3);
            }
        }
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
        setChanged();
        BlockState s = getBlockState();
        if (s.hasProperty(TankFarmControllerBlock.FORMED)) {
            level.setBlock(worldPosition, s.setValue(TankFarmControllerBlock.FORMED, false), 3);
        }
    }

    public Component problemMessage() {
        return Component.translatable("message.spacexworks.processing.unformed", "3x3x" + Phase2Tuning.TANK_HEIGHT, problem);
    }

    /** RP-1 or LOX of any grade, or liquid nitrogen. */
    public static boolean accepted(Fluid f) {
        if (f == Fluids.EMPTY) return false;
        if (f == ModFluids.LIQUID_NITROGEN.still().get() || f == ModFluids.LIQUID_NITROGEN.flowing().get()) return true;
        PropellantId id = PropellantId.fromFluid(f);
        // Phase 4 (locked item 12): liquid methane. Natural gas too, so the gas can be piped to the chiller.
        return id != null && (id.isFlightPropellant() || id.isMethane() || id == PropellantId.NATURAL_GAS);
    }

    public boolean isMethane() {
        PropellantId id = fluid == Fluids.EMPTY ? null : PropellantId.fromFluid(fluid);
        return id != null && id.isMethane();
    }

    public boolean isLn2() {
        return fluid != Fluids.EMPTY && (fluid == ModFluids.LIQUID_NITROGEN.still().get()
                || fluid == ModFluids.LIQUID_NITROGEN.flowing().get());
    }

    public FluidStack contents() {
        return amount <= 0 || fluid == Fluids.EMPTY ? FluidStack.EMPTY : new FluidStack(fluid, amount);
    }

    /** Adds fluid directly (test shortcuts). Returns mB added. */
    public int insert(FluidStack stack, boolean execute) {
        return handler.fill(stack, execute ? IFluidHandler.FluidAction.EXECUTE : IFluidHandler.FluidAction.SIMULATE);
    }

    /** Removes up to {@code max} mB of the stored fluid. Returns what was removed. */
    public FluidStack extract(int max, boolean execute) {
        return handler.drain(max, execute ? IFluidHandler.FluidAction.EXECUTE : IFluidHandler.FluidAction.SIMULATE);
    }

    private boolean active() { return formed && !isRemoved(); }

    private final IFluidHandler handler = new IFluidHandler() {
        @Override public int getTanks() { return 1; }
        @Override public FluidStack getFluidInTank(int tank) { return tank == 0 ? contents() : FluidStack.EMPTY; }
        @Override public int getTankCapacity(int tank) { return tank == 0 ? Phase2Tuning.TANK_CAPACITY_MB : 0; }
        @Override public boolean isFluidValid(int tank, FluidStack stack) {
            return accepted(stack.getFluid()) && (amount <= 0 || stack.getFluid() == fluid);
        }
        @Override public int fill(FluidStack resource, FluidAction action) {
            if (!active() || resource.isEmpty() || !isFluidValid(0, resource)) return 0;
            int n = Math.min(resource.getAmount(), Phase2Tuning.TANK_CAPACITY_MB - amount);
            if (n > 0 && action.execute()) {
                fluid = resource.getFluid();
                amount += n;
                setChanged();
            }
            return Math.max(0, n);
        }
        @Override public FluidStack drain(FluidStack resource, FluidAction action) {
            if (resource.isEmpty() || resource.getFluid() != fluid) return FluidStack.EMPTY;
            return drain(resource.getAmount(), action);
        }
        @Override public FluidStack drain(int maxDrain, FluidAction action) {
            if (!active() || maxDrain <= 0 || amount <= 0 || fluid == Fluids.EMPTY) return FluidStack.EMPTY;
            int n = Math.min(maxDrain, amount);
            FluidStack out = new FluidStack(fluid, n);
            if (action.execute()) {
                amount -= n;
                if (amount == 0) fluid = Fluids.EMPTY;
                setChanged();
            }
            return out;
        }
    };

    private final IFluidHandler none = new IFluidHandler() {
        @Override public int getTanks() { return 0; }
        @Override public FluidStack getFluidInTank(int tank) { return FluidStack.EMPTY; }
        @Override public int getTankCapacity(int tank) { return 0; }
        @Override public boolean isFluidValid(int tank, FluidStack stack) { return false; }
        @Override public int fill(FluidStack resource, FluidAction action) { return 0; }
        @Override public FluidStack drain(FluidStack resource, FluidAction action) { return FluidStack.EMPTY; }
        @Override public FluidStack drain(int maxDrain, FluidAction action) { return FluidStack.EMPTY; }
    };

    private final IEnergyStorage noEnergy = new IEnergyStorage() {
        @Override public int receiveEnergy(int toReceive, boolean simulate) { return 0; }
        @Override public int extractEnergy(int maxExtract, boolean simulate) { return 0; }
        @Override public int getEnergyStored() { return 0; }
        @Override public int getMaxEnergyStored() { return 0; }
        @Override public boolean canExtract() { return false; }
        @Override public boolean canReceive() { return false; }
    };

    public IFluidHandler fluidHandler() { return handler; }
    @Override public IFluidHandler inputHandler() { return handler; }
    @Override public IFluidHandler outputHandler() { return handler; }
    @Override public IEnergyStorage energyStorage() { return noEnergy; }

    @Override
    public void openFromPort(ServerPlayer player) {
        TankFarmControllerBlock.open(level, worldPosition, player);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putInt("Amount", amount);
        if (fluid != Fluids.EMPTY) tag.putString("Fluid", BuiltInRegistries.FLUID.getKey(fluid).toString());
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        amount = Math.max(0, Math.min(Phase2Tuning.TANK_CAPACITY_MB, tag.getInt("Amount")));
        fluid = Fluids.EMPTY;
        if (tag.contains("Fluid")) {
            var key = net.minecraft.resources.ResourceLocation.tryParse(tag.getString("Fluid"));
            if (key != null && BuiltInRegistries.FLUID.containsKey(key)) fluid = BuiltInRegistries.FLUID.get(key);
        }
        if (fluid == Fluids.EMPTY) amount = 0;
    }

    public static final int D_AMOUNT_LO = 0, D_AMOUNT_HI = 1, D_FLUID = 2, D_FORMED = 3, D_COUNT = 4;

    final ContainerData data = new ContainerData() {
        @Override public int get(int i) {
            return switch (i) {
                case D_AMOUNT_LO -> amount & 0x7FFF;
                case D_AMOUNT_HI -> amount >> 15;
                case D_FLUID -> fluid == Fluids.EMPTY ? -1 : BuiltInRegistries.FLUID.getId(fluid);
                case D_FORMED -> formed ? 1 : 0;
                default -> 0;
            };
        }
        @Override public void set(int i, int value) {}
        @Override public int getCount() { return D_COUNT; }
    };

    @Override public Component getDisplayName() { return Component.translatable("block.spacexworks.propellant_tank_controller"); }

    @Nullable @Override
    public AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) {
        return new TankFarmMenu(id, inventory, this);
    }
}
