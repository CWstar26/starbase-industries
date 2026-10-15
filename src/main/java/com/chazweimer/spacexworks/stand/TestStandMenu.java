package com.chazweimer.spacexworks.stand;

import com.chazweimer.spacexworks.registry.ModMerlin;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

public final class TestStandMenu extends AbstractContainerMenu {
    private final TestStandBlockEntity stand;
    private int progress;
    private int loxAmount;
    private int rp1Amount;
    private int lastStatus;
    private int lastEfficiency;

    public TestStandMenu(int id, Inventory inventory, TestStandBlockEntity stand) {
        super(ModMerlin.TEST_STAND_MENU.get(), id);
        this.stand = stand;
        addSlot(new Slot(stand, TestStandBlockEntity.SLOT_ENGINE, 56, 17) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return TestStandBlockEntity.acceptsEngine(stack);
            }
        });
        addSlot(new Slot(stand, TestStandBlockEntity.SLOT_IGNITER, 56, 53) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return stack.is(ModMerlin.TEA_TEB.get());
            }
        });
        addSlot(new Slot(stand, TestStandBlockEntity.SLOT_OUTPUT, 116, 35) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return false;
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
        addDataSlots(new ContainerData() {
            @Override
            public int get(int index) {
                return switch (index) {
                    case 0 -> stand.progress();
                    case 1 -> stand.loxAmount();
                    case 2 -> stand.rp1Amount();
                    case 3 -> stand.lastStatus();
                    default -> stand.lastEfficiency();
                };
            }

            @Override
            public void set(int index, int value) {
                if (index == 0) {
                    progress = value;
                } else if (index == 1) {
                    loxAmount = value;
                } else if (index == 2) {
                    rp1Amount = value;
                } else if (index == 3) {
                    lastStatus = value;
                } else if (index == 4) {
                    lastEfficiency = value;
                }
            }

            @Override
            public int getCount() {
                return 5;
            }
        });
    }

    public static TestStandMenu fromNetwork(int id, Inventory inventory, RegistryFriendlyByteBuf buf) {
        if (inventory.player.level().getBlockEntity(buf.readBlockPos()) instanceof TestStandBlockEntity stand) {
            return new TestStandMenu(id, inventory, stand);
        }
        throw new IllegalStateException("Merlin test stand is not loaded");
    }

    public int progress() {
        return progress;
    }

    public int loxAmount() {
        return loxAmount;
    }

    public int rp1Amount() {
        return rp1Amount;
    }

    /** Last standalone short-test health report: ControllerStatus code (0 none) and efficiency for a tested engine. */
    public int lastStatus() {
        return lastStatus;
    }

    public int lastEfficiency() {
        return lastEfficiency;
    }

    /** B1 side-config window: cycles one face of this stand. */
    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (stand != null && com.chazweimer.spacexworks.sideconfig.SideConfig.buttonTarget(id) == 0) {
            com.chazweimer.spacexworks.sideconfig.SideConfigHost.cycle(stand, stand.sideConfig(),
                    com.chazweimer.spacexworks.sideconfig.SideConfig.buttonFace(id));
            return true;
        }
        return false;
    }

    @Override
    public boolean stillValid(Player player) {
        return stand != null && stand.stillValid(player);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = slots.get(index);
        if (!slot.hasItem()) {
            return ItemStack.EMPTY;
        }
        ItemStack stack = slot.getItem();
        ItemStack copy = stack.copy();
        if (index < 3) {
            if (!moveItemStackTo(stack, 3, slots.size(), true)) {
                return ItemStack.EMPTY;
            }
        } else if (TestStandBlockEntity.acceptsEngine(stack)) {
            if (!moveItemStackTo(stack, TestStandBlockEntity.SLOT_ENGINE, TestStandBlockEntity.SLOT_ENGINE + 1, false)) {
                return ItemStack.EMPTY;
            }
        } else if (stack.is(ModMerlin.TEA_TEB.get())) {
            if (!moveItemStackTo(stack, TestStandBlockEntity.SLOT_IGNITER, TestStandBlockEntity.SLOT_IGNITER + 1, false)) {
                return ItemStack.EMPTY;
            }
        } else if (index < 30) {
            if (!moveItemStackTo(stack, 30, 39, false)) {
                return ItemStack.EMPTY;
            }
        } else if (!moveItemStackTo(stack, 3, 30, false)) {
            return ItemStack.EMPTY;
        }
        if (stack.isEmpty()) {
            slot.set(ItemStack.EMPTY);
        } else {
            slot.setChanged();
        }
        return copy;
    }

    @Nullable
    public TestStandBlockEntity stand() {
        return stand;
    }
}
