package com.chazweimer.spacexworks.engine;

import com.chazweimer.spacexworks.merlin.MerlinData;
import com.chazweimer.spacexworks.merlin.MerlinType;
import com.chazweimer.spacexworks.merlin.MerlinWear;
import com.chazweimer.spacexworks.registry.ModMerlin;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

public final class MerlinEngineBlockEntity extends BlockEntity {
    private int efficiency;
    private int flightCount;
    private int refurbishedAt;
    private boolean failed;
    @Nullable
    private MerlinType type;

    public MerlinEngineBlockEntity(BlockPos pos, BlockState state) {
        super(ModMerlin.ENGINE_BE.get(), pos, state);
    }

    public void readFrom(ItemStack stack) {
        type = MerlinData.typeOf(stack);
        if (MerlinData.hasEngineStats(stack)) {
            efficiency = MerlinData.efficiency(stack);
            flightCount = MerlinData.flightCount(stack);
            refurbishedAt = MerlinData.refurbishedAt(stack);
            failed = MerlinData.isFailed(stack);
        }
        setChanged();
    }

    public ItemStack toItem() {
        ItemStack stack = new ItemStack(ModMerlin.ENGINE.get());
        if (type != null) {
            MerlinData.writeEngine(stack, efficiency, flightCount, type);
            if (refurbishedAt > 0) MerlinData.setRefurbishedAt(stack, refurbishedAt);
            if (failed) MerlinData.setFailed(stack, true);
        }
        return stack;
    }

    /** Flight calls this after a flight. Wear is rolled, then flight_count increases by one. */
    public void applyPostFlightWear(RandomSource random) {
        if (type == null) {
            return;
        }
        MerlinWear.Result result = MerlinWear.apply(efficiency, flightCount, random::nextInt);
        efficiency = result.efficiency();
        flightCount = result.flightCount();
        setChanged();
    }

    /** Lets the merlin_engine loot table copy engine stats onto the dropped item (copy_components). */
    @Override
    protected void collectImplicitComponents(net.minecraft.core.component.DataComponentMap.Builder components) {
        super.collectImplicitComponents(components);
        net.minecraft.world.item.component.CustomData data = toItem().get(net.minecraft.core.component.DataComponents.CUSTOM_DATA);
        if (data != null) {
            components.set(net.minecraft.core.component.DataComponents.CUSTOM_DATA, data);
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putInt(MerlinData.EFFICIENCY, efficiency);
        tag.putInt(MerlinData.FLIGHT_COUNT, flightCount);
        tag.putInt(MerlinData.REFURBISHED_AT, refurbishedAt);
        tag.putBoolean(MerlinData.FAILED, failed);
        if (type != null) {
            tag.putString(MerlinData.TYPE, type.id());
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        efficiency = tag.getInt(MerlinData.EFFICIENCY);
        flightCount = tag.getInt(MerlinData.FLIGHT_COUNT);
        refurbishedAt = tag.getInt(MerlinData.REFURBISHED_AT);
        failed = tag.getBoolean(MerlinData.FAILED);
        type = tag.contains(MerlinData.TYPE) ? MerlinType.byId(tag.getString(MerlinData.TYPE)) : null;
    }
}
