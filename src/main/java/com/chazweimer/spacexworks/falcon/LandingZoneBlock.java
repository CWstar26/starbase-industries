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
        this(Properties.of().strength(3.5F, 6.0F).sound(SoundType.METAL).noLootTable());
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return CODEC;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level instanceof ServerLevel server) {
            LaunchConsoleBlockEntity console = ConsoleIndex.nearest(server, pos, 64);
            if (console != null) {
                console.setLandingZone(pos);
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide());
    }

    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (!level.isClientSide() && !player.getAbilities().instabuild) {
            popResource(level, pos, new ItemStack(this));
        }
        return super.playerWillDestroy(level, pos, state, player);
    }
}
