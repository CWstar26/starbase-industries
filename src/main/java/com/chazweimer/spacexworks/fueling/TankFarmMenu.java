package com.chazweimer.spacexworks.fueling;

import com.chazweimer.spacexworks.registry.ModFueling;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.item.ItemStack;

public final class TankFarmMenu extends AbstractContainerMenu {
    @Nullable private final TankFarmBlockEntity controller;
    private final ContainerData data;

    public TankFarmMenu(int id, Inventory inventory, TankFarmBlockEntity controller) {
        super(ModFueling.TANK_MENU.get(), id);
        this.controller = controller;
        this.data = controller.data;
        addDataSlots(data);
    }

    private TankFarmMenu(int id) {
        super(ModFueling.TANK_MENU.get(), id);
        this.controller = null;
        this.data = new SimpleContainerData(TankFarmBlockEntity.D_COUNT);
        addDataSlots(data);
    }

    public static TankFarmMenu fromNetwork(int id, Inventory inventory, RegistryFriendlyByteBuf buf) {
        buf.readBlockPos();
        return new TankFarmMenu(id);
    }

    public int get(int index) { return data.get(index); }
    public int amount() { return (get(TankFarmBlockEntity.D_AMOUNT_HI) << 15) | (get(TankFarmBlockEntity.D_AMOUNT_LO) & 0x7FFF); }

    @Override public boolean stillValid(Player player) {
        if (controller == null) return true;
        if (controller.isRemoved()) return false;
        BlockPos p = controller.getBlockPos();
        return player.distanceToSqr(p.getX() + 0.5, p.getY() + 0.5, p.getZ() + 0.5) <= 64.0;
    }

    @Override public ItemStack quickMoveStack(Player player, int index) { return ItemStack.EMPTY; }
}
