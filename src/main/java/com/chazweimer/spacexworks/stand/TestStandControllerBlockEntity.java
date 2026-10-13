package com.chazweimer.spacexworks.stand;

import com.chazweimer.spacexworks.registry.ModMerlin;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

public class TestStandControllerBlockEntity extends BlockEntity {
    @Nullable
    protected BlockPos linkedStand;

    public TestStandControllerBlockEntity(BlockPos pos, BlockState state) {
        super(ModMerlin.TEST_STAND_CONTROLLER_BE.get(), pos, state);
    }

    public void link(@Nullable BlockPos stand) {
        linkedStand = stand == null ? null : stand.immutable();
        setChanged();
    }

    @Nullable
    public BlockPos linkedStandPos() {
        return linkedStand;
    }

    /** The linked stand, or null when unlinked or the stand is gone ("Not linked"). */
    @Nullable
    public TestStandBlockEntity stand() {
        if (level == null || linkedStand == null || !level.isLoaded(linkedStand)) {
            return null;
        }
        return level.getBlockEntity(linkedStand) instanceof TestStandBlockEntity stand ? stand : null;
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (linkedStand != null) {
            tag.putLong(TestStandControllerItem.LINK_KEY, linkedStand.asLong());
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        linkedStand = tag.contains(TestStandControllerItem.LINK_KEY) ? BlockPos.of(tag.getLong(TestStandControllerItem.LINK_KEY)) : null;
    }
}
