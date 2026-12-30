package com.chazweimer.spacexworks.dev;

import com.chazweimer.spacexworks.oil.ChillerBlockEntity;
import com.chazweimer.spacexworks.oil.OilDepositMath;
import com.chazweimer.spacexworks.oil.OilDeposits;
import com.chazweimer.spacexworks.oil.PumpJackBlockEntity;
import com.chazweimer.spacexworks.oil.PumpJackControllerBlock;
import com.chazweimer.spacexworks.oil.SurveyToolItem;
import com.chazweimer.spacexworks.oil.VanillaFixTuning;
import com.chazweimer.spacexworks.processing.ProcessControllerBlockEntity;
import com.chazweimer.spacexworks.processing.ProcessPortBlock;
import com.chazweimer.spacexworks.processing.ProcessSpec;
import com.chazweimer.spacexworks.registry.ModFluids;
import com.chazweimer.spacexworks.registry.ModOil;
import com.chazweimer.spacexworks.registry.ModProcessing;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import java.util.Optional;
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
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;

/** TEST SHORTCUTS ONLY (operator level 2). Not a gameplay path. /spacexworks_vanilla_test ... */
public final class VanillaFixTestCommands {
    private VanillaFixTestCommands() {}

    public static void init() { NeoForge.EVENT_BUS.addListener(VanillaFixTestCommands::register); }

    private static int say(CommandSourceStack s, String text) {
        s.sendSuccess(() -> Component.literal("TEST SHORTCUT: " + text), false);
        return 1;
    }

    private static void register(RegisterCommandsEvent event) {
        var root = Commands.literal("spacexworks_vanilla_test").requires(s -> s.hasPermission(2));

        // Nearest deposit to a position, searching up to N blocks (default: the survey range).
        root.then(Commands.literal("deposit").then(Commands.argument("pos", BlockPosArgument.blockPos())
                .executes(c -> deposit(c.getSource(), BlockPosArgument.getLoadedBlockPos(c, "pos"), 512))
                .then(Commands.argument("range", IntegerArgumentType.integer(1, 4096)).executes(c ->
                        deposit(c.getSource(), BlockPosArgument.getLoadedBlockPos(c, "pos"), IntegerArgumentType.getInteger(c, "range"))))));

        root.then(Commands.literal("survey").then(Commands.argument("pos", BlockPosArgument.blockPos()).executes(c -> {
            var s = c.getSource();
            return say(s, "survey: " + SurveyToolItem.survey(s.getLevel(), BlockPosArgument.getLoadedBlockPos(c, "pos")).getString());
        })));

        // Build a pump jack whose centre column is at pos, facing south.
        root.then(Commands.literal("pumpjack").then(Commands.argument("pos", BlockPosArgument.blockPos()).executes(c -> {
            var level = c.getSource().getLevel();
            BlockPos centre = BlockPosArgument.getLoadedBlockPos(c, "pos");
            Direction facing = Direction.SOUTH;
            BlockPos controller = PumpJackBlockEntity.world(centre, facing, 1, 0, 1) == centre
                    ? centre.relative(facing, 1) : centre;
            // centre = controller + inward, so controller = centre - inward = centre toward facing
            for (int y = 0; y < VanillaFixTuning.PUMP_JACK_HEIGHT; y++) for (int z = 0; z < 3; z++) for (int x = 0; x < 3; x++) {
                BlockPos p = PumpJackBlockEntity.world(controller, facing, x, y, z);
                BlockState s = ModOil.PUMP_JACK_CASING.get().defaultBlockState();
                if (x == 1 && z == 1 && y > 0 && y < VanillaFixTuning.PUMP_JACK_HEIGHT - 1) s = Blocks.AIR.defaultBlockState();
                else if (x == 1 && y == 0 && z == 0)
                    s = ModOil.PUMP_JACK_CONTROLLER.get().defaultBlockState().setValue(PumpJackControllerBlock.FACING, facing);
                else if (x == 2 && y == 0 && z == 0) s = ModProcessing.FLUID_OUTPUT.get().defaultBlockState();
                else if (x == 0 && y == 0 && z == 0) s = ModProcessing.ENERGY.get().defaultBlockState();
                level.setBlock(p, s, 3);
            }
            if (level.getBlockEntity(controller) instanceof PumpJackBlockEntity be) {
                be.revalidate();
                return say(c.getSource(), "pump jack controller at " + controller.toShortString() + "; " + describe(be));
            }
            return 0;
        })));

        root.then(Commands.literal("chiller").then(Commands.argument("pos", BlockPosArgument.blockPos()).executes(c -> {
            var level = c.getSource().getLevel();
            BlockPos pos = BlockPosArgument.getLoadedBlockPos(c, "pos");
            level.setBlock(pos, ModOil.LN2_CHILLER.get().defaultBlockState(), 3);
            return say(c.getSource(), "chiller placed at " + pos.toShortString());
        })));

        root.then(Commands.literal("power").then(Commands.argument("pos", BlockPosArgument.blockPos()).executes(c -> {
            var s = c.getSource();
            BlockPos pos = BlockPosArgument.getLoadedBlockPos(c, "pos");
            var be = s.getLevel().getBlockEntity(pos);
            if (be instanceof PumpJackBlockEntity jack) {
                int total = 0;
                for (BlockPos p : jackPorts(jack)) {
                    var e = s.getLevel().getCapability(net.neoforged.neoforge.capabilities.Capabilities.EnergyStorage.BLOCK, p, Direction.UP);
                    if (e != null) total += e.receiveEnergy(VanillaFixTuning.PUMP_JACK_ENERGY_CAPACITY, false);
                }
                return say(s, "added " + total + " RF; " + describe(jack));
            }
            if (be instanceof ChillerBlockEntity chiller) {
                int n = chiller.energyStorage().receiveEnergy(VanillaFixTuning.CHILLER_ENERGY_CAPACITY, false);
                return say(s, "added " + n + " RF; " + describe(chiller));
            }
            s.sendFailure(Component.literal("No pump jack controller or chiller there"));
            return 0;
        })));

        root.then(Commands.literal("fill").then(Commands.argument("pos", BlockPosArgument.blockPos())
                .then(Commands.argument("fluid", com.mojang.brigadier.arguments.StringArgumentType.greedyString()).executes(c -> {
            var s = c.getSource();
            BlockPos pos = BlockPosArgument.getLoadedBlockPos(c, "pos");
            if (!(s.getLevel().getBlockEntity(pos) instanceof ChillerBlockEntity chiller)) return 0;
            var id = net.minecraft.resources.ResourceLocation.tryParse(
                    com.mojang.brigadier.arguments.StringArgumentType.getString(c, "fluid"));
            if (id == null || !BuiltInRegistries.FLUID.containsKey(id)) { s.sendFailure(Component.literal("Unknown fluid")); return 0; }
            int n = chiller.fluidHandler().fill(new FluidStack(BuiltInRegistries.FLUID.get(id), VanillaFixTuning.CHILLER_TANK_CAPACITY),
                    FluidAction.EXECUTE);
            return say(s, "filled " + n + " mB " + id + "; " + describe(chiller));
        }))));

        root.then(Commands.literal("drain").then(Commands.argument("pos", BlockPosArgument.blockPos()).executes(c -> {
            var s = c.getSource();
            BlockPos pos = BlockPosArgument.getLoadedBlockPos(c, "pos");
            var be = s.getLevel().getBlockEntity(pos);
            FluidStack out = FluidStack.EMPTY;
            if (be instanceof ChillerBlockEntity chiller) out = chiller.fluidHandler().drain(Integer.MAX_VALUE, FluidAction.EXECUTE);
            else if (be instanceof PumpJackBlockEntity jack) out = jack.outputHandler().drain(Integer.MAX_VALUE, FluidAction.EXECUTE);
            else if (be instanceof ProcessControllerBlockEntity pc) out = pc.outputHandler().drain(Integer.MAX_VALUE, FluidAction.EXECUTE);
            else return 0;
            return say(s, "drained " + out.getAmount() + " mB " + (out.isEmpty() ? "nothing" : BuiltInRegistries.FLUID.getKey(out.getFluid())));
        })));

        root.then(Commands.literal("mode").then(Commands.argument("pos", BlockPosArgument.blockPos()).executes(c -> {
            var s = c.getSource();
            BlockPos pos = BlockPosArgument.getLoadedBlockPos(c, "pos");
            if (!(s.getLevel().getBlockEntity(pos) instanceof ProcessControllerBlockEntity be)
                    || be.spec() != ProcessSpec.AIR_SEPARATION) {
                s.sendFailure(Component.literal("No air separation unit controller there"));
                return 0;
            }
            boolean ok = be.toggleNitrogenMode();
            return say(s, (ok ? "switched to " : "refused (output tank not empty), still ")
                    + (be.isNitrogenMode() ? "liquid nitrogen" : "LOX"));
        })));

        root.then(Commands.literal("status").then(Commands.argument("pos", BlockPosArgument.blockPos()).executes(c -> {
            var s = c.getSource();
            BlockPos pos = BlockPosArgument.getLoadedBlockPos(c, "pos");
            var be = s.getLevel().getBlockEntity(pos);
            if (be instanceof PumpJackBlockEntity jack) {
                StringBuilder sb = new StringBuilder(describe(jack));
                int checked = 0, good = 0;
                for (BlockPos p : jackPorts(jack)) {
                    ProcessPortBlock.Kind kind = ((ProcessPortBlock) s.getLevel().getBlockState(p).getBlock()).kind();
                    for (int i = 0; i <= 6; i++) {
                        Direction side = i == 6 ? null : Direction.values()[i];
                        checked++;
                        var f = s.getLevel().getCapability(net.neoforged.neoforge.capabilities.Capabilities.FluidHandler.BLOCK, p, side);
                        var e = s.getLevel().getCapability(net.neoforged.neoforge.capabilities.Capabilities.EnergyStorage.BLOCK, p, side);
                        if ((kind == ProcessPortBlock.Kind.ENERGY && e != null) || (kind != ProcessPortBlock.Kind.ENERGY && f != null)) good++;
                    }
                }
                return say(s, sb.append("; port faces ").append(good).append('/').append(checked).toString());
            }
            if (be instanceof ChillerBlockEntity chiller) {
                int faces = 0;
                for (int i = 0; i <= 6; i++) {
                    Direction side = i == 6 ? null : Direction.values()[i];
                    if (s.getLevel().getCapability(net.neoforged.neoforge.capabilities.Capabilities.FluidHandler.BLOCK, pos, side) != null
                            && s.getLevel().getCapability(net.neoforged.neoforge.capabilities.Capabilities.EnergyStorage.BLOCK, pos, side) != null) faces++;
                }
                return say(s, describe(chiller) + "; faces with fluid+energy caps " + faces + "/7");
            }
            if (be instanceof ProcessControllerBlockEntity pc) {
                var out = pc.outputHandler().getFluidInTank(0);
                return say(s, pc.spec().path + " formed=" + pc.isFormed() + " status=" + pc.status()
                        + " nitrogenMode=" + pc.isNitrogenMode() + " energy=" + pc.state().energy
                        + " input=" + pc.state().input + " output=" + pc.state().output + " outputFluid="
                        + (out.isEmpty() ? "none" : BuiltInRegistries.FLUID.getKey(out.getFluid())));
            }
            s.sendFailure(Component.literal("Nothing known there"));
            return 0;
        })));
        event.getDispatcher().register(root);
    }

    private static int deposit(CommandSourceStack s, BlockPos pos, int range) {
        ServerLevel level = s.getLevel();
        Optional<OilDepositMath.Deposit> d = OilDeposits.nearest(level, pos, range);
        if (d.isEmpty()) return say(s, "no deposit within " + range + " blocks of " + pos.toShortString());
        OilDepositMath.Deposit dep = d.get();
        return say(s, "deposit at " + OilDeposits.pos(dep).toShortString() + " capacity=" + dep.capacity()
                + " remaining=" + OilDeposits.get(level).remaining(dep) + " distance="
                + Math.round(OilDeposits.distance(dep, pos)) + " direction=" + OilDeposits.direction(dep, pos)
                + " chunk=" + (dep.x() >> 4) + "," + (dep.z() >> 4));
    }

    private static java.util.List<BlockPos> jackPorts(PumpJackBlockEntity be) {
        java.util.List<BlockPos> out = new java.util.ArrayList<>();
        Direction facing = be.getBlockState().getValue(PumpJackControllerBlock.FACING);
        for (int y = 0; y < VanillaFixTuning.PUMP_JACK_HEIGHT; y++) for (int z = 0; z < 3; z++) for (int x = 0; x < 3; x++) {
            BlockPos p = PumpJackBlockEntity.world(be.getBlockPos(), facing, x, y, z);
            if (be.getLevel().getBlockState(p).getBlock() instanceof ProcessPortBlock) out.add(p);
        }
        return out;
    }

    private static String describe(PumpJackBlockEntity be) {
        var d = be.deposit();
        return "pump_jack formed=" + be.isFormed() + " status=" + be.status() + " energy=" + be.state().energy
                + " output=" + be.state().output + " deposit=" + (d == null ? "none"
                : OilDeposits.pos(d).toShortString() + " remaining=" + be.depositRemaining() + "/" + d.capacity());
    }

    private static String describe(ChillerBlockEntity be) {
        var st = be.state();
        return "ln2_chiller status=" + be.status() + " energy=" + st.energy + " input=" + st.input
                + (st.inputId == null ? "" : " (" + st.inputId.path() + ")") + " ln2=" + st.ln2 + " output=" + st.output
                + (st.outputId == null ? "" : " (" + st.outputId.path() + ")");
    }
}
