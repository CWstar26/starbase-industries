package com.chazweimer.spacexworks.processing;

/** Pure layout and processing rules for the RP-1 Refinery and the Air Separation Unit. */
public enum ProcessSpec {
    // Locked: size, power and rates (Chaz, Dec 30). Buffers and tanks are implementation choices, not locked.
    REFINERY("rp1_refinery", 6, 200, 20, 10),
    AIR_SEPARATION("air_separation_unit", 5, 400, 0, 10);

    public static final int ENERGY_CAPACITY = 20_000;
    public static final int TANK_CAPACITY = 4_000;
    public static final int CYCLE = 1_000;

    public enum Cell { INTERIOR, CONTROLLER, CASING, FLUID_INPUT, FLUID_OUTPUT, ENERGY, OTHER_CONTROLLER, EMPTY, FOREIGN }
    public enum Status { UNFORMED, RUNNING, NO_POWER, NO_INPUT, OUTPUT_FULL }

    public final String path;
    public final int height, power, inputPerTick, outputPerTick;

    ProcessSpec(String path, int height, int power, int inputPerTick, int outputPerTick) {
        this.path = path;
        this.height = height;
        this.power = power;
        this.inputPerTick = inputPerTick;
        this.outputPerTick = outputPerTick;
    }

    public boolean needsInput() { return inputPerTick > 0; }

    /** x and z are 0..2; the controller is at x=1, y=0, z=0 (bottom centre of the front). */
    public boolean isInterior(int x, int y, int z) {
        return x == 1 && z == 1 && y > 0 && y < height - 1;
    }

    public boolean accepts(int x, int y, int z, Cell cell) {
        if (isInterior(x, y, z)) return cell == Cell.EMPTY;
        if (x == 1 && y == 0 && z == 0) return cell == Cell.CONTROLLER;
        return switch (cell) {
            case CASING, FLUID_OUTPUT, ENERGY -> true;
            case FLUID_INPUT -> needsInput();
            default -> false;
        };
    }

    public int shellBlocks() {
        return 9 * height - (height - 2);
    }

    /** Mutable state, independent of Minecraft, so the processing rules can be unit-tested. */
    public static final class State {
        public final ProcessSpec spec;
        public int energy, input, output, progress;

        public State(ProcessSpec spec) { this.spec = spec; }

        public Status tick(boolean formed) {
            return tick(formed, spec.power, spec.outputPerTick);
        }

        /** Same rules with explicit power and output rate (the ASU's liquid nitrogen mode uses its own tuning). */
        public Status tick(boolean formed, int power, int outputPerTick) {
            if (!formed) return Status.UNFORMED;
            if (energy < power) return Status.NO_POWER;
            if (input < spec.inputPerTick) return Status.NO_INPUT;
            if (TANK_CAPACITY - output < outputPerTick) return Status.OUTPUT_FULL;
            energy -= power;
            input -= spec.inputPerTick;
            output += outputPerTick;
            progress = (progress + outputPerTick) % CYCLE;
            return Status.RUNNING;
        }
    }
}
