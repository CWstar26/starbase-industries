package com.chazweimer.spacexworks.stand;

import com.chazweimer.spacexworks.merlin.MerlinData;
import com.chazweimer.spacexworks.merlin.MerlinRolls;
import com.chazweimer.spacexworks.merlin.MerlinType;
import com.chazweimer.spacexworks.propellant.PropellantId;
import com.chazweimer.spacexworks.registry.ModFluids;
import com.chazweimer.spacexworks.registry.ModMerlin;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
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
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidUtil;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.wrapper.RangedWrapper;
import org.jetbrains.annotations.Nullable;

public class TestStandBlockEntity extends BlockEntity implements Container, MenuProvider, com.chazweimer.spacexworks.sideconfig.SideConfigHost {
    public static final int DURATION = StandaloneCycle.DURATION_TICKS;
    public static final int EXPLOSION_PERCENT = 12;
    public static final int SLOT_ENGINE = 0;
    public static final int SLOT_IGNITER = 1;
    public static final int SLOT_OUTPUT = 2;

    /** B1: per-face input/output/off, default input on every face. */
    private final com.chazweimer.spacexworks.sideconfig.SideConfig sideConfig = new com.chazweimer.spacexworks.sideconfig.SideConfig();
    private final NonNullList<ItemStack> items = NonNullList.withSize(3, ItemStack.EMPTY);
    private final StandFluids fluids = new StandFluids(this::setChanged);
    private final IItemHandler inputItems = new RangedWrapper(new StandItemHandler(this), 0, 2);
    private final IItemHandler outputItems = new RangedWrapper(new StandItemHandler(this), 2, 3);
    private int progress;
    /** Propellant drawn so far by the running standalone cycle, mB. */
    private int cycleDrawn;
    /** Last standalone health report: ControllerStatus code (0 none) and the engine's efficiency for a tested engine. */
    private int lastStatus;
    private int lastEfficiency;
    /** Synced to clients for the horizontal stand's engine model. */
    private boolean engineShown;
    /** Game time until which a linked controller is running a test here; the stand's own cycle waits meanwhile. */
    private long controllerHoldUntil;

    /** Synced to clients: a test fire is running here (controller test or the stand's own cycle), and its throttle. */
    private boolean firing;
    private int firingThrottle = TestProgram.MAX_THROTTLE;
    private int pendingThrottle = TestProgram.MAX_THROTTLE;

    public TestStandBlockEntity(BlockPos pos, BlockState state) {
        this(ModMerlin.TEST_STAND_BE.get(), pos, state);
    }

    /** Shared by every stand layout (vertical, horizontal): same tanks, slots, menu and test rules. */
    protected TestStandBlockEntity(net.minecraft.world.level.block.entity.BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, TestStandBlockEntity stand) {
        stand.tickServer();
    }

    @Override
    public com.chazweimer.spacexworks.sideconfig.SideConfig sideConfig() {
        return sideConfig;
    }

    /** The two internal tanks as one standard FluidHandler (any mod's pipes), gated by the face's mode (B1). */
    @Nullable
    public IFluidHandler fluidHandler(@Nullable Direction side) {
        // Q3: a query with no side gets the default (input) mode, same as the Giga Bay ports.
        return com.chazweimer.spacexworks.sideconfig.Gated.fluids(fluids, com.chazweimer.spacexworks.sideconfig.Gated.mode(sideConfig, side));
    }

    public StandFluids fluids() {
        return fluids;
    }

    public int progress() {
        return progress;
    }

    public int loxAmount() {
        return fluids.lox().getFluidAmount();
    }

    public int rp1Amount() {
        return fluids.rp1().getFluidAmount();
    }

    /** B1: an input face inserts into the engine/igniter slots; an output face extracts from the output slot; off: none. */
    @Nullable
    public IItemHandler itemHandler(@Nullable Direction side) {
        // Q3: a query with no side gets the default (input) mode, same as the Giga Bay ports.
        var mode = com.chazweimer.spacexworks.sideconfig.Gated.mode(sideConfig, side);
        return com.chazweimer.spacexworks.sideconfig.Gated.items(
                mode == com.chazweimer.spacexworks.sideconfig.FaceMode.OUTPUT ? outputItems : inputItems, mode);
    }

    /** Called every tick by a linked controller while its test runs. */
    public void holdForController() {
        holdForController(TestProgram.MAX_THROTTLE);
    }

    /** As {@link #holdForController()}, with the controller's current throttle (percent) for the fire visuals. */
    public void holdForController(int throttlePercent) {
        if (level != null) {
            controllerHoldUntil = level.getGameTime() + 2;
            pendingThrottle = throttlePercent;
        }
    }

    /** Client-side render state: true only while a test fire is running here. */
    public boolean firing() {
        return firing;
    }

    /** Throttle of the running fire, percent (40-100). */
    public int firingThrottle() {
        return firingThrottle;
    }

    private void updateFiring(boolean now, int throttle) {
        if (now == firing && (!now || throttle == firingThrottle)) {
            return;
        }
        firing = now;
        firingThrottle = throttle;
        setChanged();
        if (level != null && !level.isClientSide()) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), net.minecraft.world.level.block.Block.UPDATE_CLIENTS);
        }
    }

    public boolean outputEmpty() {
        return items.get(SLOT_OUTPUT).isEmpty();
    }

    /** True when the stand's tanks plus adjacent fluid handlers hold the full LOX and the full RP-1 share of
     *  {@code mB} (locked: no substitution between fluids). */
    public boolean hasPropellant(int mB) {
        if (mB <= 0) {
            return true;
        }
        long[] avail = availablePropellant(propellantSources());
        return PropellantDraw.plan(mB, avail[0], avail[1]) != null;
    }

    /** Draws the 62/38 split of {@code mB} from the stand's tanks and adjacent handlers. */
    public boolean drainPropellant(int mB) {
        PropellantDraw draw = PropellantDraw.plan(mB, Long.MAX_VALUE, Long.MAX_VALUE);
        return drainPropellant(draw.lox, draw.rp1);
    }

    /**
     * Draws exactly {@code lox} mB of LOX and {@code rp1} mB of RP-1. If either runs dry it takes what there is and
     * returns false (fallback: the running test stops); the start check should prevent that.
     */
    public boolean drainPropellant(int loxMb, int rp1Mb) {
        if (loxMb <= 0 && rp1Mb <= 0) {
            return true;
        }
        java.util.List<IFluidHandler> sources = propellantSources();
        int loxLeft = Math.max(0, loxMb);
        int rp1Left = Math.max(0, rp1Mb);
        for (IFluidHandler h : sources) {
            for (int t = 0; t < h.getTanks() && (loxLeft > 0 || rp1Left > 0); t++) {
                FluidStack in = h.getFluidInTank(t);
                Boolean lox = fuelSide(in);
                if (lox == null) {
                    continue;
                }
                int want = Math.min(in.getAmount(), lox ? loxLeft : rp1Left);
                if (want <= 0) {
                    continue;
                }
                int got = h.drain(in.copyWithAmount(want), IFluidHandler.FluidAction.EXECUTE).getAmount();
                if (lox) {
                    loxLeft -= got;
                } else {
                    rp1Left -= got;
                }
            }
        }
        setChanged();
        return loxLeft <= 0 && rp1Left <= 0;
    }

    /** Own tank first, then each adjacent block's FluidHandler capability (other test stands' own tanks included). */
    private java.util.List<IFluidHandler> propellantSources() {
        java.util.List<IFluidHandler> out = new java.util.ArrayList<>();
        out.add(fluids);
        if (level == null) {
            return out;
        }
        for (Direction d : Direction.values()) {
            if (!sideConfig.get(d.get3DDataValue()).exposes()) {
                continue; // B1: an off face does not interact with its neighbour
            }
            BlockPos p = worldPosition.relative(d);
            IFluidHandler h = level.getCapability(
                    net.neoforged.neoforge.capabilities.Capabilities.FluidHandler.BLOCK, p, d.getOpposite());
            if (h != null && h != fluids && !out.contains(h)) {
                out.add(h);
            }
        }
        return out;
    }

    /** {LOX mB, RP-1 mB} across all sources. */
    private long[] availablePropellant(java.util.List<IFluidHandler> sources) {
        long[] a = new long[2];
        for (IFluidHandler h : sources) {
            for (int t = 0; t < h.getTanks(); t++) {
                FluidStack in = h.getFluidInTank(t);
                Boolean lox = fuelSide(in);
                if (lox != null) {
                    a[lox ? 0 : 1] += in.getAmount();
                }
            }
        }
        return a;
    }

    @Nullable
    private static Boolean loxKind(FluidStack stack) {
        return StandFluids.kind(stack);
    }

    /**
     * Controller test of 30 s or more: the existing static-fire outcome (flat EXPLOSION_PERCENT, fresh efficiency roll).
     * The controller already used its own TEA-TEB, so only the engine is consumed here.
     * @return the rolled efficiency, or -1 if the engine was lost
     */
    public int resolveControllerTest() {
        int efficiency = resolveEngine();
        setChanged();
        return efficiency;
    }

    public boolean hasUntestedEngine() {
        return MerlinData.isUntested(items.get(SLOT_ENGINE));
    }

    /** Engines the stand accepts: untested Merlins and already-tested engines (question 19). */
    public static boolean acceptsEngine(ItemStack stack) {
        return MerlinData.isUntested(stack) || MerlinData.isEngine(stack)
                || com.chazweimer.spacexworks.starship.RaptorData.isRaptor(stack);
    }

    /** Phase 4: a Raptor on the stand runs on methalox (LOX + liquid methane) instead of LOX + RP-1. */
    public boolean raptorTest() {
        return com.chazweimer.spacexworks.starship.RaptorData.isRaptor(items.get(SLOT_ENGINE));
    }

    /** Fuel side of a source tank: RP-1 for Merlin, liquid methane for Raptor. Null if neither. */
    @Nullable
    private Boolean fuelSide(FluidStack in) {
        Boolean lox = loxKind(in);
        if (lox != null) {
            return lox;
        }
        if (raptorTest() && StandFluids.isMethane(in)) {
            return Boolean.FALSE;
        }
        return null;
    }

    /** Any engine a controller can test: untested or already tested. */
    public boolean hasEngine() {
        return acceptsEngine(items.get(SLOT_ENGINE));
    }

    /** Current efficiency of an already-tested engine on the stand, or -1 if it is untested or absent. */
    public int testedEngineEfficiency() {
        ItemStack engine = items.get(SLOT_ENGINE);
        if (com.chazweimer.spacexworks.starship.RaptorData.isTested(engine)) {
            return com.chazweimer.spacexworks.starship.RaptorData.efficiency(engine);
        }
        return MerlinData.isEngine(engine) ? MerlinData.efficiency(engine) : -1;
    }

    public boolean tryInsertEngine(ItemStack stack) {
        if (!acceptsEngine(stack) || !items.get(SLOT_ENGINE).isEmpty()) {
            return false;
        }
        items.set(SLOT_ENGINE, stack.copyWithCount(1));
        stack.shrink(1);
        setChanged();
        return true;
    }

    public boolean tryFluidContainer(Player player, net.minecraft.world.InteractionHand hand) {
        ItemStack held = player.getItemInHand(hand);
        var emptied = FluidUtil.tryEmptyContainer(held, fluids, StandFluids.LOX_CAPACITY, player, true);
        if (emptied.isSuccess()) {
            player.setItemInHand(hand, emptied.getResult());
            setChanged();
            return true;
        }
        var filled = FluidUtil.tryFillContainer(held, fluids, StandFluids.LOX_CAPACITY, player, true);
        if (filled.isSuccess()) {
            player.setItemInHand(hand, filled.getResult());
            setChanged();
            return true;
        }
        return false;
    }

    public void dropContents(Level level, BlockPos pos) {
        for (int slot = 0; slot < items.size(); slot++) {
            ItemStack stack = items.get(slot);
            if (!stack.isEmpty()) {
                net.minecraft.world.level.block.Block.popResource(level, pos, stack);
                items.set(slot, ItemStack.EMPTY);
            }
        }
        for (FluidTank tank : new FluidTank[] {fluids.lox(), fluids.rp1()}) {
            PropellantId id = tank.isEmpty() ? null : PropellantId.fromFluid(tank.getFluid().getFluid());
            while (id != null && tank.getFluidAmount() >= 1000) {
                net.minecraft.world.level.block.Block.popResource(level, pos, new ItemStack(ModFluids.ALL.get(id).bucket().get()));
                tank.drain(1000, IFluidHandler.FluidAction.EXECUTE);
            }
        }
    }

    private void tickServer() {
        if (level == null) {
            return;
        }
        updateEngineShown(!items.get(SLOT_ENGINE).isEmpty());
        if (level.getGameTime() < controllerHoldUntil) {
            updateFiring(true, pendingThrottle);
            return;
        }
        boolean ready = progress > 0 ? canContinue() : canStart();
        updateFiring(ready && progress < DURATION, StandaloneCycle.THROTTLE); // waiting on a full output slot is not firing
        if (!ready) {
            if (progress != 0) {
                progress = 0; // engine or cartridge removed: the cycle stops; propellant already burnt stays burnt
                cycleDrawn = 0;
                setChanged();
            }
            return;
        }
        if (progress < DURATION) {
            progress++;
            int target = StandaloneCycle.drawnBy(progress);
            if (target > cycleDrawn) {
                PropellantDraw step = PropellantDraw.step(cycleDrawn, target);
                if (!drainPropellant(step.lox, step.rp1)) {
                    progress = 0; // fallback: a tank ran dry mid-cycle (the start check should prevent this)
                    cycleDrawn = 0;
                    setChanged();
                    return;
                }
                cycleDrawn = target;
            }
            setChanged();
        }
        if (progress >= DURATION && items.get(SLOT_OUTPUT).isEmpty()) {
            finish();
            progress = 0;
            cycleDrawn = 0;
            setChanged();
        }
    }

    /** Start: any engine, a TEA-TEB, and the full 1,335 mB (62/38) for the whole cycle available. */
    private boolean canStart() {
        return hasEngine() && items.get(SLOT_IGNITER).is(ModMerlin.TEA_TEB.get())
                && hasPropellant(StandaloneCycle.propellant());
    }

    /** A running cycle only needs its engine and cartridge to stay; propellant is drawn as it burns. */
    private boolean canContinue() {
        return hasEngine() && items.get(SLOT_IGNITER).is(ModMerlin.TEA_TEB.get());
    }

    /**
     * Locked short test: uses the TEA-TEB, never rolls efficiency, never explodes. The engine is reported on and
     * moved unchanged to the output slot (so the cycle does not repeat on the same engine).
     */
    private void finish() {
        shrink(SLOT_IGNITER);
        ItemStack engine = items.get(SLOT_ENGINE);
        boolean tested = MerlinData.isEngine(engine) || com.chazweimer.spacexworks.starship.RaptorData.isTested(engine);
        lastStatus = StandaloneCycle.resultStatus(tested);
        lastEfficiency = tested ? Math.max(0, testedEngineEfficiency()) : 0;
        items.set(SLOT_OUTPUT, engine.copy());
        items.set(SLOT_ENGINE, ItemStack.EMPTY);
        announce(tested
                ? Component.translatable("message.spacexworks.short_test_tested", lastEfficiency)
                : Component.translatable("message.spacexworks.short_test_untested"));
    }

    /** Last standalone health report (ControllerStatus code, 0 when none yet). */
    public int lastStatus() {
        return lastStatus;
    }

    public int lastEfficiency() {
        return lastEfficiency;
    }

    /** Client-side: an engine is in the engine slot (drawn by the horizontal stand's renderer). */
    public boolean engineShown() {
        return engineShown;
    }

    private void updateEngineShown(boolean now) {
        if (now != engineShown) {
            engineShown = now;
            setChanged();
            if (level != null && !level.isClientSide()) {
                level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), net.minecraft.world.level.block.Block.UPDATE_CLIENTS);
            }
        }
    }

    /** Shared static-fire outcome: consumes the engine, then either a tested engine in the output or an explosion. */
    private int resolveEngine() {
        ItemStack engine = items.get(SLOT_ENGINE);
        if (com.chazweimer.spacexworks.starship.RaptorData.isRaptor(engine)) {
            // Phase 4 (locked item 11): same outcome rules as Merlin, on methalox.
            boolean raptorExplode = level.random.nextInt(100) < EXPLOSION_PERCENT;
            shrink(SLOT_ENGINE);
            if (!raptorExplode) {
                ItemStack result = new ItemStack(com.chazweimer.spacexworks.registry.ModStarship.RAPTOR_ENGINE.get());
                int efficiency = MerlinRolls.rollFreshEfficiency(level.random::nextInt);
                com.chazweimer.spacexworks.starship.RaptorData.writeTested(result, efficiency, 0);
                items.set(SLOT_OUTPUT, result);
                announce(Component.translatable("message.spacexworks.static_fire_complete", efficiency));
                return efficiency;
            }
            explodeRaptor();
            return -1;
        }
        MerlinType type = MerlinData.typeOf(engine);
        boolean explode = level.random.nextInt(100) < EXPLOSION_PERCENT;
        shrink(SLOT_ENGINE);
        if (!explode && type != null) {
            ItemStack result = new ItemStack(ModMerlin.ENGINE.get());
            int efficiency = MerlinRolls.rollFreshEfficiency(level.random::nextInt);
            MerlinData.writeEngine(result, efficiency, 0, type);
            items.set(SLOT_OUTPUT, result);
            announce(Component.translatable("message.spacexworks.static_fire_complete", efficiency));
            return efficiency;
        }
        if (level instanceof ServerLevel server) {
            double x = worldPosition.getX() + 0.5D;
            double y = worldPosition.getY() + 0.8D;
            double z = worldPosition.getZ() + 0.5D;
            server.sendParticles(ParticleTypes.EXPLOSION, x, y, z, 1, 0.0D, 0.0D, 0.0D, 0.0D);
            server.playSound(null, worldPosition, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.BLOCKS, 0.7F, 1.1F);
        }
        announce(Component.translatable("message.spacexworks.static_fire_lost"));
        return -1;
    }

    private void explodeRaptor() {
        if (level instanceof ServerLevel server) {
            double x = worldPosition.getX() + 0.5D;
            double y = worldPosition.getY() + 0.8D;
            double z = worldPosition.getZ() + 0.5D;
            server.sendParticles(ParticleTypes.EXPLOSION, x, y, z, 1, 0.0D, 0.0D, 0.0D, 0.0D);
            server.playSound(null, worldPosition, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.BLOCKS, 0.7F, 1.1F);
        }
        announce(Component.translatable("message.spacexworks.static_fire_lost"));
    }

    private void announce(Component message) {
        if (!(level instanceof ServerLevel server)) {
            return;
        }
        for (ServerPlayer player : server.players()) {
            if (stillValid(player)) {
                player.displayClientMessage(message, true);
            }
        }
    }

    private void shrink(int slot) {
        ItemStack stack = items.get(slot);
        stack.shrink(1);
        if (stack.isEmpty()) {
            items.set(slot, ItemStack.EMPTY);
        }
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
        items.set(slot, stack);
        setChanged();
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
        return Component.translatable(getBlockState().getBlock().getDescriptionId());
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) {
        return new TestStandMenu(id, inventory, this);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        ContainerHelper.saveAllItems(tag, items, registries);
        fluids.save(tag, registries);
        tag.putInt("progress", progress);
        com.chazweimer.spacexworks.sideconfig.SideConfigHost.save(sideConfig, tag);
        tag.putInt("CycleDrawn", cycleDrawn);
        tag.putInt("LastStatus", lastStatus);
        tag.putInt("LastEfficiency", lastEfficiency);
        tag.putBoolean("EngineShown", engineShown);
        tag.putBoolean("Firing", firing);
        tag.putInt("FiringThrottle", firingThrottle);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        ContainerHelper.loadAllItems(tag, items, registries);
        fluids.load(tag, registries);
        progress = tag.getInt("progress");
        com.chazweimer.spacexworks.sideconfig.SideConfigHost.load(sideConfig, tag);
        cycleDrawn = tag.getInt("CycleDrawn");
        lastStatus = tag.getInt("LastStatus");
        lastEfficiency = tag.getInt("LastEfficiency");
        engineShown = tag.getBoolean("EngineShown");
        firing = tag.getBoolean("Firing");
        firingThrottle = tag.contains("FiringThrottle") ? tag.getInt("FiringThrottle") : TestProgram.MAX_THROTTLE;
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        tag.putBoolean("Firing", firing);
        tag.putInt("FiringThrottle", firingThrottle);
        tag.putBoolean("EngineShown", engineShown);
        com.chazweimer.spacexworks.sideconfig.SideConfigHost.save(sideConfig, tag);
        return tag;
    }

    @Nullable
    @Override
    public net.minecraft.network.protocol.Packet<net.minecraft.network.protocol.game.ClientGamePacketListener> getUpdatePacket() {
        return net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public void onDataPacket(net.minecraft.network.Connection net, net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket pkt,
            HolderLookup.Provider registries) {
        CompoundTag tag = pkt.getTag();
        com.chazweimer.spacexworks.sideconfig.SideConfigHost.load(sideConfig, tag);
        engineShown = tag.getBoolean("EngineShown");
        firing = tag.getBoolean("Firing");
        firingThrottle = tag.contains("FiringThrottle") ? tag.getInt("FiringThrottle") : TestProgram.MAX_THROTTLE;
    }

    @Override
    public void handleUpdateTag(CompoundTag tag, HolderLookup.Provider registries) {
        com.chazweimer.spacexworks.sideconfig.SideConfigHost.load(sideConfig, tag);
        engineShown = tag.getBoolean("EngineShown");
        firing = tag.getBoolean("Firing");
        firingThrottle = tag.contains("FiringThrottle") ? tag.getInt("FiringThrottle") : TestProgram.MAX_THROTTLE;
    }
}
