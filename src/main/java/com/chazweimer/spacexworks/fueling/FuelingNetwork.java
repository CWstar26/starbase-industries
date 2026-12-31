package com.chazweimer.spacexworks.fueling;

import com.chazweimer.spacexworks.falcon.StrongbackBlock;
import com.chazweimer.spacexworks.falcon.StrongbackPorts;
import com.chazweimer.spacexworks.processing.ProcessPortBlock;
import com.chazweimer.spacexworks.processing.ProcessPortBlockEntity;
import com.chazweimer.spacexworks.propellant.PropellantId;
import com.chazweimer.spacexworks.registry.ModFluids;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.Capabilities;

/**
 * Finds the lines from a strongback back to the tank farm.
 *
 * <p>A line starts at the block on the back face of a strongback port (LOX on block 1, RP-1 on block 4) and runs
 * through cryo pipes, fueling pumps and other mods' pipes, up to {@link Phase2Tuning#PIPE_RANGE_BLOCKS} blocks, to a
 * formed propellant storage tank. A line needs at least one fueling pump on it. LN2 is taken from any LN2 tank on
 * the LOX line, the RP-1 line, or a line on the back face of the power port (block 7).
 */
public final class FuelingNetwork {
    private FuelingNetwork() {}

    public static final class Line {
        public final List<TankFarmBlockEntity> tanks = new ArrayList<>();
        public final List<FuelingPumpBlockEntity> pumps = new ArrayList<>();
        public boolean connected;

        public boolean hasPump() { return !pumps.isEmpty(); }

        @Nullable
        public FuelingPumpBlockEntity poweredPump() {
            for (FuelingPumpBlockEntity p : pumps) if (p.hasPower()) return p;
            return null;
        }

        public int stored(java.util.function.Predicate<TankFarmBlockEntity> which) {
            int n = 0;
            for (TankFarmBlockEntity t : tanks) if (which.test(t)) n += t.amount();
            return n;
        }
    }

    public static boolean isLoxTank(TankFarmBlockEntity t) {
        PropellantId id = PropellantId.fromFluid(t.fluid());
        return id != null && id.isFlightPropellant() && id.path().startsWith("densified_lox");
    }

    public static boolean isRp1Tank(TankFarmBlockEntity t) {
        PropellantId id = PropellantId.fromFluid(t.fluid());
        return id != null && id.isFlightPropellant() && id.path().startsWith("densified_rp1");
    }

    public static boolean isLn2Tank(TankFarmBlockEntity t) {
        return t.isLn2() || (t.amount() <= 0 && false);
    }

    /** Other mods' pipes: a block with a fluid capability whose name says pipe/tube/duct/conduit. */
    static boolean modPipe(Level level, BlockPos pos, BlockState s) {
        if (s.isAir() || s.hasBlockEntity() && level.getBlockEntity(pos) instanceof TankFarmBlockEntity) return false;
        String path = BuiltInRegistries.BLOCK.getKey(s.getBlock()).getPath();
        if (!(path.contains("pipe") || path.contains("tube") || path.contains("duct") || path.contains("conduit"))) return false;
        if (level.getCapability(Capabilities.FluidHandler.BLOCK, pos, null) != null) return true;
        for (Direction d : Direction.values()) {
            if (level.getCapability(Capabilities.FluidHandler.BLOCK, pos, d) != null) return true;
        }
        return false;
    }

    @Nullable
    static TankFarmBlockEntity tankAt(Level level, BlockPos pos) {
        BlockState s = level.getBlockState(pos);
        if (level.getBlockEntity(pos) instanceof TankFarmBlockEntity t) return t.isFormed() ? t : null;
        if (s.getBlock() instanceof ProcessPortBlock && level.getBlockEntity(pos) instanceof ProcessPortBlockEntity port
                && port.host() instanceof TankFarmBlockEntity t) {
            return t;
        }
        if (s.getBlock() instanceof TankFarmCasingBlock) {
            for (int y = 0; y < Phase2Tuning.TANK_HEIGHT; y++) {
                for (int x = -2; x <= 2; x++) {
                    for (int z = -2; z <= 2; z++) {
                        BlockPos p = pos.offset(x, -y, z);
                        if (level.isLoaded(p) && level.getBlockEntity(p) instanceof TankFarmBlockEntity t
                                && t.isFormed() && t.contains(pos)) return t;
                    }
                }
            }
        }
        return null;
    }

    static boolean conduit(Level level, BlockPos pos) {
        BlockState s = level.getBlockState(pos);
        if (s.getBlock() instanceof CryoPipeBlock || s.getBlock() instanceof FuelingPumpBlock) return true;
        return modPipe(level, pos, s);
    }

    /** Traces the line starting at the back-face neighbour of strongback port {@code port}. */
    public static Line trace(Level level, BlockPos strongbackBase, StrongbackPorts.Port port) {
        Line line = new Line();
        Direction pad = StrongbackBlock.padDirection(level, strongbackBase);
        if (pad == null) return line;
        BlockPos portBlock = strongbackBase.above(StrongbackPorts.dy(port));
        BlockPos start = portBlock.relative(pad.getOpposite());
        if (!level.isLoaded(start)) return line;
        Set<Long> seen = new HashSet<>();
        Set<BlockPos> tanks = new HashSet<>();
        ArrayDeque<BlockPos> queue = new ArrayDeque<>();
        Map<Long, Integer> dist = new HashMap<>();
        // The start block may itself be a tank touching the port.
        TankFarmBlockEntity direct = tankAt(level, start);
        if (direct != null) {
            line.connected = true;
            line.tanks.add(direct);
            return line; // touching tank: no pump on the line
        }
        if (!conduit(level, start)) return line;
        queue.add(start);
        dist.put(start.asLong(), 1);
        seen.add(start.asLong());
        while (!queue.isEmpty()) {
            BlockPos p = queue.poll();
            int d = dist.get(p.asLong());
            line.connected = true;
            if (level.getBlockEntity(p) instanceof FuelingPumpBlockEntity pump) line.pumps.add(pump);
            for (Direction dir : Direction.values()) {
                BlockPos n = p.relative(dir);
                if (!level.isLoaded(n) || seen.contains(n.asLong())) continue;
                TankFarmBlockEntity tank = tankAt(level, n);
                if (tank != null) {
                    seen.add(n.asLong());
                    if (tanks.add(tank.getBlockPos())) line.tanks.add(tank);
                    continue;
                }
                if (d + 1 > Phase2Tuning.PIPE_RANGE_BLOCKS) continue;
                if (!conduit(level, n)) continue;
                seen.add(n.asLong());
                dist.put(n.asLong(), d + 1);
                queue.add(n);
            }
        }
        return line;
    }

    /** Phase 4: traces a line from an explicit start block (the Starship test mount's ports). Same rules as the strongback. */
    public static Line traceFrom(Level level, BlockPos start) {
        Line line = new Line();
        if (!level.isLoaded(start)) return line;
        Set<Long> seen = new HashSet<>();
        Set<BlockPos> tanks = new HashSet<>();
        ArrayDeque<BlockPos> queue = new ArrayDeque<>();
        Map<Long, Integer> dist = new HashMap<>();
        TankFarmBlockEntity direct = tankAt(level, start);
        if (direct != null) {
            line.connected = true;
            line.tanks.add(direct);
            return line;
        }
        if (!conduit(level, start)) return line;
        queue.add(start);
        dist.put(start.asLong(), 1);
        seen.add(start.asLong());
        while (!queue.isEmpty()) {
            BlockPos p = queue.poll();
            int d = dist.get(p.asLong());
            line.connected = true;
            if (level.getBlockEntity(p) instanceof FuelingPumpBlockEntity pump) line.pumps.add(pump);
            for (Direction dir : Direction.values()) {
                BlockPos n = p.relative(dir);
                if (!level.isLoaded(n) || seen.contains(n.asLong())) continue;
                TankFarmBlockEntity tank = tankAt(level, n);
                if (tank != null) {
                    seen.add(n.asLong());
                    if (tanks.add(tank.getBlockPos())) line.tanks.add(tank);
                    continue;
                }
                if (d + 1 > Phase2Tuning.PIPE_RANGE_BLOCKS) continue;
                if (!conduit(level, n)) continue;
                seen.add(n.asLong());
                dist.put(n.asLong(), d + 1);
                queue.add(n);
            }
        }
        return line;
    }

    public static boolean isMethaneTank(TankFarmBlockEntity t) {
        return t.isMethane();
    }

    public static Line loxLine(Level level, BlockPos base) { return trace(level, base, StrongbackPorts.Port.LOX); }
    public static Line rp1Line(Level level, BlockPos base) { return trace(level, base, StrongbackPorts.Port.RP1); }

    /** LN2 tanks reachable from the LOX, RP-1 or power port lines. */
    public static List<TankFarmBlockEntity> ln2Tanks(Level level, BlockPos base) {
        List<TankFarmBlockEntity> out = new ArrayList<>();
        Set<BlockPos> seen = new HashSet<>();
        for (StrongbackPorts.Port port : StrongbackPorts.Port.values()) {
            for (TankFarmBlockEntity t : trace(level, base, port).tanks) {
                if (t.isLn2() && seen.add(t.getBlockPos())) out.add(t);
            }
        }
        return out;
    }

    /** Pumps on the LN2 lines (lines that reach an LN2 tank). */
    public static List<FuelingPumpBlockEntity> ln2Pumps(Level level, BlockPos base) {
        List<FuelingPumpBlockEntity> out = new ArrayList<>();
        Set<BlockPos> seen = new HashSet<>();
        for (StrongbackPorts.Port port : StrongbackPorts.Port.values()) {
            Line line = trace(level, base, port);
            boolean ln2 = line.tanks.stream().anyMatch(TankFarmBlockEntity::isLn2);
            if (!ln2) continue;
            for (FuelingPumpBlockEntity p : line.pumps) if (seen.add(p.getBlockPos())) out.add(p);
        }
        return out;
    }

    public static int ln2Stored(Level level, BlockPos base) {
        int n = 0;
        for (TankFarmBlockEntity t : ln2Tanks(level, base)) n += t.amount();
        return n;
    }

    /** Removes up to {@code mb} LN2 from reachable LN2 tanks. Returns mB removed. */
    public static int drainLn2(Level level, BlockPos base, int mb) {
        int left = mb;
        for (TankFarmBlockEntity t : ln2Tanks(level, base)) {
            if (left <= 0) break;
            left -= t.extract(left, true).getAmount();
        }
        return mb - left;
    }

    public static boolean isLn2Fluid(net.minecraft.world.level.material.Fluid f) {
        return f == ModFluids.LIQUID_NITROGEN.still().get();
    }
}
