package com.chazweimer.spacexworks.falcon;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

public final class FalconMessages {
    public static final String ORBIT_RECOVERED = "message.spacexworks.orbit_recovered";
    public static final String ASCENT_FAILURE = "message.spacexworks.ascent_failure";
    public static final String STAGE_LOST = "message.spacexworks.stage_lost";
    public static final String CHECKLIST_STEP = "message.spacexworks.checklist_step";
    public static final String COUNTDOWN_STARTED = "message.spacexworks.countdown_started";
    public static final String LIFTOFF_AUTHORIZED = "message.spacexworks.liftoff_authorized";

    public static final String WEATHER_NO_GO = "message.spacexworks.weather_no_go";
    public static final String PAD_ABORT = "message.spacexworks.pad_abort";
    public static final String BOOSTER_EXPENDED = "message.spacexworks.booster_expended";
    public static final String STATIC_FIRE_STARTED = "message.spacexworks.static_fire_started";
    public static final String STATIC_FIRE_COMPLETE = "message.spacexworks.static_fire_complete";
    public static final String STATIC_FIRE_SCRUB = "message.spacexworks.static_fire_scrub";
    public static final String NO_CARTRIDGE = "message.spacexworks.no_cartridge";
    public static final String PLACE_VIA_STRONGBACK = "message.spacexworks.place_via_strongback";

    private FalconMessages() {}

    /** Chat range for milestone and landing reports, blocks from the console. */
    public static final double CHAT_RANGE = 128.0D;

    public static void chat(ServerLevel level, BlockPos pos, Component message) {
        double range = CHAT_RANGE * CHAT_RANGE;
        for (ServerPlayer player : level.players()) {
            if (player.distanceToSqr(pos.getX() + 0.5D, pos.getY() + 0.5D, pos.getZ() + 0.5D) <= range) {
                player.sendSystemMessage(message);
            }
        }
    }

    public static void milestone(ServerLevel level, BlockPos pos, FlightTimeline.Milestone m) {
        chat(level, pos, Component.literal("[" + FlightTimeline.clock(m.seconds) + "] ")
                .append(Component.translatable(m.messageKey())));
    }

    public static void actionBar(ServerLevel level, BlockPos pos, String key) {
        Component message = Component.translatable(key);
        double range = 64.0D * 64.0D;
        for (ServerPlayer player : level.players()) {
            if (player.distanceToSqr(pos.getX() + 0.5D, pos.getY() + 0.5D, pos.getZ() + 0.5D) <= range) {
                player.displayClientMessage(message, true);
            }
        }
    }
}
