package com.chazweimer.spacexworks.stand;

import com.chazweimer.spacexworks.registry.ModMerlin;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

public class TestStandControllerBlockEntity extends BlockEntity implements MenuProvider {
    public static final int DATA_COUNT = 9;
    public static final int D_LINK = 0;       // 0 not linked, 1 linked, 2 linked + engine loaded
    public static final int D_PRESET = 1;     // -1 custom, else Preset ordinal
    public static final int D_SECONDS = 2;
    public static final int D_THROTTLE_START = 3;
    public static final int D_THROTTLE_END = 4;
    public static final int D_ELAPSED = 5;    // ticks
    public static final int D_STATUS = 6;
    public static final int D_RESULT = 7;     // efficiency after a passed test
    public static final int D_THROTTLE_NOW = 8;

    public static final int STATUS_IDLE = ControllerStatus.STATUS_IDLE;
    public static final int STATUS_RUNNING = ControllerStatus.STATUS_RUNNING;
    public static final int STATUS_PASSED = ControllerStatus.STATUS_PASSED;
    public static final int STATUS_SHORT = ControllerStatus.STATUS_SHORT;
    public static final int STATUS_LOST = ControllerStatus.STATUS_LOST;
    public static final int STATUS_NOT_LINKED = ControllerStatus.STATUS_NOT_LINKED;
    public static final int STATUS_NO_ENGINE = ControllerStatus.STATUS_NO_ENGINE;
    public static final int STATUS_NO_CARTRIDGE = ControllerStatus.STATUS_NO_CARTRIDGE;
    public static final int STATUS_OUTPUT_FULL = ControllerStatus.STATUS_OUTPUT_FULL;
    public static final int STATUS_ABORTED = ControllerStatus.STATUS_ABORTED;
    public static final int STATUS_NO_PROPELLANT = ControllerStatus.STATUS_NO_PROPELLANT;
    public static final int STATUS_SHORT_TESTED = ControllerStatus.STATUS_SHORT_TESTED;

    @Nullable
    protected BlockPos linkedStand;
    protected final SimpleContainer slots = new SimpleContainer(1) {
        @Override
        public boolean canPlaceItem(int slot, ItemStack stack) {
            return stack.is(ModMerlin.TEA_TEB.get());
        }

        @Override
        public int getMaxStackSize() {
            return 1;
        }

        @Override
        public void setChanged() {
            super.setChanged();
            TestStandControllerBlockEntity.this.setChanged();
        }
    };
    protected int preset = TestProgram.Preset.ACCEPTANCE.ordinal();
    protected int seconds = TestProgram.Preset.ACCEPTANCE.seconds;
    protected int throttleStart = TestProgram.Preset.ACCEPTANCE.throttleStart;
    protected int throttleEnd = TestProgram.Preset.ACCEPTANCE.throttleEnd;
    protected int elapsed;
    protected int status = STATUS_IDLE;
    protected int result;
    /** Propellant drawn so far by the running test, mB. */
    protected int drawn;

    private final ContainerData data = new ContainerData() {
        @Override
        public int get(int index) {
            return switch (index) {
                case D_LINK -> linkState();
                case D_PRESET -> preset;
                case D_SECONDS -> seconds;
                case D_THROTTLE_START -> throttleStart;
                case D_THROTTLE_END -> throttleEnd;
                case D_ELAPSED -> elapsed;
                case D_STATUS -> status;
                case D_RESULT -> result;
                case D_THROTTLE_NOW -> TestProgram.throttleAt(seconds, throttleStart, throttleEnd, elapsed);
                default -> 0;
            };
        }

        @Override
        public void set(int index, int value) {}

        @Override
        public int getCount() {
            return DATA_COUNT;
        }
    };

    public TestStandControllerBlockEntity(BlockPos pos, BlockState state) {
        super(ModMerlin.TEST_STAND_CONTROLLER_BE.get(), pos, state);
    }

    public void link(@Nullable BlockPos stand) {
        linkedStand = stand == null ? null : stand.immutable();
        setChanged();
    }

    @Nullable
    public BlockPos linkedStandPos() {
        return linkedStand;
    }

    /** The linked stand, or null when unlinked or the stand is gone ("Not linked"). */
    @Nullable
    public TestStandBlockEntity stand() {
        if (level == null || linkedStand == null || !level.isLoaded(linkedStand)) {
            return null;
        }
        return level.getBlockEntity(linkedStand) instanceof TestStandBlockEntity stand ? stand : null;
    }

    protected int linkState() {
        TestStandBlockEntity stand = stand();
        if (stand == null) {
            return 0;
        }
        return stand.hasEngine() ? 2 : 1;
    }

    public SimpleContainer slots() {
        return slots;
    }

    public boolean running() {
        return status == STATUS_RUNNING;
    }

    public void selectPreset(TestProgram.Preset p) {
        if (running()) {
            return;
        }
        preset = p.ordinal();
        seconds = p.seconds;
        throttleStart = p.throttleStart;
        throttleEnd = p.throttleEnd;
        setChanged();
    }

    public void setCustomDuration(int value) {
        if (running()) {
            return;
        }
        preset = -1;
        seconds = TestProgram.clampDuration(value);
        throttleStart = throttleEnd;
        setChanged();
    }

    public void setCustomThrottle(int value) {
        if (running()) {
            return;
        }
        preset = -1;
        throttleStart = throttleEnd = TestProgram.clampThrottle(value);
        setChanged();
    }

    /** TEST SHORTCUT: test clock multiplier, set only by /spacexworks_test controllerspeed (op level 2). */
    protected int speed = 1;

    public void setSpeed(int scale) {
        speed = Math.max(1, Math.min(120, scale));
        setChanged();
    }

    public int speed() {
        return speed;
    }

    public void start(Player player) {
        if (running() || level == null || level.isClientSide()) {
            return;
        }
        TestStandBlockEntity stand = stand();
        status = startCheck(stand != null, stand != null && stand.hasEngine(), slots.getItem(0).is(ModMerlin.TEA_TEB.get()),
                stand != null && stand.outputEmpty(), seconds);
        if (status == STATUS_RUNNING && !stand.hasPropellant(TestProgram.propellantFor(seconds, throttleStart, throttleEnd))) {
            status = STATUS_NO_PROPELLANT; // the full LOX and RP-1 share of the whole test must be available
        }
        if (status == STATUS_RUNNING) {
            slots.removeItem(0, 1); // one TEA-TEB per test
            elapsed = 0;
            result = 0;
            drawn = 0;
        }
        setChanged();
    }

    public static int startCheck(boolean linked, boolean engine, boolean cartridge, boolean outputEmpty, int seconds) {
        return ControllerStatus.startCheck(linked, engine, cartridge, outputEmpty, seconds);
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, TestStandControllerBlockEntity controller) {
        controller.tickServer();
    }

    protected void tickServer() {
        if (!running()) {
            return;
        }
        TestStandBlockEntity stand = stand();
        if (stand == null || !stand.hasEngine()) {
            status = STATUS_ABORTED;
            setChanged();
            return;
        }
        stand.holdForController(TestProgram.throttleAt(seconds, throttleStart, throttleEnd, elapsed));
        elapsed = Math.min(seconds * 20, elapsed + speed);
        int target = TestProgram.propellantDrawnBy(seconds, throttleStart, throttleEnd, elapsed);
        if (target > drawn) {
            PropellantDraw step = PropellantDraw.step(drawn, target);
            if (!stand.drainPropellant(step.lox, step.rp1)) {
                status = STATUS_NO_PROPELLANT; // fallback: a tank ran dry mid-test (the start check should prevent this)
                setChanged();
                return;
            }
            drawn = target;
        }
        if (elapsed >= seconds * 20) {
            if (TestProgram.appliesRoll(seconds)) {
                result = stand.resolveControllerTest();
                status = result < 0 ? STATUS_LOST : STATUS_PASSED;
            } else {
                // Short test: no roll, no explosion, efficiency untouched; report the engine's real condition.
                int efficiency = stand.testedEngineEfficiency();
                status = ControllerStatus.shortTestStatus(efficiency >= 0);
                result = Math.max(0, efficiency);
            }
        }
        setChanged();
    }

    public boolean stillValid(Player player) {
        if (level == null || level.getBlockEntity(worldPosition) != this) {
            return false;
        }
        return player.distanceToSqr(worldPosition.getX() + 0.5D, worldPosition.getY() + 0.5D, worldPosition.getZ() + 0.5D) <= 64.0D;
    }

    public void dropContents(Level level, BlockPos pos) {
        ItemStack stack = slots.removeItemNoUpdate(0);
        if (!stack.isEmpty()) {
            net.minecraft.world.level.block.Block.popResource(level, pos, stack);
        }
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("block.spacexworks.test_stand_controller");
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) {
        return new TestStandControllerMenu(id, inventory, this, slots, data);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (linkedStand != null) {
            tag.putLong(TestStandControllerItem.LINK_KEY, linkedStand.asLong());
        }
        tag.put("Slots", slots.createTag(registries));
        tag.putInt("Preset", preset);
        tag.putInt("Seconds", seconds);
        tag.putInt("ThrottleStart", throttleStart);
        tag.putInt("ThrottleEnd", throttleEnd);
        tag.putInt("Elapsed", elapsed);
        tag.putInt("Status", status);
        tag.putInt("Result", result);
        tag.putInt("Drawn", drawn);
        tag.putInt("Speed", speed);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        linkedStand = tag.contains(TestStandControllerItem.LINK_KEY) ? BlockPos.of(tag.getLong(TestStandControllerItem.LINK_KEY)) : null;
        if (tag.contains("Slots")) {
            slots.fromTag(tag.getList("Slots", 10), registries);
        }
        if (tag.contains("Seconds")) {
            preset = tag.getInt("Preset");
            seconds = TestProgram.clampDuration(tag.getInt("Seconds"));
            throttleStart = TestProgram.clampThrottle(tag.getInt("ThrottleStart"));
            throttleEnd = TestProgram.clampThrottle(tag.getInt("ThrottleEnd"));
        }
        elapsed = tag.getInt("Elapsed");
        status = tag.getInt("Status");
        result = tag.getInt("Result");
        drawn = tag.getInt("Drawn");
        speed = tag.contains("Speed") ? Math.max(1, tag.getInt("Speed")) : 1;
    }
}
