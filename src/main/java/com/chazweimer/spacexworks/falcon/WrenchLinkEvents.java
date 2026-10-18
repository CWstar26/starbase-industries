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
        if (!strongback && !console) {
            return;
        }
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
        if (level.isClientSide) {
            return;
        }
        if (strongback) {
            select(level, pos, stack, player);
        } else {
            link(level, pos, stack, player);
        }
    }

    private static void select(Level level, BlockPos pos, ItemStack stack, Player player) {
        BlockPos base = StrongbackBlock.base(level, pos);
        ConsoleLink.Result result = ConsoleLink.select(StrongbackBlock.structureDirection(level, base) != null);
        if (result.ok()) {
            stack.set(ModComponents.STRONGBACK_SELECTION.get(), GlobalPos.of(level.dimension(), base.immutable()));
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

    private static String xyz(BlockPos pos) {
        return pos.getX() + " " + pos.getY() + " " + pos.getZ();
    }

    private static void tell(Player player, ConsoleLink.Result result, Object... args) {
        player.displayClientMessage(Component.translatable(result.key, args)
                .withStyle(result.ok() ? ChatFormatting.GREEN : ChatFormatting.RED), false);
    }
}
