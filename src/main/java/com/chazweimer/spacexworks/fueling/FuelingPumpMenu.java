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

public final class FuelingPumpMenu extends AbstractContainerMenu {
    @Nullable private final FuelingPumpBlockEntity pump;
    private final ContainerData data;

    public FuelingPumpMenu(int id, Inventory inventory, FuelingPumpBlockEntity pump) {
        super(ModFueling.PUMP_MENU.get(), id);
        this.pump = pump;
        this.data = pump.data;
        addDataSlots(data);
    }

    private FuelingPumpMenu(int id) {
        super(ModFueling.PUMP_MENU.get(), id);
        this.pump = null;
        this.data = new SimpleContainerData(FuelingPumpBlockEntity.D_COUNT);
        addDataSlots(data);
    }

    public static FuelingPumpMenu fromNetwork(int id, Inventory inventory, RegistryFriendlyByteBuf buf) {
        buf.readBlockPos();
        return new FuelingPumpMenu(id);
    }

    public int get(int index) { return data.get(index); }

    @Override public boolean stillValid(Player player) {
        if (pump == null) return true;
        if (pump.isRemoved()) return false;
        BlockPos p = pump.getBlockPos();
        return player.distanceToSqr(p.getX() + 0.5, p.getY() + 0.5, p.getZ() + 0.5) <= 64.0;
    }

    @Override public ItemStack quickMoveStack(Player player, int index) { return ItemStack.EMPTY; }
}
