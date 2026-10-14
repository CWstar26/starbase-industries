package com.chazweimer.spacexworks.falcon;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import org.jetbrains.annotations.Nullable;

public final class FalconVehicleBlock extends BaseEntityBlock {
    public static final MapCodec<FalconVehicleBlock> CODEC = simpleCodec(FalconVehicleBlock::new);

    public FalconVehicleBlock(Properties properties) {
        super(properties);
    }

    public FalconVehicleBlock() {
        // No loot table on purpose: a vehicle destroyed by an explosion is lost with its contents.
        // A player break drops the item (with serial) and contents in playerWillDestroy.
        this(Properties.of().strength(3.5F, 6.0F).sound(SoundType.METAL).noLootTable().noOcclusion()); // drawn by its renderer: must not cull neighbour faces
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.ENTITYBLOCK_ANIMATED; // A2: drawn by FalconVehicleRenderer (rendering only; shape unchanged)
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new FalconVehicleBlockEntity(pos, state);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        open(level, pos, player);
        return InteractionResult.sidedSuccess(level.isClientSide());
    }

    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (!level.isClientSide() && !player.getAbilities().instabuild
                && level.getBlockEntity(pos) instanceof FalconVehicleBlockEntity vehicle) {
            vehicle.clearMate();
            ItemStack drop = new ItemStack(this);
            if (!vehicle.serial().isEmpty() || vehicle.boosterFlights() > 0) {
                net.minecraft.nbt.CompoundTag tag = new net.minecraft.nbt.CompoundTag();
                BoosterHistory.write(tag, vehicle.serial(), vehicle.boosterFlights());
                drop.set(net.minecraft.core.component.DataComponents.CUSTOM_DATA,
                        net.minecraft.world.item.component.CustomData.of(tag));
            }
            if (vehicle.isExpendable()) {
                drop.set(com.chazweimer.spacexworks.registry.ModComponents.EXPENDABLE.get(), net.minecraft.util.Unit.INSTANCE);
            }
            popResource(level, pos, drop);
            Containers.dropContents(level, pos, vehicle);
        }
        return super.playerWillDestroy(level, pos, state, player);
    }

    private static void open(Level level, BlockPos pos, Player player) {
        if (player instanceof ServerPlayer server && level.getBlockEntity(pos) instanceof FalconVehicleBlockEntity vehicle) {
            server.openMenu(vehicle, buf -> buf.writeBlockPos(pos));
        }
    }

    // Invisible as a block (the renderer draws it): let light through so the pad face below is not dark.
    @Override
    protected boolean propagatesSkylightDown(BlockState state, BlockGetter level, BlockPos pos) { return true; }

    @Override
    protected float getShadeBrightness(BlockState state, BlockGetter level, BlockPos pos) { return 1.0F; }
}
