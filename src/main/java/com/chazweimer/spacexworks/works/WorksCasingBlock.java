package com.chazweimer.spacexworks.works;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/** Casing of a Phase 3 multiblock. Removing one stops its machine at once. */
public final class WorksCasingBlock extends Block {
    private final WorksKind kind;

    public WorksCasingBlock(Properties properties, WorksKind kind) {
        super(properties);
        this.kind = kind;
    }

    public WorksKind kind() { return kind; }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState next, boolean moved) {
        if (!state.is(next.getBlock()) && !level.isClientSide()) notifyControllers(level, pos);
        super.onRemove(state, level, pos, next, moved);
    }

    static void notifyControllers(Level level, BlockPos pos) {
        int reach = 8;
        int up = 1 + Phase3Tuning.STATIC_FIRE_TOWER_HEIGHT;
        for (int y = 0; y < up; y++) {
            for (int x = -reach; x <= reach; x++) {
                for (int z = -reach; z <= reach; z++) {
                    BlockPos p = pos.offset(x, -y, z);
                    if (!level.isLoaded(p)) continue;
                    if (level.getBlockState(p).getBlock() instanceof WorksBlock b && !b.casing()
                            && level.getBlockEntity(p) instanceof WorksBlockEntity be && be.isFormed()
                            && be.contains(pos)) {
                        be.shellRemoved(pos);
                    }
                }
            }
        }
    }
}
