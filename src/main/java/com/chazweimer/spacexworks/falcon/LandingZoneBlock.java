package com.chazweimer.spacexworks.falcon;

import com.mojang.serialization.MapCodec;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;

/** Landing zone: assigned only with a wrench (WrenchLinkEvents). Clicking it by hand does nothing (Chaz, Dec 29). */
public final class LandingZoneBlock extends Block {
    public static final MapCodec<LandingZoneBlock> CODEC = simpleCodec(LandingZoneBlock::new);

    public LandingZoneBlock(Properties properties) {
        super(properties);
    }

    public LandingZoneBlock() {
        this(Properties.of().strength(3.5F, 6.0F).sound(SoundType.METAL));
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return CODEC;
    }
}
