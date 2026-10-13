package com.chazweimer.spacexworks.boiloff;

import com.chazweimer.spacexworks.SpaceXWorks;
import com.chazweimer.spacexworks.propellant.BoilOffMath;
import com.chazweimer.spacexworks.propellant.PropellantId;
import com.chazweimer.spacexworks.registry.ModTags;
import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import org.jetbrains.annotations.Nullable;

/**
 * Tracks loaded storage tanks and applies boil-off on the 5-minute tick.
 * Unloaded chunks are dropped from this map, so missed checks are not caught up.
 * Tanks outside {@code spacexworks:propellant_storage} and {@code spacexworks:insulated_tanks} are ignored.
 * Only densified LOX and densified RP-1 boil. Coolant and catalyst do not.
 */
public final class BoilOffRuntime {
    private static final Map<ServerLevel, BoilOffRuntime> RUNTIMES = new WeakHashMap<>();

    private final ArrayDeque<Long> queue = new ArrayDeque<>();
    private final Set<Long> queued = new HashSet<>();
    private final Map<BlockPos, Boolean> tanks = new HashMap<>();

    public static BoilOffRuntime get(ServerLevel level) {
        return RUNTIMES.computeIfAbsent(level, ignored -> new BoilOffRuntime());
    }

    public void enqueue(long chunkKey) {
        if (queued.add(chunkKey)) {
            queue.addLast(chunkKey);
        }
    }

    public void forgetChunk(long chunkKey) {
        queued.remove(chunkKey);
        queue.remove(chunkKey);
        int chunkX = ChunkPos.getX(chunkKey);
        int chunkZ = ChunkPos.getZ(chunkKey);
        tanks.keySet().removeIf(pos -> (pos.getX() >> 4) == chunkX && (pos.getZ() >> 4) == chunkZ);
    }

    public void tick(ServerLevel level) {
        long gameTime = level.getGameTime();
        if (gameTime % BoilOffMath.SCAN_INTERVAL_TICKS == 0L) {
            scanSome(level);
        }
        if (gameTime != 0L && gameTime % BoilOffMath.TICKS_PER_CHECK == 0L) {
            apply(level);
        }
    }

    private void scanSome(ServerLevel level) {
        int scanned = 0;
        while (scanned < BoilOffMath.CHUNKS_PER_SCAN && !queue.isEmpty()) {
            long chunkKey = queue.removeFirst();
            queued.remove(chunkKey);
            int chunkX = ChunkPos.getX(chunkKey);
            int chunkZ = ChunkPos.getZ(chunkKey);
            if (!level.getChunkSource().hasChunk(chunkX, chunkZ)) {
                continue;
            }
            try {
                scanChunk(level, level.getChunk(chunkX, chunkZ));
            } catch (RuntimeException exception) {
                SpaceXWorks.LOGGER.warn("Propellant boil-off skipped chunk {}, {}: {}", chunkX, chunkZ, exception.toString());
            }
            enqueue(chunkKey);
            scanned++;
        }
    }

    private void scanChunk(ServerLevel level, LevelChunk chunk) {
        long chunkKey = chunk.getPos().toLong();
        int chunkX = ChunkPos.getX(chunkKey);
        int chunkZ = ChunkPos.getZ(chunkKey);
        Set<BlockPos> seen = new HashSet<>();
        for (BlockEntity blockEntity : chunk.getBlockEntities().values()) {
            BlockPos pos = blockEntity.getBlockPos();
            if (consider(level, pos)) {
                seen.add(pos);
            }
        }
        tanks.keySet().removeIf(pos -> (pos.getX() >> 4) == chunkX && (pos.getZ() >> 4) == chunkZ && !seen.contains(pos));
    }

    private boolean consider(ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        boolean insulated = state.is(ModTags.INSULATED_TANKS);
        if (!insulated && !state.is(ModTags.PROPELLANT_STORAGE)) {
            tanks.remove(pos);
            return false;
        }
        IFluidHandler handler = findHandler(level, pos);
        if (handler == null || !containsBoilOff(handler)) {
            tanks.remove(pos);
            return false;
        }
        tanks.put(pos, insulated);
        return true;
    }

    private void apply(ServerLevel level) {
        BoilOffSavedData saved = BoilOffSavedData.get(level);
        Iterator<Map.Entry<BlockPos, Boolean>> iterator = tanks.entrySet().iterator();
        while (iterator.hasNext()) {
            Map.Entry<BlockPos, Boolean> entry = iterator.next();
            BlockPos pos = entry.getKey();
            if (!level.isLoaded(pos)) {
                iterator.remove();
                continue;
            }
            BlockState state = level.getBlockState(pos);
            boolean insulated = state.is(ModTags.INSULATED_TANKS);
            if (!insulated && !state.is(ModTags.PROPELLANT_STORAGE)) {
                iterator.remove();
                saved.clearPos(pos);
                continue;
            }
            IFluidHandler handler = findHandler(level, pos);
            if (handler == null) {
                iterator.remove();
                saved.clearPos(pos);
                continue;
            }
            boil(pos, handler, insulated, saved);
        }
    }

    private static void boil(BlockPos pos, IFluidHandler handler, boolean insulated, BoilOffSavedData saved) {
        Map<Fluid, Integer> totals = new HashMap<>();
        for (int tank = 0; tank < handler.getTanks(); tank++) {
            FluidStack stack = handler.getFluidInTank(tank);
            if (stack.isEmpty() || !boilsOff(stack.getFluid())) {
                continue;
            }
            totals.merge(stack.getFluid(), stack.getAmount(), Integer::sum);
        }
        Set<String> present = new HashSet<>();
        for (Map.Entry<Fluid, Integer> entry : totals.entrySet()) {
            PropellantId id = PropellantId.fromFluid(entry.getKey());
            if (id == null || !id.boilsOff()) {
                continue;
            }
            String fluidId = id.path();
            present.add(fluidId);
            int numerator = insulated ? id.tier().insulatedNumerator() : id.tier().boilNumerator();
            BoilOffMath.Step step = BoilOffMath.step(entry.getValue(), saved.remainder(pos, fluidId), numerator);
            if (step.drained() > 0) {
                handler.drain(new FluidStack(entry.getKey(), step.drained()), IFluidHandler.FluidAction.EXECUTE);
            }
            saved.setRemainder(pos, fluidId, step.remainder());
        }
        saved.retain(pos, present);
    }

    private static boolean containsBoilOff(IFluidHandler handler) {
        for (int tank = 0; tank < handler.getTanks(); tank++) {
            FluidStack stack = handler.getFluidInTank(tank);
            if (!stack.isEmpty() && boilsOff(stack.getFluid())) {
                return true;
            }
        }
        return false;
    }

    private static boolean boilsOff(Fluid fluid) {
        PropellantId id = PropellantId.fromFluid(fluid);
        return id != null && id.boilsOff();
    }

    @Nullable
    private static IFluidHandler findHandler(ServerLevel level, BlockPos pos) {
        IFluidHandler handler = level.getCapability(Capabilities.FluidHandler.BLOCK, pos, (Direction) null);
        if (handler != null) {
            return handler;
        }
        for (Direction direction : Direction.values()) {
            handler = level.getCapability(Capabilities.FluidHandler.BLOCK, pos, direction);
            if (handler != null) {
                return handler;
            }
        }
        return null;
    }
}
