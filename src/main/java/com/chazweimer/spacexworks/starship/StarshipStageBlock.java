package com.chazweimer.spacexworks.starship;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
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

/**
 * Super Heavy (ship = false) or Starship ship (ship = true). Right-click with a tested Raptor engine to mount it
 * (33 on the booster, 6 on the ship). Right-click empty-handed to read its status.
 *
 * <p>Stacking: the ship belongs {@link StarshipSpec#BOOSTER_HEIGHT} blocks above a Super Heavy.
 * TODO (blocked on Chaz's tower and build-structure dimensions): the Starship build structure that assembles these.
 */
public final class StarshipStageBlock extends BaseEntityBlock {
    public static final MapCodec<StarshipStageBlock> BOOSTER_CODEC = simpleCodec(p -> new StarshipStageBlock(p, false));
    public static final MapCodec<StarshipStageBlock> SHIP_CODEC = simpleCodec(p -> new StarshipStageBlock(p, true));
    private final boolean ship;

    public StarshipStageBlock(Properties properties, boolean ship) {
        super(properties);
        this.ship = ship;
    }

    public StarshipStageBlock(boolean ship) {
        this(Properties.of().strength(3.5F, 6.0F).sound(SoundType.METAL).noOcclusion().noLootTable(), ship);
    }

    public boolean ship() { return ship; }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return ship ? SHIP_CODEC : BOOSTER_CODEC;
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.ENTITYBLOCK_ANIMATED;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new StarshipStageBlockEntity(pos, state);
    }

    public static String status(Level level, StarshipStageBlockEntity be) {
        String name = be.ship() ? "Starship" : "Super Heavy";
        String stack;
        if (!be.ship()) {
            boolean ship = level.getBlockEntity(be.getBlockPos().above(StarshipSpec.BOOSTER_HEIGHT)) instanceof StarshipStageBlockEntity s && s.ship();
            stack = ship ? ", ship stacked" : ", no ship stacked";
        } else {
            boolean booster = level.getBlockEntity(be.getBlockPos().below(StarshipSpec.BOOSTER_HEIGHT)) instanceof StarshipStageBlockEntity s && !s.ship();
            stack = booster ? ", stacked on Super Heavy" : ", not stacked";
        }
        return name + ": Raptors " + be.engines() + "/" + be.enginesNeeded() + ", LOX " + be.lox() + "/" + be.loxNeeded()
                + " mB, CH4 " + be.ch4() + "/" + be.ch4Needed() + " mB" + stack;
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
                                              InteractionHand hand, BlockHitResult hit) {
        if (!RaptorData.isRaptor(stack)) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (!(level.getBlockEntity(pos) instanceof StarshipStageBlockEntity be)) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (!level.isClientSide()) {
            if (!RaptorData.installable(stack)) {
                player.displayClientMessage(Component.literal("Only a tested Raptor that has not failed can be mounted."), true);
            } else if (be.enginesReady()) {
                player.displayClientMessage(Component.literal("All " + be.enginesNeeded() + " Raptors are mounted."), true);
            } else {
                be.mountEngines(1);
                if (!player.getAbilities().instabuild) stack.shrink(1);
                player.displayClientMessage(Component.literal("Raptor mounted: " + be.engines() + "/" + be.enginesNeeded()), true);
            }
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide());
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide() && level.getBlockEntity(pos) instanceof StarshipStageBlockEntity be) {
            player.displayClientMessage(Component.literal(status(level, be)), false);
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
