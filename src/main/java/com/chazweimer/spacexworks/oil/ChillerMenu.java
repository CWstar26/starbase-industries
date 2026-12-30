package com.chazweimer.spacexworks.oil;

import com.chazweimer.spacexworks.registry.ModOil;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.item.ItemStack;

public final class ChillerMenu extends AbstractContainerMenu {
    @Nullable private final ChillerBlockEntity chiller;
    private final ContainerData data;

    public ChillerMenu(int id, Inventory inventory, ChillerBlockEntity chiller) {
        super(ModOil.CHILLER_MENU.get(), id);
        this.chiller = chiller;
        this.data = chiller.data;
        addDataSlots(data);
    }

    private ChillerMenu(int id) {
        super(ModOil.CHILLER_MENU.get(), id);
        this.chiller = null;
        this.data = new SimpleContainerData(ChillerBlockEntity.D_COUNT);
        addDataSlots(data);
    }

    public static ChillerMenu fromNetwork(int id, Inventory inventory, RegistryFriendlyByteBuf buf) {
        buf.readBlockPos();
        return new ChillerMenu(id);
    }

    public int get(int index) { return data.get(index); }

    @Override public boolean stillValid(Player player) {
        if (chiller == null) return true;
        if (chiller.isRemoved()) return false;
        BlockPos p = chiller.getBlockPos();
        return player.distanceToSqr(p.getX() + 0.5, p.getY() + 0.5, p.getZ() + 0.5) <= 64.0;
    }

    @Override public ItemStack quickMoveStack(Player player, int index) { return ItemStack.EMPTY; }
}
