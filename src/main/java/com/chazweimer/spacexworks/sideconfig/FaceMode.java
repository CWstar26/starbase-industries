package com.chazweimer.spacexworks.sideconfig;

/**
 * B1 (locked by Spec Keeper): each face is input, output or off. Input accepts insertion only, output allows
 * extraction only, off exposes nothing. The default is input. Nothing ever pushes automatically.
 */
public enum FaceMode {
    INPUT("Input"),
    OUTPUT("Output"),
    OFF("Off");

    public static final FaceMode DEFAULT = INPUT;

    private final String label;

    FaceMode(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }

    /** A capability is exposed on this face at all (off: pipes and cables do not connect). */
    public boolean exposes() {
        return this != OFF;
    }

    /** Insert / fill / receive energy through this face. */
    public boolean allowsInsert() {
        return this == INPUT;
    }

    /** Extract / drain / extract energy through this face. */
    public boolean allowsExtract() {
        return this == OUTPUT;
    }

    /** Click order in the window: input, output, off, input... */
    public FaceMode next() {
        return values()[(ordinal() + 1) % values().length];
    }

    public static FaceMode byOrdinal(int ordinal) {
        return ordinal >= 0 && ordinal < values().length ? values()[ordinal] : DEFAULT;
    }
}
