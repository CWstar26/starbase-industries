package com.chazweimer.spacexworks.gigabay;

import com.chazweimer.spacexworks.merlin.MerlinType;
import com.chazweimer.spacexworks.recipe.GigaBayRecipe;
import com.chazweimer.spacexworks.registry.ModFalcon;
import com.chazweimer.spacexworks.registry.ModGigaBay;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.LongTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Containers;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeInput;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemStackHandler;
import org.jetbrains.annotations.Nullable;

public final class GigaBayControllerBlockEntity extends BlockEntity implements net.minecraft.world.MenuProvider {
    public static final int INPUT_SLOTS = 18;
    public static final int OUTPUT_SLOT = INPUT_SLOTS;
    /** Worn engine for a refurbish recipe (Q37). After the output so older saves keep their slot numbers. */
    public static final int REFURBISH_SLOT = INPUT_SLOTS + 1;
    public static final int TOTAL_SLOTS = INPUT_SLOTS + 2;
    public static final int VALIDATE_INTERVAL = 40;
    /** Vehicle item data: Falcon 9 serial number. */
    public static final String SERIAL = "Serial";

    private final ItemStackHandler items = new ItemStackHandler(TOTAL_SLOTS) {
        @Override
        protected void onContentsChanged(int slot) { setChanged(); }
        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            if (slot == REFURBISH_SLOT) return GigaBayRecipe.isRefurbishable(stack);
            if (slot < INPUT_SLOTS) return com.chazweimer.spacexworks.merlin.MerlinData.bayInputAccepts(stack);
            return true;
        }
        @Override
        public int getSlotLimit(int slot) { return slot == REFURBISH_SLOT ? 1 : super.getSlotLimit(slot); }
    };
    private final IItemHandler portItems = new PortItems();
    private final Energy energy = new Energy();
    private boolean formed;
    private final List<BlockPos> ports = new ArrayList<>();
    private int energyStored;
    /** Craft progress as RF spent on the active recipe (throttle lock: progress is never lost while power is short). */
    private int progress;
    /** Active recipe's RF and ticks, cached for the menu's progress arrow. */
    private int activeEnergy, activeTime;
    @Nullable
    private ResourceLocation activeRecipe;

    public GigaBayControllerBlockEntity(BlockPos pos, BlockState state) {
        super(ModGigaBay.CONTROLLER_BE.get(), pos, state);
    }

    public boolean isFormed() { return formed; }
    /** Linked ports (energy, then item, then fluid), as found by the last structure check. */
    public List<BlockPos> ports() { return java.util.Collections.unmodifiableList(ports); }
    public IEnergyStorage energyStorage() { return energy; }
    public IItemHandler portItems() { return portItems; }
    /** GUI view: full access to the inputs; the output slot is take-only in the menu. */
    IItemHandler menuItems() { return items; }

    private final net.minecraft.world.inventory.ContainerData menuData = new net.minecraft.world.inventory.ContainerData() {
        @Override
        public int get(int index) {
            return switch (index) {
                case 0 -> activeRecipe == null ? 0 : GigaBayMath.progressTicks(progress, activeEnergy, activeTime);
                case 1 -> activeRecipe == null ? 0 : activeTime;
                case 2 -> energyStored >>> 16;
                case 3 -> energyStored & 0xFFFF;
                default -> 0;
            };
        }
        @Override public void set(int index, int value) {}
        @Override public int getCount() { return GigaBayMenu.DATA_COUNT; }
    };
    net.minecraft.world.inventory.ContainerData menuData() { return menuData; }

    @Override
    public Component getDisplayName() { return Component.translatable("block.spacexworks.giga_bay_controller"); }

    @Override
    public net.minecraft.world.inventory.AbstractContainerMenu createMenu(int id, net.minecraft.world.entity.player.Inventory inventory,
            net.minecraft.world.entity.player.Player player) {
        return new GigaBayMenu(id, inventory, this);
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, GigaBayControllerBlockEntity bay) {
        if (level.getGameTime() % VALIDATE_INTERVAL == Math.floorMod(pos.asLong(), VALIDATE_INTERVAL)) {
            bay.revalidate();
        }
        if (bay.formed) bay.work();
    }

    public void revalidate() {
        if (level == null || level.isClientSide()) return;
        GigaBayStructure.Result result = GigaBayStructure.find(level, worldPosition);
        List<BlockPos> newPorts = new ArrayList<>();
        if (result != null) {
            newPorts.addAll(result.energyPorts());
            newPorts.addAll(result.itemPorts());
            newPorts.addAll(result.fluidPorts());
        }
        boolean nowFormed = result != null;
        if (nowFormed == formed && newPorts.equals(ports)) return;
        for (BlockPos old : ports) {
            if (!newPorts.contains(old) && level.getBlockEntity(old) instanceof GigaBayPortBlockEntity port) port.link(null);
        }
        for (BlockPos p : newPorts) {
            if (level.getBlockEntity(p) instanceof GigaBayPortBlockEntity port) port.link(worldPosition);
        }
        ports.clear();
        ports.addAll(newPorts);
        formed = nowFormed;
        if (!formed) progress = 0;
        BlockState state = getBlockState();
        if (state.hasProperty(GigaBayControllerBlock.FORMED) && state.getValue(GigaBayControllerBlock.FORMED) != formed) {
            level.setBlockAndUpdate(worldPosition, state.setValue(GigaBayControllerBlock.FORMED, formed));
        }
        setChanged();
    }

    private RecipeInput input() {
        return new GigaBayRecipe.BayInput() {
            @Override
            public ItemStack getItem(int index) { return items.getStackInSlot(index); }
            @Override
            public int size() { return INPUT_SLOTS; }
            @Override
            public ItemStack refurbishEngine() { return items.getStackInSlot(REFURBISH_SLOT); }
        };
    }

    private Optional<RecipeHolder<GigaBayRecipe>> findRecipe() {
        // Several recipes can match (e.g. reusable and expendable Falcon): the one with the most ingredients wins.
        java.util.List<RecipeHolder<GigaBayRecipe>> matches =
                level.getRecipeManager().getRecipesFor(ModGigaBay.GIGA_BAY_TYPE.get(), input(), level);
        int[] weights = new int[matches.size()];
        for (int i = 0; i < weights.length; i++) {
            weights[i] = matches.get(i).value().ingredientWeight();
        }
        int best = GigaBayMath.mostIngredients(weights);
        return best < 0 ? Optional.empty() : Optional.of(matches.get(best));
    }

    /** Fixed bay buffer (Chaz direction #2). */
    private int capacity() { return GigaBayMath.BUFFER_CAPACITY; }

    private void work() {
        Optional<RecipeHolder<GigaBayRecipe>> found = findRecipe();
        if (found.isEmpty() || !items.getStackInSlot(OUTPUT_SLOT).isEmpty()) {
            if (progress != 0 || activeRecipe != null) { progress = 0; activeRecipe = null; setChanged(); }
            return;
        }
        RecipeHolder<GigaBayRecipe> holder = found.get();
        if (!holder.id().equals(activeRecipe)) { activeRecipe = holder.id(); progress = 0; }
        GigaBayRecipe recipe = holder.value();
        activeEnergy = recipe.energy();
        activeTime = recipe.time();
        // Throttle (Chaz lock, replaces pause-when-short): take what is there, up to the full-power rate.
        int take = GigaBayMath.throttleTake(energyStored, recipe.energy(), recipe.time(), progress);
        if (take <= 0 && progress < recipe.energy()) return;
        energyStored -= take;
        progress += take;
        if (progress >= recipe.energy()) {
            finish(recipe);
            progress = 0;
            activeRecipe = null;
        }
        setChanged();
    }


    private void finish(GigaBayRecipe recipe) {
        if (recipe.refurbish().isPresent()) {
            finishRefurbish(recipe);
            return;
        }
        List<ItemStack> seaLevel = takeMerlins(MerlinType.SEA_LEVEL, recipe.merlins().seaLevel());
        List<ItemStack> mvac = takeMerlins(MerlinType.MVAC, recipe.merlins().mvac());
        ItemStack fairing = ItemStack.EMPTY, fins = ItemStack.EMPTY, legs = ItemStack.EMPTY;
        for (GigaBayRecipe.CountedIngredient counted : recipe.ingredients()) {
            int left = counted.count();
            for (int i = 0; i < INPUT_SLOTS && left > 0; i++) {
                ItemStack stack = items.getStackInSlot(i);
                if (!stack.isEmpty() && counted.ingredient().test(stack)) {
                    int take = Math.min(left, stack.getCount());
                    ItemStack got = items.extractItem(i, take, false);
                    left -= take;
                    if (got.is(ModFalcon.FINS.get())) fins = merge(fins, got);
                    else if (got.is(ModFalcon.LEGS.get())) legs = merge(legs, got);
                    else if (got.is(ModFalcon.FAIRING.get())) fairing = merge(fairing, got);
                }
            }
        }
        ItemStack result = recipe.result().copy();
        // Lock 6: engine history travels with the vehicle; slots 0-8 sea-level, slot 9 MVac.
        List<ItemStack> engines = new ArrayList<>();
        for (int i = 0; i < 9; i++) engines.add(i < seaLevel.size() ? seaLevel.get(i) : ItemStack.EMPTY);
        engines.add(mvac.isEmpty() ? ItemStack.EMPTY : mvac.get(0));
        // The vehicle is delivered complete: fairing slot 10, fins slot 11, legs slot 12.
        engines.add(fairing);
        engines.add(fins);
        engines.add(legs);
        result.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(engines));
        String serial = GigaBaySerials.nextSerial((ServerLevel) level);
        CompoundTag tag = new CompoundTag();
        tag.putString(SERIAL, serial);
        result.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
        items.setStackInSlot(OUTPUT_SLOT, result);
    }

    /** Refurbish recipe: consume the listed inputs and the worn engine; the output is that engine, re-rolled. */
    private void finishRefurbish(GigaBayRecipe recipe) {
        takeMerlins(MerlinType.SEA_LEVEL, recipe.merlins().seaLevel());
        takeMerlins(MerlinType.MVAC, recipe.merlins().mvac());
        for (GigaBayRecipe.CountedIngredient counted : recipe.ingredients()) {
            int left = counted.count();
            for (int i = 0; i < INPUT_SLOTS && left > 0; i++) {
                ItemStack stack = items.getStackInSlot(i);
                if (!stack.isEmpty() && counted.ingredient().test(stack)) {
                    int take = Math.min(left, stack.getCount());
                    items.extractItem(i, take, false);
                    left -= take;
                }
            }
        }
        ItemStack worn = items.extractItem(REFURBISH_SLOT, 1, false);
        items.setStackInSlot(OUTPUT_SLOT, GigaBayRecipe.refurbished(worn, level.random::nextInt));
    }

    private static ItemStack merge(ItemStack into, ItemStack add) {
        if (into.isEmpty()) return add.copy();
        into.grow(add.getCount());
        return into;
    }

    private List<ItemStack> takeMerlins(MerlinType type, int count) {
        List<ItemStack> taken = new ArrayList<>();
        for (int i = 0; i < INPUT_SLOTS && taken.size() < count; i++) {
            ItemStack stack = items.getStackInSlot(i);
            while (taken.size() < count && GigaBayRecipe.isTestPassed(stack, type) && !stack.isEmpty()) {
                taken.add(items.extractItem(i, 1, false));
                stack = items.getStackInSlot(i);
            }
        }
        return taken;
    }

    /** TEST SHORTCUT (dev command only): insert stacks into input slots; optionally fill the buffer. */
    public int devStock(List<ItemStack> stacks, boolean fillEnergy) {
        int left = 0;
        for (ItemStack stack : stacks) {
            ItemStack rest = stack;
            for (int i = 0; i < INPUT_SLOTS && !rest.isEmpty(); i++) rest = items.insertItem(i, rest, false);
            if (!rest.isEmpty()) left++;
        }
        if (fillEnergy) energyStored = Math.max(energyStored, capacity());
        setChanged();
        return left;
    }

    /** Approved: empty-hand pickup. Removes and returns the finished vehicle (components intact), or EMPTY. */
    public ItemStack takeOutput() {
        ItemStack out = items.getStackInSlot(OUTPUT_SLOT);
        if (out.isEmpty()) return ItemStack.EMPTY;
        items.setStackInSlot(OUTPUT_SLOT, ItemStack.EMPTY);
        setChanged();
        return out;
    }

    public Component statusMessage() {
        int cap = capacity();
        if (!formed) {
            return Component.translatable("message.spacexworks.giga_bay.not_formed");
        }
        Optional<RecipeHolder<GigaBayRecipe>> found = findRecipe();
        int energy = found.map(h -> h.value().energy()).orElse(0);
        int percent = energy <= 0 || !found.get().id().equals(activeRecipe) ? 0 : (int) ((long) progress * 100 / energy);
        return Component.translatable("message.spacexworks.giga_bay.formed", percent, energyStored, cap,
                Component.translatable(!items.getStackInSlot(OUTPUT_SLOT).isEmpty() ? "message.spacexworks.giga_bay.output_full"
                        : found.isPresent() ? "message.spacexworks.giga_bay.ready"
                        : "message.spacexworks.giga_bay.missing"));
    }

    public void dropContents() {
        if (level == null) return;
        for (int i = 0; i < items.getSlots(); i++) {
            Containers.dropItemStack(level, worldPosition.getX(), worldPosition.getY(), worldPosition.getZ(), items.getStackInSlot(i));
            items.setStackInSlot(i, ItemStack.EMPTY);
        }
        for (BlockPos p : ports) {
            if (level.getBlockEntity(p) instanceof GigaBayPortBlockEntity port) port.link(null);
        }
        ports.clear();
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.put("Items", items.serializeNBT(registries));
        tag.putBoolean("Formed", formed);
        tag.putInt("Energy", energyStored);
        tag.putInt("Spent", progress);
        if (activeRecipe != null) tag.putString("Recipe", activeRecipe.toString());
        ListTag list = new ListTag();
        ports.forEach(p -> list.add(LongTag.valueOf(p.asLong())));
        tag.put("Ports", list);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        items.deserializeNBT(registries, tag.getCompound("Items"));
        if (items.getSlots() < TOTAL_SLOTS) {
            // Older saves stored 19 slots; deserialize resized the handler. Grow it back, keeping the contents.
            List<ItemStack> old = new ArrayList<>();
            for (int i = 0; i < items.getSlots(); i++) old.add(items.getStackInSlot(i));
            items.setSize(TOTAL_SLOTS);
            for (int i = 0; i < old.size(); i++) items.setStackInSlot(i, old.get(i));
        }
        formed = tag.getBoolean("Formed");
        energyStored = tag.getInt("Energy");
        // "Spent" is RF; pre-throttle saves stored ticks in "Progress" (1 tick = 2,500 RF at the only recipe's rate).
        progress = tag.contains("Spent") ? tag.getInt("Spent") : tag.getInt("Progress") * GigaBayMath.fullRate(3_000_000, 1_200);
        activeRecipe = tag.contains("Recipe") ? ResourceLocation.tryParse(tag.getString("Recipe")) : null;
        ports.clear();
        ListTag list = tag.getList("Ports", Tag.TAG_LONG);
        for (Tag t : list) ports.add(BlockPos.of(((LongTag) t).getAsLong()));
    }

    private final class Energy implements IEnergyStorage {
        @Override
        public int receiveEnergy(int max, boolean simulate) {
            int accepted = Math.max(0, Math.min(max, capacity() - energyStored));
            if (!simulate && accepted > 0) { energyStored += accepted; setChanged(); }
            return accepted;
        }
        @Override public int extractEnergy(int max, boolean simulate) { return 0; }
        @Override public int getEnergyStored() { return energyStored; }
        @Override public int getMaxEnergyStored() { return capacity(); }
        @Override public boolean canExtract() { return false; }
        @Override public boolean canReceive() { return true; }
    }

    /**
     * True when a port insert should steer this stack to the refurbish slot: a worn engine (one that has flown) while
     * the slot is empty. Hoppers and pipes fill the first slot that accepts, so the input slots decline it then.
     * Test-passed engines that have never flown (flight count 0) always go to the input slots.
     */
    private boolean steerToRefurbish(ItemStack stack) {
        return GigaBayMath.steerToRefurbish(GigaBayRecipe.isRefurbishable(stack),
                com.chazweimer.spacexworks.merlin.MerlinData.flightCount(stack), items.getStackInSlot(REFURBISH_SLOT).isEmpty());
    }

    /** Port view: input and refurbish slots accept inserts only; the output slot allows extraction only. */
    private final class PortItems implements IItemHandler {
        @Override public int getSlots() { return items.getSlots(); }
        @Override public ItemStack getStackInSlot(int slot) { return items.getStackInSlot(slot); }
        @Override
        public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
            if (!isItemValid(slot, stack)) return stack;
            return items.insertItem(slot, stack, simulate);
        }
        @Override
        public ItemStack extractItem(int slot, int amount, boolean simulate) {
            return slot == OUTPUT_SLOT ? items.extractItem(slot, amount, simulate) : ItemStack.EMPTY;
        }
        @Override public int getSlotLimit(int slot) { return items.getSlotLimit(slot); }
        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            if (slot == OUTPUT_SLOT) return false;
            if (slot == REFURBISH_SLOT) return items.isItemValid(slot, stack);
            return !steerToRefurbish(stack);
        }
    }
}
