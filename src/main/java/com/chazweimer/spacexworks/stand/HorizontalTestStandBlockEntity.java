package com.chazweimer.spacexworks.stand;

import com.chazweimer.spacexworks.registry.ModMerlin;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;

/** A5: the horizontal stand runs exactly the vertical stand's logic; its own type only gives it its own renderer. */
public final class HorizontalTestStandBlockEntity extends TestStandBlockEntity {
    public HorizontalTestStandBlockEntity(BlockPos pos, BlockState state) {
        super(ModMerlin.HORIZONTAL_TEST_STAND_BE.get(), pos, state);
    }
}
