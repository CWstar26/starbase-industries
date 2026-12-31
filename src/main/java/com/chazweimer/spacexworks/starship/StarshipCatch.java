package com.chazweimer.spacexworks.starship;

import net.minecraft.server.level.ServerLevel;

/**
 * Tower catch hook. Replaced by the real chopstick catch once the tower exists.
 * TODO (recovery lock: the tower catches both booster and ship 1:1): implement with the Pad B carriage.
 */
public final class StarshipCatch {
    private StarshipCatch() {}

    public static boolean tryCatch(ServerLevel level, StarshipFlightEntity vehicle, boolean booster) {
        return PadCatchHandler.HANDLER.tryCatch(level, vehicle, booster);
    }

    public interface Handler {
        boolean tryCatch(ServerLevel level, StarshipFlightEntity vehicle, boolean booster);
    }

    public static final class PadCatchHandler {
        private PadCatchHandler() {}
        public static Handler HANDLER = (level, vehicle, booster) -> false;
    }
}
