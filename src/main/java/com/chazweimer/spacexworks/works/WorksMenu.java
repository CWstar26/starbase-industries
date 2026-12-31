package com.chazweimer.spacexworks.works;

import com.chazweimer.spacexworks.registry.ModWorks;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.ItemStackHandler;
import net.neoforged.neoforge.items.SlotItemHandler;

/** Phase 3 machine GUI: 4 inputs, template, output, plus the player inventory. */
public final class WorksMenu extends AbstractContainerMenu {
    public static final int WIDTH = 240, HEIGHT = 222;
    public static final int SLOT_Y = 92;
    public static final int INV_X = 39, INV_Y = 140, HOTBAR_Y = 198;
    public static final int BUTTON_MODE = 0;
    public static final int BUTTON_STATIC_FIRE = 1;

    @Nullable private final WorksBlockEntity machine;
    private final ContainerData data;
    private final WorksKind kind;

    public WorksMenu(int id, Inventory inventory, WorksBlockEntity machine) {
        super(ModWorks.WORKS_MENU.get(), id);
        this.machine = machine;
        this.data = machine.data;
        this.kind = machine.kind();
        addMachineSlots(machine.items());
        addPlayerSlots(inventory);
        addDataSlots(data);
    }

    private WorksMenu(int id, Inventory inventory, WorksKind kind) {
        super(ModWorks.WORKS_MENU.get(), id);
        this.machine = null;
        this.data = new SimpleContainerData(WorksBlockEntity.D_COUNT);
        this.kind = kind;
        addMachineSlots(new ItemStackHandler(WorksBlockEntity.SLOTS));
        addPlayerSlots(inventory);
        addDataSlots(data);
    }

    public static WorksMenu fromNetwork(int id, Inventory inventory, RegistryFriendlyByteBuf buf) {
        buf.readBlockPos();
        return new WorksMenu(id, inventory, WorksKind.byOrdinal(buf.readVarInt()));
    }

    public static void writeOpenData(RegistryFriendlyByteBuf buf, WorksBlockEntity be) {
        buf.writeBlockPos(be.getBlockPos());
        buf.writeVarInt(be.kind().ordinal());
    }

    private void addMachineSlots(ItemStackHandler items) {
        boolean usesItems = kind.role == WorksKind.Role.PROCESS || kind.role == WorksKind.Role.GENERATOR
                || kind.role == WorksKind.Role.STANDBY || kind.role == WorksKind.Role.STATIC_FIRE;
        if (!usesItems) return;
        if (kind.role == WorksKind.Role.GENERATOR) {
            addSlot(new SlotItemHandler(items, 0, 111, SLOT_Y));
            return;
        }
        if (kind.role == WorksKind.Role.STANDBY || kind.role == WorksKind.Role.STATIC_FIRE) {
            addSlot(new SlotItemHandler(items, 0, 111, SLOT_Y));
            return;
        }
        int shown = inputSlotsShown(kind);
        int x0 = shown > 4 ? 12 : 30;
        for (int i = 0; i < shown; i++) {
            addSlot(new SlotItemHandler(items, i, x0 + i * 18, SLOT_Y));
        }
        if (kind == WorksKind.PRINTER_3D) addSlot(new SlotItemHandler(items, WorksBlockEntity.SLOT_TEMPLATE, 120, SLOT_Y));
        addSlot(new SlotItemHandler(items, WorksBlockEntity.SLOT_OUTPUT, shown > 4 ? 204 : 180, SLOT_Y) {
            @Override public boolean mayPlace(ItemStack stack) { return false; }
        });
    }

    private void addPlayerSlots(Inventory inventory) {
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) addSlot(new Slot(inventory, col + row * 9 + 9, INV_X + 18 * col, INV_Y + 18 * row));
        }
        for (int col = 0; col < 9; col++) addSlot(new Slot(inventory, col, INV_X + 18 * col, HOTBAR_Y));
    }

    public static int inputSlotsShown(WorksKind kind) {
        return kind == WorksKind.ENGINE_BAY ? 9 : 4;
    }

    public WorksKind kind() { return kind; }
    public int get(int index) { return data.get(index); }
    public int extra() { return (get(WorksBlockEntity.D_EXTRA_HI) << 15) | (get(WorksBlockEntity.D_EXTRA_LO) & 0x7FFF); }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (id == BUTTON_MODE && machine != null && (machine.kind() == WorksKind.ROLLING_MILL || machine.kind() == WorksKind.ENGINE_BAY)) {
            machine.cycleMode();
            return true;
        }
        if (id == BUTTON_STATIC_FIRE && machine != null && machine.kind() == WorksKind.STATIC_FIRE_SITE) {
            machine.startSiteStaticFire();
            return true;
        }
        return false;
    }

    @Override public boolean stillValid(Player player) {
        if (machine == null) return true;
        if (machine.isRemoved()) return false;
        BlockPos p = machine.getBlockPos();
        return player.distanceToSqr(p.getX() + 0.5, p.getY() + 0.5, p.getZ() + 0.5) <= 64.0;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = slots.get(index);
        if (!slot.hasItem()) return ItemStack.EMPTY;
        ItemStack stack = slot.getItem();
        ItemStack copy = stack.copy();
        int machineSlots = slots.size() - 36;
        if (index < machineSlots) {
            if (!moveItemStackTo(stack, machineSlots, slots.size(), true)) return ItemStack.EMPTY;
        } else if (machineSlots == 0 || !moveItemStackTo(stack, 0, machineSlots, false)) {
            return ItemStack.EMPTY;
        }
        if (stack.isEmpty()) slot.set(ItemStack.EMPTY); else slot.setChanged();
        return copy;
    }
}
