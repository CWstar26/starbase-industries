package com.chazweimer.spacexworks.stand;

import com.chazweimer.spacexworks.propellant.PropellantId;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import org.jetbrains.annotations.Nullable;

/**
 * The test stand's two internal tanks (locked): LOX {@value #LOX_CAPACITY} mB and RP-1 {@value #RP1_CAPACITY} mB.
 * Exposed as one standard NeoForge {@link IFluidHandler} on every side so any mod's pipe can fill it; each fluid is
 * routed to its matching tank. Nothing here is mod-specific.
 */
public final class StandFluids implements IFluidHandler {
    public static final int LOX_CAPACITY = 10_000;
    public static final int RP1_CAPACITY = 6_500;
    public static final int TANK_LOX = 0;
    public static final int TANK_RP1 = 1;

    private final FluidTank lox;
    private final FluidTank rp1;

    public StandFluids(Runnable onChange) {
        this.lox = new Notifying(LOX_CAPACITY, s -> kind(s) == Boolean.TRUE, onChange);
        // Phase 4: the fuel tank also takes liquid methane, the Raptor's fuel (a tank holds one fluid at a time).
        this.rp1 = new Notifying(RP1_CAPACITY, s -> kind(s) == Boolean.FALSE || isMethane(s), onChange);
    }

    public FluidTank lox() {
        return lox;
    }

    public FluidTank rp1() {
        return rp1;
    }

    /** TRUE for densified LOX, FALSE for densified RP-1, null for anything else. */
    @Nullable
    public static Boolean kind(FluidStack stack) {
        if (stack == null || stack.isEmpty()) {
            return null;
        }
        PropellantId id = PropellantId.fromFluid(stack.getFluid());
        if (id == null || !id.isFlightPropellant()) {
            return null;
        }
        return id.name().contains("LOX");
    }

    /** Phase 4: liquid methane. */
    public static boolean isMethane(FluidStack stack) {
        if (stack == null || stack.isEmpty()) {
            return false;
        }
        PropellantId id = PropellantId.fromFluid(stack.getFluid());
        return id != null && id.isMethane();
    }

    @Nullable
    private FluidTank route(FluidStack stack) {
        if (isMethane(stack)) {
            return rp1;
        }
        Boolean k = kind(stack);
        return k == null ? null : k ? lox : rp1;
    }

    @Override
    public int getTanks() {
        return 2;
    }

    private FluidTank tank(int index) {
        return index == TANK_LOX ? lox : rp1;
    }

    @Override
    public FluidStack getFluidInTank(int index) {
        return index < 0 || index > 1 ? FluidStack.EMPTY : tank(index).getFluid();
    }

    @Override
    public int getTankCapacity(int index) {
        return index < 0 || index > 1 ? 0 : tank(index).getCapacity();
    }

    @Override
    public boolean isFluidValid(int index, FluidStack stack) {
        return index >= 0 && index <= 1 && tank(index).isFluidValid(stack);
    }

    @Override
    public int fill(FluidStack resource, FluidAction action) {
        FluidTank t = route(resource);
        return t == null ? 0 : t.fill(resource, action);
    }

    @Override
    public FluidStack drain(FluidStack resource, FluidAction action) {
        FluidTank t = route(resource);
        return t == null ? FluidStack.EMPTY : t.drain(resource, action);
    }

    /** Untyped drain: LOX tank first, then RP-1 (buckets and pipes that pull without naming a fluid). */
    @Override
    public FluidStack drain(int maxDrain, FluidAction action) {
        FluidStack out = lox.drain(maxDrain, action);
        return out.isEmpty() ? rp1.drain(maxDrain, action) : out;
    }

    public void save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.put("lox_tank", lox.writeToNBT(registries, new CompoundTag()));
        tag.put("rp1_tank", rp1.writeToNBT(registries, new CompoundTag()));
    }

    public void load(CompoundTag tag, HolderLookup.Provider registries) {
        lox.setFluid(FluidStack.EMPTY);
        rp1.setFluid(FluidStack.EMPTY);
        if (tag.contains("lox_tank")) {
            lox.readFromNBT(registries, tag.getCompound("lox_tank"));
        }
        if (tag.contains("rp1_tank")) {
            rp1.readFromNBT(registries, tag.getCompound("rp1_tank"));
        }
        if (tag.contains("tank")) {
            // Older saves: one 1,000 mB tank. Move its contents into the matching new tank.
            FluidTank legacy = new FluidTank(Integer.MAX_VALUE);
            legacy.readFromNBT(registries, tag.getCompound("tank"));
            FluidTank t = route(legacy.getFluid());
            if (t != null && t.isEmpty()) {
                t.setFluid(legacy.getFluid().copyWithAmount(Math.min(t.getCapacity(), legacy.getFluidAmount())));
            }
        }
    }

    private static final class Notifying extends FluidTank {
        private final Runnable onChange;

        Notifying(int capacity, java.util.function.Predicate<FluidStack> valid, Runnable onChange) {
            super(capacity, valid);
            this.onChange = onChange;
        }

        @Override
        protected void onContentsChanged() {
            onChange.run();
        }
    }
}
