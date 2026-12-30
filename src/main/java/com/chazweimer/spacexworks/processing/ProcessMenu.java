package com.chazweimer.spacexworks.processing;

import com.chazweimer.spacexworks.registry.ModProcessing;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.item.ItemStack;

public final class ProcessMenu extends AbstractContainerMenu {
    @Nullable private final ProcessControllerBlockEntity controller;
    public final ProcessSpec spec;
    private final ContainerData data;

    public ProcessMenu(int id, Inventory inventory, ProcessControllerBlockEntity controller) {
        super(ModProcessing.MENU.get(), id);
        this.controller = controller;
        this.spec = controller.spec();
        this.data = controller.data;
        addDataSlots(data);
    }

    private ProcessMenu(int id, ProcessSpec spec) {
        super(ModProcessing.MENU.get(), id);
        this.controller = null;
        this.spec = spec;
        this.data = new SimpleContainerData(ProcessControllerBlockEntity.D_COUNT);
        addDataSlots(data);
    }

    public static ProcessMenu fromNetwork(int id, Inventory inventory, RegistryFriendlyByteBuf buf) {
        BlockPos pos = buf.readBlockPos();
        ProcessSpec spec = ProcessSpec.values()[buf.readVarInt()];
        return new ProcessMenu(id, spec);
    }

    public int get(int index) { return data.get(index); }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (controller != null && id == ProcessControllerBlockEntity.BUTTON_TOGGLE_NITROGEN && stillValid(player)) {
            if (!controller.toggleNitrogenMode() && controller.spec() == ProcessSpec.AIR_SEPARATION) {
                player.displayClientMessage(Component.translatable("message.spacexworks.processing.mode_locked"), true);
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
