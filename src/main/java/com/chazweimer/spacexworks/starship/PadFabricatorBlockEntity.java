package com.chazweimer.spacexworks.starship;

import com.chazweimer.spacexworks.registry.ModStarship;
import com.chazweimer.spacexworks.registry.ModWorks;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.Nullable;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.energy.IEnergyStorage;

/**
 * pad_fabricator state: design ID, built segments (bottom-up), construction progress, validation, refund on cancel,
 * carriage Y and per-arm states, launch power, and the Starship fueling/launch logic.
 */
public final class PadFabricatorBlockEntity extends BlockEntity {
    /**
     * My choice, not locked: origin (bore centre) is this many blocks to the fabricator's left, just outside the 27x27 pad.
     * The fabricator stands on the west side of the pad (layout X -14), not on the south side where the flame trench runs out.
     */
    public static final int ORIGIN_DISTANCE = PadLayout.PAD_HALF + 1;
    /** My choice, not locked: steel ingots per segment. */
    public static final int STEEL_PER_SEGMENT = 32;
    /** My choice, not locked: build time per segment. */
    public static final int TICKS_PER_SEGMENT = 100;
    public static final String DESIGN_ID = "starbase_pad_b";

    private int built;            // number of segments completed, in ORDER
    private int building = -1;    // segment index under construction, or -1
    private int progress;
    private int steelPaid;
    private int energy;
    private int carriageY = PadLayout.CARRIAGE_MIN;
    private final int[] arm = {0, 0}; // 0 OPEN, 1 PARTIAL, 2 CLOSED
    public final StarshipFueling fueling = new StarshipFueling(this);
    private int launchCountdown = -1;
    /** Display only (Starship console): last tower catch results since the last liftoff. 0 none, 1 caught, 2 missed. */
    private int boosterCatch;
    private int shipCatch;
    private final CarriageSequence carriageSeq = new CarriageSequence();

    public PadFabricatorBlockEntity(BlockPos pos, BlockState state) {
        super(ModStarship.FABRICATOR_BE.get(), pos, state);
    }

    public Direction facing() {
        BlockState s = getBlockState();
        return s.hasProperty(PadFabricatorBlock.FACING) ? s.getValue(PadFabricatorBlock.FACING) : Direction.NORTH;
    }

    /** Bore centre at pad grade. The fabricator faces the pad. */
    public BlockPos origin() {
        return worldPosition.relative(facing().getClockWise(), ORIGIN_DISTANCE);
    }

    /** Relative layout coords to world. Layout is authored with the tower on the north; rotate by fabricator facing. */
    public BlockPos world(int x, int y, int z) {
        BlockPos o = origin();
        return switch (facing()) {
            case SOUTH -> o.offset(-x, y, -z);
            case EAST -> o.offset(-z, y, x);
            case WEST -> o.offset(z, y, -x);
            default -> o.offset(x, y, z);
        };
    }

    public int built() { return built; }
    public int building() { return building; }
    public int progress() { return progress; }
    public int carriageY() { return carriageY; }
    public int arm(int i) { return arm[i]; }
    public int energy() { return energy; }
    public boolean complete() { return built >= PadLayout.ORDER.size(); }

    public static void serverTick(Level level, BlockPos pos, BlockState state, PadFabricatorBlockEntity be) {
        if (be.building >= 0) {
            be.progress++;
            if (be.progress >= TICKS_PER_SEGMENT) {
                be.placeSegment(PadLayout.ORDER.get(be.building));
                be.built = be.building + 1;
                be.building = -1;
                be.progress = 0;
                be.announce("Segment built: " + PadLayout.ORDER.get(be.built - 1).id + " (" + be.built + "/"
                        + PadLayout.ORDER.size() + ")" + (be.complete() ? ". Pad B complete." : ""));
            }
            be.setChanged();
        }
        be.fueling.tick(level);
        be.tickCarriage();
        if (be.launchCountdown >= 0) {
            be.launchCountdown--;
            if (be.launchCountdown < 0) be.liftoff();
            else if (be.launchCountdown % 20 == 0) be.announce("T-" + (be.launchCountdown / 20 + 1));
        }
    }

    private int countSteel(Player player) {
        int n = 0;
        for (ItemStack s : player.getInventory().items) if (s.is(ModWorks.STEEL_INGOT.get())) n += s.getCount();
        return n;
    }

    private void takeSteel(Player player, int count) {
        for (ItemStack s : player.getInventory().items) {
            if (count <= 0) break;
            if (s.is(ModWorks.STEEL_INGOT.get())) {
                int n = Math.min(count, s.getCount());
                s.shrink(n);
                count -= n;
            }
        }
    }

    public String buildNext(@Nullable Player player) {
        if (building >= 0) {
            return "Building " + PadLayout.ORDER.get(building).id + ": " + (progress * 100 / TICKS_PER_SEGMENT) + "%. " + status();
        }
        if (complete()) return "Pad B complete. " + status();
        String problem = validate();
        if (problem != null) {
            if (!blockers.isEmpty() && level instanceof ServerLevel server) {
                PadBlockerHighlight.show(server, worldPosition, blockers);
                if (blockers.size() > PadBlockerHighlight.MAX_BLOCKS) {
                    problem += " Highlighting the first " + PadBlockerHighlight.MAX_BLOCKS + " blocks.";
                }
            }
            return "Validation failed: " + problem;
        }
        PadLayout.Segment next = PadLayout.ORDER.get(built);
        if (next == PadLayout.Segment.CHOPSTICK_CARRIAGE && built < PadLayout.Segment.TOWER_MODULE_8.ordinal() + 1) {
            return "The carriage needs all 8 tower modules first.";
        }
        if (player != null && !player.getAbilities().instabuild) {
            if (countSteel(player) < STEEL_PER_SEGMENT) {
                return "Need " + STEEL_PER_SEGMENT + " steel ingots for " + next.id + " (have " + countSteel(player) + ").";
            }
            takeSteel(player, STEEL_PER_SEGMENT);
        }
        steelPaid += STEEL_PER_SEGMENT;
        building = built;
        progress = 0;
        setChanged();
        return "Design " + DESIGN_ID + ": building " + next.id + " bottom-up (" + STEEL_PER_SEGMENT + " steel).";
    }

    public String cancel(@Nullable Player player) {
        if (built == 0 && building < 0) return "Nothing to cancel.";
        int refund = steelPaid;
        for (int i = 0; i < built; i++) removeSegment(PadLayout.ORDER.get(i));
        built = 0;
        building = -1;
        progress = 0;
        steelPaid = 0;
        if (player != null && !player.getAbilities().instabuild && refund > 0) {
            ItemStack give = new ItemStack(ModWorks.STEEL_INGOT.get(), refund);
            if (!player.getInventory().add(give)) player.drop(give, false);
        }
        setChanged();
        return "Construction cancelled. Refunded " + refund + " steel ingots.";
    }

    /**
     * Any breakable block or fluid may be cleared. Blocks with a block entity (chests, machines) and unbreakable
     * blocks (bedrock, barrier) remain.
     */
    private boolean canDig(BlockState s, BlockPos p) {
        boolean be = s.hasBlockEntity();
        boolean fluid = s.liquid() || s.getBlock() instanceof net.minecraft.world.level.block.BubbleColumnBlock;
        return PadClearRules.canClear(be, be ? 0 : s.getDestroySpeed(level, p), fluid);
    }

    /** Lowest layout Y the trench pit uses (pit floor). */
    private static final int PIT_FLOOR_Y = PadLayout.TRENCH_BOTTOM;

    /**
     * Positions of {@code next} that must be clear: its own voxels, plus, for the trench pit, the pit interior and the
     * exit trench air. Clearable blocks there are allowed and are removed when the segment is placed.
     */
    private List<BlockPos> clearPositions(PadLayout.Segment next) {
        List<BlockPos> out = new ArrayList<>();
        for (PadLayout.Voxel v : PadLayout.voxels(next)) out.add(world(v.x(), v.y(), v.z()));
        for (int[] a : PadLayout.aboveGradeAir(next)) out.add(world(a[0], a[1], a[2]));
        if (next == PadLayout.Segment.TRENCH_PIT) {
            for (int[] a : PadLayout.pitAir()) out.add(world(a[0], a[1], a[2]));
            for (int[] a : PadLayout.flameTrenchAir()) out.add(world(a[0], a[1], a[2]));
        }
        return out;
    }

    private boolean clearable(BlockState s, BlockPos p) {
        return s.isAir() || s.getBlock() instanceof PadFrameBlock || canDig(s, p);
    }

    private final List<BlockPos> blockers = new ArrayList<>();

    /**
     * Static validation: every voxel of the next segment (and the pit and exit trench air) must be air or clearable.
     * If the pit would reach below the world bottom or bedrock, the pad must go higher.
     */
    public String validate() {
        blockers.clear();
        if (level == null || built >= PadLayout.ORDER.size()) return null;
        PadLayout.Segment next = PadLayout.ORDER.get(built);
        if (next == PadLayout.Segment.TRENCH_PIT && origin().getY() + PIT_FLOOR_Y < level.getMinBuildHeight()) {
            return "the trench pit would go below the bottom of the world (pit floor Y "
                    + (origin().getY() + PIT_FLOOR_Y) + ", world bottom Y " + level.getMinBuildHeight()
                    + "). Build the fabricator higher.";
        }
        BlockPos bedrock = null;
        java.util.Set<BlockPos> seen = new java.util.HashSet<>();
        List<String> listed = new ArrayList<>();
        for (BlockPos p : clearPositions(next)) {
            if (!level.isLoaded(p)) return "segment " + next.id + " is not loaded";
            BlockState s = level.getBlockState(p);
            if (clearable(s, p)) continue;
            if (!seen.add(p.immutable())) continue;
            blockers.add(p.immutable());
            if (s.getDestroySpeed(level, p) < 0 && bedrock == null) bedrock = p;
            if (listed.size() < PadClearRules.MAX_LISTED) {
                var id = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(s.getBlock());
                listed.add(PadClearRules.blocker(s.getBlock().getName().getString() + " [" + id + "]",
                        p.getX(), p.getY(), p.getZ()));
            }
        }
        return PadClearRules.message(next.id, blockers.size(), listed,
                bedrock == null ? null : bedrock.toShortString());
    }

    /** Removes a clearable block without drops, to avoid item lag. */
    private void digTerrain(BlockPos p) {
        if (level == null || !level.isLoaded(p)) return;
        BlockState s = level.getBlockState(p);
        if (!s.isAir() && !(s.getBlock() instanceof PadFrameBlock) && canDig(s, p)) {
            level.setBlock(p, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(),
                    Block.UPDATE_CLIENTS | Block.UPDATE_SUPPRESS_DROPS);
        }
    }

    /** Checks formed segments still match their manifests. */
    public String checkFormed() {
        if (level == null) return "";
        List<String> bad = new ArrayList<>();
        for (int i = 0; i < built; i++) {
            PadLayout.Segment s = PadLayout.ORDER.get(i);
            for (PadLayout.Voxel v : PadLayout.voxels(s)) {
                BlockPos p = world(v.x(), v.y(), v.z());
                if (level.isLoaded(p) && !(level.getBlockState(p).getBlock() instanceof PadFrameBlock)
                        && !(level.getBlockState(p).getBlock() instanceof com.chazweimer.spacexworks.works.DelugePlateBlock)
                        && !(level.getBlockState(p).getBlock() instanceof StarshipStageBlock)) {
                    bad.add(s.id);
                    break;
                }
            }
        }
        return bad.isEmpty() ? "all formed segments valid" : "damaged: " + String.join(", ", bad);
    }

    private void placeSegment(PadLayout.Segment s) {
        if (level == null) return;
        if (s == PadLayout.Segment.TRENCH_PIT) {
            // Dig the pit interior and open the exit trench to the sky, including through terrain.
            for (int[] a : PadLayout.pitAir()) digTerrain(world(a[0], a[1], a[2]));
            for (int[] a : PadLayout.flameTrenchAir()) digTerrain(world(a[0], a[1], a[2]));
        }
        if (s != PadLayout.Segment.TRENCH_PIT) {
            // Drain any fluid that flowed back into the pit or exit trench since the first segment.
            for (int[] a : PadLayout.pitAir()) drainFluid(world(a[0], a[1], a[2]));
            for (int[] a : PadLayout.flameTrenchAir()) drainFluid(world(a[0], a[1], a[2]));
        }
        for (int[] a : PadLayout.aboveGradeAir(s)) digTerrain(world(a[0], a[1], a[2]));
        for (PadLayout.Voxel v : PadLayout.voxels(s)) {
            BlockPos p = world(v.x(), v.y(), v.z());
            BlockState current = level.getBlockState(p);
            // A chest or machine placed while this segment was under construction is not destroyed.
            if (!clearable(current, p)) {
                announce("Left " + current.getBlock().getName().getString() + " at " + p.toShortString()
                        + ": it was placed after validation and the fabricator cannot clear it.");
                continue;
            }
            digTerrain(p);
            level.setBlock(p, ModStarship.PAD_FRAME.get().defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_SUPPRESS_DROPS);
        }
        if (s == PadLayout.Segment.OLM_MOUNT) {
            // Phase 3 deluge plate becomes the OLM top: centre of the bore at the deck top.
            level.setBlock(world(0, PadLayout.OLM_TOP - 1, 0),
                    ModWorks.DELUGE_PLATE.get().defaultBlockState(), 3);
        }
        setChanged();
    }

    private void drainFluid(BlockPos p) {
        if (level == null || !level.isLoaded(p)) return;
        BlockState s = level.getBlockState(p);
        if (!s.isAir() && (s.liquid() || s.getBlock() instanceof net.minecraft.world.level.block.BubbleColumnBlock)) {
            digTerrain(p);
        }
    }

    private void removeSegment(PadLayout.Segment s) {
        if (level == null) return;
        for (PadLayout.Voxel v : PadLayout.voxels(s)) {
            BlockPos p = world(v.x(), v.y(), v.z());
            if (level.getBlockState(p).getBlock() instanceof PadFrameBlock) level.setBlock(p, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 2);
        }
        if (s == PadLayout.Segment.OLM_MOUNT) {
            BlockPos p = world(0, PadLayout.OLM_TOP - 1, 0);
            if (level.getBlockState(p).getBlock() instanceof com.chazweimer.spacexworks.works.DelugePlateBlock) {
                level.setBlock(p, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 2);
            }
        }
    }

    /** Booster stand position: bore centre, on the OLM top. */
    public BlockPos boosterPos() { return world(0, PadLayout.OLM_TOP, 0); }
    public BlockPos shipPos() { return boosterPos().above(StarshipSpec.BOOSTER_HEIGHT); }

    public StarshipStageBlockEntity booster() {
        return level != null && level.getBlockEntity(boosterPos()) instanceof StarshipStageBlockEntity b && !b.ship() ? b : null;
    }

    public StarshipStageBlockEntity ship() {
        return level != null && level.getBlockEntity(shipPos()) instanceof StarshipStageBlockEntity s && s.ship() ? s : null;
    }

    public String status() {
        StringBuilder sb = new StringBuilder();
        sb.append("Pad B: ").append(built).append("/").append(PadLayout.ORDER.size()).append(" segments");
        if (building >= 0) sb.append(", building ").append(PadLayout.ORDER.get(building).id);
        sb.append(", ").append(checkFormed());
        sb.append(", carriage Y+").append(carriageY).append(", arms ").append(armName(arm[0])).append("/").append(armName(arm[1]));
        sb.append(", power ").append(energy).append("/").append(StarshipSpec.LAUNCH_RF).append(" RF");
        sb.append(", fueling ").append(fueling.describe());
        StarshipStageBlockEntity b = booster();
        StarshipStageBlockEntity s = ship();
        if (b != null) sb.append(". ").append(StarshipStageBlock.status(level, b));
        if (s != null) sb.append(". ").append(StarshipStageBlock.status(level, s));
        return sb.toString();
    }

    public static String armName(int s) {
        return s == 2 ? "CLOSED" : s == 1 ? "PARTIAL" : "OPEN";
    }

    /**
     * Starts the automatic rise to the ship catch height after a successful booster catch, opening both arms so they
     * are ready for the ship. Speed: see {@link CarriageSequence#TICKS_PER_BLOCK} (my choice, not locked).
     */
    public void startShipCatchRaise() {
        setArm(0, CarriageSequence.ARM_OPEN);
        setArm(1, CarriageSequence.ARM_OPEN);
        int from = carriageY;
        if (carriageSeq.start(carriageY)) {
            announce("Chopsticks open. Carriage rising on its own from Y+" + from + " to the ship catch height Y+"
                    + PadLayout.SHIP_CATCH_Y + ".");
        } else {
            announce("Chopsticks open. Carriage already at the ship catch height Y+" + carriageY + ".");
        }
        setChanged();
    }

    public int launchCountdown() { return launchCountdown; }
    public int boosterCatch() { return boosterCatch; }
    public int shipCatch() { return shipCatch; }

    /** Display only: records the tower catch result for the Starship console. */
    public void recordCatch(boolean booster, boolean caught) {
        if (booster) boosterCatch = caught ? 1 : 2; else shipCatch = caught ? 1 : 2;
        setChanged();
    }

    public boolean carriageAutoMoving() { return carriageSeq.moving(); }

    private void tickCarriage() {
        if (!carriageSeq.moving()) return;
        int next = carriageSeq.tick(carriageY);
        if (next == Integer.MIN_VALUE) return;
        carriageY = next;
        sync();
        if (!carriageSeq.moving()) {
            announce("Carriage reached the ship catch height Y+" + carriageY + ", arms "
                    + armName(arm[0]) + "/" + armName(arm[1]) + ", waiting for the ship.");
        }
    }

    /** Manual set (test command). Cancels any automatic rise. */
    public void setCarriageY(int y) {
        carriageSeq.cancel();
        carriageY = Math.max(PadLayout.CARRIAGE_MIN, Math.min(PadLayout.CARRIAGE_MAX, y));
        sync();
    }

    public void setArm(int i, int state) {
        arm[i] = Math.max(0, Math.min(2, state));
        sync();
    }

    public boolean towerReady() {
        return built >= PadLayout.Segment.CHOPSTICK_CARRIAGE.ordinal() + 1;
    }

    public void announce(String text) {
        com.chazweimer.spacexworks.SpaceXWorks.LOGGER.info("[Pad B {}] {}", worldPosition.toShortString(), text);
        if (level instanceof ServerLevel server) {
            for (var p : server.players()) {
                if (p.blockPosition().distSqr(worldPosition) < 512 * 512) p.sendSystemMessage(Component.literal(text));
            }
        }
    }

    private void sync() {
        setChanged();
        if (level != null) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
    }

    // ---- launch ----
    public String startLaunch() {
        if (!complete()) return "Pad B is not complete (" + built + "/" + PadLayout.ORDER.size() + ").";
        StarshipStageBlockEntity b = booster();
        StarshipStageBlockEntity s = ship();
        if (b == null) return "No Super Heavy on the OLM.";
        if (s == null) return "No Starship stacked on the Super Heavy.";
        if (!b.enginesReady() || !s.enginesReady()) return "Raptors missing: booster " + b.engines() + "/33, ship " + s.engines() + "/6.";
        if (!fueling.ready()) return "Not fueled: " + fueling.describe();
        if (!b.fullLoad() || !s.fullLoad()) return "Propellant short: booster " + b.propellant() + " mB, ship " + s.propellant() + " mB.";
        if (energy < StarshipSpec.LAUNCH_RF) {
            return "Launch refused: needs " + StarshipSpec.LAUNCH_RF + " RF, has " + energy + " RF.";
        }
        launchCountdown = 10 * 20;
        boosterCatch = 0;
        shipCatch = 0;
        return "Go for launch: 10 s countdown.";
    }

    private void liftoff() {
        if (!(level instanceof ServerLevel server)) return;
        StarshipStageBlockEntity b = booster();
        StarshipStageBlockEntity s = ship();
        if (b == null || s == null) {
            announce("Launch aborted: stack missing.");
            return;
        }
        if (energy < StarshipSpec.LAUNCH_RF) {
            announce("Launch refused at ignition: needs " + StarshipSpec.LAUNCH_RF + " RF, has " + energy + " RF.");
            return;
        }
        energy -= StarshipSpec.LAUNCH_RF;
        boolean deluge = com.chazweimer.spacexworks.works.Deluge.tryFire(server, world(0, PadLayout.OLM_TOP - 1, 0));
        BlockPos bp = boosterPos();
        level.removeBlock(shipPos(), false);
        level.removeBlock(bp, false);
        StarshipFlightEntity flight = new StarshipFlightEntity(server, bp, StarshipFlightEntity.MODE_STACK);
        server.addFreshEntity(flight);
        fueling.reset();
        announce("Ignition: 10,000,000 RF charged. Starship liftoff" + (deluge ? ", deluge firing." : "."));
        sync();
    }

    public void addEnergy(int rf) {
        energy = Math.max(0, Math.min(StarshipSpec.LAUNCH_RF, energy + rf));
        setChanged();
    }

    private final IEnergyStorage energyStorage = new IEnergyStorage() {
        @Override public int receiveEnergy(int toReceive, boolean simulate) {
            int n = Math.max(0, Math.min(toReceive, StarshipSpec.LAUNCH_RF - energy));
            if (!simulate && n > 0) { energy += n; setChanged(); }
            return n;
        }
        @Override public int extractEnergy(int maxExtract, boolean simulate) { return 0; }
        @Override public int getEnergyStored() { return energy; }
        @Override public int getMaxEnergyStored() { return StarshipSpec.LAUNCH_RF; }
        @Override public boolean canExtract() { return false; }
        @Override public boolean canReceive() { return true; }
    };

    public IEnergyStorage energyStorage() { return energyStorage; }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putInt("Built", built);
        tag.putInt("Building", building);
        tag.putInt("Progress", progress);
        tag.putInt("SteelPaid", steelPaid);
        tag.putInt("Energy", energy);
        tag.putInt("CarriageY", carriageY);
        tag.putInt("Arm0", arm[0]);
        tag.putInt("Arm1", arm[1]);
        tag.putInt("Countdown", launchCountdown);
        tag.putInt("BoosterCatch", boosterCatch);
        tag.putInt("ShipCatch", shipCatch);
        carriageSeq.save(tag);
        fueling.save(tag);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        built = tag.getInt("Built");
        building = tag.contains("Building") ? tag.getInt("Building") : -1;
        progress = tag.getInt("Progress");
        steelPaid = tag.getInt("SteelPaid");
        energy = tag.getInt("Energy");
        carriageY = tag.contains("CarriageY") ? tag.getInt("CarriageY") : PadLayout.CARRIAGE_MIN;
        arm[0] = tag.getInt("Arm0");
        arm[1] = tag.getInt("Arm1");
        launchCountdown = tag.contains("Countdown") ? tag.getInt("Countdown") : -1;
        boosterCatch = tag.getInt("BoosterCatch");
        shipCatch = tag.getInt("ShipCatch");
        fueling.load(tag);
        carriageSeq.load(tag);
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return saveWithoutMetadata(registries);
    }

    @Override
    public net.minecraft.network.protocol.Packet<net.minecraft.network.protocol.game.ClientGamePacketListener> getUpdatePacket() {
        return net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket.create(this);
    }
}
