package com.chazweimer.spacexworks.starship;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;

/**
 * Recovery lock: the tower catches both the booster and the ship 1:1.
 * Booster catch: carriage at the booster top (~Y +92 on the 20-block mount), arms close on the booster, then the
 * carriage lowers it onto the OLM. Ship catch: carriage near Y +140, arms close on the ship and stack it on the booster.
 * My choice, not locked: the arms must be OPEN or PARTIAL and the carriage within 4 blocks of the catch height when
 * the vehicle arrives; the catch then closes both arms.
 */
public final class TowerCatch implements StarshipCatch.Handler {
    private TowerCatch() {}

    public static void install() {
        StarshipCatch.PadCatchHandler.HANDLER = new TowerCatch();
    }

    public static PadFabricatorBlockEntity findPad(ServerLevel level, BlockPos near) {
        for (BlockPos p : BlockPos.betweenClosed(near.offset(-48, -160, -48), near.offset(48, 32, 48))) {
            BlockEntity be = level.isLoaded(p) ? level.getBlockEntity(p) : null;
            if (be instanceof PadFabricatorBlockEntity f && f.boosterPos().distSqr(near) < 64) return f;
        }
        return null;
    }

    @Override
    public boolean tryCatch(ServerLevel level, StarshipFlightEntity vehicle, boolean booster) {
        PadFabricatorBlockEntity pad = findPad(level, vehicle.pad());
        if (pad == null || !pad.towerReady()) return false;
        boolean caught = tryCatchAt(pad, level, booster);
        pad.recordCatch(booster, caught);
        return caught;
    }

    private boolean tryCatchAt(PadFabricatorBlockEntity pad, ServerLevel level, boolean booster) {
        int want = booster ? PadLayout.boosterCatchY() : PadLayout.SHIP_CATCH_Y;
        if (Math.abs(pad.carriageY() - want) > 4) {
            pad.announce("Catch missed: carriage at Y+" + pad.carriageY() + ", needs Y+" + want + ".");
            return false;
        }
        if (pad.arm(0) == 2 && pad.arm(1) == 2) {
            pad.announce("Catch missed: chopstick arms were already closed.");
            return false;
        }
        pad.setArm(0, 2);
        pad.setArm(1, 2);
        BlockPos place = booster ? pad.boosterPos() : pad.shipPos();
        if (booster && pad.booster() != null) return false;
        if (!booster && pad.booster() == null) {
            pad.announce("Ship catch: no booster on the OLM to stack the ship on. Ship held by the arms.");
        }
        if (!level.getBlockState(place).isAir() && !(level.getBlockEntity(place) instanceof StarshipStageBlockEntity)) {
            return false;
        }
        level.setBlock(place, (booster ? com.chazweimer.spacexworks.registry.ModStarship.SUPER_HEAVY
                : com.chazweimer.spacexworks.registry.ModStarship.STARSHIP_SHIP).get().defaultBlockState(), 3);
        if (level.getBlockEntity(place) instanceof StarshipStageBlockEntity stage) {
            stage.setEngines(stage.enginesNeeded());
        }
        pad.announce((booster ? "Booster caught by the chopsticks at Y+" : "Ship caught by the chopsticks at Y+")
                + pad.carriageY() + (booster ? ". Super Heavy set down on the OLM." : ". Ship stacked on the booster."));
        // Locked (Chaz, Dec 30, 9:59 PM): after a successful booster catch the carriage rises on its own to the ship
        // catch height and opens its arms. A missed booster catch returns above, so the carriage stays put.
        if (booster) pad.startShipCatchRaise();
        return true;
    }
}
