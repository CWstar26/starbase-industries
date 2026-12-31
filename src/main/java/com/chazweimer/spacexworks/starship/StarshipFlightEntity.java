package com.chazweimer.spacexworks.starship;

import com.chazweimer.spacexworks.registry.ModGigaBay;
import com.chazweimer.spacexworks.registry.ModStarship;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;

/**
 * Starship in flight, reusing the Falcon ascent speeds. Modes:
 * STACK climbs from the pad; at the separation altitude the ship splits off and keeps climbing to orbit while the
 * booster flips for boost-back. Booster and ship return modes descend toward the tower for the chopstick catches.
 *
 * <p>TODO recovery lock (tower catches both booster and ship 1:1): the catch itself is done by the tower carriage.
 */
public final class StarshipFlightEntity extends Entity {
    public static final int MODE_STACK = 0;
    public static final int MODE_SHIP = 1;
    public static final int MODE_BOOSTER_RETURN = 2;
    public static final int MODE_SHIP_RETURN = 3;
    public static final int MODE_BOOSTER_SEPARATED = 4;

    /** Same climb profile as the Falcon ascent (approved overnight vote). */
    public static final double START_SPEED = 0.1D;
    public static final double ACCEL = 0.01D;
    /** My choice, not locked: hot staging separation this many blocks above the pad. */
    public static final double SEPARATION_ALTITUDE = 96.0D;
    /** My choice, not locked: the ship counts as in orbit this many blocks above the pad. */
    public static final double ORBIT_ALTITUDE = 220.0D;
    /** My choice, not locked: return starts this many blocks above the catch height. */
    public static final double RETURN_HEIGHT = 110.0D;
    public static final double DESCENT_SPEED = 0.45D;
    /** My choice, not locked: ship waits this long after orbit before descending (60 s). */
    public static final int SHIP_HOLD_TICKS = 1200;

    private static final EntityDataAccessor<Integer> MODE =
            SynchedEntityData.defineId(StarshipFlightEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> SHIP_LIFT =
            SynchedEntityData.defineId(StarshipFlightEntity.class, EntityDataSerializers.INT);

    private BlockPos pad = BlockPos.ZERO;
    private double anchorX;
    private double anchorZ;
    private int startY;
    private int age;
    private double posY;
    private double speed = START_SPEED;
    private double catchY;
    private boolean separated;
    private boolean orbitAnnounced;
    private int holdTicks;

    public StarshipFlightEntity(EntityType<?> type, Level level) {
        super(type, level);
        setNoGravity(true);
        noPhysics = true;
    }

    public StarshipFlightEntity(Level level, BlockPos pad, int mode) {
        this(ModStarship.FLIGHT.get(), level);
        this.pad = pad.immutable();
        anchorX = pad.getX() + 0.5D;
        anchorZ = pad.getZ() + 0.5D;
        startY = pad.getY();
        posY = startY;
        setPos(anchorX, posY, anchorZ);
        setMode(mode);
    }

    public int mode() { return entityData.get(MODE); }
    public void setMode(int mode) { entityData.set(MODE, mode); }
    /** Blocks the ship has lifted above the booster after separation (visual). */
    public int shipLift() { return entityData.get(SHIP_LIFT); }
    public BlockPos pad() { return pad; }
    public double catchY() { return catchY; }

    /** Starts a return: places the vehicle RETURN_HEIGHT above the catch point. */
    /** Turns this flying vehicle around into a return descent, keeping it where it is if it is already above the start height. */
    private void beginReturn(int returnMode, double targetCatchY) {
        double from = posY;
        setMode(returnMode);
        age = 0;
        startReturn(targetCatchY);
        if (from > posY) {
            posY = from;
            setPos(anchorX, posY, anchorZ);
        }
    }

    public void startReturn(double catchY) {
        this.catchY = catchY;
        posY = catchY + RETURN_HEIGHT;
        setPos(anchorX, posY, anchorZ);
    }

    public void setAnchor(BlockPos p) {
        pad = p.immutable();
        anchorX = p.getX() + 0.5D;
        anchorZ = p.getZ() + 0.5D;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(MODE, MODE_STACK);
        builder.define(SHIP_LIFT, 0);
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide() || !(level() instanceof ServerLevel server)) return;
        age++;
        int mode = mode();
        if (mode == MODE_STACK || mode == MODE_SHIP || mode == MODE_BOOSTER_SEPARATED) {
            speed += ACCEL;
            if (mode == MODE_BOOSTER_SEPARATED) {
                // Booster after hot staging: slows, then falls away. Recovery is the tower catch on its return.
                posY += Math.max(-0.6D, 0.6D - age * 0.03D);
                entityData.set(SHIP_LIFT, shipLift() + 1);
            } else {
                posY += speed;
            }
            setPos(anchorX, posY, anchorZ);
            server.sendParticles(ModGigaBay.ENGINE_FLAME.get(), anchorX, posY + 0.2D, anchorZ, 10, 1.5D, 0.4D, 1.5D, 0.05D);
            if (age <= 20) {
                server.sendParticles(ModGigaBay.LAUNCH_SMOKE.get(), anchorX, startY + 0.3D, anchorZ, 20, 6.0D, 0.3D, 6.0D, 0.05D);
            }
            double climbed = posY - startY;
            if (mode == MODE_STACK && !separated && climbed >= SEPARATION_ALTITUDE) {
                separated = true;
                StarshipFlightEntity ship = new StarshipFlightEntity(server, pad, MODE_SHIP);
                ship.posY = posY + StarshipSpec.BOOSTER_HEIGHT;
                ship.startY = startY;
                ship.speed = speed;
                ship.setPos(anchorX, ship.posY, anchorZ);
                server.addFreshEntity(ship);
                setMode(MODE_BOOSTER_SEPARATED);
                age = 0;
                announce(server, "Hot staging: Starship separated from Super Heavy at " + (int) climbed + " blocks.");
            }
            if (mode == MODE_SHIP && !orbitAnnounced && posY - startY >= ORBIT_ALTITUDE) {
                orbitAnnounced = true;
                announce(server, "Starship reached orbit (" + (int) (posY - startY) + " blocks above the pad).");
                // Ship return: comes back from orbit to the tower for the ship catch.
                beginReturn(MODE_SHIP_RETURN, pad.getY() - PadLayout.OLM_TOP + PadLayout.SHIP_CATCH_Y);
                holdTicks = SHIP_HOLD_TICKS;
                announce(server, "Starship returning from orbit to the tower for the catch.");
                return;
            }
            if (mode == MODE_BOOSTER_SEPARATED && age > 80) {
                // Booster return: after the boost-back it comes down to the tower for the chopstick catch.
                beginReturn(MODE_BOOSTER_RETURN, pad.getY() + StarshipSpec.BOOSTER_HEIGHT);
                announce(server, "Super Heavy boost-back: returning to the tower for the catch.");
                return;
            }
            if (age > 1200) discard();
            return;
        }
        // Returns: descend to the catch height, then hand over to the tower carriage.
        if (mode == MODE_SHIP_RETURN && holdTicks > 0) {
            // My choice, not locked: the ship stays up for 60 s after orbit so the booster can be caught first
            // and the carriage moved to the ship catch height.
            holdTicks--;
            return;
        }
        posY -= DESCENT_SPEED;
        setPos(anchorX, posY, anchorZ);
        server.sendParticles(ModGigaBay.ENGINE_FLAME.get(), anchorX, posY - 0.3D, anchorZ, 8, 1.2D, 0.4D, 1.2D, 0.06D);
        if (posY <= catchY) {
            posY = catchY;
            setPos(anchorX, posY, anchorZ);
            boolean caught = StarshipCatch.tryCatch(server, this, mode == MODE_BOOSTER_RETURN);
            if (!caught) {
                announce(server, (mode == MODE_BOOSTER_RETURN ? "Super Heavy" : "Starship")
                        + " reached the tower but the chopsticks were not ready: no catch.");
            }
            discard();
        }
    }

    private void announce(ServerLevel server, String text) {
        for (var p : server.players()) {
            if (p.distanceToSqr(anchorX, p.getY(), anchorZ) < 512 * 512) p.sendSystemMessage(net.minecraft.network.chat.Component.literal(text));
        }
        com.chazweimer.spacexworks.SpaceXWorks.LOGGER.info(text);
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return distance < 512 * 512;
    }

    @Override
    public AABB getBoundingBoxForCulling() {
        return new AABB(getX() - 16, getY() - 2, getZ() - 16, getX() + 16, getY() + StarshipSpec.STACK_HEIGHT + 16, getZ() + 16);
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        pad = BlockPos.of(tag.getLong("Pad"));
        anchorX = tag.getDouble("X");
        anchorZ = tag.getDouble("Z");
        startY = tag.getInt("StartY");
        age = tag.getInt("Age");
        posY = tag.getDouble("PosY");
        speed = tag.getDouble("Speed");
        catchY = tag.getDouble("CatchY");
        separated = tag.getBoolean("Separated");
        orbitAnnounced = tag.getBoolean("Orbit");
        holdTicks = tag.getInt("Hold");
        setMode(tag.getInt("Mode"));
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        tag.putLong("Pad", pad.asLong());
        tag.putDouble("X", anchorX);
        tag.putDouble("Z", anchorZ);
        tag.putInt("StartY", startY);
        tag.putInt("Age", age);
        tag.putDouble("PosY", posY);
        tag.putDouble("Speed", speed);
        tag.putDouble("CatchY", catchY);
        tag.putBoolean("Separated", separated);
        tag.putBoolean("Orbit", orbitAnnounced);
        tag.putInt("Hold", holdTicks);
        tag.putInt("Mode", mode());
    }

    @Override
    public boolean isPickable() {
        return false;
    }
}
