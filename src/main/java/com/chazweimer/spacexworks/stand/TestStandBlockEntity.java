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

public final class TestStandBlockEntity extends BlockEntity implements Container, MenuProvider {
    public static final int DURATION = 100;
    public static final int PROPELLANT_MB = 100;
    public static final int TANK_CAPACITY = 1000;
    public static final int EXPLOSION_PERCENT = 12;
    public static final int SLOT_ENGINE = 0;
    public static final int SLOT_IGNITER = 1;
    public static final int SLOT_OUTPUT = 2;

    private final NonNullList<ItemStack> items = NonNullList.withSize(3, ItemStack.EMPTY);
    private final FluidTank tank = new FluidTank(TANK_CAPACITY, this::acceptsPropellant);
    private final IItemHandler inputItems = new RangedWrapper(new StandItemHandler(this), 0, 2);
    private final IItemHandler outputItems = new RangedWrapper(new StandItemHandler(this), 2, 3);
    private int progress;
    /** Game time until which a linked controller is running a test here; the stand's own cycle waits meanwhile. */
    private long controllerHoldUntil;

    public TestStandBlockEntity(BlockPos pos, BlockState state) {
        super(ModMerlin.TEST_STAND_BE.get(), pos, state);
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, TestStandBlockEntity stand) {
        stand.tickServer();
    }

    public FluidTank fluidTank() {
        return tank;
    }

    public int progress() {
        return progress;
    }

    public int fluidAmount() {
        return tank.getFluidAmount();
    }

    public IItemHandler itemHandler(@Nullable Direction side) {
        if (side == Direction.DOWN) {
            return outputItems;
        }
        return inputItems;
    }

    /** Called every tick by a linked controller while its test runs. */
    public void holdForController() {
        if (level != null) {
            controllerHoldUntil = level.getGameTime() + 2;
        }
    }

    public boolean outputEmpty() {
        return items.get(SLOT_OUTPUT).isEmpty();
    }

    /** True when the stand's tank plus adjacent fluid handlers hold at least {@code mB} of flight propellant (Q4). */
    public boolean hasPropellant(int mB) {
        if (mB <= 0) {
            return true;
        }
        long[] avail = availablePropellant(propellantSources());
        return avail[0] + avail[1] >= mB;
    }

    /** Draws {@code mB} from the stand's tank and adjacent handlers, aiming for ~62% LOX / 38% RP-1 (not enforced). */
    public boolean drainPropellant(int mB) {
        if (mB <= 0) {
            return true;
        }
        java.util.List<IFluidHandler> sources = propellantSources();
        long[] avail = availablePropellant(sources);
        PropellantDraw draw = PropellantDraw.plan(mB, avail[0], avail[1]);
        if (draw == null) {
            return false;
        }
        int loxLeft = draw.lox;
        int rp1Left = draw.rp1;
        for (IFluidHandler h : sources) {
            for (int t = 0; t < h.getTanks() && (loxLeft > 0 || rp1Left > 0); t++) {
                FluidStack in = h.getFluidInTank(t);
                Boolean lox = loxKind(in);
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
        out.add(tank);
        if (level == null) {
            return out;
        }
        for (Direction d : Direction.values()) {
            BlockPos p = worldPosition.relative(d);
            IFluidHandler h = level.getCapability(
                    net.neoforged.neoforge.capabilities.Capabilities.FluidHandler.BLOCK, p, d.getOpposite());
            if (h != null && h != tank && !out.contains(h)) {
                out.add(h);
            }
        }
        return out;
    }

    /** {LOX mB, RP-1 mB} across all sources. */
    private static long[] availablePropellant(java.util.List<IFluidHandler> sources) {
        long[] a = new long[2];
        for (IFluidHandler h : sources) {
            for (int t = 0; t < h.getTanks(); t++) {
                FluidStack in = h.getFluidInTank(t);
                Boolean lox = loxKind(in);
                if (lox != null) {
                    a[lox ? 0 : 1] += in.getAmount();
                }
            }
        }
        return a;
    }

    /** TRUE for densified LOX, FALSE for densified RP-1, null for anything else. */
    @Nullable
    private static Boolean loxKind(FluidStack stack) {
        if (stack.isEmpty()) {
            return null;
        }
        PropellantId id = PropellantId.fromFluid(stack.getFluid());
        if (id == null || !id.isFlightPropellant()) {
            return null;
        }
        return id.name().contains("LOX");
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
        return MerlinData.isUntested(stack) || MerlinData.isEngine(stack);
    }

    /** Any engine a controller can test: untested or already tested. */
    public boolean hasEngine() {
        return acceptsEngine(items.get(SLOT_ENGINE));
    }

    /** Current efficiency of an already-tested engine on the stand, or -1 if it is untested or absent. */
    public int testedEngineEfficiency() {
        ItemStack engine = items.get(SLOT_ENGINE);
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
        var emptied = FluidUtil.tryEmptyContainer(held, tank, TANK_CAPACITY, player, true);
        if (emptied.isSuccess()) {
            player.setItemInHand(hand, emptied.getResult());
            setChanged();
            return true;
        }
        var filled = FluidUtil.tryFillContainer(held, tank, TANK_CAPACITY, player, true);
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
        if (tank.getFluidAmount() >= TANK_CAPACITY) {
            PropellantId id = PropellantId.fromFluid(tank.getFluid().getFluid());
            if (id != null) {
                net.minecraft.world.level.block.Block.popResource(level, pos, new ItemStack(ModFluids.ALL.get(id).bucket().get()));
                tank.drain(TANK_CAPACITY, IFluidHandler.FluidAction.EXECUTE);
            }
        }
    }

    private void tickServer() {
        if (level == null) {
            return;
        }
        if (level.getGameTime() < controllerHoldUntil) {
            return;
        }
        if (!ready()) {
            if (progress != 0) {
                progress = 0;
                setChanged();
            }
            return;
        }
        if (progress < DURATION) {
            progress++;
            setChanged();
        }
        if (progress >= DURATION && items.get(SLOT_OUTPUT).isEmpty()) {
            finish();
            progress = 0;
            setChanged();
        }
    }

    private boolean ready() {
        return MerlinData.isUntested(items.get(SLOT_ENGINE))
                && items.get(SLOT_IGNITER).is(ModMerlin.TEA_TEB.get())
                && tank.getFluidAmount() >= PROPELLANT_MB;
    }

    private void finish() {
        shrink(SLOT_IGNITER);
        tank.drain(PROPELLANT_MB, IFluidHandler.FluidAction.EXECUTE);
        resolveEngine();
    }

    /** Shared static-fire outcome: consumes the engine, then either a tested engine in the output or an explosion. */
    private int resolveEngine() {
        ItemStack engine = items.get(SLOT_ENGINE);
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

    private boolean acceptsPropellant(FluidStack stack) {
        PropellantId id = PropellantId.fromFluid(stack.getFluid());
        return id != null && id.isFlightPropellant();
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
        return Component.translatable("block.spacexworks.test_stand");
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
        tag.put("tank", tank.writeToNBT(registries, new CompoundTag()));
        tag.putInt("progress", progress);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        ContainerHelper.loadAllItems(tag, items, registries);
        if (tag.contains("tank")) {
            tank.readFromNBT(registries, tag.getCompound("tank"));
        }
        progress = tag.getInt("progress");
    }
}
