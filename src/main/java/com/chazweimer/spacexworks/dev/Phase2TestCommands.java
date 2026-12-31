package com.chazweimer.spacexworks.dev;

import com.chazweimer.spacexworks.falcon.LaunchConsoleBlockEntity;
import com.chazweimer.spacexworks.falcon.StrongbackBlock;
import com.chazweimer.spacexworks.fueling.ConsoleFueling;
import com.chazweimer.spacexworks.fueling.CryoPipeBlock;
import com.chazweimer.spacexworks.fueling.FuelingNetwork;
import com.chazweimer.spacexworks.fueling.FuelingPumpBlockEntity;
import com.chazweimer.spacexworks.fueling.FuelingSequence;
import com.chazweimer.spacexworks.fueling.Phase2Tuning;
import com.chazweimer.spacexworks.fueling.TankFarmBlockEntity;
import com.chazweimer.spacexworks.fueling.TankFarmControllerBlock;
import com.chazweimer.spacexworks.registry.ModFluids;
import com.chazweimer.spacexworks.registry.ModFueling;
import com.chazweimer.spacexworks.registry.ModProcessing;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.coordinates.BlockPosArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.fluids.FluidStack;

/**
 * TEST SHORTCUTS ONLY (operator level 2). Not a gameplay path. /spacexworks_phase2_test ...
 */
public final class Phase2TestCommands {
    private Phase2TestCommands() {}

    public static void init() { NeoForge.EVENT_BUS.addListener(Phase2TestCommands::register); }

    private static int say(CommandSourceStack s, String text) {
        s.sendSuccess(() -> Component.literal("TEST SHORTCUT: " + text), false);
        return 1;
    }

    private static void register(RegisterCommandsEvent event) {
        var root = Commands.literal("spacexworks_phase2_test").requires(s -> s.hasPermission(2));

        // Build a tank farm behind the strongback base: LOX, RP-1 and LN2 tanks, each with a pump and cryo pipes.
        root.then(Commands.literal("farm").then(Commands.argument("strongback", BlockPosArgument.blockPos()).executes(c -> {
            ServerLevel level = c.getSource().getLevel();
            BlockPos base = StrongbackBlock.base(level, BlockPosArgument.getLoadedBlockPos(c, "strongback"));
            Direction pad = StrongbackBlock.padDirection(level, base);
            if (pad == null) { c.getSource().sendFailure(Component.literal("No pad behind/in front of that strongback")); return 0; }
            Direction back = pad.getOpposite();
            Direction right = back.getClockWise();
            // LOX line straight back from the LOX port (block 1).
            pipe(level, base.relative(back, 1));
            pump(level, base.relative(back, 2));
            pipe(level, base.relative(back, 3));
            tank(level, base.relative(back, 4), pad);
            // RP-1 line from the RP-1 port (block 4): out, sideways, pump, sideways, tank.
            BlockPos rp1 = base.above(3);
            pipe(level, rp1.relative(back, 1));
            pipe(level, rp1.relative(back, 1).relative(right, 1));
            pipe(level, rp1.relative(back, 1).relative(right, 2));
            pipe(level, rp1.relative(back, 1).relative(right, 3));
            for (int dy = 2; dy >= 0; dy--) pipe(level, base.above(dy).relative(back, 1).relative(right, 3));
            pump(level, base.relative(back, 2).relative(right, 3));
            pipe(level, base.relative(back, 3).relative(right, 3));
            tank(level, base.relative(back, 4).relative(right, 3), pad);
            // LN2 line from the power port (block 7), other side.
            BlockPos pw = base.above(6);
            pipe(level, pw.relative(back, 1));
            for (int i = 1; i <= 3; i++) pipe(level, pw.relative(back, 1).relative(right.getOpposite(), i));
            for (int dy = 5; dy >= 0; dy--) pipe(level, base.above(dy).relative(back, 1).relative(right.getOpposite(), 3));
            pump(level, base.relative(back, 2).relative(right.getOpposite(), 3));
            pipe(level, base.relative(back, 3).relative(right.getOpposite(), 3));
            tank(level, base.relative(back, 4).relative(right.getOpposite(), 3), pad);
            return say(c.getSource(), "tank farm built behind strongback " + base.toShortString() + "; " + lines(level, base));
        })));

        root.then(Commands.literal("fill").then(Commands.argument("tank", BlockPosArgument.blockPos())
                .then(Commands.argument("fluid", StringArgumentType.string())
                .then(Commands.argument("mb", IntegerArgumentType.integer(1)).executes(c -> {
            ServerLevel level = c.getSource().getLevel();
            BlockPos pos = BlockPosArgument.getLoadedBlockPos(c, "tank");
            if (!(level.getBlockEntity(pos) instanceof TankFarmBlockEntity tank)) { c.getSource().sendFailure(Component.literal("No tank controller there")); return 0; }
            tank.revalidate();
            var id = net.minecraft.resources.ResourceLocation.tryParse(StringArgumentType.getString(c, "fluid"));
            if (id == null || !BuiltInRegistries.FLUID.containsKey(id)) { c.getSource().sendFailure(Component.literal("Unknown fluid")); return 0; }
            int n = tank.insert(new FluidStack(BuiltInRegistries.FLUID.get(id), IntegerArgumentType.getInteger(c, "mb")), true);
            return say(c.getSource(), "filled " + n + " mB; " + describe(tank));
        })))));

        root.then(Commands.literal("drain").then(Commands.argument("tank", BlockPosArgument.blockPos()).executes(c -> {
            ServerLevel level = c.getSource().getLevel();
            BlockPos pos = BlockPosArgument.getLoadedBlockPos(c, "tank");
            if (!(level.getBlockEntity(pos) instanceof TankFarmBlockEntity tank)) return 0;
            var out = tank.extract(Integer.MAX_VALUE, true);
            return say(c.getSource(), "drained " + out.getAmount() + " mB; " + describe(tank));
        })));

        root.then(Commands.literal("power").then(Commands.argument("pump", BlockPosArgument.blockPos()).executes(c -> {
            ServerLevel level = c.getSource().getLevel();
            BlockPos pos = BlockPosArgument.getLoadedBlockPos(c, "pump");
            if (!(level.getBlockEntity(pos) instanceof FuelingPumpBlockEntity pump)) return 0;
            pump.testFillPumpPower();
            return say(c.getSource(), "pump powered " + pump.energy() + " RF");
        })));

        root.then(Commands.literal("unpower").then(Commands.argument("pump", BlockPosArgument.blockPos()).executes(c -> {
            ServerLevel level = c.getSource().getLevel();
            BlockPos pos = BlockPosArgument.getLoadedBlockPos(c, "pump");
            if (!(level.getBlockEntity(pos) instanceof FuelingPumpBlockEntity pump)) return 0;
            pump.energyStorage().extractEnergy(Integer.MAX_VALUE, false);
            // energy storage cannot extract; drain by using power
            while (pump.usePower()) { }
            return say(c.getSource(), "pump drained to " + pump.energy() + " RF");
        })));

        root.then(Commands.literal("status").then(Commands.argument("pos", BlockPosArgument.blockPos()).executes(c -> {
            ServerLevel level = c.getSource().getLevel();
            BlockPos pos = BlockPosArgument.getLoadedBlockPos(c, "pos");
            var be = level.getBlockEntity(pos);
            if (be instanceof TankFarmBlockEntity tank) { tank.revalidate(); return say(c.getSource(), describe(tank)); }
            if (be instanceof FuelingPumpBlockEntity pump) return say(c.getSource(), "pump energy=" + pump.energy() + " status=" + pump.status());
            if (be instanceof LaunchConsoleBlockEntity console) return say(c.getSource(), consoleStatus(console));

            if (level.getBlockState(pos).getBlock() instanceof StrongbackBlock) return say(c.getSource(), lines(level, StrongbackBlock.base(level, pos)));
            return say(c.getSource(), "nothing phase 2 at " + pos.toShortString());
        })));

        root.then(Commands.literal("lines").then(Commands.argument("strongback", BlockPosArgument.blockPos()).executes(c -> {
            ServerLevel level = c.getSource().getLevel();
            return say(c.getSource(), lines(level, StrongbackBlock.base(level, BlockPosArgument.getLoadedBlockPos(c, "strongback"))));
        })));

        root.then(Commands.literal("start").then(Commands.argument("console", BlockPosArgument.blockPos()).executes(c -> {
            ServerLevel level = c.getSource().getLevel();
            BlockPos pos = BlockPosArgument.getLoadedBlockPos(c, "console");
            if (!(level.getBlockEntity(pos) instanceof LaunchConsoleBlockEntity console)) return 0;
            console.requestCountdown();
            return say(c.getSource(), consoleStatus(console));
        })));

        root.then(Commands.literal("scrub").then(Commands.argument("console", BlockPosArgument.blockPos())
                .then(Commands.argument("reason", StringArgumentType.word()).executes(c -> {
            ServerLevel level = c.getSource().getLevel();
            BlockPos pos = BlockPosArgument.getLoadedBlockPos(c, "console");
            if (!(level.getBlockEntity(pos) instanceof LaunchConsoleBlockEntity console)) return 0;
            String r = StringArgumentType.getString(c, "reason").toUpperCase();
            FuelingSequence.Scrub scrub;
            try { scrub = FuelingSequence.Scrub.valueOf(r); } catch (IllegalArgumentException e) {
                c.getSource().sendFailure(Component.literal("reason: temperature, flow, pressure, ln2_shortage, propellant_shortage"));
                return 0;
            }
            console.fueling().forceScrub(scrub);
            return say(c.getSource(), "next fueling check scrubs: " + scrub.label());
        }))));

        root.then(Commands.literal("loadedago").then(Commands.argument("console", BlockPosArgument.blockPos())
                .then(Commands.argument("seconds", IntegerArgumentType.integer(0)).executes(c -> {
            ServerLevel level = c.getSource().getLevel();
            BlockPos pos = BlockPosArgument.getLoadedBlockPos(c, "console");
            if (!(level.getBlockEntity(pos) instanceof LaunchConsoleBlockEntity console)) return 0;
            console.fueling().setLoadedAt(level.getGameTime() - 20L * IntegerArgumentType.getInteger(c, "seconds"));
            return say(c.getSource(), "propellant marked as loaded " + IntegerArgumentType.getInteger(c, "seconds") + " s ago");
        }))));

        event.getDispatcher().register(root);
    }

    private static void pipe(ServerLevel level, BlockPos p) {
        level.setBlock(p, ModFueling.CRYO_PIPE.get().defaultBlockState(), 3);
    }

    private static void pump(ServerLevel level, BlockPos p) {
        level.setBlock(p, ModFueling.FUELING_PUMP.get().defaultBlockState(), 3);
    }

    private static void tank(ServerLevel level, BlockPos controller, Direction facing) {
        for (int y = 0; y < Phase2Tuning.TANK_HEIGHT; y++) for (int z = 0; z < 3; z++) for (int x = 0; x < 3; x++) {
            BlockPos p = TankFarmBlockEntity.world(controller, facing, x, y, z);
            BlockState s = ModFueling.TANK_CASING.get().defaultBlockState();
            if (x == 1 && z == 1 && y > 0 && y < Phase2Tuning.TANK_HEIGHT - 1) s = Blocks.AIR.defaultBlockState();
            else if (p.equals(controller)) s = ModFueling.TANK_CONTROLLER.get().defaultBlockState()
                    .setValue(TankFarmControllerBlock.FACING, facing);
            else if (x == 2 && y == 0 && z == 0) s = ModProcessing.FLUID_OUTPUT.get().defaultBlockState();
            level.setBlock(p, s, 3);
        }
        if (level.getBlockEntity(controller) instanceof TankFarmBlockEntity be) be.revalidate();
        // refresh pipe connections
        for (Direction d : Direction.values()) {
            BlockPos n = controller.relative(d);
            if (level.getBlockState(n).getBlock() instanceof CryoPipeBlock) {
                level.updateNeighborsAt(n, ModFueling.CRYO_PIPE.get());
            }
        }
    }

    private static String describe(TankFarmBlockEntity t) {
        return "tank formed=" + t.isFormed() + " fluid=" + (t.amount() <= 0 ? "empty" : BuiltInRegistries.FLUID.getKey(t.fluid()))
                + " amount=" + t.amount() + "/" + Phase2Tuning.TANK_CAPACITY_MB;
    }

    private static String lineText(String name, FuelingNetwork.Line l) {
        StringBuilder sb = new StringBuilder(name + ": connected=" + l.connected + " pumps=" + l.pumps.size() + " tanks=");
        for (TankFarmBlockEntity t : l.tanks) sb.append(describe(t)).append("; ");
        return sb.toString();
    }

    private static String lines(ServerLevel level, BlockPos base) {
        return lineText("LOX", FuelingNetwork.loxLine(level, base)) + lineText("RP1", FuelingNetwork.rp1Line(level, base))
                + "LN2 tanks=" + FuelingNetwork.ln2Tanks(level, base).size() + " ln2=" + FuelingNetwork.ln2Stored(level, base)
                + " ln2pumps=" + FuelingNetwork.ln2Pumps(level, base).size();
    }

    private static String consoleStatus(LaunchConsoleBlockEntity c) {
        ConsoleFueling f = c.fueling();
        var v = c.matedVehicle();
        return "fueling step=" + f.step() + " ticks=" + f.ticks() + " scrub=" + f.scrub() + " paused=" + f.paused()
                + " countdown=" + c.countdownTicks() + (v == null ? " vehicle=none"
                : " lox=" + v.loxAmount() + " " + v.loxTier() + " rp1=" + v.rp1Amount() + " " + v.rp1Tier());
    }
}
