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
 * TEST SHORTCUT ONLY (op level 2): /spacexworks_test rocket | merlins | stockbay <controller pos> [fillEnergy].
 * Merlin stats are rolled with the real MerlinRolls.rollFreshEfficiency code; no gameplay path uses this.
 */
public final class DevTestCommands {
    private DevTestCommands() {}

    public static void register(RegisterCommandsEvent event) {
        CommandDispatcher<CommandSourceStack> d = event.getDispatcher();
        d.register(Commands.literal("spacexworks_test").requires(s -> s.hasPermission(2))
                .then(Commands.literal("rocket").executes(ctx -> rocket(ctx.getSource())))
                .then(Commands.literal("recipes").executes(ctx -> {
                    int n = ctx.getSource().getServer().getRecipeManager()
                            .getAllRecipesFor(com.chazweimer.spacexworks.registry.ModGigaBay.GIGA_BAY_TYPE.get()).size();
                    ctx.getSource().sendSuccess(() -> Component.literal("spacexworks:giga_bay recipes loaded: " + n), false);
                    return n;
                }))
                .then(Commands.literal("probe").then(Commands.argument("pos", BlockPosArgument.blockPos())
                        .executes(ctx -> probe(ctx.getSource(), BlockPosArgument.getLoadedBlockPos(ctx, "pos")))))
                .then(Commands.literal("merlins").executes(ctx -> merlins(ctx.getSource())))
                .then(Commands.literal("stockbay")
                        .then(Commands.argument("pos", BlockPosArgument.blockPos())
                                .executes(ctx -> stock(ctx.getSource(), BlockPosArgument.getLoadedBlockPos(ctx, "pos"), false))
                                .then(Commands.literal("fillEnergy")
                                        .executes(ctx -> stock(ctx.getSource(), BlockPosArgument.getLoadedBlockPos(ctx, "pos"), true))))));
    }

    /** TEST SHORTCUT: read-only report of the FE capability at a block for every side and null. */
    private static int probe(CommandSourceStack source, BlockPos pos) {
        StringBuilder out = new StringBuilder("FE probe " + pos.toShortString() + ":");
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
        source.sendSuccess(() -> Component.literal("[test shortcut] Gave Falcon 9 " + serial), true);
        return 1;
    }

    private static int merlins(CommandSourceStack source) throws CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        rolledSet(source.getLevel()).forEach(s -> player.getInventory().placeItemBackInInventory(s));
        source.sendSuccess(() -> Component.literal("[test shortcut] Gave 9 sea-level + 1 MVac test-passed Merlins"), true);
        return 1;
    }

    private static int stock(CommandSourceStack source, BlockPos pos, boolean fill) {
        if (!(source.getLevel().getBlockEntity(pos) instanceof GigaBayControllerBlockEntity bay)) {
            source.sendFailure(Component.literal("No Giga Bay controller at " + pos.toShortString()));
            return 0;
        }
        List<ItemStack> stock = rolledSet(source.getLevel());
        stock.add(new ItemStack(ModFalcon.LEGS.get(), 4));
        stock.add(new ItemStack(ModFalcon.FINS.get(), 4));
        stock.add(new ItemStack(ModFalcon.LOX_TANK.get()));
        stock.add(new ItemStack(ModFalcon.RP1_TANK.get()));
        stock.add(new ItemStack(ModFalcon.FAIRING.get()));
        int left = bay.devStock(stock, fill);
        source.sendSuccess(() -> Component.literal("[test shortcut] Stocked Giga Bay inputs"
                + (fill ? " and filled energy" : "") + (left > 0 ? " (" + left + " stacks did not fit)" : "")), true);
        return 1;
    }
}
