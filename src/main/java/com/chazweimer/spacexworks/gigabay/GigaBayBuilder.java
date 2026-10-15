package com.chazweimer.spacexworks.gigabay;

import com.chazweimer.spacexworks.gigabay.GigaBayAutoBuild.Part;
import com.chazweimer.spacexworks.gigabay.GigaBayAutoBuild.Step;
import com.chazweimer.spacexworks.registry.ModGigaBay;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/**
 * vis-5: survival Giga Bay auto-build, started when a player places the controller. Checks the whole space and the
 * player's inventory first; only then takes the blocks (none in creative) and hands the queue to the controller,
 * which places one block per tick.
 */
public final class GigaBayBuilder {
    private GigaBayBuilder() {}

    /** Bay-local axes from the controller's FACING (its front faces the player who placed it). */
    public static Direction inward(Direction facing) { return facing.getOpposite(); }
    public static Direction right(Direction facing) { return inward(facing).getClockWise(); }

    public static BlockPos world(BlockPos controller, Direction facing, int x, int y, int z) {
        return controller.relative(right(facing), x - GigaBayAutoBuild.CONTROLLER_X).above(y - GigaBayAutoBuild.PORT_Y)
                .relative(inward(facing), z);
    }

    public static Block block(Part part) {
        return switch (part) {
            case FRAME -> ModGigaBay.FRAME.get();
            case CASING -> ModGigaBay.CASING.get();
            case ENERGY_PORT -> ModGigaBay.ENERGY_PORT.get();
            case ITEM_PORT -> ModGigaBay.ITEM_PORT.get();
            case FLUID_PORT -> ModGigaBay.FLUID_PORT.get();
        };
    }

    public static BlockState state(Part part, Direction facing) {
        BlockState s = block(part).defaultBlockState();
        return s.hasProperty(GigaBayPortBlock.FACING) ? s.setValue(GigaBayPortBlock.FACING, facing) : s;
    }

    /** Already the right block (casing spots also accept glass, as the structure check does). */
    public static boolean correct(Part part, BlockState s) {
        return s.is(block(part)) || (part == Part.CASING && s.is(ModGigaBay.GLASS.get()));
    }

    public static boolean free(BlockState s) {
        return s.isAir() || (s.canBeReplaced() && s.getFluidState().isEmpty());
    }

    /** Ordinary terrain the bottom layer may dig into (vanilla tags). */
    public static boolean terrain(BlockState s) {
        return s.is(net.minecraft.tags.BlockTags.DIRT) || s.is(net.minecraft.tags.BlockTags.BASE_STONE_OVERWORLD)
                || s.is(net.minecraft.tags.BlockTags.SAND) || s.is(net.minecraft.tags.BlockTags.MINEABLE_WITH_SHOVEL);
    }

    public static GigaBayAutoBuild.Action action(net.minecraft.world.level.Level level, BlockPos p, Step st) {
        BlockState s = level.getBlockState(p);
        return GigaBayAutoBuild.action(st.y(), new GigaBayAutoBuild.Found(s.isAir(), s.canBeReplaced(), correct(st.part(), s),
                s.hasBlockEntity() || level.getBlockEntity(p) != null, !s.getFluidState().isEmpty(),
                s.getDestroySpeed(level, p) < 0, s.is(net.neoforged.neoforge.common.Tags.Blocks.ORES), terrain(s)));
    }

    /**
     * Digs one ground block as if mined: its drops pop out in front of the controller (outside the bay), none in creative.
     */
    public static void dig(ServerLevel level, BlockPos p, BlockPos dropAt, boolean drops) {
        BlockState s = level.getBlockState(p);
        if (drops) {
            for (ItemStack st : Block.getDrops(s, level, p, null)) Block.popResource(level, dropAt, st);
        }
        level.levelEvent(2001, p, Block.getId(s)); // break particles and sound
        level.setBlock(p, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
    }

    public static ItemStack item(Part part, int count) {
        return new ItemStack(block(part).asItem(), count);
    }

    /** Called once when a player places the controller (server side). */
    public static void onPlaced(ServerLevel level, BlockPos pos, BlockState ctrl, Player player) {
        if (!(level.getBlockEntity(pos) instanceof GigaBayControllerBlockEntity bay)) return;
        if (GigaBayStructure.find(level, pos) != null) return; // a bay is already standing around it: nothing to build
        Direction facing = ctrl.getValue(GigaBayControllerBlock.FACING);
        List<Step> toPlace = new ArrayList<>();
        for (Step st : GigaBayAutoBuild.steps()) {
            BlockPos p = world(pos, facing, st.x(), st.y(), st.z());
            if (level.isOutsideBuildHeight(p) || !level.isLoaded(p)) {
                player.sendSystemMessage(Component.translatable("message.spacexworks.giga_bay.autobuild.outside", p.toShortString()));
                return;
            }
            switch (action(level, p, st)) {
                case SKIP -> { continue; } // already there: skipped and not charged
                case BLOCKED -> {
                    player.sendSystemMessage(blocked(level.getBlockState(p), p));
                    return;
                }
                default -> toPlace.add(st); // placed, or (bottom layer only) dug out of the ground and placed
            }
        }
        List<BlockPos> clear = new ArrayList<>();
        for (GigaBayAutoBuild.Cell c : GigaBayAutoBuild.inside()) {
            BlockPos p = world(pos, facing, c.x(), c.y(), c.z());
            if (level.isOutsideBuildHeight(p) || !level.isLoaded(p)) {
                player.sendSystemMessage(Component.translatable("message.spacexworks.giga_bay.autobuild.outside", p.toShortString()));
                return;
            }
            BlockState s = level.getBlockState(p);
            if (s.isAir()) continue;
            if (!free(s)) { // inside is never dug; fluids are refused
                player.sendSystemMessage(blocked(s, p));
                return;
            }
            clear.add(p.immutable()); // grass, snow layers etc. inside: cleared for free so the bay can form
        }
        if (toPlace.isEmpty() && clear.isEmpty()) return;
        Map<Part, Integer> required = GigaBayAutoBuild.required(toPlace);
        GigaBayAutoBuild.Plan plan = GigaBayAutoBuild.plan(required, count(player), player.getAbilities().instabuild);
        if (!plan.start()) {
            Map<Part, String> names = new EnumMap<>(Part.class);
            for (Part p : Part.values()) names.put(p, block(p).getName().getString());
            player.sendSystemMessage(Component.translatable("message.spacexworks.giga_bay.autobuild.missing",
                    GigaBayAutoBuild.describe(plan.missing(), names)));
            return;
        }
        take(player, plan.take());
        bay.beginBuild(toPlace, clear, facing, !plan.take().isEmpty(), !player.getAbilities().instabuild, player.getUUID());
        player.sendSystemMessage(Component.translatable("message.spacexworks.giga_bay.autobuild.started", toPlace.size()));
    }

    private static Component blocked(BlockState s, BlockPos p) {
        return Component.translatable("message.spacexworks.giga_bay.autobuild.blocked", s.getBlock().getName(), p.toShortString());
    }

    /** Bay blocks the player carries (main inventory and off hand). */
    public static Map<Part, Integer> count(Player player) {
        Map<Part, Integer> have = new EnumMap<>(Part.class);
        for (ItemStack st : stacks(player)) {
            for (Part p : Part.values()) {
                if (!st.isEmpty() && st.is(block(p).asItem())) have.merge(p, st.getCount(), Integer::sum);
            }
        }
        return have;
    }

    private static List<ItemStack> stacks(Player player) {
        List<ItemStack> out = new ArrayList<>(player.getInventory().items);
        out.addAll(player.getInventory().offhand);
        return out;
    }

    private static void take(Player player, Map<Part, Integer> take) {
        for (Map.Entry<Part, Integer> e : take.entrySet()) {
            int left = e.getValue();
            for (ItemStack st : stacks(player)) {
                if (left <= 0) break;
                if (st.is(block(e.getKey()).asItem())) {
                    int n = Math.min(left, st.getCount());
                    st.shrink(n);
                    left -= n;
                }
            }
        }
        player.getInventory().setChanged();
    }
}
