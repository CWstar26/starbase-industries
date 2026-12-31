package com.chazweimer.spacexworks.falcon;

import com.chazweimer.spacexworks.registry.ModFalcon;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.ItemStack;

public final class LaunchConsoleMenu extends AbstractContainerMenu {
    public static final int BUTTON_UMBILICAL = 0;
    public static final int BUTTON_COUNTDOWN = 1;
    public static final int BUTTON_ABORT = 2;
    public static final int BUTTON_CLEAR = 3;
    /** Q47: static fire, only with the rocket fully fuelled and a TEA-TEB loaded. */
    public static final int BUTTON_STATIC_FIRE = 4;

    private final LaunchConsoleBlockEntity console;
    private final int[] data = new int[LaunchConsoleBlockEntity.DATA_COUNT];

    public LaunchConsoleMenu(int id, Inventory inventory, LaunchConsoleBlockEntity console) {
        super(ModFalcon.CONSOLE_MENU.get(), id);
        this.console = console;
        addDataSlots(new ContainerData() {
            @Override
            public int get(int index) {
                return console.menuValue(index);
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

    public static LaunchConsoleMenu fromNetwork(int id, Inventory inventory, RegistryFriendlyByteBuf buf) {
        if (inventory.player.level().getBlockEntity(buf.readBlockPos()) instanceof LaunchConsoleBlockEntity console) {
            return new LaunchConsoleMenu(id, inventory, console);
        }
        throw new IllegalStateException("Launch console is not loaded");
    }

    /** 0 no flight, 1 visible ascent, 2 off-screen, 3 landing burn. */
    public int flightPhase() {
        return data[24];
    }

    public int flightSeconds() {
        return data[25];
    }

    public int flags() {
        return data[0];
    }

    public int countdownTicks() {
        return data[1];
    }

    public int loxAmount() {
        return amount(data[2], data[3]);
    }

    public int rp1Amount() {
        return amount(data[4], data[5]);
    }

    public int loxTier() {
        return data[6];
    }

    public int rp1Tier() {
        return data[7];
    }

    public int altitude() {
        return data[8];
    }

    public int velocity() {
        return data[9];
    }

    public int remaining() {
        return data[10];
    }

    public int reasons() {
        return data[11];
    }

    public int recovery() {
        return data[12];
    }

    public int orbit() {
        return data[13];
    }

    /** Assigned landing zone (meaningful when flags() has bit 32). */
    public int zoneX() {
        return (data[26] << 16) | (data[27] & 0xFFFF);
    }

    public int zoneY() {
        return data[28];
    }

    public int zoneZ() {
        return (data[29] << 16) | (data[30] & 0xFFFF);
    }

    public int fuelingStep() {
        return data[31];
    }

    public int fuelingTicks() {
        return data[32];
    }

    public int fuelingScrub() {
        return data[33];
    }

    public int engineCode(int slot) {
        return data[14 + slot];
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (console == null) {
            return false;
        }
        if (id == BUTTON_UMBILICAL) {
            console.toggleUmbilicals();
        } else if (id == BUTTON_COUNTDOWN) {
            console.requestCountdown();
        } else if (id == BUTTON_ABORT) {
            console.abortCountdown();
        } else if (id == BUTTON_CLEAR) {
            console.clearRecord();
        } else if (id == BUTTON_STATIC_FIRE) {
            console.staticFireButton();
        } else {
            return false;
        }
        return true;
    }

    @Override
    public boolean stillValid(Player player) {
        return console != null && console.stillValid(player);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        return ItemStack.EMPTY;
    }

    private static int amount(int high, int low) {
        return (high << 16) | (low & 0xFFFF);
    }
}
