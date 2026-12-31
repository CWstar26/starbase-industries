package com.chazweimer.spacexworks.fueling;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/** Propellant storage tank casing. Removing one stops the tank it belongs to at once. */
public final class TankFarmCasingBlock extends Block {
    public TankFarmCasingBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState next, boolean moved) {
        if (!state.is(next.getBlock()) && !level.isClientSide()) notifyControllers(level, pos);
        super.onRemove(state, level, pos, next, moved);
    }

    static void notifyControllers(Level level, BlockPos pos) {
        int h = Phase2Tuning.TANK_HEIGHT;
        for (int y = 0; y < h; y++) {
            for (int x = -2; x <= 2; x++) {
                for (int z = -2; z <= 2; z++) {
                    BlockPos p = pos.offset(x, -y, z);
                    if (!level.isLoaded(p)) continue;
                    if (level.getBlockState(p).getBlock() instanceof TankFarmControllerBlock
                            && level.getBlockEntity(p) instanceof TankFarmBlockEntity be && be.isFormed()
                            && be.contains(pos)) {
                        be.shellRemoved(pos);
                    }
                }
            }
        }
    }
}
