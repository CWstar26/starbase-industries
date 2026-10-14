package com.chazweimer.spacexworks.falcon;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;

/** A3: launch pad tile. The variant (center / grate / edge) follows the surrounding pad (LaunchStructure.padPart). */
public final class LaunchPadBlock extends Block {
    public static final MapCodec<LaunchPadBlock> CODEC = simpleCodec(LaunchPadBlock::new);

    public enum Variant implements StringRepresentable {
        CENTER("center"), GRATE("grate"), EDGE("edge");

        private final String name;

        Variant(String name) {
            this.name = name;
        }

        @Override
        public String getSerializedName() {
            return name;
        }

        static Variant of(LaunchStructure.PadPart part) {
            return switch (part) {
                case CENTER -> CENTER;
                case GRATE -> GRATE;
                case EDGE -> EDGE;
            };
        }
    }

    public static final EnumProperty<Variant> VARIANT = EnumProperty.create("variant", Variant.class);

    public LaunchPadBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(VARIANT, Variant.EDGE));
    }

    public LaunchPadBlock() {
        this(Properties.of().strength(4.0F, 12.0F).sound(SoundType.STONE));
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(VARIANT);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(VARIANT, variantAt(context.getLevel(), context.getClickedPos(), true));
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState old, boolean moved) {
        super.onPlace(state, level, pos, old, moved);
        if (!old.is(this)) refreshAround(level, pos);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState replacement, boolean moved) {
        super.onRemove(state, level, pos, replacement, moved);
        if (!replacement.is(this)) refreshAround(level, pos);
    }

    private static Variant variantAt(Level level, BlockPos pos, boolean selfIsPad) {
        return Variant.of(LaunchStructure.padPart((dx, dz) ->
                (dx == 0 && dz == 0 && selfIsPad) || level.getBlockState(pos.offset(dx, 0, dz)).getBlock() instanceof LaunchPadBlock));
    }

    /** Variants depend on pads up to 2 away, so re-derive every pad tile within the 7x7 reach. */
    private void refreshAround(Level level, BlockPos pos) {
        if (level.isClientSide()) return;
        int r = LaunchStructure.PAD_RADIUS;
        for (int dx = -r; dx <= r; dx++) {
            for (int dz = -r; dz <= r; dz++) {
                BlockPos p = pos.offset(dx, 0, dz);
                BlockState s = level.getBlockState(p);
                if (s.is(this)) {
                    Variant v = variantAt(level, p, true);
                    if (s.getValue(VARIANT) != v) {
                        level.setBlock(p, s.setValue(VARIANT, v), Block.UPDATE_CLIENTS);
                    }
                }
            }
        }
    }
}
