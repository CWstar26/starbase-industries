package com.chazweimer.spacexworks.dev;

import com.chazweimer.spacexworks.processing.ProcessControllerBlock;
import com.chazweimer.spacexworks.processing.ProcessControllerBlockEntity;
import com.chazweimer.spacexworks.processing.ProcessPortBlock;
import com.chazweimer.spacexworks.processing.ProcessSpec;
import com.chazweimer.spacexworks.registry.ModProcessing;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.minecraft.commands.Commands;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.arguments.coordinates.BlockPosArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;

/** TEST SHORTCUTS ONLY (operator level 2). Not a gameplay path. */
public final class ProcessTestCommands {
    private ProcessTestCommands() {}

    public static void init() { NeoForge.EVENT_BUS.addListener(ProcessTestCommands::register); }

    private static void say(CommandSourceStack s, String text) {
        s.sendSuccess(() -> Component.literal("TEST SHORTCUT: " + text), false);
    }

    private static void register(RegisterCommandsEvent event) {
        var root = Commands.literal("spacexworks_process_test").requires(s -> s.hasPermission(2));
        root.then(Commands.literal("build").then(Commands.argument("type", StringArgumentType.word())
                .then(Commands.argument("pos", BlockPosArgument.blockPos()).executes(c -> {
                    String type = StringArgumentType.getString(c, "type");
                    ProcessSpec spec;
                    if (type.equals("refinery")) spec = ProcessSpec.REFINERY;
                    else if (type.equals("asu")) spec = ProcessSpec.AIR_SEPARATION;
                    else { c.getSource().sendFailure(Component.literal("Use refinery or asu")); return 0; }
                    var holder = ModProcessing.controllerFor(spec);
                    if (holder == null || !holder.isBound()) {
                        c.getSource().sendFailure(Component.literal("Machine is not registered")); return 0;
                    }
                    var level = c.getSource().getLevel();
                    BlockPos pos = BlockPosArgument.getLoadedBlockPos(c, "pos");
                    Direction facing = Direction.SOUTH;
                    for (int y = 0; y < spec.height; y++) for (int z = 0; z < 3; z++) for (int x = 0; x < 3; x++) {
                        BlockPos p = ProcessControllerBlockEntity.world(pos, facing, x, y, z);
                        BlockState s = ModProcessing.casing(spec).get().defaultBlockState();
                        if (spec.isInterior(x, y, z)) s = Blocks.AIR.defaultBlockState();
                        else if (x == 1 && y == 0 && z == 0)
                            s = holder.get().defaultBlockState().setValue(ProcessControllerBlock.FACING, facing);
                        else if (spec.needsInput() && x == 0 && y == 0 && z == 0)
                            s = ModProcessing.FLUID_INPUT.get().defaultBlockState();
                        else if (x == 2 && y == 0 && z == 0)
                            s = ModProcessing.FLUID_OUTPUT.get().defaultBlockState();
                        else if (x == 2 && y == 1 && z == 0)
                            s = ModProcessing.ENERGY.get().defaultBlockState();
                        level.setBlock(p, s, 3);
                    }
                    if (level.getBlockEntity(pos) instanceof ProcessControllerBlockEntity be) {
                        be.revalidate();
                        say(c.getSource(), describe(be));
                    }
                    return 1;
                }))));

        root.then(Commands.literal("fill").then(Commands.argument("pos", BlockPosArgument.blockPos())
                .then(Commands.argument("fluid", StringArgumentType.greedyString()).executes(c -> {
                    var s = c.getSource();
                    BlockPos pos = BlockPosArgument.getLoadedBlockPos(c, "pos");
                    if (!(s.getLevel().getBlockEntity(pos) instanceof ProcessControllerBlockEntity be)) return 0;
                    var id = ResourceLocation.tryParse(StringArgumentType.getString(c, "fluid"));
                    if (id == null || !BuiltInRegistries.FLUID.containsKey(id)) {
                        s.sendFailure(Component.literal("Unknown fluid")); return 0;
                    }
                    for (BlockPos p : nearbyPorts(be)) {
                        var h = s.getLevel().getCapability(Capabilities.FluidHandler.BLOCK, p, Direction.UP);
                        if (h == be.inputHandler()) {
                            int n = h.fill(new FluidStack(BuiltInRegistries.FLUID.get(id), ProcessSpec.TANK_CAPACITY),
                                    IFluidHandler.FluidAction.EXECUTE);
                            say(s, "filled " + n + " mB " + id);
                            return n;
                        }
                    }
                    s.sendFailure(Component.literal("No fluid input port"));
                    return 0;
                }))));

        root.then(Commands.literal("power").then(Commands.argument("pos", BlockPosArgument.blockPos()).executes(c -> {
            var s = c.getSource();
            BlockPos pos = BlockPosArgument.getLoadedBlockPos(c, "pos");
            if (!(s.getLevel().getBlockEntity(pos) instanceof ProcessControllerBlockEntity be)) return 0;
            int total = 0;
            for (BlockPos p : nearbyPorts(be)) {
                var e = s.getLevel().getCapability(Capabilities.EnergyStorage.BLOCK, p, Direction.UP);
                if (e != null) total += e.receiveEnergy(ProcessSpec.ENERGY_CAPACITY, false);
            }
            say(s, "added " + total + " RF");
            return 1;
        })));

        root.then(Commands.literal("status").then(Commands.argument("pos", BlockPosArgument.blockPos()).executes(c -> {
            var s = c.getSource();
            BlockPos pos = BlockPosArgument.getLoadedBlockPos(c, "pos");
            if (!(s.getLevel().getBlockEntity(pos) instanceof ProcessControllerBlockEntity be)) return 0;
            StringBuilder lines = new StringBuilder(describe(be));
            int checked = 0, good = 0;
            for (BlockPos p : nearbyPorts(be)) {
                ProcessPortBlock.Kind kind = ((ProcessPortBlock) s.getLevel().getBlockState(p).getBlock()).kind();
                for (int i = 0; i <= 6; i++) {
                    Direction side = i == 6 ? null : Direction.values()[i];
                    checked++;
                    var f = s.getLevel().getCapability(Capabilities.FluidHandler.BLOCK, p, side);
                    var e = s.getLevel().getCapability(Capabilities.EnergyStorage.BLOCK, p, side);
                    if ((kind == ProcessPortBlock.Kind.ENERGY && e != null)
                            || (kind != ProcessPortBlock.Kind.ENERGY && f != null)) good++;
                }
            }
            lines.append("; port faces ").append(good).append('/').append(checked);
            say(s, lines.toString());
            return 1;
        })));

        root.then(Commands.literal("open").then(Commands.argument("pos", BlockPosArgument.blockPos()).executes(c -> {
            var s = c.getSource();
            BlockPos pos = BlockPosArgument.getLoadedBlockPos(c, "pos");
            if (!(s.getLevel().getBlockEntity(pos) instanceof ProcessControllerBlockEntity be)) return 0;
            var player = s.getPlayerOrException();
            player.openMenu(be, buf -> {
                buf.writeBlockPos(pos);
                buf.writeVarInt(be.spec().ordinal());
            });
            return 1;
        })));
        event.getDispatcher().register(root);
    }

    private static java.util.List<BlockPos> nearbyPorts(ProcessControllerBlockEntity be) {
        java.util.List<BlockPos> out = new java.util.ArrayList<>();
        var level = be.getLevel();
        Direction facing = be.getBlockState().getValue(ProcessControllerBlock.FACING);
        for (int y = 0; y < be.spec().height; y++) for (int z = 0; z < 3; z++) for (int x = 0; x < 3; x++) {
            BlockPos p = ProcessControllerBlockEntity.world(be.getBlockPos(), facing, x, y, z);
            if (level.getBlockState(p).getBlock() instanceof ProcessPortBlock) out.add(p);
        }
        return out;
    }

    private static String describe(ProcessControllerBlockEntity be) {
        var st = be.state();
        return be.spec().path + " formed=" + be.isFormed() + " status=" + be.status()
                + " energy=" + st.energy + " input=" + st.input + " output=" + st.output
                + " outputFluid=" + BuiltInRegistries.FLUID.getKey(
                        be.outputHandler().getFluidInTank(0).isEmpty()
                                ? net.minecraft.world.level.material.Fluids.EMPTY
                                : be.outputHandler().getFluidInTank(0).getFluid());
    }
}
