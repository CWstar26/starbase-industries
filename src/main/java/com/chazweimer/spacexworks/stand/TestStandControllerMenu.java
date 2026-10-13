package com.chazweimer.spacexworks.stand;

import com.chazweimer.spacexworks.registry.ModMerlin;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/** Positions match textures/gui/test_stand_controller.png (176x166). */
public final class TestStandControllerMenu extends AbstractContainerMenu {
    public static final int BUTTON_PRESET = 0; // 0..2
    public static final int BUTTON_START = 3;
    public static final int BUTTON_DURATION = 100; // 100 + seconds
    public static final int BUTTON_THROTTLE = 200; // 200 + percent

    @Nullable
    private final TestStandControllerBlockEntity controller;
    private final ContainerData data;

    public TestStandControllerMenu(int id, Inventory inventory, @Nullable TestStandControllerBlockEntity controller, Container slots, ContainerData data) {
        super(ModMerlin.TEST_STAND_CONTROLLER_MENU.get(), id);
        this.controller = controller;
        this.data = data;
        addSlot(new Slot(slots, 0, 8, 18) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return stack.is(ModMerlin.TEA_TEB.get());
            }

            @Override
            public int getMaxStackSize() {
                return 1;
            }
        });
        for (int row = 0; row < 3; row++) {
            for (int column = 0; column < 9; column++) {
                addSlot(new Slot(inventory, column + row * 9 + 9, 8 + column * 18, 84 + row * 18));
            }
        }
        for (int column = 0; column < 9; column++) {
            addSlot(new Slot(inventory, column, 8 + column * 18, 142));
        }
        addDataSlots(data);
    }

    public static TestStandControllerMenu fromNetwork(int id, Inventory inventory, RegistryFriendlyByteBuf buf) {
        buf.readBlockPos();
        return new TestStandControllerMenu(id, inventory, null, new SimpleContainer(1), new SimpleContainerData(TestStandControllerBlockEntity.DATA_COUNT));
    }

    public int data(int index) {
        return data.get(index);
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (controller == null) {
            return false;
        }
        if (id >= BUTTON_PRESET && id < BUTTON_PRESET + TestProgram.Preset.values().length) {
            controller.selectPreset(TestProgram.Preset.values()[id - BUTTON_PRESET]);
        } else if (id == BUTTON_START) {
            controller.start(player);
        } else if (id >= BUTTON_DURATION && id <= BUTTON_DURATION + TestProgram.MAX_DURATION) {
            controller.setCustomDuration(id - BUTTON_DURATION);
        } else if (id >= BUTTON_THROTTLE && id <= BUTTON_THROTTLE + TestProgram.MAX_THROTTLE) {
            controller.setCustomThrottle(id - BUTTON_THROTTLE);
        } else {
            return false;
        }
        return true;
    }

    @Override
    public boolean stillValid(Player player) {
        return controller == null || controller.stillValid(player);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = slots.get(index);
        if (!slot.hasItem()) {
            return ItemStack.EMPTY;
        }
        ItemStack stack = slot.getItem();
        ItemStack copy = stack.copy();
        if (index == 0) {
            if (!moveItemStackTo(stack, 1, slots.size(), true)) {
                return ItemStack.EMPTY;
            }
        } else if (stack.is(ModMerlin.TEA_TEB.get())) {
            if (!moveItemStackTo(stack, 0, 1, false)) {
                return ItemStack.EMPTY;
            }
        } else {
            return ItemStack.EMPTY;
        }
        if (stack.isEmpty()) {
            slot.set(ItemStack.EMPTY);
        } else {
            slot.setChanged();
        }
        return copy;
    }
}
