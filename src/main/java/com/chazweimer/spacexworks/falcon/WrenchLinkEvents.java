package com.chazweimer.spacexworks.falcon;

import com.chazweimer.spacexworks.registry.ModComponents;
import com.chazweimer.spacexworks.registry.ModTags;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/**
 * Wrench linking (touch-linking removed): right-click a strongback with any c:tools/wrench item to select its base,
 * then right-click a launch console cell to link. Registered at EventPriority.HIGHEST and cancelled on both sides, so
 * neither block's GUI opens and other mods' wrench behaviour (e.g. Create's rotate) does not run on these two blocks.
 * Sneak + wrench is not intercepted (unchanged behaviour).
 *
 * <p>Landing zones: a console click with no strongback selection selects that console instead (console_selection);
 * then a landing zone click assigns that zone to it (within ConsoleLink.LANDING_ZONE_RANGE, 128 blocks).
 */
public final class WrenchLinkEvents {
    private WrenchLinkEvents() {}

    public static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        ItemStack stack = event.getItemStack();
        Player player = event.getEntity();
        if (!stack.is(ModTags.WRENCHES) || player.isShiftKeyDown()) {
            return;
        }
        Level level = event.getLevel();
        BlockPos pos = event.getPos();
        BlockState state = level.getBlockState(pos);
        boolean strongback = state.getBlock() instanceof StrongbackBlock;
        boolean console = state.getBlock() instanceof LaunchConsoleBlock;
        boolean zone = state.getBlock() instanceof LandingZoneBlock;
        boolean display = state.getBlock() instanceof com.chazweimer.spacexworks.works.WorksBlock wb
                && wb.kind() == com.chazweimer.spacexworks.works.WorksKind.MISSION_CONTROL;
        if (!strongback && !console && !zone && !display) {
            return;
        }
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
        if (level.isClientSide) {
            return;
        }
        if (display) {
            linkDisplay(level, pos, stack, player);
        } else if (strongback) {
            select(level, pos, stack, player);
        } else if (zone) {
            assign(level, pos, stack, player);
        } else if (ConsoleLink.consoleClick(stack.has(ModComponents.STRONGBACK_SELECTION.get())) == ConsoleLink.Result.LINKED) {
            link(level, pos, stack, player);
        } else {
            selectConsole(level, pos, stack, player);
        }
    }

    /** Phase 3: wrench-click a console (selects it), then wrench-click a mission control display to link it. */
    private static void linkDisplay(Level level, BlockPos pos, ItemStack stack, Player player) {
        GlobalPos selection = stack.get(ModComponents.CONSOLE_SELECTION.get());
        if (selection == null) {
            player.displayClientMessage(Component.literal("Select a launch console with the wrench first."), true);
            return;
        }
        if (!selection.dimension().equals(level.dimension())) {
            player.displayClientMessage(Component.literal("That console is in another dimension."), true);
            return;
        }
        BlockPos main = selection.pos();
        double dist = Math.sqrt(main.distSqr(pos));
        if (dist > com.chazweimer.spacexworks.works.Phase3Tuning.MISSION_CONTROL_LINK_RANGE) {
            player.displayClientMessage(Component.literal("Console is too far: " + (int) dist + " blocks (max "
                    + com.chazweimer.spacexworks.works.Phase3Tuning.MISSION_CONTROL_LINK_RANGE + ")."), true);
            return;
        }
        if (!(level.getBlockEntity(main) instanceof LaunchConsoleBlockEntity)) {
            player.displayClientMessage(Component.literal("The selected launch console is gone."), true);
            return;
        }
        if (level.getBlockEntity(pos) instanceof com.chazweimer.spacexworks.works.WorksBlockEntity display) {
            display.linkConsole(main);
            stack.remove(ModComponents.CONSOLE_SELECTION.get());
            player.displayClientMessage(Component.literal("Mission control display linked to the console (" + (int) dist + " blocks)."), true);
        }
    }

    private static void select(Level level, BlockPos pos, ItemStack stack, Player player) {
        BlockPos base = StrongbackBlock.base(level, pos);
        ConsoleLink.Result result = ConsoleLink.select(StrongbackBlock.structureDirection(level, base) != null);
        if (result.ok()) {
            stack.set(ModComponents.STRONGBACK_SELECTION.get(), GlobalPos.of(level.dimension(), base.immutable()));
            stack.remove(ModComponents.CONSOLE_SELECTION.get()); // one pending selection at a time
            tell(player, result, xyz(base), ConsoleLink.MAX_DISTANCE);
        } else {
            tell(player, result, xyz(base));
        }
    }

    private static void link(Level level, BlockPos pos, ItemStack stack, Player player) {
        LaunchConsoleBlockEntity console = LaunchConsoleBlock.consoleAt(level, pos);
        if (console == null) {
            return;
        }
        GlobalPos selection = stack.get(ModComponents.STRONGBACK_SELECTION.get());
        boolean has = selection != null;
        boolean sameDimension = has && selection.dimension().equals(level.dimension());
        BlockPos base = has ? selection.pos() : BlockPos.ZERO;
        boolean isBase = sameDimension && level.isLoaded(base)
                && level.getBlockState(base).getBlock() instanceof StrongbackBlock
                && level.getBlockEntity(base) instanceof StrongbackBlockEntity
                && StrongbackBlock.base(level, base).equals(base);
        boolean complete = isBase && StrongbackBlock.structureDirection(level, base) != null;
        BlockPos main = console.getBlockPos();
        int dx = base.getX() - main.getX();
        int dy = base.getY() - main.getY();
        int dz = base.getZ() - main.getZ();
        ConsoleLink.Result result = ConsoleLink.link(has, sameDimension, isBase, complete, dx, dy, dz);
        switch (result) {
            case LINKED -> {
                console.linkStrongback(base);
                stack.remove(ModComponents.STRONGBACK_SELECTION.get());
                tell(player, result, xyz(base), ConsoleLink.distance(dx, dy, dz));
            }
            case TOO_FAR -> tell(player, result, ConsoleLink.distance(dx, dy, dz), ConsoleLink.MAX_DISTANCE);
            case STRONGBACK_MISSING, STRONGBACK_INCOMPLETE -> tell(player, result, xyz(base));
            default -> tell(player, result);
        }
    }

    private static void selectConsole(Level level, BlockPos pos, ItemStack stack, Player player) {
        LaunchConsoleBlockEntity console = LaunchConsoleBlock.consoleAt(level, pos);
        if (console == null) {
            return;
        }
        BlockPos main = console.getBlockPos().immutable();
        stack.set(ModComponents.CONSOLE_SELECTION.get(), GlobalPos.of(level.dimension(), main));
        tell(player, ConsoleLink.Result.CONSOLE_SELECTED, xyz(main), ConsoleLink.LANDING_ZONE_RANGE);
    }

    private static void assign(Level level, BlockPos pos, ItemStack stack, Player player) {
        GlobalPos selection = stack.get(ModComponents.CONSOLE_SELECTION.get());
        boolean has = selection != null;
        boolean sameDimension = has && selection.dimension().equals(level.dimension());
        BlockPos main = has ? selection.pos() : BlockPos.ZERO;
        LaunchConsoleBlockEntity console = sameDimension && level.isLoaded(main)
                && level.getBlockEntity(main) instanceof LaunchConsoleBlockEntity c ? c : null;
        int dx = pos.getX() - main.getX();
        int dy = pos.getY() - main.getY();
        int dz = pos.getZ() - main.getZ();
        ConsoleLink.Result result = ConsoleLink.assign(has, sameDimension, console != null, dx, dy, dz);
        switch (result) {
            case ZONE_ASSIGNED -> {
                console.setLandingZone(pos);
                stack.remove(ModComponents.CONSOLE_SELECTION.get());
                tell(player, result, xyz(pos), xyz(main));
            }
            case ZONE_TOO_FAR -> tell(player, result, ConsoleLink.distance(dx, dy, dz), ConsoleLink.LANDING_ZONE_RANGE);
            case CONSOLE_MISSING -> tell(player, result, xyz(main));
            default -> tell(player, result);
        }
    }

    private static String xyz(BlockPos pos) {
        return pos.getX() + " " + pos.getY() + " " + pos.getZ();
    }

    private static void tell(Player player, ConsoleLink.Result result, Object... args) {
        player.displayClientMessage(Component.translatable(result.key, args)
                .withStyle(result.ok() ? ChatFormatting.GREEN : ChatFormatting.RED), false);
    }
}
