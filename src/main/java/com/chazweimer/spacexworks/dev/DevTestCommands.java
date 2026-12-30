package com.chazweimer.spacexworks.dev;

import com.chazweimer.spacexworks.gigabay.GigaBayControllerBlockEntity;
import com.chazweimer.spacexworks.gigabay.GigaBaySerials;
import com.chazweimer.spacexworks.merlin.MerlinData;
import com.chazweimer.spacexworks.merlin.MerlinRolls;
import com.chazweimer.spacexworks.merlin.MerlinType;
import com.chazweimer.spacexworks.registry.ModFalcon;
import com.chazweimer.spacexworks.registry.ModMerlin;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.coordinates.BlockPosArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemContainerContents;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/**
 * TEST SHORTCUT ONLY (op level 2): /spacexworks_test rocket | merlins | stockbay <controller pos> [fillEnergy]
 * | timeline <console pos> <1..120> (TEST SHORTCUT: speeds up the off-screen flight clock; real times are unchanged).
 * | controllerspeed <controller pos> <1..120> (TEST SHORTCUT: speeds up a test stand controller test; durations unchanged).
 * | padfail (TEST SHORTCUT: the next pad-hold engine check fails once, then the locked check is restored).
 * Merlin stats are rolled with the real MerlinRolls.rollFreshEfficiency code; no gameplay path uses this.
 */
public final class DevTestCommands {
    private DevTestCommands() {}

    public static void register(RegisterCommandsEvent event) {
        CommandDispatcher<CommandSourceStack> d = event.getDispatcher();
        if (!feederHooked) {
            feederHooked = true;
            net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(DevTestCommands::feedTick);
        }
        d.register(Commands.literal("spacexworks_test").requires(s -> s.hasPermission(2))
                .then(Commands.literal("rocket").executes(ctx -> rocket(ctx.getSource())))
                .then(Commands.literal("recipes").executes(ctx -> {
                    int n = ctx.getSource().getServer().getRecipeManager()
                            .getAllRecipesFor(com.chazweimer.spacexworks.registry.ModGigaBay.GIGA_BAY_TYPE.get()).size();
                    ctx.getSource().sendSuccess(() -> Component.literal("TEST SHORTCUT: spacexworks:giga_bay recipes loaded: " + n), false);
                    return n;
                }))
                .then(Commands.literal("probe").then(Commands.argument("pos", BlockPosArgument.blockPos())
                        .executes(ctx -> probe(ctx.getSource(), BlockPosArgument.getLoadedBlockPos(ctx, "pos")))))
                .then(Commands.literal("feedbay").then(Commands.argument("pos", BlockPosArgument.blockPos())
                        .then(Commands.argument("rate", com.mojang.brigadier.arguments.IntegerArgumentType.integer(1))
                                .then(Commands.argument("itemport", BlockPosArgument.blockPos())
                                .executes(ctx -> feed(ctx.getSource(), BlockPosArgument.getLoadedBlockPos(ctx, "pos"),
                                        com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(ctx, "rate"),
                                        BlockPosArgument.getLoadedBlockPos(ctx, "itemport")))))))
                .then(Commands.literal("timeline").then(Commands.argument("pos", BlockPosArgument.blockPos())
                        .then(Commands.argument("scale", com.mojang.brigadier.arguments.IntegerArgumentType.integer(
                                        com.chazweimer.spacexworks.falcon.FlightTimeline.MIN_SCALE,
                                        com.chazweimer.spacexworks.falcon.FlightTimeline.MAX_SCALE))
                                .executes(ctx -> timeline(ctx.getSource(), BlockPosArgument.getLoadedBlockPos(ctx, "pos"),
                                        com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(ctx, "scale"))))))
                .then(Commands.literal("controllerspeed").then(Commands.argument("pos", BlockPosArgument.blockPos())
                        .then(Commands.argument("scale", com.mojang.brigadier.arguments.IntegerArgumentType.integer(1, 120))
                                .executes(ctx -> controllerSpeed(ctx.getSource(), BlockPosArgument.getLoadedBlockPos(ctx, "pos"),
                                        com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(ctx, "scale"))))))
                .then(Commands.literal("padfail").executes(ctx -> padFail(ctx.getSource())))
                .then(Commands.literal("staticfire").then(Commands.argument("console", BlockPosArgument.blockPos())
                        .executes(ctx -> staticFire(ctx.getSource(), BlockPosArgument.getLoadedBlockPos(ctx, "console"), false))
                        .then(Commands.literal("fail")
                                .executes(ctx -> staticFire(ctx.getSource(), BlockPosArgument.getLoadedBlockPos(ctx, "console"), true)))))
                .then(Commands.literal("merlins").executes(ctx -> merlins(ctx.getSource())))
                .then(Commands.literal("buildall").executes(ctx -> BuildAllCommand.run(ctx.getSource())))
                .then(Commands.literal("launch").then(Commands.argument("console", BlockPosArgument.blockPos())
                        .executes(ctx -> launch(ctx.getSource(), BlockPosArgument.getLoadedBlockPos(ctx, "console")))))
                .then(Commands.literal("padsoot").then(Commands.argument("pos", BlockPosArgument.blockPos())
                        .then(Commands.argument("stage", com.mojang.brigadier.arguments.IntegerArgumentType.integer(0, com.chazweimer.spacexworks.falcon.PadSoot.MAX_STAGE))
                                .executes(ctx -> padSoot(ctx.getSource(), BlockPosArgument.getLoadedBlockPos(ctx, "pos"),
                                        com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(ctx, "stage"))))))
                .then(Commands.literal("worstconsole").then(Commands.argument("pos", BlockPosArgument.blockPos())
                        .executes(ctx -> worstConsole(ctx.getSource(), BlockPosArgument.getLoadedBlockPos(ctx, "pos")))))
                .then(Commands.literal("stockbay")
                        .then(Commands.argument("pos", BlockPosArgument.blockPos())
                                .executes(ctx -> stock(ctx.getSource(), BlockPosArgument.getLoadedBlockPos(ctx, "pos"), false))
                                .then(Commands.literal("fillEnergy")
                                        .executes(ctx -> stock(ctx.getSource(), BlockPosArgument.getLoadedBlockPos(ctx, "pos"), true))))));
    }

    /**
     * TEST SHORTCUT (op level 2): arms a one-shot forced engine failure for the next pad-hold engine check,
     * then restores the locked check. Lets a pad abort be reproduced in game without waiting on the real odds.
     */
    /**
     * TEST SHORTCUT (op level 2): starts a static fire on the launch console at {@code pos}, bypassing the
     * console button's full-load gate (Q47). With {@code fail}, engine 1 is forced to fail once, then the locked check is restored.
     */
    private static int staticFire(CommandSourceStack source, BlockPos pos, boolean forceFail) {
        ServerLevel level = source.getLevel();
        if (!(com.chazweimer.spacexworks.falcon.LaunchConsoleBlock.consoleAt(level, pos) instanceof com.chazweimer.spacexworks.falcon.LaunchConsoleBlockEntity console)) {
            source.sendFailure(Component.literal("TEST SHORTCUT: no launch console at " + pos.toShortString()));
            return 0;
        }
        if (forceFail) {
            com.chazweimer.spacexworks.falcon.StaticFire.setCheck((efficiency, present, roll) -> {
                com.chazweimer.spacexworks.falcon.StaticFire.setCheck(null);
                boolean[] failed = new boolean[present.length];
                failed[0] = present[0];
                return present[0] ? failed : null;
            });
        }
        String refused = console.startStaticFire();
        if (forceFail) {
            com.chazweimer.spacexworks.falcon.StaticFire.setCheck(null);
        }
        if (refused != null) {
            source.sendFailure(Component.literal("TEST SHORTCUT: static fire not started: " + refused));
            return 0;
        }
        source.sendSuccess(() -> Component.literal("TEST SHORTCUT: static fire started"
                + (forceFail ? " (engine 1 forced to fail)" : "")), true);
        return 1;
    }

    /**
     * TEST SHORTCUT (op level 2): fills the console's mated Falcon to the full load, loads a TEA-TEB if the slot is empty,
     * connects the umbilicals, fills the strongback power buffer and requests the countdown through the normal path (the locked checklist still applies).
     */
    private static int launch(CommandSourceStack source, BlockPos pos) {
        if (!(com.chazweimer.spacexworks.falcon.LaunchConsoleBlock.consoleAt(source.getLevel(), pos) instanceof com.chazweimer.spacexworks.falcon.LaunchConsoleBlockEntity console)) {
            source.sendFailure(Component.literal(com.chazweimer.spacexworks.falcon.LaunchShortcut.refusal(
                    java.util.List.of("no launch console at " + pos.toShortString()))));
            return 0;
        }
        java.util.List<String> missing = console.testLaunch();
        if (!missing.isEmpty()) {
            source.sendFailure(Component.literal(com.chazweimer.spacexworks.falcon.LaunchShortcut.refusal(missing)));
            return 0;
        }
        source.sendSuccess(() -> Component.literal("TEST SHORTCUT: launch countdown started (full load "
                + String.format(java.util.Locale.ROOT, "%,d", com.chazweimer.spacexworks.propellant.PropellantLoad.TOTAL_MB)
                + " mB, TEA-TEB, umbilicals connected, strongback power full)"), true);
        return 1;
    }

    private static int padFail(CommandSourceStack source) {
        com.chazweimer.spacexworks.falcon.HoldDown.setHook((heldTicks, efficiency, present, roll) -> {
            if (heldTicks != com.chazweimer.spacexworks.falcon.HoldDown.ENGINE_CHECK_TICK) return null;
            com.chazweimer.spacexworks.falcon.HoldDown.setHook(null);
            boolean[] failed = new boolean[present.length];
            for (int i = 0; i < present.length; i++) {
                if (present[i]) { failed[i] = true; break; } // first mounted engine fails
            }
            return failed;
        });
        source.sendSuccess(() -> Component.literal("TEST SHORTCUT: next pad-hold engine check will fail (one shot)"), true);
        return 1;
    }

    /** TEST SHORTCUT (op level 2): multiplies a test stand controller's test clock. Program durations are unchanged. */
    private static int controllerSpeed(CommandSourceStack source, BlockPos pos, int scale) {
        if (!(source.getLevel().getBlockEntity(pos) instanceof com.chazweimer.spacexworks.stand.TestStandControllerBlockEntity controller)) {
            source.sendFailure(Component.literal("TEST SHORTCUT: no test stand controller at " + pos.toShortString()));
            return 0;
        }
        controller.setSpeed(scale);
        source.sendSuccess(() -> Component.literal("TEST SHORTCUT: test stand controller clock x" + controller.speed()
                + " at " + pos.toShortString() + ". Real test durations unchanged; set 1 for real time."), true);
        return controller.speed();
    }

    /** TEST SHORTCUT (op level 2): multiplies the console's off-screen flight clock. FlightTimeline times are unchanged. */
    private static int timeline(CommandSourceStack source, BlockPos pos, int scale) {
        if (!(com.chazweimer.spacexworks.falcon.LaunchConsoleBlock.consoleAt(source.getLevel(), pos) instanceof com.chazweimer.spacexworks.falcon.LaunchConsoleBlockEntity console)) {
            source.sendFailure(Component.literal("TEST SHORTCUT: no launch console at " + pos.toShortString()));
            return 0;
        }
        console.setTimeScale(scale);
        int t = com.chazweimer.spacexworks.falcon.FlightTimeline.seconds(console.flightTicks());
        source.sendSuccess(() -> Component.literal("TEST SHORTCUT: off-screen flight clock x" + console.timeScale()
                + " at " + pos.toShortString() + " (flight " + (console.flightOpen() ? com.chazweimer.spacexworks.falcon.FlightTimeline.clock(t) : "not running")
                + "). Real flight times unchanged; set 1 for real time."), true);
        return console.timeScale();
    }

    /** TEST SHORTCUT: read-only report of the FE capability at a block for every side and null. */
    private static int probe(CommandSourceStack source, BlockPos pos) {
        StringBuilder out = new StringBuilder("TEST SHORTCUT: FE probe " + pos.toShortString() + ":");
        java.util.List<net.minecraft.core.Direction> sides = new java.util.ArrayList<>(java.util.Arrays.asList(net.minecraft.core.Direction.values()));
        sides.add(null);
        for (net.minecraft.core.Direction side : sides) {
            net.neoforged.neoforge.energy.IEnergyStorage e = source.getLevel()
                    .getCapability(net.neoforged.neoforge.capabilities.Capabilities.EnergyStorage.BLOCK, pos, side);
            out.append("\n ").append(side == null ? "null" : side.getName()).append(": ");
            if (e == null) { out.append("none"); continue; }
            out.append("stored=").append(e.getEnergyStored()).append("/").append(e.getMaxEnergyStored())
                    .append(" canReceive=").append(e.canReceive()).append(" canExtract=").append(e.canExtract())
                    .append(" simReceive1000=").append(e.receiveEnergy(1000, true))
                    .append(" simExtract1000=").append(e.extractEnergy(1000, true));
        }
        String text = out.toString();
        source.sendSuccess(() -> Component.literal(text), false);
        return 1;
    }

    private static ItemStack rolledMerlin(ServerLevel level, MerlinType type) {
        ItemStack stack = new ItemStack(ModMerlin.ENGINE.get());
        MerlinData.writeEngine(stack, MerlinRolls.rollFreshEfficiency(level.random::nextInt), 0, type);
        return stack;
    }

    private static List<ItemStack> rolledSet(ServerLevel level) {
        List<ItemStack> list = new ArrayList<>();
        for (int i = 0; i < 9; i++) list.add(rolledMerlin(level, MerlinType.SEA_LEVEL));
        list.add(rolledMerlin(level, MerlinType.MVAC));
        return list;
    }

    private static int rocket(CommandSourceStack source) throws CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        ServerLevel level = source.getLevel();
        List<ItemStack> slots = rolledSet(level);
        slots.add(new ItemStack(ModFalcon.FAIRING.get()));
        slots.add(new ItemStack(ModFalcon.FINS.get(), 4));
        slots.add(new ItemStack(ModFalcon.LEGS.get(), 4));
        ItemStack vehicle = new ItemStack(ModFalcon.VEHICLE_ITEM.get());
        vehicle.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(slots));
        String serial = GigaBaySerials.nextSerial(level);
        CompoundTag tag = new CompoundTag();
        tag.putString(GigaBayControllerBlockEntity.SERIAL, serial);
        vehicle.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
        player.getInventory().placeItemBackInInventory(vehicle);
        source.sendSuccess(() -> Component.literal("TEST SHORTCUT: Gave Falcon 9 " + serial), true);
        return 1;
    }

    private static int merlins(CommandSourceStack source) throws CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        rolledSet(source.getLevel()).forEach(s -> player.getInventory().placeItemBackInInventory(s));
        source.sendSuccess(() -> Component.literal("TEST SHORTCUT: Gave 9 sea-level + 1 MVac test-passed Merlins"), true);
        return 1;
    }

    private static int stock(CommandSourceStack source, BlockPos pos, boolean fill) {
        if (!(source.getLevel().getBlockEntity(pos) instanceof GigaBayControllerBlockEntity bay)) {
            source.sendFailure(Component.literal("TEST SHORTCUT: no Giga Bay controller at " + pos.toShortString()));
            return 0;
        }
        List<ItemStack> stock = rolledSet(source.getLevel());
        stock.add(new ItemStack(ModFalcon.LEGS.get(), 4));
        stock.add(new ItemStack(ModFalcon.FINS.get(), 4));
        stock.add(new ItemStack(ModFalcon.LOX_TANK.get()));
        stock.add(new ItemStack(ModFalcon.RP1_TANK.get()));
        stock.add(new ItemStack(ModFalcon.FAIRING.get()));
        int left = bay.devStock(stock, fill);
        source.sendSuccess(() -> Component.literal("TEST SHORTCUT: Stocked Giga Bay inputs"
                + (fill ? " and filled energy" : "") + (left > 0 ? " (" + left + " stacks did not fit)" : "")), true);
        return 1;
    }

    private static boolean feederHooked;
    private static BlockPos feedPos, feedItemPos;
    private static int feedRate, feedTicks;
    private static long feedTotal;

    /** TEST SHORTCUT: push exactly `rate` RF/t into an energy port's FE capability every server tick until its output slot fills. */
    private static int feed(CommandSourceStack source, BlockPos pos, int rate, BlockPos itemPort) {
        feedPos = pos.immutable();
        feedItemPos = itemPort.immutable();
        feedRate = rate;
        feedTicks = 0;
        feedTotal = 0;
        source.sendSuccess(() -> Component.literal("TEST SHORTCUT: Feeding " + rate + " RF/t into " + pos.toShortString()), true);
        return 1;
    }

    private static void feedTick(net.neoforged.neoforge.event.tick.ServerTickEvent.Pre event) {
        if (feedPos == null) return;
        ServerLevel level = event.getServer().overworld();
        net.neoforged.neoforge.items.IItemHandler items = level.getCapability(
                net.neoforged.neoforge.capabilities.Capabilities.ItemHandler.BLOCK, feedItemPos, null);
        if ((items != null && !items.getStackInSlot(GigaBayControllerBlockEntity.OUTPUT_SLOT).isEmpty()) || feedTicks > 6000) {
            com.chazweimer.spacexworks.SpaceXWorks.LOGGER.info("[feedbay] done: ticks={} totalFed={} rate={}", feedTicks, feedTotal, feedRate);
            feedPos = null;
            return;
        }
        net.neoforged.neoforge.energy.IEnergyStorage e = level.getCapability(
                net.neoforged.neoforge.capabilities.Capabilities.EnergyStorage.BLOCK, feedPos, null);
        if (e == null) return;
        feedTotal += e.receiveEnergy(feedRate, false);
        feedTicks++;
        if (feedTicks % 200 == 0) {
            com.chazweimer.spacexworks.SpaceXWorks.LOGGER.info("[feedbay] ticks={} totalFed={} stored={}", feedTicks, feedTotal, e.getEnergyStored());
        }
    }

    private static int padSoot(CommandSourceStack source, BlockPos pos, int stage) {
        int n = com.chazweimer.spacexworks.falcon.LaunchPadBlock.applySoot(source.getLevel(), pos, stage);
        source.sendSuccess(() -> Component.literal("TEST SHORTCUT: set soot=" + stage + " on " + n + " launch pad tiles around " + pos.toShortString()), false);
        return n;
    }

    private static int worstConsole(CommandSourceStack source, BlockPos pos) {
        if (!(com.chazweimer.spacexworks.falcon.LaunchConsoleBlock.consoleAt(source.getLevel(), pos) instanceof com.chazweimer.spacexworks.falcon.LaunchConsoleBlockEntity console)) {
            source.sendFailure(Component.literal("TEST SHORTCUT: no launch console at " + pos.toShortString()));
            return 0;
        }
        console.testPopulateWorstCase();
        source.sendSuccess(() -> Component.literal("TEST SHORTCUT: populated worst-case console telemetry at " + pos.toShortString()), false);
        return 1;
    }
}
