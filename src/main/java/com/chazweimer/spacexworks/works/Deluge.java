package com.chazweimer.spacexworks.works;

import com.chazweimer.spacexworks.registry.ModWorks;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Deluge (locked 24a-d): no tower. Two water tanks (3x3x4, 100,000 mB each) and modified-Raptor pressurizers that
 * hold LN2 from the tank farm. When a launch lifts off from a deluge plate, 50,000 mB water and 5,000 mB LN2 are
 * used and pad soot builds one stage slower. My choice, not locked: tanks and pressurizers count within 32 blocks
 * of the plate, and the deluge needs at least one formed tank and one pressurizer.
 */
public final class Deluge {
    private Deluge() {}

    public record Found(List<DelugeTankBlockEntity> tanks, List<DelugeTankBlockEntity> pressurizers) {
        public int water() { return tanks.stream().mapToInt(DelugeTankBlockEntity::fluid).sum(); }
        public int ln2() { return pressurizers.stream().mapToInt(DelugeTankBlockEntity::fluid).sum(); }
    }

    public static boolean isPlate(BlockState s) {
        return s.getBlock() instanceof DelugePlateBlock;
    }

    public static Found find(ServerLevel level, BlockPos plate) {
        List<DelugeTankBlockEntity> tanks = new ArrayList<>();
        List<DelugeTankBlockEntity> press = new ArrayList<>();
        int r = Phase3Tuning.DELUGE_RANGE;
        for (BlockPos p : BlockPos.betweenClosed(plate.offset(-r, -8, -r), plate.offset(r, 8, r))) {
            if (!level.isLoaded(p)) continue;
            if (level.getBlockEntity(p) instanceof DelugeTankBlockEntity be && be.isFormed()) {
                if (be.pressurizer()) press.add(be);
                else tanks.add(be);
            }
        }
        return new Found(tanks, press);
    }

    /** Fires the deluge if the pad centre is a deluge plate with enough water and LN2. Returns true if it fired. */
    public static boolean tryFire(ServerLevel level, BlockPos padCenter) {
        if (!isPlate(level.getBlockState(padCenter))) return false;
        Found f = find(level, padCenter);
        if (f.tanks().isEmpty() || f.pressurizers().isEmpty()) return false;
        if (f.water() < Phase3Tuning.DELUGE_WATER_PER_LAUNCH || f.ln2() < Phase3Tuning.DELUGE_LN2_PER_LAUNCH) return false;
        int need = Phase3Tuning.DELUGE_WATER_PER_LAUNCH;
        for (DelugeTankBlockEntity t : f.tanks()) need -= t.drainFluid(need);
        int ln2 = Phase3Tuning.DELUGE_LN2_PER_LAUNCH;
        for (DelugeTankBlockEntity p : f.pressurizers()) ln2 -= p.drainFluid(ln2);
        level.sendParticles(ParticleTypes.CLOUD, padCenter.getX() + 0.5, padCenter.getY() + 1.2, padCenter.getZ() + 0.5,
                200, 3.0, 0.5, 3.0, 0.05);
        level.sendParticles(ParticleTypes.SPLASH, padCenter.getX() + 0.5, padCenter.getY() + 1.2, padCenter.getZ() + 0.5,
                200, 3.0, 0.5, 3.0, 0.2);
        return true;
    }

}
