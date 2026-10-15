package com.chazweimer.spacexworks.falcon;

import com.chazweimer.spacexworks.registry.ModFalcon;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import org.jetbrains.annotations.Nullable;

public final class StrongbackBlock extends BaseEntityBlock {
    public static final MapCodec<StrongbackBlock> CODEC = simpleCodec(StrongbackBlock::new);

    /** A3: base / segment / top, from the strongback blocks below and above. */
    public enum Part implements net.minecraft.util.StringRepresentable {
        BASE("base"), SEGMENT("segment"), TOP("top");

        private final String name;

        Part(String name) {
            this.name = name;
        }

        @Override
        public String getSerializedName() {
            return name;
        }
    }

    public static final net.minecraft.world.level.block.state.properties.EnumProperty<Part> PART =
            net.minecraft.world.level.block.state.properties.EnumProperty.create("part", Part.class);

    public StrongbackBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(PART, Part.BASE));
    }

    @Override
    protected void createBlockStateDefinition(net.minecraft.world.level.block.state.StateDefinition.Builder<net.minecraft.world.level.block.Block, BlockState> builder) {
        builder.add(PART);
    }

    static Part partFor(net.minecraft.world.level.LevelReader level, BlockPos pos) {
        LaunchStructure.StrongbackPart p = LaunchStructure.strongbackPart(
                level.getBlockState(pos.below()).getBlock() instanceof StrongbackBlock,
                level.getBlockState(pos.above()).getBlock() instanceof StrongbackBlock);
        return switch (p) {
            case BASE -> Part.BASE;
            case SEGMENT -> Part.SEGMENT;
            case TOP -> Part.TOP;
        };
    }

    @Override
    public BlockState getStateForPlacement(net.minecraft.world.item.context.BlockPlaceContext context) {
        return defaultBlockState().setValue(PART, partFor(context.getLevel(), context.getClickedPos()));
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction direction, BlockState neighbor,
                                     net.minecraft.world.level.LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
        if (direction.getAxis().isVertical()) {
            return state.setValue(PART, partFor(level, pos));
        }
        return state;
    }

    /** The bottom block of this strongback column (the one linked to the vehicle and console). */
    public static BlockPos base(net.minecraft.world.level.BlockGetter level, BlockPos pos) {
        BlockPos p = pos;
        while (level.getBlockState(p.below()).getBlock() instanceof StrongbackBlock) {
            p = p.below();
        }
        return p;
    }

    public StrongbackBlock() {
        this(Properties.of().strength(3.5F, 6.0F).sound(SoundType.METAL).noOcclusion()); // cutout truss: must not cull neighbour faces
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new StrongbackBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide()) {
            return null;
        }
        return createTickerHelper(type, ModFalcon.STRONGBACK_BE.get(), StrongbackBlockEntity::serverTick);
    }

    /**
     * Chaz (Oct 15): the rocket goes on the pad ONLY through the strongback screen's rocket slot; there is no hand
     * placement on the side face any more. Right-clicking with the Falcon item (or an empty hand / non-block item)
     * opens the screen; holding a block still places it, so the column can be stacked by clicking it.
     */
    @Override
    protected ItemInteractionResult useItemOn(
            ItemStack stack,
            BlockState state,
            Level level,
            BlockPos pos,
            Player player,
            net.minecraft.world.InteractionHand hand,
            BlockHitResult hit
    ) {
        if (stack.getItem() instanceof net.minecraft.world.item.BlockItem && !stack.is(ModFalcon.VEHICLE_ITEM.get())) {
            return ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION;
        }
        open(level, pos, player);
        return ItemInteractionResult.sidedSuccess(level.isClientSide());
    }

    @Override
    protected net.minecraft.world.InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        open(level, pos, player);
        return net.minecraft.world.InteractionResult.sidedSuccess(level.isClientSide());
    }

    private static void open(Level level, BlockPos pos, Player player) {
        BlockPos base = base(level, pos);
        if (player instanceof net.minecraft.server.level.ServerPlayer server && level.getBlockEntity(base) instanceof StrongbackBlockEntity back) {
            server.openMenu(back, buf -> buf.writeBlockPos(base));
        }
    }

    /** Toward the rocket: the side whose pad centre (3 out, one down) is a grate tile; null when not on a pad. */
    @Nullable
    public static Direction padDirection(net.minecraft.world.level.BlockGetter level, BlockPos base) {
        for (Direction d : Direction.Plane.HORIZONTAL) {
            BlockState s = level.getBlockState(base.relative(d, LaunchStructure.STRONGBACK_OFFSET).below());
            if (s.getBlock() instanceof LaunchPadBlock && s.getValue(LaunchPadBlock.VARIANT) == LaunchPadBlock.Variant.GRATE) {
                return d;
            }
        }
        return null;
    }

    /** Direction from the base to a full 7x7 pad whose centre this 57-tall strongback serves, or null. */
    @Nullable
    public static Direction structureDirection(net.minecraft.world.level.BlockGetter level, BlockPos base) {
        for (Direction d : Direction.Plane.HORIZONTAL) {
            if (LaunchStructures.valid(level, base.relative(d, LaunchStructure.STRONGBACK_OFFSET), d.getOpposite())) {
                return d;
            }
        }
        return null;
    }

    public static StrongbackPorts.PadState padState(Level level, BlockPos base) {
        StrongbackBlockEntity back = level.getBlockEntity(base) instanceof StrongbackBlockEntity b ? b : null;
        boolean mated = back != null && back.vehicle() != null;
        Direction d = structureDirection(level, base);
        boolean free = d != null && level.getBlockState(base.relative(d, LaunchStructure.STRONGBACK_OFFSET)).canBeReplaced();
        return StrongbackPorts.padState(mated, d != null, free);
    }

    /**
     * Rocket slot: places the Falcon on the pad centre and mates it to this strongback, restoring the serial, engines
     * and hardware carried on the item (lock 6). Returns false (nothing placed, item untouched) if the pad is not ready.
     */
    public static boolean placeRocket(Level level, BlockPos anyStrongback, ItemStack stack) {
        if (level.isClientSide() || !stack.is(ModFalcon.VEHICLE_ITEM.get())) {
            return false;
        }
        BlockPos base = base(level, anyStrongback);
        if (padState(level, base) != StrongbackPorts.PadState.READY) {
            return false;
        }
        Direction d = structureDirection(level, base);
        BlockPos place = base.relative(d, LaunchStructure.STRONGBACK_OFFSET);
        level.setBlock(place, ModFalcon.VEHICLE_BLOCK.get().defaultBlockState(), 3);
        if (level.getBlockEntity(place) instanceof FalconVehicleBlockEntity placed) {
            placed.applyComponentsFromItemStack(stack);
            placed.setChanged();
        }
        if (!(level.getBlockEntity(place) instanceof FalconVehicleBlockEntity vehicle) || !vehicle.tryMate(base)) {
            level.removeBlock(place, false);
            return false;
        }
        return true;
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState old, boolean moving) {
        super.onPlace(state, level, pos, old, moving);
        if (!level.isClientSide()) StrongbackBlockEntity.invalidatePorts(level, base(level, pos));
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, java.util.List<net.minecraft.network.chat.Component> tooltip,
                                net.minecraft.world.item.TooltipFlag flag) {
        tooltip.add(net.minecraft.network.chat.Component.translatable("tooltip.spacexworks.strongback.screen").withStyle(net.minecraft.ChatFormatting.GRAY));
        tooltip.add(net.minecraft.network.chat.Component.translatable("tooltip.spacexworks.strongback.ports").withStyle(net.minecraft.ChatFormatting.GRAY));
    }
}
