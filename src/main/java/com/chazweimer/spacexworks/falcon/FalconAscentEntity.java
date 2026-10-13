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
    // Per-tick counts are fractions of the ignition burst (40 flame, 60 smoke).
    private static final int FLAME_PER_TICK = 10;      // 40 / 4
    private static final int SMOKE_PAD_PER_TICK = 30;  // 60 / 2
    private static final int SMOKE_PER_TICK = 15;      // 60 / 4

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

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide()) {
            return;
        }
        age++;
        speed += ASCENT_ACCEL;
        posY += speed;
        setPos(anchorX, posY, anchorZ);
        if (!(level() instanceof ServerLevel server)) {
            return;
        }
        if (!(server.getBlockEntity(consolePos) instanceof LaunchConsoleBlockEntity console)) {
            discard();
            return;
        }
        server.sendParticles(ModGigaBay.ENGINE_FLAME.get(), anchorX, posY + 0.2D, anchorZ,
                FLAME_PER_TICK, 0.6D, 0.3D, 0.6D, 0.05D);
        server.sendParticles(ModGigaBay.LAUNCH_SMOKE.get(), anchorX, posY + 0.5D, anchorZ,
                age <= PAD_SMOKE_TICKS ? SMOKE_PAD_PER_TICK : SMOKE_PER_TICK, 2.0D, 0.5D, 2.0D, 0.02D);
        double climbed = posY - startY;
        if (age % 10 == 0) {
            console.noteTelemetry((int) Math.floor(climbed), telemetrySpeed(speed));
        }
        if (climbed >= VISUAL_RANGE_BLOCKS || age > ASCENT_MAX_TICKS) {
            com.chazweimer.spacexworks.SpaceXWorks.LOGGER.info("Falcon ascent handoff after {} ticks, {} blocks above pad", age, String.format("%.2f", climbed));
            console.finishFlight();
            discard();
        }
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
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
    }

    @Override
    public boolean isPickable() {
        return false;
    }
}
