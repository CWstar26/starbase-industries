package com.chazweimer.spacexworks.sideconfig;

import java.util.function.BooleanSupplier;
import java.util.function.IntSupplier;
import java.util.function.Supplier;

/**
 * The capability gating decisions, free of Minecraft types so they are unit-tested; the item, fluid and energy
 * wrappers ({@link Gated}) only route their calls through here. A blocked call never reaches the real handler.
 */
public final class SideGate {
    private SideGate() {}

    /** Off exposes nothing (null capability: pipes and cables do not connect); otherwise the handler. */
    public static <H> H expose(FaceMode mode, Supplier<H> handler) {
        return mode != null && mode.exposes() ? handler.get() : null;
    }

    /** Insert-type call (insertItem, fill, receiveEnergy): runs only on an input face; otherwise {@code rejected}. */
    public static <T> T insert(FaceMode mode, T rejected, Supplier<T> delegate) {
        return mode.allowsInsert() ? delegate.get() : rejected;
    }

    /** Extract-type call (extractItem, drain, extractEnergy): runs only on an output face; otherwise {@code nothing}. */
    public static <T> T extract(FaceMode mode, T nothing, Supplier<T> delegate) {
        return mode.allowsExtract() ? delegate.get() : nothing;
    }

    public static int insertAmount(FaceMode mode, IntSupplier delegate) {
        return mode.allowsInsert() ? delegate.getAsInt() : 0;
    }

    public static int extractAmount(FaceMode mode, IntSupplier delegate) {
        return mode.allowsExtract() ? delegate.getAsInt() : 0;
    }

    public static boolean canInsert(FaceMode mode, BooleanSupplier delegate) {
        return mode.allowsInsert() && delegate.getAsBoolean();
    }

    public static boolean canExtract(FaceMode mode, BooleanSupplier delegate) {
        return mode.allowsExtract() && delegate.getAsBoolean();
    }
}
