package com.chazweimer.spacexworks.dev;

import com.chazweimer.spacexworks.starship.PadFabricatorBlockEntity;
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

    private static void register(net.neoforged.neoforge.event.RegisterCommandsEvent event) {
        var root = Commands.literal("spacexworks_phase4_test").requires(s -> s.hasPermission(2));

        root.then(Commands.literal("buildall").then(Commands.argument("fab", BlockPosArgument.blockPos()).executes(c -> {
            ServerLevel level = c.getSource().getLevel();
            PadFabricatorBlockEntity f = pad(level, BlockPosArgument.getLoadedBlockPos(c, "fab"));
            if (f == null) return say(c.getSource(), "no fabricator");
            var player = c.getSource().getPlayerOrException();
            boolean was = player.getAbilities().instabuild;
            player.getAbilities().instabuild = true;
            String last = "";
            for (int i = 0; i < 20 && !f.complete(); i++) {
                last = f.buildNext(player);
                for (int t = 0; t < PadFabricatorBlockEntity.TICKS_PER_SEGMENT + 1; t++) {
                    PadFabricatorBlockEntity.serverTick(level, f.getBlockPos(), f.getBlockState(), f);
                }
            }
            player.getAbilities().instabuild = was;
            return say(c.getSource(), last + " | " + f.status());
        })));

        root.then(Commands.literal("stack").then(Commands.argument("fab", BlockPosArgument.blockPos()).executes(c -> {
            ServerLevel level = c.getSource().getLevel();
            PadFabricatorBlockEntity f = pad(level, BlockPosArgument.getLoadedBlockPos(c, "fab"));
            if (f == null) return say(c.getSource(), "no fabricator");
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
            if (f == null) return say(c.getSource(), "no fabricator");
            f.addEnergy(IntegerArgumentType.getInteger(c, "rf") - f.energy());
            return say(c.getSource(), "power " + f.energy());
        }))));

        root.then(Commands.literal("fuel").then(Commands.argument("fab", BlockPosArgument.blockPos()).executes(c -> {
            ServerLevel level = c.getSource().getLevel();
            PadFabricatorBlockEntity f = pad(level, BlockPosArgument.getLoadedBlockPos(c, "fab"));
            if (f == null) return say(c.getSource(), "no fabricator");
            return say(c.getSource(), f.fueling.start() + "; " + f.fueling.lines(level));
        })));

        root.then(Commands.literal("fill").then(Commands.argument("fab", BlockPosArgument.blockPos()).executes(c -> {
            ServerLevel level = c.getSource().getLevel();
            PadFabricatorBlockEntity f = pad(level, BlockPosArgument.getLoadedBlockPos(c, "fab"));
            if (f == null) return say(c.getSource(), "no fabricator");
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
            if (f == null) return say(c.getSource(), "no fabricator");
            return say(c.getSource(), f.startLaunch());
        })));

        root.then(Commands.literal("status").then(Commands.argument("fab", BlockPosArgument.blockPos()).executes(c -> {
            ServerLevel level = c.getSource().getLevel();
            PadFabricatorBlockEntity f = pad(level, BlockPosArgument.getLoadedBlockPos(c, "fab"));
            if (f == null) return say(c.getSource(), "no fabricator");
            return say(c.getSource(), f.status() + "; " + f.fueling.lines(level) + "; origin " + f.origin().toShortString());
        })));

        root.then(Commands.literal("carriage").then(Commands.argument("fab", BlockPosArgument.blockPos())
                .then(Commands.argument("y", IntegerArgumentType.integer(0, 200))
                .then(Commands.argument("arm0", IntegerArgumentType.integer(0, 2))
                .then(Commands.argument("arm1", IntegerArgumentType.integer(0, 2)).executes(c -> {
            ServerLevel level = c.getSource().getLevel();
            PadFabricatorBlockEntity f = pad(level, BlockPosArgument.getLoadedBlockPos(c, "fab"));
            if (f == null) return say(c.getSource(), "no fabricator");
            f.setCarriageY(IntegerArgumentType.getInteger(c, "y"));
            f.setArm(0, IntegerArgumentType.getInteger(c, "arm0"));
            f.setArm(1, IntegerArgumentType.getInteger(c, "arm1"));
            return say(c.getSource(), f.status());
        }))))));

        root.then(Commands.literal("return").then(Commands.argument("fab", BlockPosArgument.blockPos())
                .then(Commands.argument("which", com.mojang.brigadier.arguments.StringArgumentType.word()).executes(c -> {
            ServerLevel level = c.getSource().getLevel();
            PadFabricatorBlockEntity f = pad(level, BlockPosArgument.getLoadedBlockPos(c, "fab"));
            if (f == null) return say(c.getSource(), "no fabricator");
            boolean booster = com.mojang.brigadier.arguments.StringArgumentType.getString(c, "which").startsWith("b");
            BlockPos bp = f.boosterPos();
            StarshipFlightEntity e = new StarshipFlightEntity(level, bp,
                    booster ? StarshipFlightEntity.MODE_BOOSTER_RETURN : StarshipFlightEntity.MODE_SHIP_RETURN);
            e.startReturn(booster ? bp.getY() : f.shipPos().getY());
            level.addFreshEntity(e);
            return say(c.getSource(), (booster ? "booster" : "ship") + " returning to the tower");
        }))));

        event.getDispatcher().register(root);
    }
}
