package com.chazweimer.spacexworks.item;

import com.chazweimer.spacexworks.propellant.PropellantId;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.phys.BlockHitResult;

public final class PropellantBucketItem extends BucketItem {
    private final PropellantId propellant;

    public PropellantBucketItem(Fluid fluid, PropellantId propellant, Properties properties) {
        super(fluid, properties);
        this.propellant = propellant;
    }

    public PropellantId propellant() {
        return propellant;
    }

    @Override
    public boolean emptyContents(Player player, Level level, BlockPos pos, BlockHitResult hit) {
        return false;
    }

    @Override
    public boolean emptyContents(Player player, Level level, BlockPos pos, BlockHitResult hit, ItemStack stack) {
        return false;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        InteractionResultHolder<ItemStack> result = super.use(level, player, hand);
        if (result.getResult().equals(net.minecraft.world.InteractionResult.FAIL) && !level.isClientSide()) {
            player.displayClientMessage(Component.translatable("message.spacexworks.tank_only"), true);
        }
        return result;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.spacexworks." + propellant.path()));
        if (propellant.isFlightPropellant()) {
            tooltip.add(Component.translatable("tooltip.spacexworks.yield", propellant.tier().yieldPercent()));
            tooltip.add(Component.translatable("tooltip.spacexworks.multiplier", propellant.tier().multiplierText()));
        }
        if (propellant.boilsOff()) {
            tooltip.add(Component.translatable("tooltip.spacexworks.boiloff", propellant.tier().boilOffPercentPerHour()));
        }
    }
}
