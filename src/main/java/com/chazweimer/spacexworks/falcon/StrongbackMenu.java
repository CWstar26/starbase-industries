package com.chazweimer.spacexworks.falcon;

import com.chazweimer.spacexworks.propellant.PropellantLoad;
import com.chazweimer.spacexworks.registry.ModFalcon;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/**
 * Cleanup: strongback screen. One rocket slot (put the Falcon in to place it on the pad centre and mate it; take it out
 * to get the rocket back while it holds no propellant), LOX / RP-1 load bars, power buffer and port status.
 * The rocket stays the FalconVehicleBlock on the pad; the slot is a view of it, not storage.
 */
public final class StrongbackMenu extends AbstractContainerMenu {
    /** Placeholder layout (no strongback art yet): rocket slot item origin. */
    public static final int ROCKET_X = 80, ROCKET_Y = 18;
    public static final int INV_Y = 112, HOTBAR_Y = 170;

    public static final int F_MATED = 1, F_UMBILICALS = 2, F_LOX_PIPED = 4, F_RP1_PIPED = 8, F_POWER_PIPED = 16,
            F_BACK_KNOWN = 32, F_FULL = 64, F_REMOVABLE = 128;

    private final StrongbackBlockEntity strongback;
    private final BlockPos base;
    private final int[] data = new int[8];

    public StrongbackMenu(int id, Inventory inventory, StrongbackBlockEntity strongback) {
        super(ModFalcon.STRONGBACK_MENU.get(), id);
        this.strongback = strongback;
        this.base = strongback.getBlockPos();
        boolean client = inventory.player.level().isClientSide();
        Container rocket = client ? new SimpleContainer(1) : new RocketContainer();
        addSlot(new Slot(rocket, 0, ROCKET_X, ROCKET_Y) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                if (!stack.is(ModFalcon.VEHICLE_ITEM.get())) return false;
                Player p = inventory.player;
                return p.level().isClientSide() ? padState() == StrongbackPorts.PadState.READY
                        : StrongbackBlock.padState(p.level(), base) == StrongbackPorts.PadState.READY;
            }

            @Override
            public boolean mayPickup(Player player) {
                if (player.level().isClientSide()) return (data[6] & F_REMOVABLE) != 0;
                FalconVehicleBlockEntity v = strongback.vehicle();
                return v != null && StrongbackPorts.removable(v.loxAmount(), v.rp1Amount());
            }

            @Override
            public int getMaxStackSize() {
                return 1;
            }
        });
        for (int row = 0; row < 3; row++) {
            for (int column = 0; column < 9; column++) {
                addSlot(new Slot(inventory, column + row * 9 + 9, 8 + column * 18, INV_Y + row * 18));
            }
        }
        for (int column = 0; column < 9; column++) {
            addSlot(new Slot(inventory, column, 8 + column * 18, HOTBAR_Y));
        }
        addDataSlots(new ContainerData() {
            @Override
            public int get(int index) {
                return client ? data[index] : serverValue(index);
            }

            @Override
            public void set(int index, int value) {
                data[index] = value;
            }

            @Override
            public int getCount() {
                return data.length;
            }
        });
    }

    public static StrongbackMenu fromNetwork(int id, Inventory inventory, RegistryFriendlyByteBuf buf) {
        if (inventory.player.level().getBlockEntity(buf.readBlockPos()) instanceof StrongbackBlockEntity back) {
            return new StrongbackMenu(id, inventory, back);
        }
        throw new IllegalStateException("Strongback is not loaded");
    }

    private int serverValue(int index) {
        FalconVehicleBlockEntity v = strongback.vehicle();
        return switch (index) {
            case 0 -> v == null ? 0 : v.loxAmount() >>> 16;
            case 1 -> v == null ? 0 : v.loxAmount() & 0xFFFF;
            case 2 -> v == null ? 0 : v.rp1Amount() >>> 16;
            case 3 -> v == null ? 0 : v.rp1Amount() & 0xFFFF;
            case 4 -> strongback.energy() >>> 16;
            case 5 -> strongback.energy() & 0xFFFF;
            case 6 -> flags(v);
            case 7 -> strongback.getLevel() == null ? 0 : StrongbackBlock.padState(strongback.getLevel(), base).ordinal();
            default -> 0;
        };
    }

    private int flags(@Nullable FalconVehicleBlockEntity v) {
        int f = 0;
        if (v != null) f |= F_MATED;
        LaunchConsoleBlockEntity console = strongback.console();
        if (console != null && console.umbilicalsConnected()) f |= F_UMBILICALS;
        if (strongback.portConnected(StrongbackPorts.Port.LOX)) f |= F_LOX_PIPED;
        if (strongback.portConnected(StrongbackPorts.Port.RP1)) f |= F_RP1_PIPED;
        if (strongback.portConnected(StrongbackPorts.Port.POWER)) f |= F_POWER_PIPED;
        if (strongback.getLevel() != null && StrongbackBlock.padDirection(strongback.getLevel(), base) != null) f |= F_BACK_KNOWN;
        if (v != null && v.isFullLoad()) f |= F_FULL;
        if (v != null && StrongbackPorts.removable(v.loxAmount(), v.rp1Amount())) f |= F_REMOVABLE;
        return f;
    }

    private static int amount(int hi, int lo) {
        return ((hi & 0xFFFF) << 16) | (lo & 0xFFFF);
    }

    public int lox() { return amount(data[0], data[1]); }
    public int rp1() { return amount(data[2], data[3]); }
    public int energy() { return amount(data[4], data[5]); }
    public boolean flag(int f) { return (data[6] & f) != 0; }
    public int loxRequired() { return PropellantLoad.loxMb(); }
    public int rp1Required() { return PropellantLoad.rp1Mb(); }

    public StrongbackPorts.PadState padState() {
        StrongbackPorts.PadState[] all = StrongbackPorts.PadState.values();
        return data[7] >= 0 && data[7] < all.length ? all[data[7]] : StrongbackPorts.PadState.NO_STRUCTURE;
    }

    @Override
    public boolean stillValid(Player player) {
        return !strongback.isRemoved() && player.distanceToSqr(base.getX() + 0.5, base.getY() + 0.5, base.getZ() + 0.5) <= 64.0 * 64.0;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = slots.get(index);
        if (index == 0) {
            if (!slot.hasItem() || !slot.mayPickup(player)) return ItemStack.EMPTY;
            ItemStack taken = slot.remove(1);
            if (!taken.isEmpty()) player.getInventory().placeItemBackInInventory(taken);
            return ItemStack.EMPTY;
        }
        ItemStack stack = slot.getItem();
        Slot rocket = slots.get(0);
        if (stack.isEmpty() || rocket.hasItem() || !rocket.mayPlace(stack)) return ItemStack.EMPTY;
        rocket.set(stack.split(1));
        slot.setChanged();
        return ItemStack.EMPTY;
    }

    /** Server-side view of the rocket on the pad. Putting a Falcon in places it; taking it out removes it. */
    private final class RocketContainer implements Container {
        @Override public int getContainerSize() { return 1; }
        @Override public boolean isEmpty() { return strongback.vehicle() == null; }

        @Override
        public ItemStack getItem(int slot) {
            FalconVehicleBlockEntity v = strongback.vehicle();
            return v == null ? ItemStack.EMPTY : v.toItem();
        }

        @Override
        public ItemStack removeItem(int slot, int amount) {
            FalconVehicleBlockEntity v = strongback.vehicle();
            return v == null || amount <= 0 ? ItemStack.EMPTY : v.takeAsItem();
        }

        @Override
        public ItemStack removeItemNoUpdate(int slot) {
            return removeItem(slot, 1);
        }

        @Override
        public void setItem(int slot, ItemStack stack) {
            // Setting empty never deletes the rocket (vanilla clears a slot after a pickup that already removed it).
            if (!stack.isEmpty() && strongback.getLevel() != null) {
                if (!StrongbackBlock.placeRocket(strongback.getLevel(), base, stack)) {
                    // Never lose the rocket: if the pad changed between the check and the placement, drop it at the base.
                    net.minecraft.world.Containers.dropItemStack(strongback.getLevel(), base.getX() + 0.5, base.getY() + 1.0, base.getZ() + 0.5, stack.copy());
                }
            }
        }

        @Override public int getMaxStackSize() { return 1; }
        @Override public void setChanged() {}
        @Override public boolean stillValid(Player player) { return true; }
        @Override public void clearContent() {}
    }
}
