package com.chazweimer.spacexworks.gigabay;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/** Energy, item or fluid port; capabilities delegate to the linked, formed controller. */
public final class GigaBayPortBlock extends BaseEntityBlock {
    public enum Kind { ENERGY, ITEM, FLUID }

    private final Kind kind;
    private final MapCodec<GigaBayPortBlock> codec;

    public GigaBayPortBlock(Properties properties, Kind kind) {
        super(properties);
        this.kind = kind;
        this.codec = simpleCodec(p -> new GigaBayPortBlock(p, kind));
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() { return codec; }

    @Override
    public RenderShape getRenderShape(BlockState state) { return RenderShape.MODEL; }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new GigaBayPortBlockEntity(pos, state);
    }

    public Kind kind() { return kind; }
}
