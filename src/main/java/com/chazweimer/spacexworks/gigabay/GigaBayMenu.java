package com.chazweimer.spacexworks.gigabay;

import com.chazweimer.spacexworks.registry.ModGigaBay;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemStackHandler;
import net.neoforged.neoforge.items.SlotItemHandler;

/** Giga Bay GUI: 10 single Merlin slots, 5 stackable part slots, 3 spares, 1 output (Graphics Lead layout 4a99337). */
public final class GigaBayMenu extends AbstractContainerMenu {
    public static final int MERLIN_SLOTS = 10;
    public static final int PART_SLOTS = 5;
    public static final int SPARE_SLOTS = 3;
    public static final int BAY_SLOTS = GigaBayControllerBlockEntity.TOTAL_SLOTS;
    /** Refurbish slot position (Q37). The three spares sit to its right. */
    public static final int REFURBISH_X = 8, REFURBISH_Y = 72;
    /** progress, time, energy high, energy low (data slots sync as shorts). */
    public static final int DATA_COUNT = 4;

    private final BlockPos pos;
    private final ContainerData data;
    /** B1: the bay's ports, configured from the side-config window (index = button target). */
    private final java.util.List<BlockPos> ports;

    /** Server side. */
    public GigaBayMenu(int id, Inventory inventory, GigaBayControllerBlockEntity bay) {
        this(id, inventory, bay.getBlockPos(), bay.menuItems(), bay.menuData(), bay.ports());
    }

    private GigaBayMenu(int id, Inventory inventory, BlockPos pos, IItemHandler items, ContainerData data, java.util.List<BlockPos> ports) {
        super(ModGigaBay.GIGA_BAY_MENU.get(), id);
        this.pos = pos;
        this.data = data;
        this.ports = java.util.List.copyOf(ports);
        int slot = 0;
        for (int row = 0; row < 2; row++) {
            for (int col = 0; col < 5; col++) addSlot(single(items, slot++, 8 + 18 * col, 18 + 18 * row));
        }
        for (int col = 0; col < PART_SLOTS; col++) addSlot(new SlotItemHandler(items, slot++, 8 + 18 * col, 54));
        for (int x : new int[] {26, 44, 62}) addSlot(new SlotItemHandler(items, slot++, x, 72));
        addSlot(new SlotItemHandler(items, GigaBayControllerBlockEntity.OUTPUT_SLOT, 132, 37) {
            @Override public boolean mayPlace(ItemStack stack) { return false; }
        });
        addSlot(single(items, GigaBayControllerBlockEntity.REFURBISH_SLOT, REFURBISH_X, REFURBISH_Y));
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) addSlot(new Slot(inventory, col + row * 9 + 9, 8 + 18 * col, 102 + 18 * row));
        }
        for (int col = 0; col < 9; col++) addSlot(new Slot(inventory, col, 8 + 18 * col, 160));
        addDataSlots(data);
    }

    public static GigaBayMenu fromNetwork(int id, Inventory inventory, RegistryFriendlyByteBuf buf) {
        BlockPos pos = buf.readBlockPos();
        int n = buf.readVarInt();
        java.util.List<BlockPos> ports = new java.util.ArrayList<>();
        for (int i = 0; i < n; i++) ports.add(buf.readBlockPos());
        return new GigaBayMenu(id, inventory, pos, new ItemStackHandler(BAY_SLOTS), new SimpleContainerData(DATA_COUNT), ports);
    }

    public static void writeOpenData(RegistryFriendlyByteBuf buf, BlockPos pos, java.util.List<BlockPos> ports) {
        buf.writeBlockPos(pos);
        buf.writeVarInt(ports.size());
        ports.forEach(buf::writeBlockPos);
    }

    public java.util.List<BlockPos> ports() { return ports; }

    /** B1 side-config window: cycles one face of one of the bay's ports. */
    @Override
    public boolean clickMenuButton(Player player, int id) {
        int target = com.chazweimer.spacexworks.sideconfig.SideConfig.buttonTarget(id);
        if (target < 0 || target >= ports.size()) return false;
        if (player.level().getBlockEntity(ports.get(target)) instanceof GigaBayPortBlockEntity port) {
            com.chazweimer.spacexworks.sideconfig.SideConfigHost.cycle(port, port.sideConfig(),
                    com.chazweimer.spacexworks.sideconfig.SideConfig.buttonFace(id));
            return true;
        }
        return false;
    }

    private static Slot single(IItemHandler items, int index, int x, int y) {
        return new SlotItemHandler(items, index, x, y) {
            @Override public int getMaxStackSize() { return 1; }
            @Override public int getMaxStackSize(ItemStack stack) { return 1; }
        };
    }

    public int progress() { return data.get(0); }
    public int time() { return data.get(1); }
    public int energy() { return (data.get(2) << 16) | (data.get(3) & 0xFFFF); }
    public int capacity() { return GigaBayMath.BUFFER_CAPACITY; }

    @Override
    public boolean stillValid(Player player) {
        return player.level().getBlockEntity(pos) instanceof GigaBayControllerBlockEntity
                && player.distanceToSqr(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5) <= 64.0;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = slots.get(index);
        if (!slot.hasItem()) return ItemStack.EMPTY;
        ItemStack stack = slot.getItem();
        ItemStack copy = stack.copy();
        if (index < BAY_SLOTS) {
            if (!moveItemStackTo(stack, BAY_SLOTS, slots.size(), true)) return ItemStack.EMPTY;
        } else if (!(com.chazweimer.spacexworks.recipe.GigaBayRecipe.isRefurbishable(stack)
                && com.chazweimer.spacexworks.merlin.MerlinData.flightCount(stack) > 0
                && moveItemStackTo(stack, GigaBayControllerBlockEntity.REFURBISH_SLOT, GigaBayControllerBlockEntity.REFURBISH_SLOT + 1, false))
                && !moveItemStackTo(stack, 0, GigaBayControllerBlockEntity.INPUT_SLOTS, false)) {
            return ItemStack.EMPTY;
        }
        if (stack.isEmpty()) slot.set(ItemStack.EMPTY); else slot.setChanged();
        return copy;
    }
}
