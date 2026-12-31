package com.chazweimer.spacexworks.falcon;

import com.chazweimer.spacexworks.merlin.MerlinData;
import com.chazweimer.spacexworks.merlin.MerlinType;
import com.chazweimer.spacexworks.merlin.MerlinWear;
import com.chazweimer.spacexworks.propellant.PropellantTier;
import com.chazweimer.spacexworks.registry.ModFalcon;
import com.chazweimer.spacexworks.registry.ModGigaBay;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.phys.AABB;
import com.chazweimer.spacexworks.registry.ModMerlin;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

public final class LaunchConsoleBlockEntity extends BlockEntity implements MenuProvider {
    public static final int COUNTDOWN_TICKS = 200;
    public static final int DATA_COUNT = 34;
    public static final int PHASE_ASCENT = 0;
    public static final int PHASE_OFFSCREEN = 1;
    public static final int PHASE_LANDING = 2;

    private boolean toggle;
    private boolean wasPowered;
    private boolean booted;
    private boolean lastMated;
    private boolean lastUmbilical;
    private boolean lastFueled;
    private int countdown;
    private boolean record;
    /** Set by a pad abort so the console shows "Scrubbed (pad abort)" instead of the ended flight clock. */
    private boolean scrubbed;
    private boolean flightOpen;
    private int grace;
    private int ascentId = -1;
    /** Persistent id of the visible ascent or landing entity (runtime ids change on reload). */
    @Nullable
    private java.util.UUID flightEntity;
    private int phase;
    /** Flight clock in ticks since liftoff (scaled by timeScale off-screen). */
    private long flightTicks;
    /** Game time when the clock last advanced; the gap is caught up after the chunk was unloaded. */
    private long lastGameTime;
    /** Milestones already announced (FlightTimeline.Milestone ordinal count). */
    private int milestones;
    /** TEST SHORTCUT: off-screen clock multiplier, set only by /spacexworks_test timeline (op level 2). */
    private int timeScale = 1;
    private int altitude;
    private int velocity;
    private int savedLox;
    private int savedRp1;
    @Nullable
    private PropellantTier savedLoxTier;
    @Nullable
    private PropellantTier savedRp1Tier;
    private boolean fairing;
    /** Payload item was in the fairing slot at liftoff. */
    private boolean payload;
    private boolean fins;
    private boolean legs;
    private int remaining = -1;
    private int reasons;
    private int recovery;
    private int orbit;
    @Nullable
    /** Assigned landing zone (wrench only; earlier hand-click assignments in saves are kept); validated on use. */
    private final ConsoleLink.Link landingZone = new ConsoleLink.Link();
    @Nullable
    private BlockPos padPos;
    private final MountedEngine[] engines = newEngines();
    /** Idea 1: booster serial and landed-flight count carried through the flight. */
    private String boosterSerial = "";
    /** Idea 6: ticks the rocket has been held on the pad since ignition; -1 when not holding. */
    private int heldTicks = -1;
    private int boosterFlights;
    /** Snapshot of FalconVehicleBlockEntity#isExpendable at launch: no landing burn, no booster returned. */
    private boolean expendable;
    /** Static fire progress in ticks; -1 when not running. Not a flight. */
    private int staticFireTicks = -1;
    /** Last scrub came from a static fire (console wording). */
    private boolean staticFireScrub;
    public static final int SLOT_PATCH = 0;
    public static final int SLOT_TEA_TEB = 1;
    /** Console item slots: mission patch (mission_patch only) and the TEA-TEB cartridge. */
    private final net.minecraft.world.SimpleContainer slots = new net.minecraft.world.SimpleContainer(2) {
        @Override
        public int getMaxStackSize() {
            return 1;
        }

        @Override
        public boolean canPlaceItem(int slot, ItemStack stack) {
            if (slot == SLOT_PATCH) {
                return stack.is(com.chazweimer.spacexworks.registry.ModMerlin.MISSION_PATCH.get());
            }
            return slot != SLOT_TEA_TEB || stack.is(com.chazweimer.spacexworks.registry.ModMerlin.TEA_TEB.get());
        }

        @Override
        public void setChanged() {
            super.setChanged();
            LaunchConsoleBlockEntity.this.setChanged();
        }
    };

    public net.minecraft.world.SimpleContainer slots() {
        return slots;
    }

    public boolean cartridgeLoaded() {
        return slots.getItem(SLOT_TEA_TEB).is(com.chazweimer.spacexworks.registry.ModMerlin.TEA_TEB.get());
    }

    public void dropContents(Level level, BlockPos pos) {
        net.minecraft.world.Containers.dropContents(level, pos, slots);
    }

    public MenuProvider slotsProvider() {
        LaunchConsoleBlockEntity self = this;
        return new MenuProvider() {
            @Override
            public Component getDisplayName() {
                return Component.translatable("block.spacexworks.launch_console");
            }

            @Override
            public AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) {
                return new LaunchConsoleSlotsMenu(id, inventory, self);
            }
        };
    }

    public LaunchConsoleBlockEntity(BlockPos pos, BlockState state) {
        super(ModFalcon.CONSOLE_BE.get(), pos, state);
    }

    // ---- Phase 2 fueling sequence (tank farm -> pumps -> cryo pipes -> strongback) ----
    private final com.chazweimer.spacexworks.fueling.ConsoleFueling fueling =
            new com.chazweimer.spacexworks.fueling.ConsoleFueling(this);

    public com.chazweimer.spacexworks.fueling.ConsoleFueling fueling() {
        return fueling;
    }

    public void fuelingChanged() {
        setChanged();
    }

    /** Phase 2: strongback ports accept pipe fills only during the propellant load step. */
    public boolean farmLoadOpen() {
        return fueling.step() == com.chazweimer.spacexworks.fueling.FuelingSequence.Step.LOAD;
    }

    public String fuelingSerial() {
        FalconVehicleBlockEntity v = vehicle();
        return v != null && !v.serial().isEmpty() ? v.serial() : boosterSerial;
    }

    @Nullable
    public BlockPos fuelingBase() {
        return linkedBase();
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, LaunchConsoleBlockEntity console) {
        if (!console.partsChecked) {
            // Pre-2x2 worlds: a lone single-block console forms its three part cells once, if there is room.
            console.partsChecked = true;
            LaunchConsoleBlock.formPartsIfMissing(level, pos, state);
        }
        console.tickServer();
        if (level instanceof ServerLevel fuelingLevel) {
            StrongbackBlockEntity sb = console.strongback();
            console.fueling.tick(fuelingLevel, sb == null ? null : console.linkedBase(), console.vehicle(), console.countdown > 0);
        }
    }

    /** Not saved: re-checked once per load, so an old console that had no room forms its parts once the space is cleared. */
    private boolean partsChecked;

    /** The two bottom cells of the 2x2 console: the main cell and the one to its right (seen from the front). */
    private BlockPos[] bottomCells() {
        BlockState state = getBlockState();
        if (!(state.getBlock() instanceof LaunchConsoleBlock)) {
            return new BlockPos[] {worldPosition};
        }
        return new BlockPos[] {worldPosition,
                LaunchConsoleBlock.cellPos(worldPosition, state.getValue(LaunchConsoleBlock.FACING), ConsolePart.RIGHT)};
    }

    /** Redstone into either bottom cell counts as the console's signal. */
    private boolean redstonePowered() {
        if (level == null) return false;
        for (BlockPos cell : bottomCells()) {
            if (level.hasNeighborSignal(cell)) return true;
        }
        return false;
    }

    public boolean umbilicalsConnected() {
        return toggle || redstonePowered();
    }

    /** Assigns the landing zone at {@code pos}; re-assigning replaces the old one. */
    public void setLandingZone(BlockPos pos) {
        landingZone.set(pos.getX(), pos.getY(), pos.getZ());
        setChanged();
    }

    /**
     * The assigned landing zone, or null (auto). Validated on every lookup: a loaded position that is no longer a
     * landing zone block clears it; an unloaded one keeps it (not loaded here, so the GUI tick never loads chunks).
     */
    @Nullable
    public BlockPos assignedLandingZone() {
        if (level == null || !landingZone.present()) {
            return null;
        }
        BlockPos pos = new BlockPos(landingZone.x(), landingZone.y(), landingZone.z());
        if (level.isClientSide) {
            return pos;
        }
        boolean loaded = level.isLoaded(pos);
        boolean zone = loaded && level.getBlockState(pos).is(ModFalcon.LANDING_ZONE_BLOCK.get());
        if (!landingZone.check(loaded, zone) && loaded) {
            setChanged(); // broken landing zone: assignment cleared
            return null;
        }
        return pos;
    }

    /** @param speedBlocksPerSecond real climb speed, blocks/second (rounded). */
    public void noteTelemetry(int altitudeBlocks, int speedBlocksPerSecond) {
        if (!flightOpen) {
            return;
        }
        altitude = altitudeBlocks;
        velocity = speedBlocksPerSecond;
        setChanged();
    }

    public void toggleUmbilicals() {
        toggle = !toggle;
        if (countdown > 0 && !umbilicalsConnected()) {
            countdown = 0;
        }
        setChanged();
    }

    public void requestCountdown() {
        // Phase 2: before fueling is complete, the countdown button starts (or resumes) the fueling sequence instead.
        if (countdown == 0 && !record && !flightOpen && !fueling.ready() && level instanceof ServerLevel server) {
            StrongbackBlockEntity fsb = strongback();
            String msg = fueling.start(server, fsb == null ? null : linkedBase(), vehicle());
            FalconMessages.chat(server, worldPosition, Component.literal(msg));
            return;
        }
        if (countdown == 0 && !record && !flightOpen && level instanceof ServerLevel server) {
            FalconVehicleBlockEntity v = vehicle();
            if (v != null && v.enginesMounted() && !cartridgeLoaded()) {
                FalconMessages.actionBar(server, worldPosition, FalconMessages.NO_CARTRIDGE);
            } else if (!weatherGo(v == null ? null : v.getBlockPos())) {
                FalconMessages.actionBar(server, worldPosition, FalconMessages.WEATHER_NO_GO);
            }
        }
        if (canStart()) {
            StrongbackBlockEntity sb = strongback();
            if (sb == null || !LaunchPower.enough(sb.energy())) {
                if (level instanceof ServerLevel server) {
                    refuseNoPower(server, sb);
                }
                return;
            }
            countdown = COUNTDOWN_TICKS;
            if (level instanceof ServerLevel server) {
                FalconMessages.actionBar(server, worldPosition, FalconMessages.COUNTDOWN_STARTED);
            }
            setChanged();
        }
    }

    private void refuseNoPower(ServerLevel server, @Nullable StrongbackBlockEntity sb) {
        Component message = Component.translatable(LaunchPower.REFUSED, LaunchPower.format(LaunchPower.COST_RF),
                LaunchPower.format(sb == null ? 0 : sb.energy())).withStyle(net.minecraft.ChatFormatting.RED);
        FalconMessages.chat(server, worldPosition, message);
    }

    /** Ticks left on the countdown (0 when none is running). */
    public int countdownTicks() {
        return countdown;
    }

    /** The Falcon mated to the wrench-linked strongback, or null. */
    @Nullable
    public FalconVehicleBlockEntity matedVehicle() {
        return vehicle();
    }

    /**
     * TEST SHORTCUT `/spacexworks_test launch`: top the mated Falcon up to the full load, load a TEA-TEB if the slot is
     * empty, connect the umbilicals, then ask for the countdown through {@link #requestCountdown()} so the locked
     * checklist still decides. Returns what is still missing (empty when the countdown started).
     */
    public java.util.List<String> testLaunch() {
        if (!linked()) {
            return java.util.List.of("console not linked to a strongback (right-click the strongback, then this console, with a wrench)");
        }
        FalconVehicleBlockEntity v = vehicle();
        if (v == null) {
            return java.util.List.of("no Falcon mated to the linked strongback");
        }
        if (countdown == 0) {
            StrongbackBlockEntity sb = strongback();
            if (sb != null && !record && !flightOpen && staticFireTicks < 0) {
                sb.fillPowerForTest();
            }
            // Same tier rule as normal fueling: keep the tier already aboard, else the base (EARLY) grade.
            PropellantTier lox = v.loxTier() == null ? PropellantTier.EARLY : v.loxTier();
            PropellantTier rp1 = v.rp1Tier() == null ? PropellantTier.EARLY : v.rp1Tier();
            v.restorePropellant(Math.max(v.loxAmount(), com.chazweimer.spacexworks.propellant.PropellantLoad.loxMb()),
                    Math.max(v.rp1Amount(), com.chazweimer.spacexworks.propellant.PropellantLoad.rp1Mb()), lox, rp1);
            if (!cartridgeLoaded()) {
                slots.setItem(SLOT_TEA_TEB, new ItemStack(com.chazweimer.spacexworks.registry.ModMerlin.TEA_TEB.get()));
            }
            if (!umbilicalsConnected()) {
                toggleUmbilicals();
            }
            fueling.testSkipToReady(); // TEST SHORTCUT: skips the tank farm fueling sequence
            requestCountdown();
        }
        if (countdown > 0 && countdown == COUNTDOWN_TICKS) {
            return java.util.List.of();
        }
        java.util.List<String> missing = new java.util.ArrayList<>(LaunchShortcut.missing(v.enginesMounted(), cartridgeLoaded(),
                v.recoveryStepGo(), umbilicalsConnected(), v.isFullLoad(), weatherGo(v.getBlockPos()), record, flightOpen,
                staticFireTicks >= 0, countdown > 0));
        StrongbackBlockEntity sb = strongback();
        if (sb == null || !LaunchPower.enough(sb.energy())) {
            missing.add("strongback power (" + LaunchPower.format(sb == null ? 0 : sb.energy()) + " of "
                    + LaunchPower.format(LaunchPower.COST_RF) + " RF)");
        }
        return missing;
    }

    public void abortCountdown() {
        fueling.pause();
        if (countdown > 0) {
            countdown = 0;
            setChanged();
        }
    }

    public void clearRecord() {
        if (flightOpen) {
            return;
        }
        record = false;
        scrubbed = false;
        staticFireScrub = false;
        altitude = 0;
        velocity = 0;
        savedLox = 0;
        savedRp1 = 0;
        savedLoxTier = null;
        savedRp1Tier = null;
        fairing = false;
        fins = false;
        legs = false;
        remaining = -1;
        reasons = 0;
        recovery = 0;
        orbit = 0;
        padPos = null;
        for (int i = 0; i < engines.length; i++) {
            engines[i] = new MountedEngine();
        }
        setChanged();
    }

    /** Visible climb reached 64 blocks: the flight continues off-screen on the console's clock. */
    public void ascentHandoff() {
        if (!flightOpen || phase != PHASE_ASCENT) {
            return;
        }
        phase = PHASE_OFFSCREEN;
        flightEntity = null;
        setChanged();
    }

    public void setTimeScale(int scale) {
        timeScale = FlightTimeline.clampScale(scale);
        setChanged();
    }

    public int timeScale() {
        return timeScale;
    }

    public long flightTicks() {
        return flightTicks;
    }

    public int phase() {
        return phase;
    }

    public boolean flightOpen() {
        return flightOpen;
    }

    /** Telemetry altitude in blocks (Phase 3 telemetry station and mission control display). */
    public int altitude() {
        return altitude;
    }

    /** Telemetry speed in blocks per second. */
    public int velocity() {
        return velocity;
    }

    private void tickFlightClock(ServerLevel server) {
        long now = server.getGameTime();
        long gap = lastGameTime <= 0 ? 1 : now - lastGameTime;
        lastGameTime = now;
        if (heldTicks >= 0) {
            tickHoldDown(server);
            return;
        }
        if (phase == PHASE_ASCENT) {
            // The visible climb is entity-driven and always real time.
            flightTicks = FlightTimeline.advance(flightTicks, gap, 1);
            return;
        }
        flightTicks = FlightTimeline.advance(flightTicks, gap, phase == PHASE_OFFSCREEN ? timeScale : 1);
        if (phase != PHASE_OFFSCREEN) {
            return;
        }
        FlightTimeline.Milestone[] all = FlightTimeline.Milestone.values();
        int reached = FlightTimeline.reachedCount(flightTicks);
        while (flightOpen && phase == PHASE_OFFSCREEN && milestones < reached) {
            FlightTimeline.Milestone m = all[milestones++];
            FalconMessages.milestone(server, worldPosition, m);
            if (m == FlightTimeline.Milestone.MECO) {
                rollAscent(server);
            } else if (m == FlightTimeline.Milestone.LANDING_BURN) {
                if (expendable) {
                    expendBooster(server);
                } else {
                    startLandingBurn(server);
                }
            }
        }
        setChanged();
    }

    /** True while the rocket is clamped to the pad after ignition (idea 6). */
    public boolean holdingDown() {
        return flightOpen && heldTicks >= 0;
    }

    /** Idea 6: the flight clock stays at T+0 during the hold; release starts the climb. */
    private void tickHoldDown(ServerLevel server) {
        heldTicks++;
        int[] efficiency = new int[10];
        boolean[] present = new boolean[10];
        for (int i = 0; i < 10; i++) {
            efficiency[i] = engines[i].efficiency;
            present[i] = engines[i].present;
        }
        boolean[] failed = HoldDown.hook().engineFailure(heldTicks, efficiency, present, server.random::nextInt);
        if (failed != null) {
            // Saved with the console via the engine codes; snapshot() resets them to NOMINAL on the next launch.
            for (int i = 0; i < engines.length && i < failed.length; i++) {
                if (failed[i] && engines[i].present) {
                    engines[i].code = MountedEngine.FAILURE;
                }
            }
            padAbort(server);
            return;
        }
        if (!HoldDown.holding(heldTicks)) {
            heldTicks = -1;
        }
        setChanged();
    }

    /**
     * Idea 6 pad abort, locked (Q32, Q34): the stage goes back on the pad exactly as snapshotted (engines,
     * efficiency, attachments and the loaded propellant unchanged, re-mated to the strongback), no flight is
     * counted, the TEA-TEB stays consumed (used at ignition), and the flight log records "Scrubbed (pad abort)".
     */
    private void padAbort(ServerLevel server) {
        heldTicks = -1;
        flightOpen = false;
        velocity = 0;
        altitude = 0;
        if (flightEntity != null) {
            net.minecraft.world.entity.Entity e = server.getEntity(flightEntity);
            if (e != null) {
                e.discard();
            }
        }
        flightEntity = null;
        BlockPos spot = placeStage(server, null, false);
        if (spot != null && server.getBlockEntity(spot) instanceof FalconVehicleBlockEntity vehicle) {
            vehicle.restorePropellant(savedLox, savedRp1, savedLoxTier, savedRp1Tier);
            vehicle.mateToNeighbor();
        }
        scrubbed = true;
        FlightLog.record(server, boosterSerial, FlightLogBook.Outcome.SCRUBBED);
        FalconMessages.actionBar(server, worldPosition, FalconMessages.PAD_ABORT);
        FalconMessages.chat(server, worldPosition, net.minecraft.network.chat.Component.translatable(FalconMessages.PAD_ABORT));
        setChanged();
    }

    /**
     * Static fire (Q40/Q41). The console button (Q47) needs the mated vehicle fully loaded ({@code isFullLoad()}: the
     * full {@link com.chazweimer.spacexworks.propellant.PropellantLoad#TOTAL_MB} = 476,000 mB), all 9 sea-level engines
     * (none failed) and a TEA-TEB; this method itself only checks that the 12,015 mB the burn uses is on board. Ignition uses the cartridge, burns the propellant and runs the per-engine failure
     * check once; a failure marks the engine item failed, shows it on the console and scrubs. Otherwise the
     * engines run for 5 s. No flight count, no wear, no flight-log entry.
     * @return null when started, otherwise a short reason it could not start.
     */
    @Nullable
    public String startStaticFire() {
        if (!(level instanceof ServerLevel server)) {
            return "no level";
        }
        if (flightOpen || countdown > 0 || staticFireTicks >= 0) {
            return "console busy";
        }
        FalconVehicleBlockEntity vehicle = vehicle();
        if (vehicle == null) {
            return "no mated vehicle";
        }
        int[] efficiency = new int[10];
        boolean[] present = new boolean[10];
        for (int i = 0; i < StaticFire.ENGINES; i++) {
            ItemStack stack = vehicle.getItem(i);
            if (MerlinData.isFailed(stack)) {
                return "engine " + (i + 1) + " is failed";
            }
            if (MerlinData.isEngine(stack) && !MerlinData.installable(stack)) {
                return "engine " + (i + 1) + " has flown since its last refurbish";
            }
            present[i] = MerlinData.isEngine(stack) && MerlinData.typeOf(stack) == MerlinType.SEA_LEVEL;
            if (!present[i]) {
                return "engine " + (i + 1) + " missing";
            }
            efficiency[i] = MerlinData.efficiency(stack);
        }
        if (!cartridgeLoaded()) {
            return "no TEA-TEB";
        }
        com.chazweimer.spacexworks.stand.PropellantDraw draw = StaticFire.draw(vehicle.loxAmount(), vehicle.rp1Amount());
        if (draw == null) {
            return "needs " + StaticFire.PROPELLANT_MB + " mB on board";
        }
        slots.removeItem(SLOT_TEA_TEB, 1);
        vehicle.restorePropellant(vehicle.loxAmount() - draw.lox, vehicle.rp1Amount() - draw.rp1,
                vehicle.loxTier(), vehicle.rp1Tier());
        snapshot(vehicle);
        scrubbed = false;
        staticFireScrub = false;
        boolean[] failed = StaticFire.check().failed(efficiency, present, server.random::nextInt);
        if (failed != null) {
            record = true; // only a scrub leaves a record; a good static fire does not block the countdown
            for (int i = 0; i < StaticFire.ENGINES && i < failed.length; i++) {
                if (failed[i]) {
                    engines[i].code = MountedEngine.FAILURE;
                    ItemStack stack = vehicle.getItem(i).copy();
                    MerlinData.setFailed(stack, true);
                    vehicle.giveEngine(i, stack);
                }
            }
            scrubbed = true;
            staticFireScrub = true;
            FalconMessages.actionBar(server, worldPosition, FalconMessages.STATIC_FIRE_SCRUB);
            FalconMessages.chat(server, worldPosition, net.minecraft.network.chat.Component.translatable(FalconMessages.STATIC_FIRE_SCRUB));
            setChanged();
            return null;
        }
        staticFireTicks = 0;
        FalconMessages.actionBar(server, worldPosition, FalconMessages.STATIC_FIRE_STARTED);
        setChanged();
        return null;
    }

    /** Q47: the console's Static Fire button. Enabled only when fully fuelled with a TEA-TEB loaded. */
    public boolean staticFireAvailable() {
        FalconVehicleBlockEntity vehicle = vehicle();
        return vehicle != null && vehicle.isFullLoad() && cartridgeLoaded() && vehicle.staticFireEnginesReady()
                && !flightOpen && countdown == 0 && staticFireTicks < 0;
    }

    public void staticFireButton() {
        if (staticFireAvailable()) {
            startStaticFire();
        }
    }

    public boolean staticFireRunning() {
        return staticFireTicks >= 0;
    }

    private void tickStaticFire(ServerLevel server) {
        if (staticFireTicks < 0) {
            return;
        }
        staticFireTicks++;
        if (staticFireTicks >= StaticFire.TICKS) {
            staticFireTicks = -1;
            FalconMessages.actionBar(server, worldPosition, FalconMessages.STATIC_FIRE_COMPLETE);
            FalconMessages.chat(server, worldPosition, net.minecraft.network.chat.Component.translatable(FalconMessages.STATIC_FIRE_COMPLETE));
        }
        setChanged();
    }

    /** MECO: the existing orbit simulation decides the ascent. A failed ascent ends the flight here. */
    private void rollAscent(ServerLevel server) {
        int[] efficiency = new int[10];
        boolean[] present = new boolean[10];
        for (int i = 0; i < 10; i++) {
            efficiency[i] = engines[i].efficiency;
            present[i] = engines[i].present;
        }
        FalconFlightMath.Simulation sim = FalconFlightMath.simulate(
                efficiency, present, expendable || FalconFlightMath.recoveryHardware(fins, legs), savedLoxTier, savedRp1Tier, server.random::nextInt);
        remaining = sim.remainingPercent();
        reasons = sim.reasons();
        orbit = sim.orbit() ? 1 : 2;
        for (int i = 0; i < 10; i++) {
            engines[i].code = codeFor(present[i], sim.degraded()[i], sim.earlyShutdown()[i], sim.failed()[i]);
        }
        if (!sim.orbit()) {
            flightOpen = false;
            velocity = 0;
            FalconMessages.actionBar(server, worldPosition, FalconMessages.ASCENT_FAILURE);
            FalconMessages.chat(server, worldPosition, net.minecraft.network.chat.Component.translatable(FalconMessages.ASCENT_FAILURE));
            FlightLog.record(server, boosterSerial, FlightLogBook.Outcome.LOST);
        }
        setChanged();
    }

    /** Q45 (b): an expendable booster skips the landing burn and recovery; nothing returns to the pad. */
    private void expendBooster(ServerLevel server) {
        flightOpen = false;
        flightEntity = null;
        velocity = 0;
        altitude = 0;
        recovery = 3; // Q49: "Expended" on the console
        FlightLog.record(server, boosterSerial, FlightLogBook.Outcome.EXPENDED);
        FalconMessages.actionBar(server, worldPosition, FalconMessages.BOOSTER_EXPENDED);
        FalconMessages.chat(server, worldPosition, net.minecraft.network.chat.Component.translatable(FalconMessages.BOOSTER_EXPENDED));
        setChanged();
    }

    /** T+LANDING_BURN_VISIBLE: the booster reappears above its landing spot and burns down to it. */
    private void startLandingBurn(ServerLevel server) {
        phase = PHASE_LANDING;
        BlockPos spot = findSpot(server);
        BlockPos target = spot != null ? spot : (padPos == null ? worldPosition : padPos).above();
        FalconAscentEntity booster = FalconAscentEntity.descent(server, worldPosition, target);
        booster.setSootStage(BoosterHistory.sootStage(boosterFlights));
        booster.setGridFins(fins);
        booster.setLegs(legs);
        server.addFreshEntity(booster);
        flightEntity = booster.getUUID();
        ascentId = booster.getId();
        grace = 0;
        setChanged();
    }

    /** Touchdown: the existing recovery outcome (wear, recovery roll, return to pad or landing zone, losses). */
    public void completeLanding() {
        if (!flightOpen || !(level instanceof ServerLevel server)) {
            return;
        }
        flightOpen = false;
        flightEntity = null;
        velocity = 0;
        altitude = 0;
        boolean[] present = new boolean[10];
        int[] efficiency = new int[10];
        for (int i = 0; i < 10; i++) {
            efficiency[i] = engines[i].efficiency;
            present[i] = engines[i].present;
        }
        int average = FalconFlightMath.averageEfficiency(efficiency, present);
        for (int i = 0; i < 10; i++) {
            if (!engines[i].present) {
                continue;
            }
            MerlinWear.Result worn = MerlinWear.apply(engines[i].efficiency, engines[i].flightCount, server.random::nextInt);
            engines[i].efficiency = worn.efficiency();
            engines[i].flightCount = worn.flightCount();
        }
        if (FalconFlightMath.recoverySucceeds(remaining, average, server.random::nextInt)) {
            recovery = 1;
            // Locked (Q36): only a recovered landing counts; a lost or partly recovered booster does not.
            boosterFlights++;
            placeStage(server, null, true);
            FlightLog.record(server, boosterSerial, FlightLogBook.Outcome.LANDED);
            FalconMessages.actionBar(server, worldPosition, FalconMessages.ORBIT_RECOVERED);
            FalconMessages.chat(server, worldPosition, net.minecraft.network.chat.Component.translatable(FalconMessages.ORBIT_RECOVERED));
        } else {
            recovery = 2;
            boolean[] lost = FalconFlightMath.destructionMask(present, server.random::nextInt);
            int destroyed = 0;
            for (int i = 0; i < 10; i++) {
                if (!lost[i]) {
                    if (engines[i].present) {
                        engines[i].efficiency = FalconFlightMath.applyExtraLoss(engines[i].efficiency, server.random::nextInt);
                    }
                    continue;
                }
                engines[i].code = MountedEngine.LOST;
                destroyed++;
            }
            BlockPos spot = placeStage(server, lost, true);
            FlightLog.record(server, boosterSerial, FlightLogBook.Outcome.LOST);
            dropScrap(server, spot == null ? worldPosition : spot, destroyed);
            FalconMessages.actionBar(server, worldPosition, FalconMessages.STAGE_LOST);
            FalconMessages.chat(server, worldPosition, net.minecraft.network.chat.Component.translatable(FalconMessages.STAGE_LOST));
        }
        setChanged();
    }

    public int menuValue(int index) {
        FalconVehicleBlockEntity vehicle = vehicle();
        int flags = 0;
        if (vehicle != null) {
            flags |= 1;
        }
        if (umbilicalsConnected()) {
            flags |= 2;
        }
        if (vehicle != null && vehicle.isFullLoad()) {
            flags |= 4;
        }
        if (countdown > 0) {
            flags |= 8;
        }
        if (record) {
            flags |= 16;
        }
        BlockPos zone = assignedLandingZone();
        if (zone != null) {
            flags |= 32;
        }
        if (flightOpen) {
            flags |= 64;
        }
        if (toggle) {
            flags |= 128;
        }
        if (!weatherGo(vehicle == null ? null : vehicle.getBlockPos())) {
            flags |= 256;
        }
        if (scrubbed) {
            flags |= 512;
        }
        if (staticFireScrub) {
            flags |= 4096;
        }
        if (staticFireTicks >= 0) {
            flags |= 8192;
        }
        if (staticFireAvailable()) {
            flags |= 16384;
        }
        if (linked()) {
            flags |= 32768;
        }
        if (vehicle != null && vehicle.payloadLoaded()) {
            flags |= 65536;
        }
        if (vehicle != null && vehicle.enginesMounted() && cartridgeLoaded()) {
            flags |= 1024;
        }
        if (vehicle != null && vehicle.recoveryStepGo()) {
            flags |= 2048;
        }
        int lox = record ? savedLox : vehicle == null ? 0 : vehicle.loxAmount();
        int rp1 = record ? savedRp1 : vehicle == null ? 0 : vehicle.rp1Amount();
        PropellantTier loxTier = record ? savedLoxTier : vehicle == null ? null : vehicle.loxTier();
        PropellantTier rp1Tier = record ? savedRp1Tier : vehicle == null ? null : vehicle.rp1Tier();
        return switch (index) {
            case 0 -> flags;
            case 1 -> countdown;
            case 2 -> lox >>> 16;
            case 3 -> lox & 0xFFFF;
            case 4 -> rp1 >>> 16;
            case 5 -> rp1 & 0xFFFF;
            case 6 -> loxTier == null ? -1 : loxTier.ordinal();
            case 7 -> rp1Tier == null ? -1 : rp1Tier.ordinal();
            case 8 -> altitude;
            case 9 -> velocity;
            case 10 -> remaining;
            case 11 -> reasons;
            case 12 -> recovery;
            case 13 -> orbit;
            case 24 -> flightOpen ? phase + 1 : 0;
            case 25 -> record ? FlightTimeline.seconds(flightTicks) : 0;
            // Assigned landing zone for the GUI (shown when flag 32 is set); x and z split into 16-bit halves.
            case 26 -> zone == null ? 0 : zone.getX() >> 16;
            case 27 -> zone == null ? 0 : zone.getX() & 0xFFFF;
            case 28 -> zone == null ? 0 : zone.getY();
            case 29 -> zone == null ? 0 : zone.getZ() >> 16;
            case 30 -> zone == null ? 0 : zone.getZ() & 0xFFFF;
            // Phase 2 fueling: step, ticks in step, scrub reason.
            case 31 -> fueling.step().ordinal() | (fueling.paused() ? 16 : 0);
            case 32 -> fueling.ticks();
            case 33 -> fueling.scrub().ordinal();
            default -> index >= 14 && index < 24 ? engines[index - 14].code : 0;
        };
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (level instanceof ServerLevel server) {
            ConsoleIndex.add(server, worldPosition);
        }
    }

    @Override
    public void setRemoved() {
        if (level instanceof ServerLevel server) {
            ConsoleIndex.remove(server, worldPosition);
        }
        super.setRemoved();
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("block.spacexworks.launch_console");
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) {
        return new LaunchConsoleMenu(id, inventory, this);
    }

    public boolean stillValid(Player player) {
        if (level == null || level.getBlockEntity(worldPosition) != this) {
            return false;
        }
        return player.distanceToSqr(worldPosition.getX() + 0.5D, worldPosition.getY() + 0.5D, worldPosition.getZ() + 0.5D) <= 64.0D;
    }

    private void tickServer() {
        if (!(level instanceof ServerLevel server)) {
            return;
        }
        watchFlight(server);
        tickStaticFire(server);
        FalconVehicleBlockEntity vehicle = vehicle();
        boolean matedNow = vehicle != null;
        boolean umbilicalNow = umbilicalsConnected();
        boolean fueledNow = vehicle != null && vehicle.isFullLoad();
        if (!booted) {
            lastMated = matedNow;
            lastUmbilical = umbilicalNow;
            lastFueled = fueledNow;
            booted = true;
        } else if ((matedNow && !lastMated) || (umbilicalNow && !lastUmbilical) || (fueledNow && !lastFueled)) {
            FalconMessages.actionBar(server, worldPosition, FalconMessages.CHECKLIST_STEP);
        }
        lastMated = matedNow;
        lastUmbilical = umbilicalNow;
        lastFueled = fueledNow;

        boolean powered = redstonePowered();
        boolean rising = powered && !wasPowered;
        boolean falling = !powered && wasPowered;
        wasPowered = powered;
        if (countdown > 0) {
            if (!stepsReady(vehicle) || falling) {
                countdown = 0;
            } else {
                countdown--;
                if (countdown == 0) {
                    launch(server, vehicle);
                }
            }
            setChanged();
            return;
        }
        if (rising) {
            requestCountdown();
        }
    }

    private void watchFlight(ServerLevel server) {
        if (!flightOpen) {
            return;
        }
        tickFlightClock(server);
        if (!flightOpen || phase == PHASE_OFFSCREEN) {
            return;
        }
        net.minecraft.world.entity.Entity visible = flightEntity == null ? null : server.getEntity(flightEntity);
        if (visible == null || visible.isRemoved()) {
            // Entity gone (killed, or never reloaded): skip ahead the same way its own end would.
            grace++;
            if (grace > 40) {
                if (phase == PHASE_ASCENT) {
                    ascentHandoff();
                } else {
                    completeLanding();
                }
            }
        } else {
            grace = 0;
        }
    }

    private boolean canStart() {
        return staticFireTicks < 0 && countdown == 0 && !record && !flightOpen && stepsReady(vehicle());
    }

    private boolean stepsReady(@Nullable FalconVehicleBlockEntity vehicle) {
        // Locked 5-step checklist. Step 5 (clear pad) always passes: anything too close is roasted at ignition.
        return vehicle != null && LaunchChecklist.ready(vehicle.enginesMounted(), cartridgeLoaded(), vehicle.recoveryStepGo(),
                umbilicalsConnected(), vehicle.isFullLoad(), weatherGo(vehicle.getBlockPos()));
    }

    /** Idea 3: rain is checked with level.isRainingAt at the top of the pad column (so a roof over the pad does not
     *  hide the weather and dry biomes never rain), thunder with level.isThundering() for the whole dimension. */
    public boolean weatherGo(@Nullable BlockPos pad) {
        if (level == null) {
            return true;
        }
        BlockPos at = pad == null ? worldPosition : pad;
        BlockPos sky = level.getHeightmapPos(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, at);
        return LaunchChecklist.weatherGo(level.isRainingAt(sky), level.isThundering());
    }


    private void launch(ServerLevel server, @Nullable FalconVehicleBlockEntity vehicle) {
        if (vehicle == null || !stepsReady(vehicle)) {
            return;
        }
        // Charge at liftoff (countdown end), before consuming anything else. Refuse without changing the rocket.
        StrongbackBlockEntity powerSource = strongback();
        if (powerSource == null || !powerSource.consumeLaunchPower()) {
            countdown = 0;
            refuseNoPower(server, powerSource);
            setChanged();
            return;
        }
        snapshot(vehicle);
        slots.removeItem(SLOT_TEA_TEB, 1); // one cartridge per launch
        BlockPos vehiclePos = vehicle.getBlockPos();
        record = true;
        scrubbed = false;
        flightOpen = true;
        grace = 0;
        altitude = 0;
        velocity = FalconAscentEntity.telemetrySpeed(FalconAscentEntity.ASCENT_START_SPEED);
        remaining = -1;
        reasons = 0;
        recovery = 0;
        orbit = 0;
        FalconAscentEntity ascent = new FalconAscentEntity(
                server, worldPosition, vehiclePos.getX() + 0.5D, vehiclePos.getY(), vehiclePos.getZ() + 0.5D);
        ascent.setSootStage(BoosterHistory.sootStage(boosterFlights));
        ascent.setGridFins(fins);
        ascent.setLegs(legs);
        server.addFreshEntity(ascent);
        ascentId = ascent.getId();
        flightEntity = ascent.getUUID();
        phase = PHASE_ASCENT;
        flightTicks = 0;
        lastGameTime = server.getGameTime();
        milestones = 0;
        heldTicks = 0;
        vehicle.prepareForLaunch();
        fueling.reset();
        server.removeBlock(vehiclePos, false);
        roastPad(server, vehiclePos);
        StrongbackBlockEntity sb = strongback();
        BlockPos padCenter = vehiclePos.below();
        if (sb != null) {
            sb.recordPadFlight(server, padCenter);
        } else {
            BlockState cs = server.getBlockState(padCenter);
            int cur = cs.getBlock() instanceof LaunchPadBlock ? cs.getValue(LaunchPadBlock.SOOT) : 0;
            boolean deluge = com.chazweimer.spacexworks.works.Deluge.tryFire(server, padCenter);
            LaunchPadBlock.applySoot(server, padCenter, com.chazweimer.spacexworks.works.Phase3Tuning.delugeSootStage(
                    PadSoot.stageForFlights(PadSoot.nextPadFlights(0, cur)), deluge));
        }
        FalconMessages.actionBar(server, worldPosition, FalconMessages.LIFTOFF_AUTHORIZED);
        setChanged();
    }

    /** Locked roast zone: radius in blocks from the rocket's base. */
    public static final int ROAST_RADIUS = 6;
    /** Locked roast damage: 10 hearts. */
    public static final float ROAST_DAMAGE = 20.0F;
    private static final int ROAST_FIRE_SECONDS = 8;

    private static void roastPad(ServerLevel server, BlockPos base) {
        double cx = base.getX() + 0.5D;
        double cy = base.getY();
        double cz = base.getZ() + 0.5D;
        double r2 = (double) ROAST_RADIUS * ROAST_RADIUS;
        AABB box = new AABB(base).inflate(ROAST_RADIUS);
        for (LivingEntity living : server.getEntitiesOfClass(LivingEntity.class, box,
                e -> e.isAlive() && e.distanceToSqr(cx, cy, cz) <= r2)) {
            living.igniteForSeconds(ROAST_FIRE_SECONDS);
            living.hurt(server.damageSources().onFire(), ROAST_DAMAGE);
        }
        for (BlockPos pos : BlockPos.betweenClosed(base.offset(-ROAST_RADIUS, -ROAST_RADIUS, -ROAST_RADIUS),
                base.offset(ROAST_RADIUS, ROAST_RADIUS, ROAST_RADIUS))) {
            if (pos.distSqr(base) > r2) {
                continue;
            }
            BlockState state = server.getBlockState(pos);
            if (state.isAir()) {
                continue;
            }
            for (Direction side : Direction.values()) {
                if (!state.isFlammable(server, pos, side)) {
                    continue;
                }
                BlockPos target = pos.relative(side);
                if (server.getBlockState(target).isAir() && BaseFireBlock.canBePlacedAt(server, target, side.getOpposite())) {
                    server.setBlockAndUpdate(target, BaseFireBlock.getState(server, target));
                    break;
                }
            }
        }
        server.sendParticles(ModGigaBay.ENGINE_FLAME.get(), cx, cy + 0.2D, cz, 40, 0.6D, 0.3D, 0.6D, 0.05D);
        server.sendParticles(ModGigaBay.LAUNCH_SMOKE.get(), cx, cy + 0.5D, cz, 60, 2.0D, 0.5D, 2.0D, 0.02D);
    }

    private void snapshot(FalconVehicleBlockEntity vehicle) {
        savedLox = vehicle.loxAmount();
        savedRp1 = vehicle.rp1Amount();
        savedLoxTier = vehicle.loxTier();
        savedRp1Tier = vehicle.rp1Tier();
        fairing = vehicle.fairingAttached();
        payload = vehicle.payloadLoaded();
        fins = vehicle.getItem(FalconVehicleBlockEntity.SLOT_FINS).is(ModFalcon.FINS.get());
        legs = vehicle.getItem(FalconVehicleBlockEntity.SLOT_LEGS).is(ModFalcon.LEGS.get());
        padPos = vehicle.getBlockPos().immutable();
        boosterSerial = vehicle.serial();
        boosterFlights = vehicle.boosterFlights();
        expendable = vehicle.isExpendable();
        for (int slot = 0; slot < 10; slot++) {
            MountedEngine engine = new MountedEngine();
            ItemStack stack = vehicle.getItem(slot);
            MerlinType expected = slot == FalconVehicleBlockEntity.SLOT_MVAC ? MerlinType.MVAC : MerlinType.SEA_LEVEL;
            if (MerlinData.isEngine(stack) && MerlinData.typeOf(stack) == expected) {
                engine.present = true;
                engine.efficiency = MerlinData.efficiency(stack);
                engine.flightCount = MerlinData.flightCount(stack);
                engine.refurbishedAt = MerlinData.refurbishedAt(stack);
                engine.type = expected;
                engine.code = MountedEngine.NOMINAL;
            }
            engines[slot] = engine;
        }
    }

    @Nullable
    private BlockPos placeStage(ServerLevel server, @Nullable boolean[] lost, boolean flown) {
        BlockPos spot = findSpot(server);
        if (spot == null) {
            dropReturnedPieces(server, worldPosition, lost, flown);
            return null;
        }
        server.setBlock(spot, ModFalcon.VEHICLE_BLOCK.get().defaultBlockState(), 3);
        if (!(server.getBlockEntity(spot) instanceof FalconVehicleBlockEntity vehicle)) {
            dropReturnedPieces(server, spot, lost, flown);
            return null;
        }
        vehicle.restoreHistory(boosterSerial, boosterFlights);
        for (int slot = 0; slot < 10; slot++) {
            MountedEngine engine = engines[slot];
            if (!engine.present || engine.type == null || engine.code == MountedEngine.LOST) {
                continue;
            }
            if (lost != null && lost[slot]) {
                continue;
            }
            if (!LandingReturn.returnsEngine(slot, flown)) {
                continue;
            }
            ItemStack stack = new ItemStack(ModMerlin.ENGINE.get());
            MerlinData.writeEngine(stack, engine.efficiency, engine.flightCount, engine.type);
            if (engine.refurbishedAt > 0) MerlinData.setRefurbishedAt(stack, engine.refurbishedAt);
            if (!flown && engine.code == MountedEngine.FAILURE) {
                MerlinData.setFailed(stack, true); // Q46: a pad-failed engine is marked failed
            }
            vehicle.giveEngine(slot, stack);
        }
        if (fairing && LandingReturn.returnsFairing(flown)) {
            vehicle.giveFairing(payload);
        }
        if (fins) {
            vehicle.giveAttachment(FalconVehicleBlockEntity.SLOT_FINS);
        }
        if (legs) {
            vehicle.giveAttachment(FalconVehicleBlockEntity.SLOT_LEGS);
            if (flown) {
                vehicle.setLegsDeployed(true); // A2: landed booster keeps its legs out
            }
        }
        return spot;
    }

    private void dropReturnedPieces(ServerLevel server, BlockPos pos, @Nullable boolean[] lost, boolean flown) {
        for (int slot = 0; slot < 10; slot++) {
            MountedEngine engine = engines[slot];
            if (!engine.present || engine.type == null || engine.code == MountedEngine.LOST) {
                continue;
            }
            if (lost != null && lost[slot]) {
                continue;
            }
            if (!LandingReturn.returnsEngine(slot, flown)) {
                continue;
            }
            ItemStack stack = new ItemStack(ModMerlin.ENGINE.get());
            MerlinData.writeEngine(stack, engine.efficiency, engine.flightCount, engine.type);
            if (engine.refurbishedAt > 0) MerlinData.setRefurbishedAt(stack, engine.refurbishedAt);
            if (!flown && engine.code == MountedEngine.FAILURE) {
                MerlinData.setFailed(stack, true);
            }
            Block.popResource(server, pos, stack);
        }
        if (fairing && LandingReturn.returnsFairing(flown)) {
            Block.popResource(server, pos, new ItemStack(payload ? ModFalcon.PAYLOAD.get() : ModFalcon.FAIRING.get()));
        }
        if (fins) {
            Block.popResource(server, pos, new ItemStack(ModFalcon.FINS.get(),
                    LandingReturn.attachmentCount(FalconVehicleBlockEntity.SLOT_FINS)));
        }
        if (legs) {
            Block.popResource(server, pos, new ItemStack(ModFalcon.LEGS.get(),
                    LandingReturn.attachmentCount(FalconVehicleBlockEntity.SLOT_LEGS)));
        }
    }

    private void dropScrap(ServerLevel server, BlockPos pos, int destroyed) {
        if (destroyed <= 0) {
            return;
        }
        Item scrap = BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("mekanism", "alloy_reinforced"));
        if (scrap != Items.AIR) {
            Block.popResource(server, pos, new ItemStack(scrap, destroyed));
        }
    }

    @Nullable
    private BlockPos findSpot(ServerLevel server) {
        BlockPos origin = padPos == null ? worldPosition : padPos;
        // Existing rule kept: land on the assigned zone if it is still a landing zone block, else the pad.
        BlockPos zone = assignedLandingZone();
        boolean stillZone = zone != null && server.getBlockState(zone).is(ModFalcon.LANDING_ZONE_BLOCK.get());
        if (ConsoleLink.landsOnZone(zone != null, stillZone)) {
            origin = zone;
        } else if (zone != null) {
            landingZone.clear(); // broken landing zone (its chunk loaded for this check): cleared
            setChanged();
        }
        BlockPos[] candidates = {
                origin, origin.above(), origin.north(), origin.south(), origin.east(), origin.west()
        };
        for (BlockPos candidate : candidates) {
            if (server.getBlockState(candidate).canBeReplaced()) {
                return candidate;
            }
        }
        return null;
    }

    @Nullable
    private FalconVehicleBlockEntity vehicle() {
        StrongbackBlockEntity strongback = strongback();
        return strongback == null ? null : strongback.vehicle();
    }

    /** Wrench link (touch-linking removed): the linked strongback base, validated on every lookup. */
    private final ConsoleLink.Link link = new ConsoleLink.Link();

    /** Links this console to the strongback base at {@code base}; relinking replaces the old link. */
    public void linkStrongback(BlockPos base) {
        link.set(base.getX(), base.getY(), base.getZ());
        setChanged();
    }

    /** The stored strongback base position (not validated), or null when unlinked. */
    @Nullable
    public BlockPos linkedBase() {
        return link.present() ? new BlockPos(link.x(), link.y(), link.z()) : null;
    }

    /** True when the linked strongback is loaded and still a strongback base. */
    public boolean linked() {
        return strongback() != null;
    }

    @Nullable
    private StrongbackBlockEntity strongback() {
        if (level == null || !link.present()) {
            return null;
        }
        BlockPos base = linkedBase();
        boolean loaded = level.isLoaded(base);
        StrongbackBlockEntity strongback = loaded && level.getBlockEntity(base) instanceof StrongbackBlockEntity s ? s : null;
        boolean isBase = strongback != null && StrongbackBlock.base(level, base).equals(base);
        if (level.isClientSide) {
            return isBase ? strongback : null;
        }
        // A missing or non-base strongback clears the stored link; an unloaded one only counts as unlinked for now.
        boolean wasPresent = link.present();
        boolean usable = link.check(loaded, isBase);
        if (wasPresent && !link.present()) {
            setChanged();
        }
        return usable ? strongback : null;
    }

    private static int codeFor(boolean present, boolean degraded, boolean shutdown, boolean failed) {
        if (!present) {
            return MountedEngine.EMPTY;
        }
        if (failed) {
            return MountedEngine.FAILURE;
        }
        if (shutdown) {
            return MountedEngine.SHUTDOWN;
        }
        if (degraded) {
            return MountedEngine.DEGRADED;
        }
        return MountedEngine.NOMINAL;
    }

    private static MountedEngine[] newEngines() {
        MountedEngine[] engines = new MountedEngine[10];
        for (int i = 0; i < engines.length; i++) {
            engines[i] = new MountedEngine();
        }
        return engines;
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        net.minecraft.world.ContainerHelper.saveAllItems(tag, slots.getItems(), registries);
        fueling.save(tag);
        tag.putBoolean("Toggle", toggle);
        tag.putBoolean("WasPowered", wasPowered);
        tag.putInt("Countdown", countdown);
        tag.putBoolean("Record", record);
        tag.putBoolean("Scrubbed", scrubbed);
        tag.putBoolean("FlightOpen", flightOpen);
        tag.putInt("AscentId", ascentId);
        if (flightEntity != null) {
            tag.putUUID("FlightEntity", flightEntity);
        }
        tag.putInt("Phase", phase);
        tag.putLong("FlightTicks", flightTicks);
        tag.putLong("LastGameTime", lastGameTime);
        tag.putInt("Milestones", milestones);
        tag.putInt("TimeScale", timeScale);
        tag.putInt("Altitude", altitude);
        tag.putInt("Velocity", velocity);
        tag.putInt("Lox", savedLox);
        tag.putInt("Rp1", savedRp1);
        if (savedLoxTier != null) {
            tag.putString("LoxTier", savedLoxTier.name());
        }
        if (savedRp1Tier != null) {
            tag.putString("Rp1Tier", savedRp1Tier.name());
        }
        tag.putBoolean("Fairing", fairing);
        tag.putBoolean("Payload", payload);
        tag.putBoolean("Fins", fins);
        tag.putBoolean("Legs", legs);
        tag.putInt("Remaining", remaining);
        tag.putInt("Reasons", reasons);
        tag.putInt("Recovery", recovery);
        tag.putInt("Orbit", orbit);
        if (landingZone.present()) {
            tag.putLong("Landing", BlockPos.asLong(landingZone.x(), landingZone.y(), landingZone.z()));
        }
        if (padPos != null) {
            tag.putLong("Pad", padPos.asLong());
        }
        ListTag list = new ListTag();
        for (MountedEngine engine : engines) {
            list.add(engine.save());
        }
        tag.put("Engines", list);
        tag.putString("BoosterSerial", boosterSerial);
        tag.putInt("BoosterFlights", boosterFlights);
        tag.putBoolean("Expendable", expendable);
        tag.putInt("StaticFireTicks", staticFireTicks);
        tag.putBoolean("StaticFireScrub", staticFireScrub);
        tag.putInt("HeldTicks", heldTicks);
        if (link.present()) {
            tag.putIntArray("LinkedStrongback", link.encode());
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        slots.clearContent();
        fueling.load(tag);
        net.minecraft.world.ContainerHelper.loadAllItems(tag, slots.getItems(), registries);
        link.decode(tag.contains("LinkedStrongback") ? tag.getIntArray("LinkedStrongback") : null);
        toggle = tag.getBoolean("Toggle");
        wasPowered = tag.getBoolean("WasPowered");
        countdown = tag.getInt("Countdown");
        record = tag.getBoolean("Record");
        scrubbed = tag.getBoolean("Scrubbed");
        flightOpen = tag.getBoolean("FlightOpen");
        ascentId = tag.getInt("AscentId");
        flightEntity = tag.hasUUID("FlightEntity") ? tag.getUUID("FlightEntity") : null;
        phase = tag.getInt("Phase");
        flightTicks = tag.getLong("FlightTicks");
        lastGameTime = tag.getLong("LastGameTime");
        milestones = tag.getInt("Milestones");
        timeScale = tag.contains("TimeScale") ? FlightTimeline.clampScale(tag.getInt("TimeScale")) : 1;
        altitude = tag.getInt("Altitude");
        velocity = tag.getInt("Velocity");
        savedLox = tag.getInt("Lox");
        savedRp1 = tag.getInt("Rp1");
        savedLoxTier = tier(tag, "LoxTier");
        savedRp1Tier = tier(tag, "Rp1Tier");
        fairing = tag.getBoolean("Fairing");
        payload = tag.getBoolean("Payload");
        fins = tag.getBoolean("Fins");
        legs = tag.getBoolean("Legs");
        remaining = tag.contains("Remaining") ? tag.getInt("Remaining") : -1;
        reasons = tag.getInt("Reasons");
        recovery = tag.getInt("Recovery");
        orbit = tag.getInt("Orbit");
        if (tag.contains("Landing")) {
            BlockPos zone = BlockPos.of(tag.getLong("Landing"));
            landingZone.set(zone.getX(), zone.getY(), zone.getZ());
        } else {
            landingZone.clear();
        }
        padPos = tag.contains("Pad") ? BlockPos.of(tag.getLong("Pad")) : null;
        ListTag list = tag.getList("Engines", Tag.TAG_COMPOUND);
        for (int i = 0; i < engines.length && i < list.size(); i++) {
            engines[i] = MountedEngine.load(list.getCompound(i));
        }
        boosterSerial = tag.getString("BoosterSerial");
        boosterFlights = tag.getInt("BoosterFlights");
        expendable = tag.getBoolean("Expendable");
        staticFireTicks = tag.contains("StaticFireTicks") ? tag.getInt("StaticFireTicks") : -1;
        staticFireScrub = tag.getBoolean("StaticFireScrub");
        heldTicks = tag.contains("HeldTicks") ? tag.getInt("HeldTicks") : -1;
    }

    @Nullable
    private static PropellantTier tier(CompoundTag tag, String key) {
        if (!tag.contains(key)) {
            return null;
        }
        try {
            return PropellantTier.valueOf(tag.getString(key));
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }

    /** TEST SHORTCUT ONLY (op level 2): populates worst-case display values so the GUI layout can be verified in game. */
    public void testPopulateWorstCase() {
        record = true;
        scrubbed = false;
        staticFireScrub = false;
        flightOpen = false;
        countdown = COUNTDOWN_TICKS;
        savedLox = 100000;
        savedRp1 = 100000;
        savedLoxTier = PropellantTier.EARLY;
        savedRp1Tier = PropellantTier.EARLY;
        altitude = 99999;
        velocity = 9999;
        remaining = 100;
        recovery = 1;
        reasons = FalconFlightMath.REASON_EFFICIENCY | FalconFlightMath.REASON_ENGINES | FalconFlightMath.REASON_HARDWARE;
        for (int i = 0; i < engines.length; i++) {
            MountedEngine e = new MountedEngine(); e.present = true; e.efficiency = 80; e.type = MerlinType.SEA_LEVEL; e.code = MountedEngine.SHUTDOWN; engines[i] = e;
        }
        landingZone.set(-99999, 320, -99999);
        setChanged();
    }
}
