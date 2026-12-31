package com.chazweimer.spacexworks.works;

import com.chazweimer.spacexworks.processing.MachineHost;
import com.chazweimer.spacexworks.processing.ProcessPortBlock;
import com.chazweimer.spacexworks.processing.ProcessPortBlockEntity;
import com.chazweimer.spacexworks.registry.ModWorks;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Containers;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemStackHandler;

/**
 * Controller (or single block) of a Phase 3 machine. Item machines have 4 input slots, 1 template slot and 1 output
 * slot. Energy comes in through the block itself or any linked process energy port, so any mod's cables work.
 */
public class WorksBlockEntity extends BlockEntity implements MenuProvider, MachineHost {
    /** Up to 9 input slots (the Engine Assembly Bay's Merlin takes 9 different parts). */
    public static final int INPUT_SLOTS = 9;
    public static final int SLOT_TEMPLATE = 9;
    public static final int SLOT_OUTPUT = 10;
    public static final int SLOTS = 11;

    public enum Status {
        UNFORMED, IDLE, RUNNING, NO_POWER, NO_INPUT, OUTPUT_FULL, NO_FUEL, STANDBY, NO_LINK
    }

    private final WorksKind kind;
    protected boolean formed;
    private boolean checked;
    protected Status status = Status.UNFORMED;
    protected int energy;
    protected int progress;
    protected int mode;
    private int burnLeft, burnTotal;
    private String problem = "";
    private final List<BlockPos> ports = new ArrayList<>();
    protected int detectedWidth, detectedHeight;

    protected final ItemStackHandler items = new ItemStackHandler(SLOTS) {
        @Override protected void onContentsChanged(int slot) { setChanged(); }
        @Override public boolean isItemValid(int slot, ItemStack stack) {
            if (slot == SLOT_OUTPUT) return false;
            if (kind.role == WorksKind.Role.GENERATOR) return slot == 0 && isFuel(stack);
            if (slot == SLOT_TEMPLATE) return kind == WorksKind.PRINTER_3D && isTemplate(stack);
            if (kind.role == WorksKind.Role.STATIC_FIRE) return slot == 0 && stack.is(com.chazweimer.spacexworks.registry.ModMerlin.TEA_TEB.get());
            if (kind.role == WorksKind.Role.STANDBY) return slot == 0 && stack.is(com.chazweimer.spacexworks.registry.ModFalcon.VEHICLE_ITEM.get());
            return slot < INPUT_SLOTS;
        }
    };

    public WorksBlockEntity(BlockPos pos, BlockState state) {
        super(ModWorks.WORKS_BE.get(), pos, state);
        this.kind = state.getBlock() instanceof WorksBlock b ? b.kind() : WorksKind.STEEL_FORGE;
        this.formed = kind.singleBlock();
    }

    public static boolean isTemplate(ItemStack stack) { return stack.is(ModWorks.PRINT_TEMPLATE.get()); }

    public WorksKind kind() { return kind; }
    public boolean isFormed() { return formed; }
    public Status status() { return status; }
    public int energy() { return energy; }
    public ItemStackHandler items() { return items; }
    public int mode() { return mode; }

    /** Rolling Mill: 0 = steel plates, 1 = steel rods (copper ingots always make copper plates). */
    public void cycleMode() { mode = (mode + 1) % (kind == WorksKind.ENGINE_BAY ? 3 : 2); progress = 0; setChanged(); }

    protected Direction facing() {
        BlockState s = getBlockState();
        return s.hasProperty(WorksBlock.FACING) ? s.getValue(WorksBlock.FACING) : Direction.NORTH;
    }

    /** Local coordinates: x across the front, y up, z inward behind the controller. */
    public BlockPos world(int x, int y, int z) {
        Direction facing = facing();
        return worldPosition.relative(facing.getClockWise(), x - kind.controllerX())
                .relative(facing.getOpposite(), z).above(y);
    }

    public boolean contains(BlockPos p) {
        int w = detectedWidth > 0 ? detectedWidth : kind.width;
        int h = detectedHeight > 0 ? detectedHeight : kind.height;
        if (kind == WorksKind.STATIC_FIRE_SITE) h = 1 + Phase3Tuning.STATIC_FIRE_TOWER_HEIGHT;
        for (int y = 0; y < h; y++) for (int z = 0; z < kind.depth; z++) for (int x = 0; x < w; x++) {
            if (world(x, y, z).equals(p)) return true;
        }
        return false;
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, WorksBlockEntity be) {
        if (level.getGameTime() % 10 == 0 || !be.checked) {
            be.checked = true;
            be.revalidate();
        }
        Status before = be.status;
        be.tickMachine();
        if (before != be.status || be.status == Status.RUNNING) be.setChanged();
    }

    protected void tickMachine() {
        switch (kind.role) {
            case PROCESS -> tickProcess();
            case GENERATOR -> tickGenerator();
            case STANDBY -> tickStandby();
            case TELEMETRY -> tickTelemetry();
            case STATIC_FIRE -> tickStaticFireSite();
            case DISPLAY -> tickDisplay();
            default -> status = formed ? Status.IDLE : Status.UNFORMED;
        }
    }

    // ---------------------------------------------------------------- processing

    private List<ItemStack> inputStacks() {
        List<ItemStack> list = new ArrayList<>();
        for (int i = 0; i < INPUT_SLOTS; i++) list.add(items.getStackInSlot(i));
        return list;
    }

    @Nullable
    protected WorksRecipes.Recipe currentRecipe() {
        List<ItemStack> in = inputStacks();
        List<WorksRecipes.Recipe> options = WorksRecipes.forKind(kind);
        if (kind == WorksKind.ROLLING_MILL && mode == 1) {
            // Rod mode: prefer the rod recipe when the inputs allow it.
            for (WorksRecipes.Recipe r : options) if (r.name().equals("steel_rod") && WorksRecipes.hasInputs(r, in)) return r;
        }
        if (kind == WorksKind.ENGINE_BAY) {
            String want = mode == 1 ? "merlin_mvac" : mode == 2 ? "raptor" : "merlin_sea_level";
            for (WorksRecipes.Recipe r : options) if (r.name().equals(want) && WorksRecipes.hasInputs(r, in)) return r;
            return null;
        }
        for (WorksRecipes.Recipe r : options) {
            if (kind == WorksKind.ROLLING_MILL && mode == 0 && r.name().equals("steel_rod")) continue;
            if (WorksRecipes.hasInputs(r, in)) return r;
        }
        return null;
    }

    public int processTicks(@Nullable WorksRecipes.Recipe r) {
        return r == null ? 0 : r.seconds() * Phase3Tuning.TICKS_PER_SECOND;
    }

    private void tickProcess() {
        if (!formed) { status = Status.UNFORMED; progress = 0; return; }
        WorksRecipes.Recipe recipe = currentRecipe();
        if (recipe == null) {
            status = Status.NO_INPUT;
            progress = 0;
            return;
        }
        if (kind == WorksKind.PRINTER_3D && !isTemplate(items.getStackInSlot(SLOT_TEMPLATE))) {
            status = Status.NO_INPUT;
            return;
        }
        ItemStack result = WorksOutputs.result(recipe);
        if (!canOutput(result)) { status = Status.OUTPUT_FULL; return; }
        if (energy < kind.rfPerTick) { status = Status.NO_POWER; return; }
        energy -= kind.rfPerTick;
        progress++;
        status = Status.RUNNING;
        if (progress >= processTicks(recipe)) {
            progress = 0;
            consume(recipe);
            ItemStack out = items.getStackInSlot(SLOT_OUTPUT);
            if (out.isEmpty()) items.setStackInSlot(SLOT_OUTPUT, result.copy());
            else { out.grow(result.getCount()); items.setStackInSlot(SLOT_OUTPUT, out); }
        }
    }

    private boolean canOutput(ItemStack result) {
        if (result.isEmpty()) return false;
        ItemStack out = items.getStackInSlot(SLOT_OUTPUT);
        if (out.isEmpty()) return true;
        return ItemStack.isSameItemSameComponents(out, result)
                && out.getCount() + result.getCount() <= out.getMaxStackSize();
    }

    private void consume(WorksRecipes.Recipe recipe) {
        for (WorksRecipes.Ing ing : recipe.inputs()) {
            if (recipe.catalyst() && ing.id().equals("spacexworks:mission_patch")) continue;
            int need = ing.count();
            for (int i = 0; i < INPUT_SLOTS && need > 0; i++) {
                ItemStack s = items.getStackInSlot(i);
                if (!ing.matches(s)) continue;
                int take = Math.min(need, s.getCount());
                s.shrink(take);
                need -= take;
                items.setStackInSlot(i, s.isEmpty() ? ItemStack.EMPTY : s);
            }
        }
    }

    // ---------------------------------------------------------------- recovery station

    /**
     * Recovery station (locked: 50 RF/t standby). My choice, not locked: while powered it holds one recovered
     * Falcon 9 booster in its slot and shows its flight count. Refurbishment stays in the Giga Bay.
     */
    private void tickStandby() {
        if (!formed) { status = Status.UNFORMED; return; }
        if (energy < kind.rfPerTick) { status = Status.NO_POWER; return; }
        energy -= kind.rfPerTick;
        status = Status.STANDBY;
    }

    public boolean holdsRecoveredBooster() {
        ItemStack s = items.getStackInSlot(0);
        return s.is(com.chazweimer.spacexworks.registry.ModFalcon.VEHICLE_ITEM.get())
                && com.chazweimer.spacexworks.falcon.BoosterHistory.flights(s) > 0;
    }

    // ---------------------------------------------------------------- static fire site

    private int siteFireTicks = -1;
    protected String siteResult = "";
    protected int siteResultCode;

    /** Booster spot: centre of the 7x7 base, one block above it. */
    public BlockPos boosterSpot() { return world(3, 1, 3); }

    private void tickStaticFireSite() {
        if (!formed) { status = Status.UNFORMED; return; }
        if (siteFireTicks >= 0) {
            siteFireTicks++;
            status = Status.RUNNING;
            if (siteFireTicks >= com.chazweimer.spacexworks.falcon.StaticFire.TICKS) {
                siteFireTicks = -1;
                siteResultCode = 1;
                setChanged();
            }
            return;
        }
        status = Status.IDLE;
    }

    /**
     * Runs the locked booster static fire (5 s, 12,015 mB, one TEA-TEB, locked engine failure check) on a Falcon 9
     * standing on the centre of the site. My choice, not locked: the TEA-TEB goes in the site's slot, and no RF is
     * needed.
     */
    public String startSiteStaticFire() {
        if (!(level instanceof net.minecraft.server.level.ServerLevel server)) return "no level";
        revalidate();
        if (!formed) return "site not formed";
        if (siteFireTicks >= 0) return "static fire already running";
        BlockPos spot = boosterSpot();
        if (!(level.getBlockEntity(spot) instanceof com.chazweimer.spacexworks.falcon.FalconVehicleBlockEntity vehicle)) {
            siteResultCode = 3;
            return "no Falcon 9 on the centre of the site";
        }
        int[] efficiency = new int[10];
        boolean[] present = new boolean[10];
        for (int i = 0; i < com.chazweimer.spacexworks.falcon.StaticFire.ENGINES; i++) {
            ItemStack stack = vehicle.getItem(i);
            if (com.chazweimer.spacexworks.merlin.MerlinData.isFailed(stack)) { siteResultCode = 4; return "engine " + (i + 1) + " is failed"; }
            present[i] = com.chazweimer.spacexworks.merlin.MerlinData.isEngine(stack)
                    && com.chazweimer.spacexworks.merlin.MerlinData.typeOf(stack) == com.chazweimer.spacexworks.merlin.MerlinType.SEA_LEVEL;
            if (!present[i]) { siteResultCode = 4; return "engine " + (i + 1) + " missing"; }
            efficiency[i] = com.chazweimer.spacexworks.merlin.MerlinData.efficiency(stack);
        }
        ItemStack tea = items.getStackInSlot(0);
        if (!tea.is(com.chazweimer.spacexworks.registry.ModMerlin.TEA_TEB.get())) { siteResultCode = 5; return "no TEA-TEB in the site"; }
        var draw = com.chazweimer.spacexworks.falcon.StaticFire.draw(vehicle.loxAmount(), vehicle.rp1Amount());
        if (draw == null) { siteResultCode = 6; return "needs " + com.chazweimer.spacexworks.falcon.StaticFire.PROPELLANT_MB + " mB on board"; }
        tea.shrink(1);
        items.setStackInSlot(0, tea.isEmpty() ? ItemStack.EMPTY : tea);
        vehicle.restorePropellant(vehicle.loxAmount() - draw.lox, vehicle.rp1Amount() - draw.rp1,
                vehicle.loxTier(), vehicle.rp1Tier());
        boolean[] failed = com.chazweimer.spacexworks.falcon.StaticFire.check().failed(efficiency, present, server.random::nextInt);
        if (failed != null) {
            for (int i = 0; i < com.chazweimer.spacexworks.falcon.StaticFire.ENGINES && i < failed.length; i++) {
                if (failed[i]) {
                    ItemStack stack = vehicle.getItem(i).copy();
                    com.chazweimer.spacexworks.merlin.MerlinData.setFailed(stack, true);
                    vehicle.giveEngine(i, stack);
                }
            }
            siteResultCode = 2;
            setChanged();
            return "static fire failed: engine failure";
        }
        siteFireTicks = 0;
        siteResultCode = 7;
        setChanged();
        return "static fire started";
    }

    // ---------------------------------------------------------------- mission control display

    @Nullable protected BlockPos linkedConsole;

    @Nullable public BlockPos linkedConsole() { return linkedConsole; }

    public void linkConsole(BlockPos pos) { linkedConsole = pos.immutable(); setChanged(); }

    /** Mission control display (locked: 20 RF/t, wrench link up to 128 blocks). Shows the linked console's flight. */
    private void tickDisplay() {
        if (!formed) { status = Status.UNFORMED; return; }
        if (linkedConsole == null) { status = Status.NO_LINK; tracked = 0; return; }
        if (energy < kind.rfPerTick) { status = Status.NO_POWER; return; }
        energy -= kind.rfPerTick;
        status = Status.RUNNING;
        if (level instanceof net.minecraft.server.level.ServerLevel server && level.getGameTime() % 10 == 0) {
            if (server.isLoaded(linkedConsole) && !(server.getBlockEntity(linkedConsole)
                    instanceof com.chazweimer.spacexworks.falcon.LaunchConsoleBlockEntity)) {
                linkedConsole = null;
                status = Status.NO_LINK;
                return;
            }
            scanConsoles(server, linkedConsole);
        }
    }

    // ---------------------------------------------------------------- telemetry

    protected int tracked, trackedAltitude, trackedVelocity, trackedFlights;

    /**
     * Telemetry station (locked: 60 RF/t, 512-block range). My choice, not locked: it tracks launch consoles within
     * 512 blocks and reports how many are in a flight, plus the altitude and speed of the nearest one in flight.
     */
    private void tickTelemetry() {
        if (!formed) { status = Status.UNFORMED; return; }
        if (energy < kind.rfPerTick) { status = Status.NO_POWER; return; }
        energy -= kind.rfPerTick;
        status = Status.RUNNING;
        if (level instanceof net.minecraft.server.level.ServerLevel server && level.getGameTime() % 10 == 0) scanConsoles(server, null);
    }

    protected void scanConsoles(net.minecraft.server.level.ServerLevel server, @Nullable BlockPos only) {
        int count = 0, flights = 0;
        double best = Double.MAX_VALUE;
        int alt = 0, vel = 0;
        double range = (double) Phase3Tuning.TELEMETRY_RANGE * Phase3Tuning.TELEMETRY_RANGE;
        for (BlockPos p : com.chazweimer.spacexworks.falcon.ConsoleIndex.consoles(server)) {
            if (only != null && !only.equals(p)) continue;
            if (!server.isLoaded(p)) continue;
            if (!(server.getBlockEntity(p) instanceof com.chazweimer.spacexworks.falcon.LaunchConsoleBlockEntity c)) continue;
            double d = p.distSqr(worldPosition);
            if (only == null && d > range) continue;
            count++;
            if (c.flightOpen()) {
                flights++;
                if (d < best) { best = d; alt = c.altitude(); vel = c.velocity(); }
            }
        }
        tracked = count;
        trackedFlights = flights;
        trackedAltitude = alt;
        trackedVelocity = vel;
    }

    // ---------------------------------------------------------------- generator

    public static boolean isFuel(ItemStack stack) {
        return !stack.isEmpty() && stack.getBurnTime(RecipeType.SMELTING) > 0;
    }

    private void tickGenerator() {
        if (!formed) { status = Status.UNFORMED; return; }
        int cap = Phase3Tuning.GENERATOR_ENERGY_CAPACITY;
        if (burnLeft <= 0 && energy + Phase3Tuning.GENERATOR_RF_PER_TICK <= cap) {
            ItemStack fuel = items.getStackInSlot(0);
            if (isFuel(fuel)) {
                int burn = fuel.getBurnTime(RecipeType.SMELTING);
                ItemStack remainder = fuel.getCraftingRemainingItem();
                fuel.shrink(1);
                if (fuel.isEmpty()) items.setStackInSlot(0, remainder.isEmpty() ? ItemStack.EMPTY : remainder);
                else items.setStackInSlot(0, fuel);
                burnLeft = burn;
                burnTotal = burn;
            }
        }
        if (burnLeft > 0) {
            burnLeft--;
            energy = Math.min(cap, energy + Phase3Tuning.GENERATOR_RF_PER_TICK);
            status = Status.RUNNING;
        } else {
            status = energy > 0 ? Status.IDLE : Status.NO_FUEL;
        }
        pushEnergy();
    }

    /** Pushes power into adjacent blocks that accept FE (machines, cables) and into our energy ports. */
    private void pushEnergy() {
        if (level == null || energy <= 0) return;
        List<BlockPos> targets = new ArrayList<>();
        for (Direction d : Direction.values()) targets.add(worldPosition.relative(d));
        for (BlockPos port : ports) {
            if (level.getBlockState(port).getBlock() instanceof ProcessPortBlock p && p.kind() == ProcessPortBlock.Kind.ENERGY) {
                for (Direction d : Direction.values()) targets.add(port.relative(d));
            }
        }
        for (BlockPos t : targets) {
            if (energy <= 0) return;
            if (!level.isLoaded(t) || contains(t) || ports.contains(t)) continue;
            for (Direction side : Direction.values()) {
                IEnergyStorage target = level.getCapability(net.neoforged.neoforge.capabilities.Capabilities.EnergyStorage.BLOCK,
                        t, side);
                if (target == null || !target.canReceive()) continue;
                int offer = Math.min(energy, Phase3Tuning.GENERATOR_PUSH_PER_SIDE);
                int accepted = target.receiveEnergy(offer, false);
                if (accepted > 0) { energy -= accepted; setChanged(); }
                break;
            }
        }
    }

    public int burnLeft() { return burnLeft; }
    public int burnTotal() { return burnTotal; }

    // ---------------------------------------------------------------- multiblock

    private WorksLayout.Cell cellAt(BlockPos p) {
        BlockState s = level.getBlockState(p);
        if (s.getBlock() instanceof WorksBlock b && b.kind() == kind && !b.casing()) return WorksLayout.Cell.CONTROLLER;
        if (s.getBlock() instanceof WorksCasingBlock c && c.kind() == kind) return WorksLayout.Cell.CASING;
        if (s.getBlock() instanceof ProcessPortBlock port) {
            return port.kind() == ProcessPortBlock.Kind.ENERGY ? WorksLayout.Cell.ENERGY_PORT : WorksLayout.Cell.FLUID_PORT;
        }
        return s.isAir() ? WorksLayout.Cell.AIR : WorksLayout.Cell.OTHER;
    }

    public void revalidate() {
        if (level == null || level.isClientSide()) return;
        if (kind.singleBlock()) { formed = true; return; }
        if (kind == WorksKind.STATIC_FIRE_SITE) { revalidateStaticFire(); return; }
        if (kind == WorksKind.MISSION_CONTROL) { revalidateMissionControl(); return; }
        List<BlockPos> found = new ArrayList<>();
        boolean ok = true;
        problem = "";
        int w = kind.width, h = kind.height;
        outer:
        for (int y = 0; y < h; y++) {
            for (int z = 0; z < kind.depth; z++) {
                for (int x = 0; x < w; x++) {
                    BlockPos p = world(x, y, z);
                    if (!level.isLoaded(p)) { ok = false; problem = "unloaded"; break outer; }
                    WorksLayout.Cell cell = cellAt(p);
                    if (!WorksLayout.accepts(kind, x, y, z, cell)) {
                        ok = false;
                        problem = p.getX() + " " + p.getY() + " " + p.getZ();
                        break outer;
                    }
                    if (cell == WorksLayout.Cell.ENERGY_PORT || cell == WorksLayout.Cell.FLUID_PORT) {
                        found.add(p);
                        if (level.getBlockEntity(p) instanceof ProcessPortBlockEntity portBe) {
                            MachineHost other = portBe.host();
                            if (other != null && other != this) { ok = false; problem = "shared"; break outer; }
                        }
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
            if (s.hasProperty(WorksBlock.FORMED)) level.setBlock(worldPosition, s.setValue(WorksBlock.FORMED, ok), 3);
        }
        if (!formed) status = Status.UNFORMED;
    }

    private boolean shellOk(BlockPos p, List<BlockPos> found) {
        WorksLayout.Cell cell = cellAt(p);
        if (cell == WorksLayout.Cell.ENERGY_PORT || cell == WorksLayout.Cell.FLUID_PORT) {
            found.add(p);
            if (level.getBlockEntity(p) instanceof ProcessPortBlockEntity portBe) {
                MachineHost other = portBe.host();
                if (other != null && other != this) return false;
            }
            return true;
        }
        return cell == WorksLayout.Cell.CASING;
    }

    private void finishFormation(boolean ok, List<BlockPos> found) {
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
            if (s.hasProperty(WorksBlock.FORMED)) level.setBlock(worldPosition, s.setValue(WorksBlock.FORMED, ok), 3);
        }
        if (!formed) status = Status.UNFORMED;
    }

    /**
     * Static fire site: 7x7 base of casing (controller at the bottom centre of the front), plus a 1-block tower at
     * the back centre rising booster height + 3 = 42 blocks above the base. My choice, not locked: tower position
     * and thickness.
     */
    private void revalidateStaticFire() {
        List<BlockPos> found = new ArrayList<>();
        boolean ok = true;
        problem = "";
        outer:
        for (int z = 0; z < 7; z++) {
            for (int x = 0; x < 7; x++) {
                BlockPos p = world(x, 0, z);
                if (!level.isLoaded(p)) { ok = false; problem = "unloaded"; break outer; }
                if (p.equals(worldPosition)) {
                    if (cellAt(p) != WorksLayout.Cell.CONTROLLER) { ok = false; problem = p.toShortString(); break outer; }
                    continue;
                }
                if (!shellOk(p, found)) { ok = false; problem = p.getX() + " " + p.getY() + " " + p.getZ(); break outer; }
            }
        }
        if (ok) {
            for (int y = 1; y <= Phase3Tuning.STATIC_FIRE_TOWER_HEIGHT; y++) {
                BlockPos p = world(3, y, 6);
                if (!level.isLoaded(p)) { ok = false; problem = "unloaded"; break; }
                if (!shellOk(p, found)) { ok = false; problem = p.getX() + " " + p.getY() + " " + p.getZ(); break; }
            }
        }
        finishFormation(ok, found);
    }

    /** Mission control display: flat wall, depth 1, 3..7 wide and 2..4 tall, controller bottom centre-left of front. */
    private void revalidateMissionControl() {
        List<BlockPos> found = new ArrayList<>();
        boolean ok = false;
        problem = "";
        int bestW = 0, bestH = 0;
        // Try every allowed size; the controller may sit at any bottom-row position of the wall.
        for (int w = Phase3Tuning.MISSION_CONTROL_MAX_WIDTH; w >= Phase3Tuning.MISSION_CONTROL_MIN_WIDTH && !ok; w--) {
            for (int h = Phase3Tuning.MISSION_CONTROL_MAX_HEIGHT; h >= Phase3Tuning.MISSION_CONTROL_MIN_HEIGHT && !ok; h--) {
                for (int cx = 0; cx < w && !ok; cx++) {
                    List<BlockPos> trial = new ArrayList<>();
                    boolean good = true;
                    for (int y = 0; y < h && good; y++) {
                        for (int x = 0; x < w && good; x++) {
                            BlockPos p = wallPos(cx, x, y);
                            if (!level.isLoaded(p)) { good = false; break; }
                            if (x == cx && y == 0) {
                                if (!p.equals(worldPosition)) good = false;
                            } else if (p.equals(worldPosition) || !shellOk(p, trial)) {
                                good = false;
                            }
                        }
                    }
                    if (good) { ok = true; found = trial; bestW = w; bestH = h; }
                }
            }
        }
        if (!ok) problem = "needs a 3x1x2 to 7x1x4 wall of display casing";
        detectedWidth = bestW;
        detectedHeight = bestH;
        finishFormation(ok, found);
    }

    private BlockPos wallPos(int cx, int x, int y) {
        Direction facing = facing();
        return worldPosition.relative(facing.getClockWise(), x - cx).above(y);
    }

    void removed() {
        if (level != null && !level.isClientSide()) {
            for (BlockPos p : ports) {
                if (level.isLoaded(p) && level.getBlockEntity(p) instanceof ProcessPortBlockEntity port) port.unlink(worldPosition);
            }
            for (int i = 0; i < SLOTS; i++) {
                Containers.dropItemStack(level, worldPosition.getX(), worldPosition.getY(), worldPosition.getZ(),
                        items.getStackInSlot(i));
            }
        }
        ports.clear();
        formed = false;
    }

    @Override
    public void shellRemoved(BlockPos p) {
        if (level == null || level.isClientSide() || !formed || kind.singleBlock()) return;
        for (BlockPos port : ports) {
            if (!port.equals(p) && level.isLoaded(port)
                    && level.getBlockEntity(port) instanceof ProcessPortBlockEntity be) be.unlink(worldPosition);
        }
        ports.clear();
        formed = false;
        status = Status.UNFORMED;
        setChanged();
        BlockState s = getBlockState();
        if (s.hasProperty(WorksBlock.FORMED)) level.setBlock(worldPosition, s.setValue(WorksBlock.FORMED, false), 3);
    }

    public Component problemMessage() {
        return Component.translatable("message.spacexworks.processing.unformed", kind.sizeText(), problem);
    }

    // ---------------------------------------------------------------- capabilities

    private boolean active() { return formed && !isRemoved(); }

    private final IEnergyStorage energyStorage = new IEnergyStorage() {
        @Override public int receiveEnergy(int toReceive, boolean simulate) {
            if (!active() || toReceive <= 0 || kind.role == WorksKind.Role.GENERATOR) return 0;
            int n = Math.min(toReceive, Phase3Tuning.ENERGY_CAPACITY - energy);
            if (!simulate && n > 0) { energy += n; setChanged(); }
            return Math.max(0, n);
        }
        @Override public int extractEnergy(int maxExtract, boolean simulate) {
            if (kind.role != WorksKind.Role.GENERATOR || maxExtract <= 0) return 0;
            int n = Math.min(maxExtract, energy);
            if (!simulate && n > 0) { energy -= n; setChanged(); }
            return n;
        }
        @Override public int getEnergyStored() { return energy; }
        @Override public int getMaxEnergyStored() {
            return kind.role == WorksKind.Role.GENERATOR ? Phase3Tuning.GENERATOR_ENERGY_CAPACITY : Phase3Tuning.ENERGY_CAPACITY;
        }
        @Override public boolean canExtract() { return kind.role == WorksKind.Role.GENERATOR; }
        @Override public boolean canReceive() { return kind.role != WorksKind.Role.GENERATOR; }
    };

    /** Automation: inserts go to the input slots (fuel slot on the generator), extracts take only the output. */
    private final IItemHandler automation = new IItemHandler() {
        @Override public int getSlots() { return SLOTS; }
        @Override public ItemStack getStackInSlot(int slot) { return items.getStackInSlot(slot); }
        @Override public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
            if (slot == SLOT_OUTPUT || slot == SLOT_TEMPLATE) return stack;
            if (kind.role == WorksKind.Role.GENERATOR && slot != 0) return stack;
            return items.insertItem(slot, stack, simulate);
        }
        @Override public ItemStack extractItem(int slot, int amount, boolean simulate) {
            if (slot != SLOT_OUTPUT) return ItemStack.EMPTY;
            return items.extractItem(slot, amount, simulate);
        }
        @Override public int getSlotLimit(int slot) { return items.getSlotLimit(slot); }
        @Override public boolean isItemValid(int slot, ItemStack stack) { return items.isItemValid(slot, stack); }
    };

    private final IFluidHandler noFluid = new IFluidHandler() {
        @Override public int getTanks() { return 1; }
        @Override public FluidStack getFluidInTank(int tank) { return FluidStack.EMPTY; }
        @Override public int getTankCapacity(int tank) { return 0; }
        @Override public boolean isFluidValid(int tank, FluidStack stack) { return false; }
        @Override public int fill(FluidStack resource, FluidAction action) { return 0; }
        @Override public FluidStack drain(FluidStack resource, FluidAction action) { return FluidStack.EMPTY; }
        @Override public FluidStack drain(int maxDrain, FluidAction action) { return FluidStack.EMPTY; }
    };

    public IItemHandler itemHandler() { return automation; }
    @Override public IEnergyStorage energyStorage() { return energyStorage; }
    @Override public IFluidHandler inputHandler() { return fluidInput(); }
    @Override public IFluidHandler outputHandler() { return fluidOutput(); }
    protected IFluidHandler fluidInput() { return noFluid; }
    protected IFluidHandler fluidOutput() { return noFluid; }

    @Override
    public void openFromPort(ServerPlayer player) {
        WorksBlock.open(level, worldPosition, player);
    }

    // ---------------------------------------------------------------- save / menu

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putInt("Energy", energy);
        tag.putInt("Progress", progress);
        tag.putInt("Mode", mode);
        tag.putInt("BurnLeft", burnLeft);
        tag.putInt("BurnTotal", burnTotal);
        tag.putBoolean("Formed", formed);
        tag.put("Items", items.serializeNBT(registries));
        saveExtra(tag, registries);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        energy = Math.max(0, tag.getInt("Energy"));
        progress = Math.max(0, tag.getInt("Progress"));
        mode = Math.max(0, tag.getInt("Mode"));
        burnLeft = Math.max(0, tag.getInt("BurnLeft"));
        burnTotal = Math.max(0, tag.getInt("BurnTotal"));
        formed = kind.singleBlock() || tag.getBoolean("Formed");
        if (tag.contains("Items")) items.deserializeNBT(registries, tag.getCompound("Items"));
        loadExtra(tag, registries);
    }

    protected void saveExtra(CompoundTag tag, HolderLookup.Provider registries) {
        if (siteResultCode != 0) tag.putInt("SiteResult", siteResultCode);
        if (linkedConsole != null) tag.putLong("LinkedConsole", linkedConsole.asLong());
    }
    protected void loadExtra(CompoundTag tag, HolderLookup.Provider registries) {
        siteResultCode = tag.getInt("SiteResult");
        linkedConsole = tag.contains("LinkedConsole") ? BlockPos.of(tag.getLong("LinkedConsole")) : null;
    }

    public static final int D_ENERGY = 0, D_PROGRESS = 1, D_TOTAL = 2, D_STATUS = 3, D_KIND = 4, D_MODE = 5,
            D_BURN_LEFT = 6, D_BURN_TOTAL = 7, D_EXTRA_LO = 8, D_EXTRA_HI = 9, D_EXTRA2 = 10, D_FORMED = 11, D_COUNT = 12;

    public final ContainerData data = new ContainerData() {
        @Override public int get(int i) {
            WorksRecipes.Recipe r = kind.role == WorksKind.Role.PROCESS ? currentRecipe() : null;
            return switch (i) {
                case D_ENERGY -> energy;
                case D_PROGRESS -> progress;
                case D_TOTAL -> processTicks(r);
                case D_STATUS -> status.ordinal();
                case D_KIND -> kind.ordinal();
                case D_MODE -> (kind.role == WorksKind.Role.TELEMETRY || kind.role == WorksKind.Role.DISPLAY) ? trackedFlights : mode;
                case D_BURN_LEFT -> (kind.role == WorksKind.Role.TELEMETRY || kind.role == WorksKind.Role.DISPLAY)
                        ? trackedVelocity : burnLeft;
                case D_BURN_TOTAL -> burnTotal;
                case D_EXTRA_LO -> extra() & 0x7FFF;
                case D_EXTRA_HI -> (extra() >> 15) & 0x7FFF;
                case D_EXTRA2 -> extra2();
                case D_FORMED -> formed ? 1 : 0;
                default -> 0;
            };
        }
        @Override public void set(int i, int value) {}
        @Override public int getCount() { return D_COUNT; }
    };

    protected int extra() {
        if (kind.role == WorksKind.Role.TELEMETRY || kind.role == WorksKind.Role.DISPLAY) return tracked;
        if (kind.role == WorksKind.Role.STANDBY) {
            ItemStack s = items.getStackInSlot(0);
            if (!s.is(com.chazweimer.spacexworks.registry.ModFalcon.VEHICLE_ITEM.get())) return 0;
            return 1 + Math.min(30000, com.chazweimer.spacexworks.falcon.BoosterHistory.flights(s));
        }
        return 0;
    }
    public int siteResultCode() { return siteResultCode; }

    protected int extra2() {
        if (kind == WorksKind.STATIC_FIRE_SITE) return siteResultCode;
        if (kind.role == WorksKind.Role.TELEMETRY || kind.role == WorksKind.Role.DISPLAY) return trackedAltitude;
        return 0;
    }

    @Override public Component getDisplayName() {
        return Component.translatable("block.spacexworks." + kind.controllerPath());
    }

    @Nullable @Override
    public AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) {
        return new WorksMenu(id, inventory, this);
    }
}
