package com.chazweimer.spacexworks.falcon;

import com.chazweimer.spacexworks.merlin.MerlinData;
import com.chazweimer.spacexworks.merlin.MerlinType;
import com.chazweimer.spacexworks.propellant.PropellantId;
import com.chazweimer.spacexworks.propellant.PropellantLoad;
import com.chazweimer.spacexworks.propellant.PropellantTier;
import com.chazweimer.spacexworks.registry.ModFalcon;
import com.chazweimer.spacexworks.registry.ModTags;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.Container;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import org.jetbrains.annotations.Nullable;

public final class FalconVehicleBlockEntity extends BlockEntity implements Container, MenuProvider, com.chazweimer.spacexworks.sideconfig.SideConfigHost {
    public static final int SLOT_COUNT = 14;
    public static final int SLOT_MVAC = 9;
    public static final int SLOT_FAIRING = 10;
    public static final int SLOT_FINS = 11;
    public static final int SLOT_LEGS = 12;
    /** Q46: strongback refit booster-engine slot; swaps into a failed sea-level position. */
    public static final int SLOT_BOOSTER_ENGINE = 13;
    /** Locked: the orbit check needs all 4 grid fins and all 4 landing legs. */
    public static final int RECOVERY_SET = 4;
    private static final int TRANSFER_MB = 500;

    private final NonNullList<ItemStack> items = NonNullList.withSize(SLOT_COUNT, ItemStack.EMPTY);
    private int loxAmount;
    private int rp1Amount;
    @Nullable
    private PropellantTier loxTier;
    @Nullable
    private PropellantTier rp1Tier;
    private boolean mated;
    /** A2: set when a recovered booster is placed back; legs stay deployed until it is mated to a strongback. */
    private boolean legsDeployed;
    private int syncedRenderFlags = -1;
    @Nullable
    private BlockPos strongbackPos;

    /** Falcon 9 serial number (lock 6), carried from the Giga Bay output item. Empty if none. */
    private String serial = "";

    public String serial() {
        return serial;
    }

    /** Idea 1: landed flights of this booster. */
    private int boosterFlights;

    public int boosterFlights() {
        return boosterFlights;
    }

    public int sootStage() {
        return BoosterHistory.sootStage(boosterFlights);
    }

    /** Set when a recovered booster is placed back (keeps its serial and history). */
    /** Q45 (b): built as the expendable Falcon (spacexworks:expendable on the item); the booster is not recovered. */
    private boolean expendable;

    public boolean isExpendable() {
        return expendable;
    }

    /** Checklist step 2: full recovery hardware, or none needed because the vehicle is expendable. */
    public boolean recoveryStepGo() {
        return expendable || recoveryHardware();
    }

    public void restoreHistory(String serial, int flights) {
        this.serial = serial == null ? "" : serial;
        this.boosterFlights = Math.max(0, flights);
        setChanged();
    }

    private final java.util.List<ItemStack> rejectedOnPlace = new java.util.ArrayList<>();

    private void dropRejectedOnPlace() {
        if (rejectedOnPlace.isEmpty() || level == null || level.isClientSide) {
            return;
        }
        for (ItemStack stack : rejectedOnPlace) {
            net.minecraft.world.Containers.dropItemStack(level,
                    worldPosition.getX() + 0.5, worldPosition.getY() + 0.5, worldPosition.getZ() + 0.5, stack);
        }
        rejectedOnPlace.clear();
    }

    @Override
    public void onLoad() {
        super.onLoad();
        dropRejectedOnPlace();
    }

    @Override
    protected void applyImplicitComponents(BlockEntity.DataComponentInput input) {
        super.applyImplicitComponents(input);
        net.minecraft.world.item.component.ItemContainerContents engines =
                input.get(net.minecraft.core.component.DataComponents.CONTAINER);
        if (engines != null) {
            NonNullList<ItemStack> stored = NonNullList.withSize(SLOT_COUNT, ItemStack.EMPTY);
            engines.copyInto(stored);
            for (int i = 0; i < SLOT_COUNT; i++) {
                if (stored.get(i).isEmpty()) {
                    continue;
                }
                if (canPlaceItem(i, stored.get(i))) {
                    items.set(i, stored.get(i));
                } else {
                    // Saved contents the slot now rejects (e.g. a flown MVac from an older save)
                    // are dropped at the placement position instead of deleted.
                    rejectedOnPlace.add(stored.get(i).copy());
                }
            }
            dropRejectedOnPlace();
        }
        expendable = input.get(com.chazweimer.spacexworks.registry.ModComponents.EXPENDABLE.get()) != null;
        net.minecraft.world.item.component.CustomData data = input.get(net.minecraft.core.component.DataComponents.CUSTOM_DATA);
        if (data != null) {
            CompoundTag tag = data.copyTag();
            if (tag.contains("Serial")) {
                serial = tag.getString("Serial");
            }
            boosterFlights = Math.max(0, tag.getInt(BoosterHistory.FLIGHTS));
        }
    }

    public FalconVehicleBlockEntity(BlockPos pos, BlockState state) {
        super(ModFalcon.VEHICLE_BE.get(), pos, state);
    }

    public boolean isMated() {
        return mated && strongbackPos != null;
    }

    public boolean isMatedTo(BlockPos pos) {
        return mated && pos.equals(strongbackPos);
    }

    public int loxAmount() {
        return loxAmount;
    }

    public int rp1Amount() {
        return rp1Amount;
    }

    public int propellantTotal() {
        return loxAmount + rp1Amount;
    }

    @Nullable
    public PropellantTier loxTier() {
        return loxTier;
    }

    @Nullable
    public PropellantTier rp1Tier() {
        return rp1Tier;
    }

    public boolean isFullLoad() {
        return loxAmount >= PropellantLoad.loxMb() && rp1Amount >= PropellantLoad.rp1Mb();
    }

    public boolean legsDeployed() {
        return legsDeployed;
    }

    public void setLegsDeployed(boolean deployed) {
        legsDeployed = deployed;
        setChanged();
    }

    /** Grid fins the renderer should draw (0 when none installed). */
    public int renderGridFins() {
        ItemStack fins = items.get(SLOT_FINS);
        return fins.is(ModFalcon.FINS.get()) ? fins.getCount() : 0;
    }

    public boolean renderLegs() {
        return items.get(SLOT_LEGS).is(ModFalcon.LEGS.get()) && items.get(SLOT_LEGS).getCount() >= RECOVERY_SET;
    }

    private int renderFlags() {
        return renderGridFins() | (renderLegs() ? 16 : 0) | (legsDeployed ? 32 : 0);
    }

    @Override
    public void setChanged() {
        super.setChanged();
        if (level != null && !level.isClientSide()) {
            int flags = renderFlags();
            if (flags != syncedRenderFlags) {
                syncedRenderFlags = flags;
                level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
            }
        }
    }

    /** B1: per-face input/output/off for the slots pipes see, default input on every face. */
    private final com.chazweimer.spacexworks.sideconfig.SideConfig sideConfig = new com.chazweimer.spacexworks.sideconfig.SideConfig();

    @Override
    public com.chazweimer.spacexworks.sideconfig.SideConfig sideConfig() {
        return sideConfig;
    }

    /** Any mod's pipe sees the slots through the Container rules (canPlaceItem enforced), gated by the face's mode. */
    @Nullable
    public net.neoforged.neoforge.items.IItemHandler itemHandler(@Nullable net.minecraft.core.Direction side) {
        net.neoforged.neoforge.items.IItemHandler all = new net.neoforged.neoforge.items.wrapper.InvWrapper(this);
        // Q3: a query with no side gets the default (input) mode, same as the Giga Bay ports.
        return com.chazweimer.spacexworks.sideconfig.Gated.items(all, com.chazweimer.spacexworks.sideconfig.Gated.mode(sideConfig, side));
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        com.chazweimer.spacexworks.sideconfig.SideConfigHost.save(sideConfig, tag);
        tag.putInt("RenderFins", renderGridFins());
        tag.putBoolean("RenderLegs", renderLegs());
        tag.putBoolean("LegsDeployed", legsDeployed);
        return tag;
    }

    @Override
    public net.minecraft.network.protocol.Packet<net.minecraft.network.protocol.game.ClientGamePacketListener> getUpdatePacket() {
        return net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public void handleUpdateTag(CompoundTag tag, HolderLookup.Provider registries) {
        readRenderTag(tag);
    }

    @Override
    public void onDataPacket(net.minecraft.network.Connection net, net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket pkt,
                             HolderLookup.Provider registries) {
        readRenderTag(pkt.getTag());
    }

    /** Client copy: only the render flags travel (inventory stays server-side). */
    private void readRenderTag(CompoundTag tag) {
        com.chazweimer.spacexworks.sideconfig.SideConfigHost.load(sideConfig, tag);
        legsDeployed = tag.getBoolean("LegsDeployed");
        int fins = tag.getInt("RenderFins");
        items.set(SLOT_FINS, fins > 0 ? new ItemStack(ModFalcon.FINS.get(), fins) : ItemStack.EMPTY);
        items.set(SLOT_LEGS, tag.getBoolean("RenderLegs") ? new ItemStack(ModFalcon.LEGS.get(), RECOVERY_SET) : ItemStack.EMPTY);
    }

    public boolean recoveryHardware() {
        return items.get(SLOT_FINS).is(ModFalcon.FINS.get()) && items.get(SLOT_FINS).getCount() >= RECOVERY_SET
                && items.get(SLOT_LEGS).is(ModFalcon.LEGS.get()) && items.get(SLOT_LEGS).getCount() >= RECOVERY_SET;
    }

    /** Checklist step 1: all 9 sea-level Merlins and the MVac are mounted. */
    public boolean enginesMounted() {
        if (anyFailedEngine()) {
            return false; // Q46: no launch until the failed engine is replaced
        }
        boolean[] installed = new boolean[10];
        int[] flights = new int[10];
        int[] refurbished = new int[10];
        for (int slot = 0; slot < 10; slot++) {
            ItemStack stack = items.get(slot);
            installed[slot] = MerlinData.isEngine(stack);
            flights[slot] = MerlinData.flightCount(stack);
            refurbished[slot] = MerlinData.refurbishedAt(stack);
        }
        if (com.chazweimer.spacexworks.merlin.EngineFitness.anyNeedsRefurbish(installed, flights, refurbished)) {
            return false; // Q51: step 1 NO-GO while any installed engine has flown since its last refurbish
        }
        for (boolean engine : present()) {
            if (!engine) {
                return false;
            }
        }
        return true;
    }

    public boolean fairingAttached() {
        // A payload (fairing integrated with a mission patch) is still a fairing on the rocket.
        ItemStack s = items.get(SLOT_FAIRING);
        return s.is(ModFalcon.FAIRING.get()) || s.is(ModFalcon.PAYLOAD.get());
    }

    public boolean payloadLoaded() {
        return items.get(SLOT_FAIRING).is(ModFalcon.PAYLOAD.get());
    }

    public int averageEfficiency() {
        return FalconFlightMath.averageEfficiency(efficiencies(), present());
    }

    public int lowestEfficiency() {
        return FalconFlightMath.lowestEfficiency(efficiencies(), present());
    }

    public boolean tryMate(BlockPos strongback) {
        if (!(level != null && level.getBlockEntity(strongback) instanceof StrongbackBlockEntity back)) {
            return false;
        }
        if (!back.link(worldPosition)) {
            return false;
        }
        mated = true;
        legsDeployed = false; // legs fold back when the booster is lifted onto the strongback
        strongbackPos = strongback.immutable();
        setChanged();
        return true;
    }

    public boolean mateToNeighbor() {
        if (level == null) {
            return false;
        }
        Direction structure = LaunchStructures.validDirection(level, worldPosition);
        if (structure != null && tryMate(worldPosition.relative(structure, LaunchStructure.STRONGBACK_OFFSET))) {
            return true; // A3: 7x7 pad + 57-tall strongback, mated to the strongback base
        }
        for (Direction direction : horizontal()) {
            BlockPos neighbor = worldPosition.relative(direction);
            if (level.getBlockEntity(neighbor) instanceof StrongbackBlockEntity && tryMate(neighbor)) {
                return true;
            }
        }
        return false;
    }

    public void clearMate() {
        mated = false;
        if (level != null && strongbackPos != null && level.getBlockEntity(strongbackPos) instanceof StrongbackBlockEntity back) {
            back.unlink(worldPosition);
        }
        strongbackPos = null;
        setChanged();
    }

    /** Copies are already stored on the console. Empty the vehicle so block removal cannot drop them. */
    public void prepareForLaunch() {
        clearMate();
        items.clear();
        loxAmount = 0;
        rp1Amount = 0;
        loxTier = null;
        rp1Tier = null;
        setChanged();
    }

    /** Pad abort (Q32): the loaded propellant stays in the vehicle. */
    public void restorePropellant(int lox, int rp1, PropellantTier loxTier, PropellantTier rp1Tier) {
        this.loxAmount = Math.max(0, lox);
        this.rp1Amount = Math.max(0, rp1);
        this.loxTier = loxTier;
        this.rp1Tier = rp1Tier;
        setChanged();
    }

    /** Game tick the per-tick transfer budget below belongs to; LOX and RP-1 each move at most TRANSFER_MB per tick. */
    private long budgetTick = Long.MIN_VALUE;
    private int loxMovedThisTick;
    private int rp1MovedThisTick;

    private void rollBudget() {
        long now = level == null ? 0L : level.getGameTime();
        if (now != budgetTick) {
            budgetTick = now;
            loxMovedThisTick = 0;
            rp1MovedThisTick = 0;
        }
    }

    /** mB of LOX (or RP-1) the rocket can still take this tick: the full-load gap, capped by the shared TRANSFER_MB budget. */
    public int portRoom(boolean lox) {
        rollBudget();
        int need = lox ? PropellantLoad.loxMb() - loxAmount : PropellantLoad.rp1Mb() - rp1Amount;
        int budget = TRANSFER_MB - (lox ? loxMovedThisTick : rp1MovedThisTick);
        return StrongbackPorts.fillAmount(Integer.MAX_VALUE, Math.max(0, need), Math.max(0, budget));
    }

    /** Cleanup: strongback port fill. Same tier rule and transfer budget as the tank pull. Returns mB accepted. */
    public int fillFromPort(PropellantId id, int offered, boolean execute) {
        if (id == null || !id.isFlightPropellant()) {
            return 0;
        }
        boolean lox = isLox(id);
        int amount = Math.min(Math.max(0, offered), portRoom(lox));
        if (execute && amount > 0) {
            accept(id, amount);
            if (lox) loxMovedThisTick += amount; else rp1MovedThisTick += amount;
            setChanged();
        }
        return amount;
    }

    /** Phase 2: tank farm fill through the fueling pump. Same tier rule, no 500 mB/t budget (the pump moves 2,000 mB/t). */
    public int fillFromFarm(PropellantId id, int offered, boolean execute) {
        if (id == null || !id.isFlightPropellant()) {
            return 0;
        }
        boolean lox = isLox(id);
        int need = lox ? PropellantLoad.loxMb() - loxAmount : PropellantLoad.rp1Mb() - rp1Amount;
        int amount = Math.min(Math.max(0, offered), Math.max(0, need));
        if (execute && amount > 0) {
            accept(id, amount);
            setChanged();
        }
        return amount;
    }

    /** Phase 2 warming: propellant loaded more than 10 minutes drops one grade (LATE to MID to EARLY). */
    public void dropOneGrade() {
        PropellantTier[] all = PropellantTier.values();
        if (loxTier != null && loxAmount > 0) {
            loxTier = com.chazweimer.spacexworks.fueling.FuelingSequence.dropGrade(loxTier, all);
        }
        if (rp1Tier != null && rp1Amount > 0) {
            rp1Tier = com.chazweimer.spacexworks.fueling.FuelingSequence.dropGrade(rp1Tier, all);
        }
        setChanged();
    }

    public static boolean isLoxFamily(PropellantId id) {
        return id != null && isLox(id);
    }

    public void pullPropellant(Level level, BlockPos strongback) {
        int loxBudget = portRoom(true);
        int rp1Budget = portRoom(false);
        int loxStart = loxBudget, rp1Start = rp1Budget;
        if (loxBudget == 0 && rp1Budget == 0) {
            return;
        }
        for (Direction direction : Direction.values()) {
            if (loxBudget == 0 && rp1Budget == 0) {
                break;
            }
            BlockPos tankPos = strongback.relative(direction);
            if (!level.getBlockState(tankPos).is(ModTags.PROPELLANT_STORAGE)) {
                continue;
            }
            IFluidHandler handler = level.getCapability(Capabilities.FluidHandler.BLOCK, tankPos, direction.getOpposite());
            if (handler == null) {
                handler = level.getCapability(Capabilities.FluidHandler.BLOCK, tankPos, null);
            }
            if (handler == null) {
                continue;
            }
            if (loxBudget > 0) {
                loxBudget -= drain(handler, true, loxBudget);
            }
            if (rp1Budget > 0) {
                rp1Budget -= drain(handler, false, rp1Budget);
            }
        }
        loxMovedThisTick += loxStart - loxBudget;
        rp1MovedThisTick += rp1Start - rp1Budget;
        setChanged();
    }

    /**
     * Cleanup: the rocket as the falcon_vehicle item, carrying what placement restores (serial, flights, expendable
     * marker, and the engines/hardware in the container component), so the strongback slot round-trips it.
     */
    public ItemStack toItem() {
        ItemStack stack = new ItemStack(ModFalcon.VEHICLE_ITEM.get());
        if (!serial.isEmpty() || boosterFlights > 0) {
            CompoundTag tag = new CompoundTag();
            BoosterHistory.write(tag, serial, boosterFlights);
            stack.set(net.minecraft.core.component.DataComponents.CUSTOM_DATA, net.minecraft.world.item.component.CustomData.of(tag));
        }
        if (expendable) {
            stack.set(com.chazweimer.spacexworks.registry.ModComponents.EXPENDABLE.get(), net.minecraft.util.Unit.INSTANCE);
        }
        boolean any = false;
        for (ItemStack item : items) {
            any |= !item.isEmpty();
        }
        if (any) {
            stack.set(net.minecraft.core.component.DataComponents.CONTAINER,
                    net.minecraft.world.item.component.ItemContainerContents.fromItems(items));
        }
        return stack;
    }

    /** Cleanup: take the rocket off the pad as an item (only while it carries no propellant). Empty if refused. */
    public ItemStack takeAsItem() {
        if (level == null || level.isClientSide() || !StrongbackPorts.removable(loxAmount, rp1Amount)) {
            return ItemStack.EMPTY;
        }
        ItemStack stack = toItem();
        clearMate();
        items.clear();
        level.removeBlock(worldPosition, false);
        return stack;
    }

    public void giveEngine(int slot, ItemStack stack) {
        items.set(slot, stack);
        setChanged();
    }

    public int menuValue(int index) {
        return switch (index) {
            case 0 -> mated ? 1 : 0;
            case 1 -> loxAmount >>> 16;
            case 2 -> loxAmount & 0xFFFF;
            case 3 -> rp1Amount >>> 16;
            case 4 -> rp1Amount & 0xFFFF;
            case 5 -> loxTier == null ? -1 : loxTier.ordinal();
            case 6 -> rp1Tier == null ? -1 : rp1Tier.ordinal();
            case 7 -> isFullLoad() ? 1 : 0;
            default -> 0;
        };
    }

    /** Returned fairing slot gets back what flew: a payload if one was loaded, else a plain fairing. */
    public void giveFairing(boolean payload) {
        items.set(SLOT_FAIRING, new ItemStack(payload ? ModFalcon.PAYLOAD.get() : ModFalcon.FAIRING.get()));
        setChanged();
    }

    public void giveAttachment(int slot) {
        ItemStack stack = ItemStack.EMPTY;
        if (slot == SLOT_FAIRING) {
            stack = new ItemStack(ModFalcon.FAIRING.get());
        } else if (slot == SLOT_FINS) {
            stack = new ItemStack(ModFalcon.FINS.get(), LandingReturn.attachmentCount(slot));
        } else if (slot == SLOT_LEGS) {
            stack = new ItemStack(ModFalcon.LEGS.get(), LandingReturn.attachmentCount(slot));
        }
        items.set(slot, stack);
        setChanged();
    }

    private int drain(IFluidHandler handler, boolean lox, int budget) {
        int taken = 0;
        for (int tank = 0; tank < handler.getTanks() && taken < budget; tank++) {
            FluidStack contents = handler.getFluidInTank(tank);
            PropellantId id = contents.isEmpty() ? null : PropellantId.fromFluid(contents.getFluid());
            if (id == null || !id.isFlightPropellant() || isLox(id) != lox) {
                continue;
            }
            int want = Math.min(budget - taken, contents.getAmount());
            FluidStack drained = handler.drain(new FluidStack(contents.getFluid(), want), IFluidHandler.FluidAction.EXECUTE);
            if (drained.isEmpty()) {
                continue;
            }
            accept(id, drained.getAmount());
            taken += drained.getAmount();
        }
        return taken;
    }

    private void accept(PropellantId id, int amount) {
        if (isLox(id)) {
            loxTier = FalconFlightMath.lowerTier(loxTier, id.tier());
            loxAmount += amount;
        } else {
            rp1Tier = FalconFlightMath.lowerTier(rp1Tier, id.tier());
            rp1Amount += amount;
        }
    }

    private static boolean isLox(PropellantId id) {
        return id.path().startsWith("densified_lox");
    }

    private int[] efficiencies() {
        int[] values = new int[10];
        for (int slot = 0; slot < 10; slot++) {
            values[slot] = MerlinData.efficiency(items.get(slot));
        }
        return values;
    }

    private boolean[] failedEngines() {
        boolean[] failed = new boolean[10];
        for (int slot = 0; slot < 10; slot++) {
            failed[slot] = MerlinData.isFailed(items.get(slot));
        }
        return failed;
    }

    private boolean[] flownUnrefurbished() {
        boolean[] flown = new boolean[10];
        for (int slot = 0; slot < 10; slot++) {
            ItemStack stack = items.get(slot);
            flown[slot] = MerlinData.isEngine(stack) && com.chazweimer.spacexworks.merlin.EngineFitness
                    .needsRefurbish(MerlinData.flightCount(stack), MerlinData.refurbishedAt(stack));
        }
        return flown;
    }

    private int swapTarget() {
        return BoosterEngineSwap.target(failedEngines(), flownUnrefurbished());
    }

    /** Static fire: all 9 sea-level engines installed and installable (not failed, not flown since refurbish). */
    public boolean staticFireEnginesReady() {
        for (int slot = 0; slot < SLOT_MVAC; slot++) {
            ItemStack stack = items.get(slot);
            if (!(MerlinData.installable(stack) && MerlinData.typeOf(stack) == MerlinType.SEA_LEVEL)) {
                return false;
            }
        }
        return true;
    }

    public boolean anyFailedEngine() {
        for (boolean f : failedEngines()) {
            if (f) return true;
        }
        return false;
    }

    private boolean[] present() {
        boolean[] values = new boolean[10];
        for (int slot = 0; slot < 10; slot++) {
            ItemStack stack = items.get(slot);
            MerlinType expected = slot == SLOT_MVAC ? MerlinType.MVAC : MerlinType.SEA_LEVEL;
            values[slot] = MerlinData.isEngine(stack) && MerlinData.typeOf(stack) == expected;
        }
        return values;
    }

    private static Direction[] horizontal() {
        return new Direction[] {Direction.NORTH, Direction.SOUTH, Direction.EAST, Direction.WEST};
    }

    @Override
    public int getContainerSize() {
        return items.size();
    }

    @Override
    public boolean isEmpty() {
        return items.stream().allMatch(ItemStack::isEmpty);
    }

    @Override
    public ItemStack getItem(int slot) {
        return items.get(slot);
    }

    @Override
    public ItemStack removeItem(int slot, int amount) {
        ItemStack removed = ContainerHelper.removeItem(items, slot, amount);
        if (!removed.isEmpty()) {
            setChanged();
        }
        return removed;
    }

    @Override
    public ItemStack removeItemNoUpdate(int slot) {
        return ContainerHelper.takeItem(items, slot);
    }

    @Override
    public void setItem(int slot, ItemStack stack) {
        if (slot == SLOT_BOOSTER_ENGINE && !stack.isEmpty() && canPlaceItem(slot, stack)) {
            int target = swapTarget();
            if (target >= 0) {
                ItemStack failed = items.get(target);
                items.set(target, stack.copyWithCount(1));
                stack.shrink(1);
                items.set(slot, failed);
                setChanged();
                return;
            }
        }
        items.set(slot, stack);
        setChanged();
    }

    @Override
    public boolean canPlaceItem(int slot, ItemStack stack) {
        if (slot >= 0 && slot < SLOT_MVAC) {
            return MerlinData.installable(stack) && MerlinData.typeOf(stack) == MerlinType.SEA_LEVEL;
        }
        if (slot == SLOT_MVAC) {
            return MerlinData.installable(stack) && MvacRefit.accepts(MerlinData.isEngine(stack), MerlinData.typeOf(stack) == MerlinType.MVAC, MerlinData.flightCount(stack));
        }
        if (slot == SLOT_BOOSTER_ENGINE) {
            // Q51: only when there is a failed or flown-unrefurbished position to swap into.
            return MerlinData.installable(stack) && MerlinData.typeOf(stack) == MerlinType.SEA_LEVEL && swapTarget() >= 0;
        }
        if (slot == SLOT_FAIRING) {
            return stack.is(ModFalcon.FAIRING.get()) || stack.is(ModFalcon.PAYLOAD.get());
        }
        if (slot == SLOT_FINS) {
            return stack.is(ModFalcon.FINS.get());
        }
        if (slot == SLOT_LEGS) {
            return stack.is(ModFalcon.LEGS.get());
        }
        return false;
    }

    @Override
    public boolean stillValid(Player player) {
        if (level == null || level.getBlockEntity(worldPosition) != this) {
            return false;
        }
        return player.distanceToSqr(worldPosition.getX() + 0.5D, worldPosition.getY() + 0.5D, worldPosition.getZ() + 0.5D) <= 64.0D;
    }

    @Override
    public void clearContent() {
        items.clear();
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("block.spacexworks.falcon_vehicle");
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) {
        return new FalconVehicleMenu(id, inventory, this);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        com.chazweimer.spacexworks.sideconfig.SideConfigHost.save(sideConfig, tag);
        ContainerHelper.saveAllItems(tag, items, registries);
        tag.putInt("Lox", loxAmount);
        tag.putInt("Rp1", rp1Amount);
        if (loxTier != null) {
            tag.putString("LoxTier", loxTier.name());
        }
        if (rp1Tier != null) {
            tag.putString("Rp1Tier", rp1Tier.name());
        }
        tag.putBoolean("Mated", mated);
        if (legsDeployed) {
            tag.putBoolean("LegsDeployed", true);
        }
        if (!serial.isEmpty()) {
            tag.putString("Serial", serial);
        }
        tag.putInt(BoosterHistory.FLIGHTS, boosterFlights);
        if (expendable) {
            tag.putBoolean("Expendable", true);
        }
        if (strongbackPos != null) {
            tag.putLong("Strongback", strongbackPos.asLong());
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        com.chazweimer.spacexworks.sideconfig.SideConfigHost.load(sideConfig, tag);
        ContainerHelper.loadAllItems(tag, items, registries);
        loxAmount = tag.getInt("Lox");
        rp1Amount = tag.getInt("Rp1");
        loxTier = tier(tag, "LoxTier");
        rp1Tier = tier(tag, "Rp1Tier");
        mated = tag.getBoolean("Mated");
        legsDeployed = tag.getBoolean("LegsDeployed");
        serial = tag.getString("Serial");
        boosterFlights = Math.max(0, tag.getInt(BoosterHistory.FLIGHTS));
        expendable = tag.getBoolean("Expendable");
        strongbackPos = tag.contains("Strongback") ? BlockPos.of(tag.getLong("Strongback")) : null;
    }

    @Nullable
    private static PropellantTier tier(CompoundTag tag, String key) {
        if (!tag.contains(key)) {
            return null;
        }
        try {
            return PropellantTier.valueOf(tag.getString(key));
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }
}
