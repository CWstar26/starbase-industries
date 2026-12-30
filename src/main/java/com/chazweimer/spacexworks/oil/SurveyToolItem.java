package com.chazweimer.spacexworks.oil;

import java.util.List;
import java.util.Locale;
import java.util.Optional;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

/** Right-click: reports the nearest oil deposit within the survey range, with direction, distance and amount. */
public final class SurveyToolItem extends Item {
    public SurveyToolItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (level instanceof ServerLevel server) {
            player.displayClientMessage(survey(server, player.blockPosition()), false);
            player.getCooldowns().addCooldown(this, 10);
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
    }

    public static Component survey(ServerLevel level, net.minecraft.core.BlockPos from) {
        if (!OilDeposits.hasDeposits(level)) {
            return Component.translatable("message.spacexworks.survey.overworld_only");
        }
        Optional<OilDepositMath.Deposit> found = OilDeposits.nearest(level, from, VanillaFixTuning.SURVEY_RANGE);
        if (found.isEmpty()) {
            return Component.translatable("message.spacexworks.survey.none", VanillaFixTuning.SURVEY_RANGE);
        }
        OilDepositMath.Deposit d = found.get();
        int remaining = OilDeposits.get(level).remaining(d);
        int distance = (int) Math.round(OilDeposits.distance(d, from));
        String dir = OilDeposits.direction(d, from);
        int depth = from.getY() - d.y();
        Component direction = Component.translatable("message.spacexworks.survey.dir." + dir);
        if (remaining <= 0) {
            return Component.translatable("message.spacexworks.survey.empty", distance, direction);
        }
        return Component.translatable("message.spacexworks.survey.found", distance, direction,
                String.format(Locale.ROOT, "%,d", remaining), d.y(), Math.max(0, depth));
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.spacexworks.survey_tool", VanillaFixTuning.SURVEY_RANGE));
    }
}
