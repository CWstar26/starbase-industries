package com.chazweimer.spacexworks.dev;

import com.chazweimer.spacexworks.falcon.ConsolePart;
import com.chazweimer.spacexworks.falcon.LaunchConsoleBlock;
import com.chazweimer.spacexworks.gigabay.GigaBayControllerBlock;
import com.chazweimer.spacexworks.gigabay.GigaBayControllerBlockEntity;
import com.chazweimer.spacexworks.gigabay.GigaBayPortBlock;
import com.chazweimer.spacexworks.registry.ModFalcon;
import com.chazweimer.spacexworks.registry.ModGigaBay;
import com.chazweimer.spacexworks.registry.ModMerlin;
import com.chazweimer.spacexworks.stand.HorizontalTestStandBlock;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/**
 * TEST SHORTCUT (op level 2, creative only): /spacexworks_test buildall builds the whole test setup on the ground in
 * front of the player, facing them: the formed Giga Bay, the 7x7 launch pad with the 57-tall strongback and the 2x2
 * launch console beside its base, the vertical
 * test stand and the horizontal test stand. Layout from {@link BuildAllLayout}; refuses if any block of it is taken.
 */
public final class BuildAllCommand {
    private BuildAllCommand() {}

    public static int run(CommandSourceStack source) throws CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        if (!player.isCreative()) {
            source.sendFailure(Component.literal("TEST SHORTCUT: buildall is creative-only; switch to creative mode first"));
            return 0;
        }
        ServerLevel level = source.getLevel();
        Direction forward = player.getDirection();
        Direction right = forward.getClockWise();
        BlockPos origin = player.blockPosition();
        for (BuildAllLayout.Box box : BuildAllLayout.boxes()) {
            for (int r = box.r0(); r <= box.r1(); r++) {
                for (int u = box.u0(); u <= box.u1(); u++) {
                    for (int f = box.f0(); f <= box.f1(); f++) {
                        BlockPos p = at(origin, forward, right, r, u, f);
                        if (level.isOutsideBuildHeight(p) || !level.isLoaded(p)) {
                            source.sendFailure(Component.literal("TEST SHORTCUT: buildall refused: the " + box.name()
                                    + " would reach outside the loaded world at " + p.toShortString()));
                            return 0;
                        }
                        BlockState s = level.getBlockState(p);
                        if (!s.isAir() && !s.canBeReplaced()) {
                            source.sendFailure(Component.literal("TEST SHORTCUT: buildall refused: "
                                    + s.getBlock().getName().getString() + " at " + p.toShortString() + " blocks the "
                                    + box.name() + ". Clear the area or stand somewhere flat and open."));
                            return 0;
                        }
                    }
                }
            }
        }
        Direction toPlayer = forward.getOpposite();
        List<BlockPos> placed = new ArrayList<>();
        BlockPos controller = null;
        for (BuildAllLayout.Placement pl : BuildAllLayout.placements()) {
            if (pl.kind() == BuildAllLayout.Kind.CONSOLE_PART) {
                continue; // placed with the console's main cell below
            }
            BlockPos p = at(origin, forward, right, pl.right(), pl.up(), pl.forward());
            BlockState state = switch (pl.kind()) {
                case BAY_FRAME -> ModGigaBay.FRAME.get().defaultBlockState();
                case BAY_CASING -> ModGigaBay.CASING.get().defaultBlockState();
                // Controller and ports face the player, as when placed by them from here.
                case BAY_CONTROLLER -> ModGigaBay.CONTROLLER.get().defaultBlockState().setValue(GigaBayControllerBlock.FACING, toPlayer);
                case BAY_ENERGY_PORT -> ModGigaBay.ENERGY_PORT.get().defaultBlockState().setValue(GigaBayPortBlock.FACING, toPlayer);
                case BAY_ITEM_PORT -> ModGigaBay.ITEM_PORT.get().defaultBlockState().setValue(GigaBayPortBlock.FACING, toPlayer);
                case BAY_FLUID_PORT -> ModGigaBay.FLUID_PORT.get().defaultBlockState().setValue(GigaBayPortBlock.FACING, toPlayer);
                case PAD -> ModFalcon.LAUNCH_PAD_BLOCK.get().defaultBlockState();
                case STRONGBACK -> ModFalcon.STRONGBACK_BLOCK.get().defaultBlockState();
                // Faces the player, as when they place it from here: main cell bottom-left, extending to their right.
                case CONSOLE -> ModFalcon.CONSOLE_BLOCK.get().defaultBlockState()
                        .setValue(LaunchConsoleBlock.FACING, toPlayer).setValue(LaunchConsoleBlock.PART, ConsolePart.MAIN);
                case CONSOLE_PART -> throw new IllegalStateException("console parts are placed with the main cell");
                case TEST_STAND -> ModMerlin.TEST_STAND_BLOCK.get().defaultBlockState();
                // Same facing a player placing it from here gets (nozzle and deflector away from them).
                case HORIZONTAL_TEST_STAND -> ModMerlin.HORIZONTAL_TEST_STAND_BLOCK.get().defaultBlockState()
                        .setValue(HorizontalTestStandBlock.FACING, forward);
            };
            level.setBlock(p, state, Block.UPDATE_ALL);
            placed.add(p);
            if (pl.kind() == BuildAllLayout.Kind.CONSOLE) {
                LaunchConsoleBlock.placeParts(level, p, state);
                // Wrench-link equivalent: buildall places the console already linked to the strongback base.
                if (level.getBlockEntity(p) instanceof com.chazweimer.spacexworks.falcon.LaunchConsoleBlockEntity console) {
                    console.linkStrongback(at(origin, forward, right, BuildAllLayout.STRONGBACK_R, 1, BuildAllLayout.STRONGBACK_F));
                }
                for (ConsolePart part : ConsolePart.values()) {
                    if (part != ConsolePart.MAIN) placed.add(LaunchConsoleBlock.cellPos(p, toPlayer, part));
                }
            }
            if (pl.kind() == BuildAllLayout.Kind.BAY_CONTROLLER) controller = p;
        }
        // Pad variants and strongback parts depend on their neighbours: settle them once everything is down.
        for (BlockPos p : placed) {
            BlockState s = level.getBlockState(p);
            BlockState settled = Block.updateFromNeighbourShapes(s, level, p);
            if (settled != s) level.setBlock(p, settled, Block.UPDATE_ALL);
        }
        boolean formed = false;
        if (controller != null && level.getBlockEntity(controller) instanceof GigaBayControllerBlockEntity bay) {
            bay.revalidate();
            formed = !bay.ports().isEmpty();
        }
        String bayState = formed ? "formed" : "NOT formed";
        source.sendSuccess(() -> Component.literal("TEST SHORTCUT: Built the test setup facing you: Giga Bay (" + bayState
                + "), 7x7 launch pad with 57-tall strongback (arms at 10, 40, 52), 2x2 launch console on the strongback base's right side (pre-linked to the strongback), vertical and horizontal test stands"), true);
        return placed.size();
    }

    static BlockPos at(BlockPos origin, Direction forward, Direction right, int r, int u, int f) {
        return origin.relative(right, r).relative(forward, f).above(u);
    }
}
