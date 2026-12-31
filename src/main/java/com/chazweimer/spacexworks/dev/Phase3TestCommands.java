package com.chazweimer.spacexworks.dev;

import com.chazweimer.spacexworks.registry.ModWorks;
import com.chazweimer.spacexworks.works.DelugeTankBlockEntity;
import com.chazweimer.spacexworks.works.Phase3Tuning;
import com.chazweimer.spacexworks.works.WorksBlock;
import com.chazweimer.spacexworks.works.WorksBlockEntity;
import com.chazweimer.spacexworks.works.WorksKind;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.coordinates.BlockPosArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/** TEST SHORTCUTS ONLY (operator level 2). Not a gameplay path. /spacexworks_phase3_test ... */
public final class Phase3TestCommands {
    private Phase3TestCommands() {}

    public static void init() { NeoForge.EVENT_BUS.addListener(Phase3TestCommands::register); }

    private static int say(CommandSourceStack s, String text) {
        s.sendSuccess(() -> Component.literal("TEST SHORTCUT: " + text), false);
        return 1;
    }

    private static WorksKind kind(String name) {
        for (WorksKind k : WorksKind.values()) if (k.path.equals(name)) return k;
        return null;
    }

    private static BlockPos world(BlockPos c, WorksKind k, int x, int y, int z) {
        Direction facing = Direction.NORTH;
        return c.relative(facing.getClockWise(), x - k.controllerX()).relative(facing.getOpposite(), z).above(y);
    }

    private static void register(RegisterCommandsEvent event) {
        var root = Commands.literal("spacexworks_phase3_test").requires(s -> s.hasPermission(2));

        root.then(Commands.literal("build").then(Commands.argument("kind", StringArgumentType.word())
                .then(Commands.argument("pos", BlockPosArgument.blockPos()).executes(c -> {
            WorksKind k = kind(StringArgumentType.getString(c, "kind"));
            if (k == null) { c.getSource().sendFailure(Component.literal("unknown kind")); return 0; }
            ServerLevel level = c.getSource().getLevel();
            BlockPos pos = BlockPosArgument.getLoadedBlockPos(c, "pos");
            WorksBlock controller = ModWorks.CONTROLLERS.get(k).get();
            BlockState cs = controller.defaultBlockState().setValue(WorksBlock.FACING, Direction.NORTH);
            int placed = 0;
            if (k.singleBlock()) {
                level.setBlock(pos, cs, 3);
                placed = 1;
            } else {
                Block casing = ModWorks.CASINGS.get(k).get();
                int w = k == WorksKind.MISSION_CONTROL ? 5 : k.width;
                int h = k == WorksKind.MISSION_CONTROL ? 3 : k.height;
                int cx = k == WorksKind.MISSION_CONTROL ? 2 : k.controllerX();
                for (int y = 0; y < h; y++) for (int z = 0; z < k.depth; z++) for (int x = 0; x < w; x++) {
                    BlockPos p = pos.relative(Direction.EAST, x - cx).relative(Direction.SOUTH, z).above(y);
                    boolean ctrl = x == cx && y == 0 && z == 0;
                    level.setBlock(p, ctrl ? cs : casing.defaultBlockState(), 3);
                    placed++;
                }
                if (k == WorksKind.STATIC_FIRE_SITE) {
                    for (int y = 1; y <= Phase3Tuning.STATIC_FIRE_TOWER_HEIGHT; y++) {
                        level.setBlock(world(pos, k, 3, y, 6), casing.defaultBlockState(), 3);
                        placed++;
                    }
                }
            }
            if (level.getBlockEntity(pos) instanceof WorksBlockEntity be) be.revalidate();
            boolean formed = level.getBlockEntity(pos) instanceof WorksBlockEntity be && be.isFormed();
            return say(c.getSource(), "built " + k.path + " at " + pos.toShortString() + " blocks=" + placed + " formed=" + formed);
        }))));

        root.then(Commands.literal("power").then(Commands.argument("pos", BlockPosArgument.blockPos())
                .then(Commands.argument("rf", IntegerArgumentType.integer(0, 20000)).executes(c -> {
            BlockPos pos = BlockPosArgument.getLoadedBlockPos(c, "pos");
            if (!(c.getSource().getLevel().getBlockEntity(pos) instanceof WorksBlockEntity be)) return 0;
            be.energyStorage().receiveEnergy(IntegerArgumentType.getInteger(c, "rf"), false);
            return say(c.getSource(), "energy=" + be.energy());
        }))));

        root.then(Commands.literal("slot").then(Commands.argument("pos", BlockPosArgument.blockPos())
                .then(Commands.argument("slot", IntegerArgumentType.integer(0, 10))
                .then(Commands.argument("count", IntegerArgumentType.integer(1, 64))
                .then(Commands.argument("item", StringArgumentType.greedyString()).executes(c -> {
            BlockPos pos = BlockPosArgument.getLoadedBlockPos(c, "pos");
            if (!(c.getSource().getLevel().getBlockEntity(pos) instanceof WorksBlockEntity be)) return 0;
            var item = BuiltInRegistries.ITEM.get(ResourceLocation.parse(StringArgumentType.getString(c, "item")));
            be.items().setStackInSlot(IntegerArgumentType.getInteger(c, "slot"),
                    new ItemStack(item, IntegerArgumentType.getInteger(c, "count")));
            return say(c.getSource(), "slot set");
        }))))));

        root.then(Commands.literal("fluid").then(Commands.argument("pos", BlockPosArgument.blockPos())
                .then(Commands.argument("mb", IntegerArgumentType.integer(0, 100000)).executes(c -> {
            BlockPos pos = BlockPosArgument.getLoadedBlockPos(c, "pos");
            if (!(c.getSource().getLevel().getBlockEntity(pos) instanceof DelugeTankBlockEntity be)) return 0;
            be.drainFluid(be.fluid());
            be.addFluid(IntegerArgumentType.getInteger(c, "mb"));
            return say(c.getSource(), "fluid=" + be.fluid());
        }))));

        root.then(Commands.literal("status").then(Commands.argument("pos", BlockPosArgument.blockPos()).executes(c -> {
            BlockPos pos = BlockPosArgument.getLoadedBlockPos(c, "pos");
            if (!(c.getSource().getLevel().getBlockEntity(pos) instanceof WorksBlockEntity be)) {
                c.getSource().sendFailure(Component.literal("no phase 3 machine there"));
                return 0;
            }
            be.revalidate();
            StringBuilder sb = new StringBuilder(be.kind().path + " formed=" + be.isFormed() + " status=" + be.status()
                    + " energy=" + be.energy() + " progress=" + be.data.get(WorksBlockEntity.D_PROGRESS));
            for (int i = 0; i < WorksBlockEntity.SLOTS; i++) {
                ItemStack s = be.items().getStackInSlot(i);
                if (!s.isEmpty()) sb.append(" [").append(i).append("]=").append(BuiltInRegistries.ITEM.getKey(s.getItem()))
                        .append("x").append(s.getCount());
            }
            if (be instanceof DelugeTankBlockEntity t) sb.append(" fluid=").append(t.fluid()).append("/").append(t.capacity());
            if (be.kind() == WorksKind.GENERATOR) sb.append(" burn=").append(be.burnLeft());
            return say(c.getSource(), sb.toString());
        })));

        event.getDispatcher().register(root);
    }
}
