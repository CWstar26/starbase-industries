package com.chazweimer.spacexworks.falcon;

import com.chazweimer.spacexworks.registry.ModFalcon;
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
        setPos(x, y, z);
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide()) {
            return;
        }
        age++;
        setPos(anchorX, startY + age, anchorZ);
        if (!(level() instanceof ServerLevel server)) {
            return;
        }
        if (!(server.getBlockEntity(consolePos) instanceof LaunchConsoleBlockEntity console)) {
            discard();
            return;
        }
        if (age % 10 == 0) {
            console.noteTelemetry(age);
        }
        double range = consolePos.getX() + 0.5D;
        double height = consolePos.getY() + 0.5D;
        double depth = consolePos.getZ() + 0.5D;
        if (age > 80 || distanceToSqr(range, height, depth) > 64.0D * 64.0D) {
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
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        tag.putLong("Console", consolePos.asLong());
        tag.putDouble("X", anchorX);
        tag.putDouble("Z", anchorZ);
        tag.putInt("StartY", startY);
        tag.putInt("Age", age);
    }

    @Override
    public boolean isPickable() {
        return false;
    }
}
