package com.chazweimer.spacexworks.oil;

/** Pure pump jack rules, independent of Minecraft, so they can be unit-tested. */
public final class PumpJackSpec {
    private PumpJackSpec() {}

    public enum Status { UNFORMED, RUNNING, NO_POWER, NO_DEPOSIT, DEPOSIT_EMPTY, OUTPUT_FULL }

    public static final class State {
        public int energy, output, progress;

        /**
         * One tick. {@code depositRemaining} is the crude left in the deposit under the jack, or -1 for no deposit.
         * Returns the status; {@link #lastPumped} says how much crude was taken from the deposit this tick.
         */
        public Status tick(boolean formed, int depositRemaining) {
            lastPumped = 0;
            if (!formed) return Status.UNFORMED;
            if (depositRemaining < 0) return Status.NO_DEPOSIT;
            int want = Math.min(VanillaFixTuning.PUMP_JACK_MB_PER_TICK, depositRemaining);
            if (want <= 0) return Status.DEPOSIT_EMPTY;
            if (energy < VanillaFixTuning.PUMP_JACK_RF_PER_TICK) return Status.NO_POWER;
            if (VanillaFixTuning.PUMP_JACK_TANK_CAPACITY - output < want) return Status.OUTPUT_FULL;
            energy -= VanillaFixTuning.PUMP_JACK_RF_PER_TICK;
            output += want;
            lastPumped = want;
            progress = (progress + want) % 1000;
            return Status.RUNNING;
        }

        public int lastPumped;
    }
}
