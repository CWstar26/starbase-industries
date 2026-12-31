package com.chazweimer.spacexworks.works;

import com.chazweimer.spacexworks.falcon.LaunchPadBlock;
import com.mojang.serialization.MapCodec;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

/** Deluge plate (locked 24c): replaces the Falcon 9 pad centre, later the OLM top. Counts as a launch pad tile. */
public final class DelugePlateBlock extends LaunchPadBlock {
    public static final MapCodec<DelugePlateBlock> PLATE_CODEC = simpleCodec(p -> new DelugePlateBlock());

    public DelugePlateBlock() {
        super(Properties.of().strength(4.0F, 12.0F).sound(net.minecraft.world.level.block.SoundType.METAL));
    }

    @Override protected MapCodec<? extends net.minecraft.world.level.block.Block> codec() { return PLATE_CODEC; }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext ctx, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.spacexworks.deluge_plate"));
    }
}
