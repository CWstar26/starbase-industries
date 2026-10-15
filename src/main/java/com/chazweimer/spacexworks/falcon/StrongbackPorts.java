package com.chazweimer.spacexworks.falcon;

/**
 * Cleanup milestone: the strongback's fueling ports (pure rules, no Minecraft classes).
 *
 * <p>Chaz (Oct 15): the LOX, RP-1 and power inputs sit on the BACK of the strongback (the face away from the pad and
 * rocket). Layout (Chaz, Oct 15 PM): LOX on strongback block 1 (the base), RP-1 on block 4, power on block 7, with two plain
 * strongback blocks between each so neighbouring pipes/cables never connect into each other. Inputs are insert-only;
 * nothing can be pulled out of them. The umbilical arms at blocks 10/40/52 are unaffected.
 */
public final class StrongbackPorts {
    private StrongbackPorts() {}

    public enum Port { LOX, RP1, POWER }

    /** Gap between ports: every third strongback block (two plain blocks between each port). */
    public static final int SPACING = 3;

    /** Blocks above the strongback base for each port (LOX 0 = block 1, RP-1 3 = block 4, power 6 = block 7). */
    public static int dy(Port port) {
        return port.ordinal() * SPACING;
    }

    /** Port on the back face of the strongback block {@code dy} above the base, or null. */
    public static Port portAt(int dy) {
        if (dy < 0 || dy % SPACING != 0) {
            return null;
        }
        int i = dy / SPACING;
        return i < Port.values().length ? Port.values()[i] : null;
    }

    /** LOX port takes only LOX-family flight propellant, the RP-1 port only RP-1-family; coolant/catalyst never. */
    public static boolean accepts(Port port, boolean flightPropellant, boolean loxFamily) {
        if (!flightPropellant || port == null) {
            return false;
        }
        return switch (port) {
            case LOX -> loxFamily;
            case RP1 -> !loxFamily;
            case POWER -> false;
        };
    }

    /** mB a port fill takes: what was offered, capped by what the rocket still needs and this tick's transfer budget. */
    public static int fillAmount(int offered, int stillNeeded, int budgetLeft) {
        return Math.max(0, Math.min(offered, Math.min(stillNeeded, budgetLeft)));
    }

    /** Chosen rule: the rocket slot gives the rocket back only while it carries no propellant at all. */
    public static boolean removable(int loxMb, int rp1Mb) {
        return loxMb <= 0 && rp1Mb <= 0;
    }

    /** Pad state shown on the strongback screen; also what the rocket slot checks before it accepts a Falcon. */
    public enum PadState { READY, NO_STRUCTURE, CENTRE_BLOCKED, MATED }

    public static PadState padState(boolean mated, boolean structure, boolean centreFree) {
        if (mated) {
            return PadState.MATED;
        }
        if (!structure) {
            return PadState.NO_STRUCTURE;
        }
        return centreFree ? PadState.READY : PadState.CENTRE_BLOCKED;
    }
}
