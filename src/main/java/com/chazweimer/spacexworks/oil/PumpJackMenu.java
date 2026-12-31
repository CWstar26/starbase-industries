package com.chazweimer.spacexworks.oil;

import com.chazweimer.spacexworks.registry.ModOil;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.item.ItemStack;

public final class PumpJackMenu extends AbstractContainerMenu {
    @Nullable private final PumpJackBlockEntity controller;
    private final ContainerData data;

    public PumpJackMenu(int id, Inventory inventory, PumpJackBlockEntity controller) {
        super(ModOil.PUMP_JACK_MENU.get(), id);
        this.controller = controller;
        this.data = controller.data;
        addDataSlots(data);
    }

    private PumpJackMenu(int id) {
        super(ModOil.PUMP_JACK_MENU.get(), id);
        this.controller = null;
        this.data = new SimpleContainerData(PumpJackBlockEntity.D_COUNT);
        addDataSlots(data);
    }

    public static PumpJackMenu fromNetwork(int id, Inventory inventory, RegistryFriendlyByteBuf buf) {
        buf.readBlockPos();
        return new PumpJackMenu(id);
    }

    public int get(int index) { return data.get(index); }

    public static final int BUTTON_MODE = 0;

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (id == BUTTON_MODE && controller != null && !controller.isRemoved()) {
            if (!controller.toggleGasMode()) {
                player.displayClientMessage(Component.translatable("message.spacexworks.pump_jack.mode_tank_not_empty"), true);
            }
            return true;
        }
        return false;
    }

    @Override public boolean stillValid(Player player) {
        if (controller == null) return true;
        if (controller.isRemoved()) return false;
        BlockPos p = controller.getBlockPos();
        return player.distanceToSqr(p.getX() + 0.5, p.getY() + 0.5, p.getZ() + 0.5) <= 64.0;
    }

    @Override public ItemStack quickMoveStack(Player player, int index) { return ItemStack.EMPTY; }
}
