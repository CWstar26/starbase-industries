package com.chazweimer.spacexworks.starship;

import com.mojang.serialization.MapCodec;
import net.minecraft.world.level.block.Block;

/** A structural block placed by the pad fabricator (trench, OLM, tower, crown, mast). */
public final class PadFrameBlock extends Block {
    public static final MapCodec<PadFrameBlock> CODEC = simpleCodec(PadFrameBlock::new);

    public PadFrameBlock(Properties properties) {
        super(properties);
    }

    public PadFrameBlock() {
        super(Properties.of().strength(5.0F, 12.0F).sound(net.minecraft.world.level.block.SoundType.METAL));
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return CODEC;
    }
}
