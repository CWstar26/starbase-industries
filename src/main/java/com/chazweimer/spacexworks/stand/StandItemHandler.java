package com.chazweimer.spacexworks.stand;

import com.chazweimer.spacexworks.merlin.MerlinData;
import com.chazweimer.spacexworks.registry.ModMerlin;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandlerModifiable;
import org.jetbrains.annotations.NotNull;

/** Hopper view of the stand. Inputs accept items. Only the output slot can be pulled. */
final class StandItemHandler implements IItemHandlerModifiable {
    private final TestStandBlockEntity stand;

    StandItemHandler(TestStandBlockEntity stand) {
        this.stand = stand;
    }

    @Override
    public int getSlots() {
        return stand.getContainerSize();
    }

    @Override
    public @NotNull ItemStack getStackInSlot(int slot) {
        return stand.getItem(slot);
    }

    @Override
    public void setStackInSlot(int slot, @NotNull ItemStack stack) {
        stand.setItem(slot, stack);
    }

    @Override
    public @NotNull ItemStack insertItem(int slot, @NotNull ItemStack stack, boolean simulate) {
        if (stack.isEmpty() || slot == TestStandBlockEntity.SLOT_OUTPUT || !canInsert(slot, stack)) {
            return stack;
        }
        ItemStack existing = stand.getItem(slot);
        if (!existing.isEmpty()) {
            return stack;
        }
        int moved = Math.min(stack.getCount(), getSlotLimit(slot));
        if (!simulate) {
            stand.setItem(slot, stack.copyWithCount(moved));
        }
        return moved >= stack.getCount() ? ItemStack.EMPTY : stack.copyWithCount(stack.getCount() - moved);
    }

    @Override
    public @NotNull ItemStack extractItem(int slot, int amount, boolean simulate) {
        if (slot != TestStandBlockEntity.SLOT_OUTPUT || amount <= 0) {
            return ItemStack.EMPTY;
        }
        ItemStack existing = stand.getItem(slot);
        if (existing.isEmpty()) {
            return ItemStack.EMPTY;
        }
        int taken = Math.min(amount, existing.getCount());
        ItemStack extracted = existing.copyWithCount(taken);
        if (!simulate) {
            existing.shrink(taken);
            if (existing.isEmpty()) {
                stand.setItem(slot, ItemStack.EMPTY);
            }
        }
        return extracted;
    }

    @Override
    public int getSlotLimit(int slot) {
        return slot == TestStandBlockEntity.SLOT_OUTPUT || slot == TestStandBlockEntity.SLOT_ENGINE ? 1 : 64;
    }

    @Override
    public boolean isItemValid(int slot, @NotNull ItemStack stack) {
        return canInsert(slot, stack);
    }

    private static boolean canInsert(int slot, ItemStack stack) {
        if (slot == TestStandBlockEntity.SLOT_ENGINE) {
            return MerlinData.isUntested(stack);
        }
        if (slot == TestStandBlockEntity.SLOT_IGNITER) {
            return stack.is(ModMerlin.TEA_TEB.get());
        }
        return false;
    }
}
