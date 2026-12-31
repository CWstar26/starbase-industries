package com.chazweimer.spacexworks.dev;

import com.chazweimer.spacexworks.starship.PadFabricatorBlockEntity;
import com.chazweimer.spacexworks.starship.PadLayout;
import net.minecraft.world.level.block.state.BlockState;
import com.chazweimer.spacexworks.starship.StarshipFlightEntity;
import com.chazweimer.spacexworks.starship.StarshipSpec;
import com.chazweimer.spacexworks.starship.StarshipStageBlockEntity;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.coordinates.BlockPosArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;

/** TEST SHORTCUTS ONLY (operator level 2). Not a gameplay path. /spacexworks_phase4_test ... */
public final class Phase4TestCommands {
    private Phase4TestCommands() {}

    public static void init() {
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(Phase4TestCommands::register);
    }

    private static int say(CommandSourceStack s, String text) {
        s.sendSuccess(() -> Component.literal("TEST SHORTCUT: " + text), false);
        return 1;
    }

    private static PadFabricatorBlockEntity pad(ServerLevel level, BlockPos pos) {
        BlockEntity be = level.getBlockEntity(pos);
        return be instanceof PadFabricatorBlockEntity f ? f : null;
    }

    private static String noFabricator(ServerLevel level, BlockPos pos) {
        String where = "(" + pos.getX() + ", " + pos.getY() + ", " + pos.getZ() + ")";
        if (!level.isLoaded(pos)) return "no fabricator at " + where + ": that position is not loaded";
        var block = level.getBlockState(pos).getBlock();
        var id = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(block);
        return "no fabricator at " + where + ": found " + block.getName().getString() + " [" + id + "]";
    }

    private static void pipe(ServerLevel level, BlockPos p) {
        level.setBlock(p, com.chazweimer.spacexworks.registry.ModFueling.CRYO_PIPE.get().defaultBlockState(), 3);
    }

    private static void pump(ServerLevel level, BlockPos p) {
        level.setBlock(p, com.chazweimer.spacexworks.registry.ModFueling.FUELING_PUMP.get().defaultBlockState(), 3);
    }

    /** Tank facing west: controller on its west face, body extending east. */
    private static void tank(ServerLevel level, BlockPos controller) {
        var facing = net.minecraft.core.Direction.WEST;
        for (int y = 0; y < 4; y++) for (int z = 0; z < 3; z++) for (int x = 0; x < 3; x++) {
            BlockPos p = com.chazweimer.spacexworks.fueling.TankFarmBlockEntity.world(controller, facing, x, y, z);
            BlockState s = com.chazweimer.spacexworks.registry.ModFueling.TANK_CASING.get().defaultBlockState();
            if (x == 1 && z == 1 && y > 0 && y < 3) s = net.minecraft.world.level.block.Blocks.AIR.defaultBlockState();
            else if (p.equals(controller)) s = com.chazweimer.spacexworks.registry.ModFueling.TANK_CONTROLLER.get().defaultBlockState()
                    .setValue(com.chazweimer.spacexworks.fueling.TankFarmControllerBlock.FACING, facing);
            level.setBlock(p, s, 3);
        }
    }

    private static void register(net.neoforged.neoforge.event.RegisterCommandsEvent event) {
        var root = Commands.literal("spacexworks_phase4_test").requires(s -> s.hasPermission(2));

        root.then(Commands.literal("buildall").then(Commands.argument("fab", BlockPosArgument.blockPos()).executes(c -> {
            ServerLevel level = c.getSource().getLevel();
            PadFabricatorBlockEntity f = pad(level, BlockPosArgument.getLoadedBlockPos(c, "fab"));
            if (f == null) return say(c.getSource(), noFabricator(level, BlockPosArgument.getBlockPos(c, "fab")));
            net.minecraft.world.entity.player.Player player = c.getSource().getPlayer();
            String last = "";
            for (int i = 0; i < 20 && !f.complete(); i++) {
                last = f.buildNext(player);
                for (int t = 0; t < PadFabricatorBlockEntity.TICKS_PER_SEGMENT + 1; t++) {
                    PadFabricatorBlockEntity.serverTick(level, f.getBlockPos(), f.getBlockState(), f);
                }
            }
            return say(c.getSource(), last + " | " + f.status());
        })));

        root.then(Commands.literal("stack").then(Commands.argument("fab", BlockPosArgument.blockPos()).executes(c -> {
            ServerLevel level = c.getSource().getLevel();
            PadFabricatorBlockEntity f = pad(level, BlockPosArgument.getLoadedBlockPos(c, "fab"));
            if (f == null) return say(c.getSource(), noFabricator(level, BlockPosArgument.getBlockPos(c, "fab")));
            level.setBlock(f.boosterPos(), com.chazweimer.spacexworks.registry.ModStarship.SUPER_HEAVY.get().defaultBlockState(), 3);
            level.setBlock(f.shipPos(), com.chazweimer.spacexworks.registry.ModStarship.STARSHIP_SHIP.get().defaultBlockState(), 3);
            if (f.booster() != null) f.booster().setEngines(StarshipSpec.BOOSTER_ENGINES);
            if (f.ship() != null) f.ship().setEngines(StarshipSpec.SHIP_ENGINES);
            return say(c.getSource(), "stack placed at " + f.boosterPos().toShortString() + "; " + f.status());
        })));

        root.then(Commands.literal("power").then(Commands.argument("fab", BlockPosArgument.blockPos())
                .then(Commands.argument("rf", IntegerArgumentType.integer(0)).executes(c -> {
            ServerLevel level = c.getSource().getLevel();
            PadFabricatorBlockEntity f = pad(level, BlockPosArgument.getLoadedBlockPos(c, "fab"));
            if (f == null) return say(c.getSource(), noFabricator(level, BlockPosArgument.getBlockPos(c, "fab")));
            f.addEnergy(IntegerArgumentType.getInteger(c, "rf") - f.energy());
            return say(c.getSource(), "power " + f.energy());
        }))));

        // Tank farm east of the OLM: LOX, CH4 and LN2 tanks, each with a pump and cryo pipes to its port.
        root.then(Commands.literal("farm").then(Commands.argument("fab", BlockPosArgument.blockPos()).executes(c -> {
            ServerLevel level = c.getSource().getLevel();
            PadFabricatorBlockEntity f = pad(level, BlockPosArgument.getLoadedBlockPos(c, "fab"));
            if (f == null) return say(c.getSource(), noFabricator(level, BlockPosArgument.getBlockPos(c, "fab")));
            int[] ys = {2, 5, 8};
            int[] zs = {0, 5, -5};
            String[] fluids = {"spacexworks:densified_lox_late", "spacexworks:liquid_methane", "spacexworks:liquid_nitrogen"};
            int[] amounts = {1_000_000, 1_000_000, 1_000_000}; // LN2 tank full: subcool needs 1 mB LN2 per 10 mB propellant (~640,000 mB)
            for (int i = 0; i < 3; i++) {
                int y = ys[i];
                int z = zs[i];
                BlockPos start = f.world(PadLayout.PAD_HALF + 1, y, z == 0 ? 0 : 0);
                // port start is at x = PAD_HALF+1, z 0; branch sideways to the tank row
                BlockPos port = f.world(PadLayout.PAD_HALF + 1, y, 0);
                pipe(level, port);
                if (z != 0) {
                    int step = z > 0 ? 1 : -1;
                    for (int k = 1; k <= Math.abs(z); k++) pipe(level, f.world(PadLayout.PAD_HALF + 1, y, k * step));
                    for (int yy = y - 1; yy >= 2; yy--) pipe(level, f.world(PadLayout.PAD_HALF + 1, yy, z));
                } else {
                    // drop to y+2 level if needed
                }
                int baseY = 2;
                pipe(level, f.world(PadLayout.PAD_HALF + 2, baseY, z));
                pump(level, f.world(PadLayout.PAD_HALF + 3, baseY, z));
                pipe(level, f.world(PadLayout.PAD_HALF + 4, baseY, z));
                if (i < 2) {
                    BlockPos c0 = f.world(PadLayout.PAD_HALF + 5, baseY, z);
                    pipe(level, c0.north(2));
                    pipe(level, c0.west().north());
                    pipe(level, c0.west().north(2)); // corner pipes: join the north spine to the line at the tank row
                    for (int dx = 1; dx <= 3; dx++) pipe(level, c0.north(2).east(dx));
                }
                BlockPos ctrl = f.world(PadLayout.PAD_HALF + 5, baseY, z);
                tank(level, ctrl);
                if (level.getBlockEntity(ctrl) instanceof com.chazweimer.spacexworks.fueling.TankFarmBlockEntity t) {
                    t.revalidate();
                    var id = net.minecraft.resources.ResourceLocation.parse(fluids[i]);
                    t.insert(new net.neoforged.neoforge.fluids.FluidStack(net.minecraft.core.registries.BuiltInRegistries.FLUID.get(id), amounts[i]), true);
                }
                // Each tank holds 1,000,000 mB; LOX and CH4 lines get 4 tanks each, chained east.
                if (i < 2) {
                    for (int k = 1; k < 4; k++) {
                        BlockPos extra = ctrl.relative(net.minecraft.core.Direction.EAST, 3 * k);
                        // pipe spine on the north side of the tank row, joining the extra tanks to the line
                        for (int dx = 0; dx < 3; dx++) pipe(level, extra.relative(net.minecraft.core.Direction.EAST, dx).north(2));
                        tank(level, extra);
                        if (level.getBlockEntity(extra) instanceof com.chazweimer.spacexworks.fueling.TankFarmBlockEntity t) {
                            t.revalidate();
                            var id = net.minecraft.resources.ResourceLocation.parse(fluids[i]);
                            t.insert(new net.neoforged.neoforge.fluids.FluidStack(net.minecraft.core.registries.BuiltInRegistries.FLUID.get(id), 1_000_000), true);
                        }
                    }
                }
                if (level.getBlockEntity(f.world(PadLayout.PAD_HALF + 3, baseY, z)) instanceof com.chazweimer.spacexworks.fueling.FuelingPumpBlockEntity pump) {
                    pump.testFillPumpPower();
                }
            }
            return say(c.getSource(), "tank farm built east of the OLM; " + f.fueling.lines(level));
        })));

        root.then(Commands.literal("fuel").then(Commands.argument("fab", BlockPosArgument.blockPos()).executes(c -> {
            ServerLevel level = c.getSource().getLevel();
            PadFabricatorBlockEntity f = pad(level, BlockPosArgument.getLoadedBlockPos(c, "fab"));
            if (f == null) return say(c.getSource(), noFabricator(level, BlockPosArgument.getBlockPos(c, "fab")));
            return say(c.getSource(), f.fueling.start() + "; " + f.fueling.lines(level));
        })));

        root.then(Commands.literal("fill").then(Commands.argument("fab", BlockPosArgument.blockPos()).executes(c -> {
            ServerLevel level = c.getSource().getLevel();
            PadFabricatorBlockEntity f = pad(level, BlockPosArgument.getLoadedBlockPos(c, "fab"));
            if (f == null) return say(c.getSource(), noFabricator(level, BlockPosArgument.getBlockPos(c, "fab")));
            StarshipStageBlockEntity b = f.booster();
            StarshipStageBlockEntity s = f.ship();
            if (b != null) b.setLoad(b.loxNeeded(), b.ch4Needed());
            if (s != null) s.setLoad(s.loxNeeded(), s.ch4Needed());
            f.fueling.testReady();
            return say(c.getSource(), "stages filled and fueling marked complete (shortcut, skips the sequence). " + f.status());
        })));

        root.then(Commands.literal("launch").then(Commands.argument("fab", BlockPosArgument.blockPos()).executes(c -> {
            ServerLevel level = c.getSource().getLevel();
            PadFabricatorBlockEntity f = pad(level, BlockPosArgument.getLoadedBlockPos(c, "fab"));
            if (f == null) return say(c.getSource(), noFabricator(level, BlockPosArgument.getBlockPos(c, "fab")));
            return say(c.getSource(), f.startLaunch());
        })));

        root.then(Commands.literal("status").then(Commands.argument("fab", BlockPosArgument.blockPos()).executes(c -> {
            ServerLevel level = c.getSource().getLevel();
            PadFabricatorBlockEntity f = pad(level, BlockPosArgument.getLoadedBlockPos(c, "fab"));
            if (f == null) return say(c.getSource(), noFabricator(level, BlockPosArgument.getBlockPos(c, "fab")));
            return say(c.getSource(), f.status() + "; " + f.fueling.lines(level) + "; origin " + f.origin().toShortString());
        })));

        root.then(Commands.literal("carriage").then(Commands.argument("fab", BlockPosArgument.blockPos())
                .then(Commands.argument("y", IntegerArgumentType.integer(0, 200))
                .then(Commands.argument("arm0", IntegerArgumentType.integer(0, 2))
                .then(Commands.argument("arm1", IntegerArgumentType.integer(0, 2)).executes(c -> {
            ServerLevel level = c.getSource().getLevel();
            PadFabricatorBlockEntity f = pad(level, BlockPosArgument.getLoadedBlockPos(c, "fab"));
            if (f == null) return say(c.getSource(), noFabricator(level, BlockPosArgument.getBlockPos(c, "fab")));
            f.setCarriageY(IntegerArgumentType.getInteger(c, "y"));
            f.setArm(0, IntegerArgumentType.getInteger(c, "arm0"));
            f.setArm(1, IntegerArgumentType.getInteger(c, "arm1"));
            return say(c.getSource(), f.status());
        }))))));

        root.then(Commands.literal("return").then(Commands.argument("fab", BlockPosArgument.blockPos())
                .then(Commands.argument("which", com.mojang.brigadier.arguments.StringArgumentType.word()).executes(c -> {
            ServerLevel level = c.getSource().getLevel();
            PadFabricatorBlockEntity f = pad(level, BlockPosArgument.getLoadedBlockPos(c, "fab"));
            if (f == null) return say(c.getSource(), noFabricator(level, BlockPosArgument.getBlockPos(c, "fab")));
            boolean booster = com.mojang.brigadier.arguments.StringArgumentType.getString(c, "which").startsWith("b");
            BlockPos bp = f.boosterPos();
            StarshipFlightEntity e = new StarshipFlightEntity(level, bp,
                    booster ? StarshipFlightEntity.MODE_BOOSTER_RETURN : StarshipFlightEntity.MODE_SHIP_RETURN);
            // catch heights are absolute: booster top (OLM top + 72) and ship catch near +140 above the pad origin
            int originY = f.origin().getY();
            e.startReturn(originY + (booster ? PadLayout.boosterCatchY() : PadLayout.SHIP_CATCH_Y));
            level.addFreshEntity(e);
            return say(c.getSource(), (booster ? "booster" : "ship") + " returning to the tower");
        }))));

        event.getDispatcher().register(root);
    }
}
