package com.chazweimer.spacexworks.falcon;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;

/**
 * A3: launch pad tile. The variant (center / grate / edge) follows the surrounding pad (LaunchStructure.padPart).
 * Phase 0: carries persistent soot stage 0..4 (driven by flights from that pad via PadSoot).
 */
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
    public static final IntegerProperty SOOT = IntegerProperty.create("soot", 0, BoosterHistory.SOOT_STAGES);

    public LaunchPadBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(VARIANT, Variant.EDGE).setValue(SOOT, 0));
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
        builder.add(VARIANT, SOOT);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(VARIANT, variantAt(context.getLevel(), context.getClickedPos(), true));
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        int soot = state.getValue(SOOT);
        if (soot < 3 || state.getValue(VARIANT) == Variant.EDGE) {
            return;
        }
        int chance = soot >= 4 ? 6 : 12;
        if (random.nextInt(chance) == 0) {
            double x = pos.getX() + 0.15D + random.nextDouble() * 0.7D;
            double y = pos.getY() + 1.05D;
            double z = pos.getZ() + 0.15D + random.nextDouble() * 0.7D;
            level.addParticle(random.nextBoolean() ? ParticleTypes.ASH : ParticleTypes.SMOKE, x, y, z, 0.0D, 0.015D, 0.0D);
        }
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

    /** Applies soot stage 0..4 to all LaunchPadBlock tiles in the 7x7 pad centred at {@code padCenter}. */
    public static int applySoot(Level level, BlockPos padCenter, int stage) {
        int clamped = Math.max(0, Math.min(PadSoot.MAX_STAGE, stage));
        int updated = 0;
        int r = LaunchStructure.PAD_RADIUS;
        for (int dx = -r; dx <= r; dx++) {
            for (int dz = -r; dz <= r; dz++) {
                BlockPos p = padCenter.offset(dx, 0, dz);
                BlockState s = level.getBlockState(p);
                if (s.getBlock() instanceof LaunchPadBlock) {
                    if (s.getValue(SOOT) != clamped) {
                        level.setBlock(p, s.setValue(SOOT, clamped), Block.UPDATE_CLIENTS);
                    }
                    updated++;
                }
            }
        }
        if (clamped > 0 && level instanceof ServerLevel server) {
            double cx = padCenter.getX() + 0.5D;
            double cy = padCenter.getY() + 1.05D;
            double cz = padCenter.getZ() + 0.5D;
            server.sendParticles(ParticleTypes.ASH, cx, cy, cz, 20 * clamped, 2.5D, 0.25D, 2.5D, 0.01D);
            server.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, cx, cy + 0.1D, cz, 4 * clamped, 1.8D, 0.15D, 1.8D, 0.01D);
        }
        return updated;
    }

    /** Variants depend on pads up to 2 away, so re-derive every pad tile within the 7x7 reach (preserving SOOT). */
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
