package com.chazweimer.spacexworks.falcon;

/**
 * Cleanup milestone: the strongback's fueling ports (pure rules, no Minecraft classes).
 *
 * <p>Chaz (Oct 15): the LOX, RP-1 and power inputs sit on the BACK of the strongback (the face away from the pad and
 * rocket). Chosen layout (not locked): the back face of the strongback base is the LOX input, the block above it is the
 * RP-1 input and the next one up is the power input. Inputs are insert-only; nothing can be pulled out of them.
 */
public final class StrongbackPorts {
    private StrongbackPorts() {}

    public enum Port { LOX, RP1, POWER }

    /** Blocks above the strongback base for each port (LOX 0, RP-1 1, power 2). */
    public static int dy(Port port) {
        return port.ordinal();
    }

    /** Port on the back face of the strongback block {@code dy} above the base, or null. */
    public static Port portAt(int dy) {
        return dy >= 0 && dy < Port.values().length ? Port.values()[dy] : null;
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
