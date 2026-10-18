package com.chazweimer.spacexworks.falcon;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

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

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level instanceof ServerLevel server) {
            LaunchConsoleBlockEntity console = ConsoleIndex.nearest(server, pos, ConsoleLink.LANDING_ZONE_RANGE);
            if (console != null) {
                console.setLandingZone(pos);
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide());
    }

}
