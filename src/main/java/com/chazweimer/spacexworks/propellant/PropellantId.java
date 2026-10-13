package com.chazweimer.spacexworks.propellant;

import java.util.HashMap;
import java.util.Map;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import com.chazweimer.spacexworks.SpaceXWorks;
import org.jetbrains.annotations.Nullable;

public enum PropellantId {
    DENSIFIED_LOX_EARLY("densified_lox_early", Role.PROPELLANT, PropellantTier.EARLY, 0xFF4FC3F7, 1141, Rarity.COMMON),
    DENSIFIED_LOX_MID("densified_lox_mid", Role.PROPELLANT, PropellantTier.MID, 0xFF1565C0, 1141, Rarity.UNCOMMON),
    DENSIFIED_LOX_LATE("densified_lox_late", Role.PROPELLANT, PropellantTier.LATE, 0xFFE3F2FD, 1141, Rarity.RARE),
    DENSIFIED_RP1_EARLY("densified_rp1_early", Role.PROPELLANT, PropellantTier.EARLY, 0xFF8D4E00, 810, Rarity.COMMON),
    DENSIFIED_RP1_MID("densified_rp1_mid", Role.PROPELLANT, PropellantTier.MID, 0xFFE65100, 810, Rarity.UNCOMMON),
    DENSIFIED_RP1_LATE("densified_rp1_late", Role.PROPELLANT, PropellantTier.LATE, 0xFFFFC107, 810, Rarity.RARE),
    CRYO_COOLANT("cryo_coolant", Role.COOLANT, PropellantTier.EARLY, 0xFF1DE9B6, 1050, Rarity.UNCOMMON),
    ADVANCED_CRYO_COOLANT("advanced_cryo_coolant", Role.COOLANT, PropellantTier.LATE, 0xFFB2EBF2, 1050, Rarity.RARE),
    RP1_CATALYST("rp1_catalyst", Role.CATALYST, PropellantTier.EARLY, 0xFF6A1B9A, 900, Rarity.UNCOMMON),
    ADVANCED_RP1_CATALYST("advanced_rp1_catalyst", Role.CATALYST, PropellantTier.LATE, 0xFFCE93D8, 900, Rarity.RARE);

    public enum Role {
        PROPELLANT,
        COOLANT,
        CATALYST
    }

    private static final Map<String, PropellantId> BY_PATH = new HashMap<>();

    static {
        for (PropellantId id : values()) {
            BY_PATH.put(id.path, id);
        }
    }

    private final String path;
    private final Role role;
    private final PropellantTier tier;
    private final int tint;
    private final int density;
    private final Rarity rarity;

    PropellantId(
            String path,
            Role role,
            PropellantTier tier,
            int tint,
            int density,
            Rarity rarity
    ) {
        this.path = path;
        this.role = role;
        this.tier = tier;
        this.tint = tint;
        this.density = density;
        this.rarity = rarity;
    }

    public String path() {
        return path;
    }

    public Role role() {
        return role;
    }

    public PropellantTier tier() {
        return tier;
    }

    public int tint() {
        return tint;
    }

    public int density() {
        return density;
    }

    public Rarity rarity() {
        return rarity;
    }

    public boolean isFlightPropellant() {
        return role == Role.PROPELLANT;
    }

    /** Densified LOX and densified RP-1. Coolant and catalyst stay in the tank. */
    public boolean boilsOff() {
        return role == Role.PROPELLANT;
    }

    @Nullable
    public static PropellantId fromFluid(Fluid fluid) {
        ResourceLocation key = BuiltInRegistries.FLUID.getKey(fluid);
        if (key == null || !SpaceXWorks.MOD_ID.equals(key.getNamespace())) {
            return null;
        }
        return BY_PATH.get(key.getPath());
    }
}
