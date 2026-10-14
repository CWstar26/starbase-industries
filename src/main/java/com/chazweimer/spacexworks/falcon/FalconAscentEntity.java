package com.chazweimer.spacexworks.falcon;

import com.chazweimer.spacexworks.registry.ModFalcon;
import com.chazweimer.spacexworks.registry.ModGigaBay;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;

public final class FalconAscentEntity extends Entity {
    private BlockPos consolePos = BlockPos.ZERO;
    private double anchorX;
    private double anchorZ;
    private int startY;
    private int age;
    private double posY;
    private double speed = ASCENT_START_SPEED;
    /** True for the visible landing burn at FlightTimeline.LANDING_BURN_VISIBLE (same entity and renderer, flying down). */
    private boolean descending;
    private int landY;

    /** Approved overnight vote: climb start speed, blocks/tick. */
    public static final double ASCENT_START_SPEED = 0.1D;
    /** Approved overnight vote: climb acceleration, blocks/tick per tick. */
    public static final double ASCENT_ACCEL = 0.01D;
    /** Approved overnight vote: hand off to simulation this many blocks above the pad. */
    public static final double VISUAL_RANGE_BLOCKS = 64.0D;
    /** Approved overnight vote: hard cap on visible climb, ticks. */
    public static final int ASCENT_MAX_TICKS = 200;
    /** Heavy pad-smoke window (first second). */
    private static final int PAD_SMOKE_TICKS = 20;
    // Approved per-tick counts (ignition burst of 40 flame / 60 smoke stays in LaunchConsoleBlockEntity).
    private static final int PAD_FLAME_PER_TICK = 8;
    private static final int PAD_SMOKE_PER_TICK = 15;
    private static final int CLIMB_FLAME_PER_TICK = 6;
    private static final int CLIMB_SMOKE_PER_TICK = 4;

    /** Telemetry speed in blocks/second, rounded. */
    public static int telemetrySpeed(double blocksPerTick) {
        return (int) Math.round(blocksPerTick * 20.0D);
    }

    public FalconAscentEntity(EntityType<?> type, Level level) {
        super(type, level);
        setNoGravity(true);
        noPhysics = true;
    }

    public FalconAscentEntity(Level level, BlockPos console, double x, double y, double z) {
        this(ModFalcon.ASCENT.get(), level);
        consolePos = console.immutable();
        anchorX = x;
        anchorZ = z;
        startY = (int) Math.floor(y);
        posY = startY;
        setPos(x, y, z);
    }

    /** The returning booster, placed LANDING_BURN_HEIGHT above its landing spot. */
    public static FalconAscentEntity descent(Level level, BlockPos console, BlockPos spot) {
        FalconAscentEntity e = new FalconAscentEntity(level, console, spot.getX() + 0.5D,
                spot.getY() + FlightTimeline.LANDING_BURN_HEIGHT, spot.getZ() + 0.5D);
        e.descending = true;
        e.landY = spot.getY();
        e.startY = spot.getY();
        e.posY = spot.getY() + FlightTimeline.LANDING_BURN_HEIGHT;
        e.speed = FlightTimeline.landingStartSpeed();
        // Q38: fins open for the landing burn (folded during the climb). Opening speed unlocked: set at once.
        e.setFinAngle(FIN_OPEN);
        return e;
    }

    public boolean descending() {
        return descending;
    }

    private void tickDescent(ServerLevel server, LaunchConsoleBlockEntity console) {
        age++;
        setLegDeploy(FlightTimeline.legDeploy(age)); // Q42: last 2 s of the 6 s burn
        double height = FlightTimeline.landingHeight(age);
        speed = Math.max(0.0D, FlightTimeline.landingStartSpeed() - FlightTimeline.landingDecel() * age);
        posY = landY + height;
        setPos(anchorX, posY, anchorZ);
        // Landing burn: flame from the bells pointing down, plus ground smoke in the last 2 seconds.
        server.sendParticles(ModGigaBay.ENGINE_FLAME.get(), anchorX, posY - 0.3D, anchorZ,
                PAD_FLAME_PER_TICK, 0.4D, 0.6D, 0.4D, 0.08D);
        server.sendParticles(ModGigaBay.LAUNCH_SMOKE.get(), anchorX, posY - 1.0D, anchorZ,
                CLIMB_SMOKE_PER_TICK, 0.5D, 0.5D, 0.5D, 0.02D);
        if (height < 8.0D) {
            server.sendParticles(ModGigaBay.LAUNCH_SMOKE.get(), anchorX, landY + 0.3D, anchorZ,
                    PAD_SMOKE_PER_TICK, 3.0D, 0.2D, 3.0D, 0.05D);
        }
        if (age % 10 == 0) {
            console.noteTelemetry((int) Math.floor(height), telemetrySpeed(speed));
        }
        if (age >= FlightTimeline.LANDING_BURN_TICKS) {
            com.chazweimer.spacexworks.SpaceXWorks.LOGGER.info("Falcon booster touchdown after {} ticks of landing burn", age);
            console.completeLanding();
            discard();
        }
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide()) {
            legDeployO = legDeployC;
            legDeployC = legDeploy();
            return;
        }
        if (descending) {
            if (level() instanceof ServerLevel server
                    && server.getBlockEntity(consolePos) instanceof LaunchConsoleBlockEntity console) {
                tickDescent(server, console);
            } else {
                discard();
            }
            return;
        }
        if (!(level() instanceof ServerLevel server)) {
            return;
        }
        if (!(server.getBlockEntity(consolePos) instanceof LaunchConsoleBlockEntity console)) {
            discard();
            return;
        }
        if (console.holdingDown()) {
            // Idea 6: clamped on the pad, engines lit.
            setPos(anchorX, posY, anchorZ);
            server.sendParticles(ModGigaBay.ENGINE_FLAME.get(), anchorX, posY + 0.2D, anchorZ,
                    PAD_FLAME_PER_TICK, 0.6D, 0.3D, 0.6D, 0.05D);
            server.sendParticles(ModGigaBay.LAUNCH_SMOKE.get(), anchorX, startY + 0.3D, anchorZ,
                    PAD_SMOKE_PER_TICK, 4.0D, 0.2D, 4.0D, 0.05D);
            return;
        }
        age++;
        speed += ASCENT_ACCEL;
        posY += speed;
        setPos(anchorX, posY, anchorZ);
        if (age <= PAD_SMOKE_TICKS) {
            // On the pad: flame at the bells, smoke rolling sideways along the ground.
            server.sendParticles(ModGigaBay.ENGINE_FLAME.get(), anchorX, posY + 0.2D, anchorZ,
                    PAD_FLAME_PER_TICK, 0.6D, 0.3D, 0.6D, 0.05D);
            server.sendParticles(ModGigaBay.LAUNCH_SMOKE.get(), anchorX, startY + 0.3D, anchorZ,
                    PAD_SMOKE_PER_TICK, 4.0D, 0.2D, 4.0D, 0.05D);
        } else {
            // Clear of the pad: flame and smoke trail from the engine bells.
            server.sendParticles(ModGigaBay.ENGINE_FLAME.get(), anchorX, posY + 0.2D, anchorZ,
                    CLIMB_FLAME_PER_TICK, 0.4D, 0.3D, 0.4D, 0.05D);
            server.sendParticles(ModGigaBay.LAUNCH_SMOKE.get(), anchorX, posY, anchorZ,
                    CLIMB_SMOKE_PER_TICK, 0.5D, 0.3D, 0.5D, 0.02D);
        }
        double climbed = posY - startY;
        if (age % 10 == 0) {
            console.noteTelemetry((int) Math.floor(climbed), telemetrySpeed(speed));
        }
        if (climbed >= VISUAL_RANGE_BLOCKS || age > ASCENT_MAX_TICKS) {
            com.chazweimer.spacexworks.SpaceXWorks.LOGGER.info("Falcon ascent handoff after {} ticks, {} blocks above pad", age, String.format("%.2f", climbed));
            console.ascentHandoff();
            discard();
        }
    }

    /** Idea 1: booster soot stage (0..BoosterHistory.SOOT_STAGES), synced so the renderer can pick a texture. */
    private static final net.minecraft.network.syncher.EntityDataAccessor<Integer> SOOT =
            SynchedEntityData.defineId(FalconAscentEntity.class, net.minecraft.network.syncher.EntityDataSerializers.INT);

    public int sootStage() {
        return entityData.get(SOOT);
    }

    public void setSootStage(int stage) {
        entityData.set(SOOT, Math.max(0, Math.min(BoosterHistory.SOOT_STAGES, stage)));
    }

    /** Grid fins aboard (locked: 4 when the vehicle has them, else 0), synced so the renderer draws them only then. */
    public static final int GRID_FIN_COUNT = 4;
    /** Fin hinge angle, degrees: 0 folded, 90 open (outward). Stays 0 until Q38 (animation) is answered. */
    public static final float FIN_FOLDED = 0.0F;
    public static final float FIN_OPEN = 90.0F;

    private static final net.minecraft.network.syncher.EntityDataAccessor<Integer> GRID_FINS =
            SynchedEntityData.defineId(FalconAscentEntity.class, net.minecraft.network.syncher.EntityDataSerializers.INT);
    private static final net.minecraft.network.syncher.EntityDataAccessor<Float> FIN_ANGLE =
            SynchedEntityData.defineId(FalconAscentEntity.class, net.minecraft.network.syncher.EntityDataSerializers.FLOAT);

    public int gridFins() {
        return entityData.get(GRID_FINS);
    }

    public boolean hasGridFins() {
        return gridFins() > 0;
    }

    /** From the vehicle's fin slot: present -> GRID_FIN_COUNT, absent -> 0. */
    public void setGridFins(boolean present) {
        entityData.set(GRID_FINS, present ? GRID_FIN_COUNT : 0);
    }

    /** Landing legs installed (renderer shows them only then). */
    private static final net.minecraft.network.syncher.EntityDataAccessor<Boolean> LEGS =
            SynchedEntityData.defineId(FalconAscentEntity.class, net.minecraft.network.syncher.EntityDataSerializers.BOOLEAN);
    /** Q42: leg deploy progress 0 folded .. 1 deployed, synced. */
    private static final net.minecraft.network.syncher.EntityDataAccessor<Float> LEG_DEPLOY =
            SynchedEntityData.defineId(FalconAscentEntity.class, net.minecraft.network.syncher.EntityDataSerializers.FLOAT);
    /** Client-side previous/current progress for partial-tick interpolation. */
    private float legDeployO;
    private float legDeployC;

    public boolean hasLegs() {
        return entityData.get(LEGS);
    }

    public void setLegs(boolean present) {
        entityData.set(LEGS, present);
    }

    public float legDeploy() {
        return entityData.get(LEG_DEPLOY);
    }

    public void setLegDeploy(float progress) {
        entityData.set(LEG_DEPLOY, Math.max(0.0F, Math.min(1.0F, progress)));
    }

    /** Leg angle for rendering, interpolated with partialTick. */
    /** Synced leg deploy progress 0..1, interpolated with partialTick (client). */
    public float legProgress(float partialTick) {
        float t = Math.max(0.0F, Math.min(1.0F, partialTick));
        return Math.max(0.0F, Math.min(1.0F, legDeployO + (legDeployC - legDeployO) * t));
    }

    public float legAngle(float partialTick) {
        return FlightTimeline.legAngle(legDeployO, legDeployC, partialTick);
    }

    public float finAngle() {
        return entityData.get(FIN_ANGLE);
    }

    public void setFinAngle(float degrees) {
        entityData.set(FIN_ANGLE, Math.max(FIN_FOLDED, Math.min(FIN_OPEN, degrees)));
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(SOOT, 0);
        builder.define(GRID_FINS, 0);
        builder.define(FIN_ANGLE, FIN_FOLDED);
        builder.define(LEGS, false);
        builder.define(LEG_DEPLOY, 0.0F);
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        consolePos = BlockPos.of(tag.getLong("Console"));
        anchorX = tag.getDouble("X");
        anchorZ = tag.getDouble("Z");
        startY = tag.getInt("StartY");
        age = tag.getInt("Age");
        posY = tag.contains("PosY") ? tag.getDouble("PosY") : startY;
        speed = tag.contains("Speed") ? tag.getDouble("Speed") : ASCENT_START_SPEED;
        descending = tag.getBoolean("Descending");
        landY = tag.getInt("LandY");
        setSootStage(tag.getInt("Soot"));
        entityData.set(GRID_FINS, Math.max(0, Math.min(GRID_FIN_COUNT, tag.getInt("GridFins"))));
        setFinAngle(tag.getFloat("FinAngle"));
        setLegs(tag.getBoolean("Legs"));
        setLegDeploy(tag.getFloat("LegDeploy"));
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        tag.putLong("Console", consolePos.asLong());
        tag.putDouble("X", anchorX);
        tag.putDouble("Z", anchorZ);
        tag.putInt("StartY", startY);
        tag.putInt("Age", age);
        tag.putDouble("PosY", posY);
        tag.putDouble("Speed", speed);
        tag.putBoolean("Descending", descending);
        tag.putInt("LandY", landY);
        tag.putInt("Soot", sootStage());
        tag.putInt("GridFins", gridFins());
        tag.putFloat("FinAngle", finAngle());
        tag.putBoolean("Legs", hasLegs());
        tag.putFloat("LegDeploy", legDeploy());
    }

    @Override
    public boolean isPickable() {
        return false;
    }
}
