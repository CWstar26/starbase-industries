package com.chazweimer.spacexworks.falcon;

import com.chazweimer.spacexworks.registry.ModFalcon;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/**
 * 2x2 launch console (Chaz's model, see {@link ConsoleMultiblock}). FACING is the direction the front (desk) faces,
 * toward the placer. The MAIN cell holds the block entity and renders the whole model; RIGHT, TOP_LEFT and TOP_RIGHT
 * are invisible part cells. Seen from the front, MAIN is bottom-left and the console extends to the viewer's right.
 * No mirrored variant: the same console works on either side of the strongback (either bottom cell links).
 */
public final class LaunchConsoleBlock extends BaseEntityBlock {
    public static final MapCodec<LaunchConsoleBlock> CODEC = simpleCodec(LaunchConsoleBlock::new);

    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final EnumProperty<ConsolePart> PART = EnumProperty.create("part", ConsolePart.class);

    /** [part][Direction.get2DDataValue()] outline/collision shapes from the model's element boxes. */
    private static final VoxelShape[][] SHAPES = new VoxelShape[ConsolePart.values().length][4];

    static {
        for (ConsolePart part : ConsolePart.values()) {
            for (int turns = 0; turns < 4; turns++) {
                VoxelShape shape = Shapes.empty();
                for (double[] b : ConsoleMultiblock.shape(part.dx, part.dy, turns)) {
                    shape = Shapes.or(shape, Block.box(b[0], b[1], b[2], b[3], b[4], b[5]));
                }
                SHAPES[part.ordinal()][turns] = shape.optimize();
            }
        }
    }

    public LaunchConsoleBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(PART, ConsolePart.MAIN));
    }

    public LaunchConsoleBlock() {
        // Parts must never be pushed apart by pistons (the main cell's block entity already blocks pushing).
        this(Properties.of().strength(3.5F, 6.0F).sound(SoundType.METAL).noOcclusion().pushReaction(PushReaction.BLOCK));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, PART);
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    // ---- cell geometry ----

    /** The direction "to the viewer's right" for a console facing {@code facing} (model +x). */
    public static Direction right(Direction facing) {
        return facing.getCounterClockWise();
    }

    public static BlockPos cellPos(BlockPos main, Direction facing, ConsolePart part) {
        return main.relative(right(facing), part.dx).above(part.dy);
    }

    public static BlockPos mainPos(BlockPos pos, BlockState state) {
        return pos.relative(right(state.getValue(FACING)).getOpposite(), state.getValue(PART).dx).below(state.getValue(PART).dy);
    }

    /** The console block entity of the console that {@code pos} belongs to (any of its four cells), or null. */
    @Nullable
    public static LaunchConsoleBlockEntity consoleAt(BlockGetter level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof LaunchConsoleBlock)) {
            return null;
        }
        return level.getBlockEntity(mainPos(pos, state)) instanceof LaunchConsoleBlockEntity console ? console : null;
    }

    private static boolean isCell(BlockState state, Direction facing, ConsolePart part) {
        return state.getBlock() instanceof LaunchConsoleBlock && state.getValue(FACING) == facing && state.getValue(PART) == part;
    }

    /** Places the three part cells of the console whose main cell is at {@code main}. */
    public static void placeParts(Level level, BlockPos main, BlockState mainState) {
        Direction facing = mainState.getValue(FACING);
        for (ConsolePart part : ConsolePart.values()) {
            if (part != ConsolePart.MAIN) {
                level.setBlock(cellPos(main, facing, part), mainState.setValue(PART, part), Block.UPDATE_ALL);
            }
        }
    }

    /** Is every part cell free (replaceable, inside the world, no entity in the cell)? */
    public static boolean partsFree(Level level, BlockPos main, Direction facing, @Nullable BlockPlaceContext ctx) {
        return refusal(level, main, facing, ctx) == null;
    }

    @Nullable
    private static String refusal(Level level, BlockPos main, Direction facing, @Nullable BlockPlaceContext ctx) {
        boolean[] free = new boolean[4];
        boolean inWorld = true;
        for (ConsolePart part : ConsolePart.values()) {
            if (part == ConsolePart.MAIN) continue;
            BlockPos p = cellPos(main, facing, part);
            if (level.isOutsideBuildHeight(p)) {
                inWorld = false;
                continue;
            }
            BlockState s = level.getBlockState(p);
            boolean replaceable = ctx != null ? s.canBeReplaced(ctx) : s.canBeReplaced();
            free[part.ordinal()] = replaceable && level.isUnobstructed(null, Shapes.block().move(p.getX(), p.getY(), p.getZ()));
        }
        return ConsoleMultiblock.refusal(free[1], free[2], free[3], inWorld);
    }

    /** Old single-block consoles (pre-2x2 worlds): form the three parts once if there is room; otherwise stay a lone main cell. */
    public static void formPartsIfMissing(Level level, BlockPos main, BlockState mainState) {
        Direction facing = mainState.getValue(FACING);
        boolean any = false;
        for (ConsolePart part : ConsolePart.values()) {
            if (part != ConsolePart.MAIN && isCell(level.getBlockState(cellPos(main, facing, part)), facing, part)) any = true;
        }
        if (!any && partsFree(level, main, facing, null)) {
            placeParts(level, main, mainState);
        }
    }

    // ---- placement / breaking ----

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        Direction facing = ctx.getHorizontalDirection().getOpposite();
        String refusal = refusal(ctx.getLevel(), ctx.getClickedPos(), facing, ctx);
        if (refusal != null) {
            if (ctx.getPlayer() != null && !ctx.getLevel().isClientSide()) {
                ctx.getPlayer().displayClientMessage(Component.translatable(refusal), true);
            }
            return null;
        }
        return defaultBlockState().setValue(FACING, facing).setValue(PART, ConsolePart.MAIN);
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (!level.isClientSide() && state.getValue(PART) == ConsolePart.MAIN) {
            placeParts(level, pos, state);
        }
    }

    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        // Creative: take the whole console down silently so nothing drops (like a creative-broken door half).
        if (!level.isClientSide() && player.isCreative() && state.getValue(PART) != ConsolePart.MAIN) {
            BlockPos main = mainPos(pos, state);
            if (isCell(level.getBlockState(main), state.getValue(FACING), ConsolePart.MAIN)) {
                level.setBlock(main, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL | Block.UPDATE_SUPPRESS_DROPS);
            }
        }
        return super.playerWillDestroy(level, pos, state, player);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moved) {
        if (!level.isClientSide() && !state.is(newState.getBlock())) {
            Direction facing = state.getValue(FACING);
            ConsolePart part = state.getValue(PART);
            if (part == ConsolePart.MAIN) {
                if (level.getBlockEntity(pos) instanceof LaunchConsoleBlockEntity console) {
                    console.dropContents(level, pos);
                }
                // The main cell's loot is the one console item; the parts go silently.
                for (ConsolePart other : ConsolePart.values()) {
                    BlockPos p = cellPos(pos, facing, other);
                    if (other != ConsolePart.MAIN && isCell(level.getBlockState(p), facing, other)) {
                        level.setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL | Block.UPDATE_SUPPRESS_DROPS);
                    }
                }
            } else {
                BlockPos main = mainPos(pos, state);
                if (isCell(level.getBlockState(main), facing, ConsolePart.MAIN)) {
                    // A part went (player, explosion, /setblock): break the main cell so its loot drops the single item.
                    level.destroyBlock(main, true);
                }
            }
        }
        super.onRemove(state, level, pos, newState, moved);
    }

    // ---- shapes / rendering ----

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES[state.getValue(PART).ordinal()][state.getValue(FACING).get2DDataValue()];
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return state.getValue(PART) == ConsolePart.MAIN ? RenderShape.MODEL : RenderShape.INVISIBLE;
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rot) {
        return state.setValue(FACING, rot.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }

    // ---- block entity ----

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return state.getValue(PART) == ConsolePart.MAIN ? new LaunchConsoleBlockEntity(pos, state) : null;
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide() || state.getValue(PART) != ConsolePart.MAIN) {
            return null;
        }
        return createTickerHelper(type, ModFalcon.CONSOLE_BE.get(), LaunchConsoleBlockEntity::serverTick);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        // Any cell opens the main cell's screens.
        LaunchConsoleBlockEntity console = consoleAt(level, pos);
        if (player instanceof ServerPlayer server && console != null) {
            BlockPos main = console.getBlockPos();
            // Sneak + right-click (empty hand) opens the item-slot screen; plain right-click keeps the launch-button screen.
            if (player.isShiftKeyDown()) {
                server.openMenu(console.slotsProvider(), buf -> buf.writeBlockPos(main));
            } else if (!console.linked()
                    && com.chazweimer.spacexworks.starship.StarshipConsoleMenu.findPad(level, main) instanceof com.chazweimer.spacexworks.starship.PadFabricatorBlockEntity pad) {
                // Starship console: an unlinked launch console within 128 blocks of a Pad B fabricator shows the Starship screen.
                BlockPos padPos = pad.getBlockPos();
                server.openMenu(new net.minecraft.world.MenuProvider() {
                    @Override
                    public net.minecraft.network.chat.Component getDisplayName() {
                        return net.minecraft.network.chat.Component.literal("Starship Launch Console");
                    }

                    @Override
                    public net.minecraft.world.inventory.AbstractContainerMenu createMenu(int id, net.minecraft.world.entity.player.Inventory inv,
                                                                                        net.minecraft.world.entity.player.Player p) {
                        return new com.chazweimer.spacexworks.starship.StarshipConsoleMenu(id, inv, console, pad);
                    }
                }, buf -> {
                    buf.writeBlockPos(main);
                    buf.writeBlockPos(padPos);
                });
            } else {
                server.openMenu(console, buf -> buf.writeBlockPos(main));
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide());
    }
}
