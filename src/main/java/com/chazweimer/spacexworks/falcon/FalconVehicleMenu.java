package com.chazweimer.spacexworks.falcon;

import com.chazweimer.spacexworks.registry.ModFalcon;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

public final class FalconVehicleMenu extends AbstractContainerMenu {
    public static final int BUTTON_MATE = 0;
    /** Q46 booster-engine slot position (slot item origin, 16x16; frame is x-1..x+17). */
    public static final int BOOSTER_ENGINE_X = 134;
    public static final int BOOSTER_ENGINE_Y = 36;

    private final FalconVehicleBlockEntity vehicle;
    private final int[] data = new int[8];

    public FalconVehicleMenu(int id, Inventory inventory, FalconVehicleBlockEntity vehicle) {
        super(ModFalcon.VEHICLE_MENU.get(), id);
        this.vehicle = vehicle;
        for (int row = 0; row < 3; row++) {
            for (int column = 0; column < 3; column++) {
                addEngineSlot(column + row * 3, 8 + column * 18, 18 + row * 18);
            }
        }
        addEngineSlot(FalconVehicleBlockEntity.SLOT_MVAC, 80, 36);
        addLimitedSlot(FalconVehicleBlockEntity.SLOT_FAIRING, 116, 18);
        addLimitedSlot(FalconVehicleBlockEntity.SLOT_FINS, 116, 36, FalconVehicleBlockEntity.RECOVERY_SET);
        addLimitedSlot(FalconVehicleBlockEntity.SLOT_LEGS, 116, 54, FalconVehicleBlockEntity.RECOVERY_SET);
        addLimitedSlot(FalconVehicleBlockEntity.SLOT_BOOSTER_ENGINE, BOOSTER_ENGINE_X, BOOSTER_ENGINE_Y);
        for (int row = 0; row < 3; row++) {
            for (int column = 0; column < 9; column++) {
                addSlot(new Slot(inventory, column + row * 9 + 9, 8 + column * 18, 139 + row * 18));
            }
        }
        for (int column = 0; column < 9; column++) {
            addSlot(new Slot(inventory, column, 8 + column * 18, 197));
        }
        addDataSlots(new ContainerData() {
            @Override
            public int get(int index) {
                return vehicle.menuValue(index);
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

    public static FalconVehicleMenu fromNetwork(int id, Inventory inventory, RegistryFriendlyByteBuf buf) {
        if (inventory.player.level().getBlockEntity(buf.readBlockPos()) instanceof FalconVehicleBlockEntity vehicle) {
            return new FalconVehicleMenu(id, inventory, vehicle);
        }
        throw new IllegalStateException("Falcon 9 vehicle is not loaded");
    }

    public boolean mated() {
        return data[0] != 0;
    }

    public int loxAmount() {
        return amount(data[1], data[2]);
    }

    public int rp1Amount() {
        return amount(data[3], data[4]);
    }

    public int loxTier() {
        return data[5];
    }

    public int rp1Tier() {
        return data[6];
    }

    public boolean fullLoad() {
        return data[7] != 0;
    }

    @org.jetbrains.annotations.Nullable
    public FalconVehicleBlockEntity vehicle() {
        return vehicle;
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (id == BUTTON_MATE && vehicle != null) {
            vehicle.mateToNeighbor();
            return true;
        }
        if (vehicle != null && com.chazweimer.spacexworks.sideconfig.SideConfig.buttonTarget(id) == 0) {
            com.chazweimer.spacexworks.sideconfig.SideConfigHost.cycle(vehicle, vehicle.sideConfig(),
                    com.chazweimer.spacexworks.sideconfig.SideConfig.buttonFace(id));
            return true;
        }
        return false;
    }

    @Override
    public boolean stillValid(Player player) {
        return vehicle != null && vehicle.stillValid(player);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = slots.get(index);
        if (!slot.hasItem()) {
            return ItemStack.EMPTY;
        }
        ItemStack stack = slot.getItem();
        ItemStack copy = stack.copy();
        if (index < FalconVehicleBlockEntity.SLOT_COUNT) {
            if (!moveItemStackTo(stack, FalconVehicleBlockEntity.SLOT_COUNT, slots.size(), true)) {
                return ItemStack.EMPTY;
            }
        } else if (!moveItemStackTo(stack, 0, FalconVehicleBlockEntity.SLOT_COUNT, false)) {
            return ItemStack.EMPTY;
        }
        if (stack.isEmpty()) {
            slot.set(ItemStack.EMPTY);
        } else {
            slot.setChanged();
        }
        return copy;
    }

    private void addEngineSlot(int index, int x, int y) {
        addLimitedSlot(index, x, y);
    }

    private void addLimitedSlot(int index, int x, int y) {
        addLimitedSlot(index, x, y, 1);
    }

    private void addLimitedSlot(int index, int x, int y, int max) {
        addSlot(new Slot(vehicle, index, x, y) {
            @Override
            public int getMaxStackSize() {
                return max;
            }

            @Override
            public boolean mayPlace(net.minecraft.world.item.ItemStack stack) {
                return vehicle.canPlaceItem(index, stack);
            }
        });
    }

    private static int amount(int high, int low) {
        return (high << 16) | (low & 0xFFFF);
    }
}
