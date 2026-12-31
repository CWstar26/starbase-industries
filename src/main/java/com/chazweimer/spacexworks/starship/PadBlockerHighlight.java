package com.chazweimer.spacexworks.starship;

import com.chazweimer.spacexworks.SpaceXWorks;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Block;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import org.joml.Vector3f;

/** Server-sent red outlines around blocks that stopped a Pad B fabricator, lasting 10 seconds. */
@EventBusSubscriber(modid = SpaceXWorks.MOD_ID)
public final class PadBlockerHighlight {
    static final int DURATION_TICKS = 200;
    static final int INTERVAL_TICKS = 10;
    static final int MAX_BLOCKS = 128;
    private static final int FULL_OUTLINE_BLOCKS = 32;
    private static final DustParticleOptions RED = new DustParticleOptions(new Vector3f(1.0F, 0.05F, 0.05F), 1.8F);
    private static final List<double[]> FULL = PadClearRules.outline(true);
    private static final List<double[]> CORNERS = PadClearRules.outline(false);

    private static final class Mark {
        final BlockPos pos;
        final Block block;
        Mark(BlockPos pos, Block block) { this.pos = pos.immutable(); this.block = block; }
    }

    private static final class Entry {
        final List<Mark> marks = new ArrayList<>();
        int age;
    }

    private static final Map<ServerLevel, Map<BlockPos, Entry>> ACTIVE = new IdentityHashMap<>();

    private PadBlockerHighlight() {}

    static void show(ServerLevel level, BlockPos fabricator, List<BlockPos> blockers) {
        Entry e = new Entry();
        for (BlockPos p : blockers) {
            if (e.marks.size() >= MAX_BLOCKS) break;
            if (level.isLoaded(p)) e.marks.add(new Mark(p, level.getBlockState(p).getBlock()));
        }
        Map<BlockPos, Entry> map = ACTIVE.computeIfAbsent(level, k -> new HashMap<>());
        Entry old = map.get(fabricator);
        // The test command retries repeatedly within one tick; keep the running highlight instead of resending.
        if (old != null && old.age == 0 && same(old, e)) return;
        map.put(fabricator.immutable(), e);
        emit(level, e);
    }

    private static boolean same(Entry a, Entry b) {
        if (a.marks.size() != b.marks.size()) return false;
        for (int i = 0; i < a.marks.size(); i++) {
            if (!a.marks.get(i).pos.equals(b.marks.get(i).pos)) return false;
        }
        return true;
    }

    private static void emit(ServerLevel level, Entry e) {
        List<ServerPlayer> players = level.players();
        if (players.isEmpty()) return;
        int i = 0;
        for (Mark m : e.marks) {
            List<double[]> points = i++ < FULL_OUTLINE_BLOCKS ? FULL : CORNERS;
            if (!level.isLoaded(m.pos)) continue;
            for (ServerPlayer player : players) {
                if (player.blockPosition().distSqr(m.pos) > 128 * 128) continue;
                for (double[] o : points) {
                    level.sendParticles(player, RED, true, m.pos.getX() + o[0], m.pos.getY() + o[1],
                            m.pos.getZ() + o[2], 0, 0, 0, 0, 0);
                }
            }
        }
    }

    @SubscribeEvent
    public static void onLevelTick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level) || ACTIVE.isEmpty()) return;
        Map<BlockPos, Entry> map = ACTIVE.get(level);
        if (map == null) return;
        var it = map.entrySet().iterator();
        while (it.hasNext()) {
            Entry e = it.next().getValue();
            e.age++;
            if (e.age >= DURATION_TICKS) {
                it.remove();
                continue;
            }
            if (e.age % INTERVAL_TICKS == 0) {
                e.marks.removeIf(m -> level.isLoaded(m.pos) && level.getBlockState(m.pos).getBlock() != m.block);
                if (e.marks.isEmpty()) it.remove();
                else emit(level, e);
            }
        }
        if (map.isEmpty()) ACTIVE.remove(level);
    }

    @SubscribeEvent
    public static void onUnload(LevelEvent.Unload event) {
        if (event.getLevel() instanceof ServerLevel level) ACTIVE.remove(level);
    }
}
