package com.chazweimer.spacexworks.falcon;

import com.chazweimer.spacexworks.registry.ModFalcon;
import com.chazweimer.spacexworks.registry.ModMerlin;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/** Launch console item slots: mission patch and TEA-TEB cartridge. Draw positions match textures/gui/launch_console.png. */
public final class LaunchConsoleSlotsMenu extends AbstractContainerMenu {
    public static final int CONSOLE_SLOTS = 2;
    private final LaunchConsoleBlockEntity console;

    public LaunchConsoleSlotsMenu(int id, Inventory inventory, LaunchConsoleBlockEntity console) {
        super(ModFalcon.CONSOLE_SLOTS_MENU.get(), id);
        this.console = console;
        addSlot(new Slot(console.slots(), LaunchConsoleBlockEntity.SLOT_PATCH, 44, 35) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return stack.is(ModMerlin.MISSION_PATCH.get());
            }

            @Override
            public int getMaxStackSize() {
                return 1;
            }
        });
        addSlot(new Slot(console.slots(), LaunchConsoleBlockEntity.SLOT_TEA_TEB, 116, 35) {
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
    }

    public static LaunchConsoleSlotsMenu fromNetwork(int id, Inventory inventory, RegistryFriendlyByteBuf buf) {
        if (inventory.player.level().getBlockEntity(buf.readBlockPos()) instanceof LaunchConsoleBlockEntity console) {
            return new LaunchConsoleSlotsMenu(id, inventory, console);
        }
        throw new IllegalStateException("Launch console is not loaded");
    }

    @Override
    public boolean stillValid(Player player) {
        return console != null && console.stillValid(player);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = slots.get(index);
        if (!slot.hasItem()) {
            return ItemStack.EMPTY;
        }
        ItemStack stack = slot.getItem();
        ItemStack copy = stack.copy();
        if (index < CONSOLE_SLOTS) {
            if (!moveItemStackTo(stack, CONSOLE_SLOTS, slots.size(), true)) {
                return ItemStack.EMPTY;
            }
        } else if (stack.is(ModMerlin.TEA_TEB.get())) {
            if (!moveItemStackTo(stack, 1, 2, false)) {
                return ItemStack.EMPTY;
            }
        } else if (stack.is(ModMerlin.MISSION_PATCH.get())) {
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
