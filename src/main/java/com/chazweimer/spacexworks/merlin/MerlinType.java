package com.chazweimer.spacexworks.merlin;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import java.util.Locale;
import org.jetbrains.annotations.Nullable;

public enum MerlinType {
    SEA_LEVEL("sea-level", "Sea-level"),
    MVAC("mvac", "MVac");

    public static final Codec<MerlinType> CODEC = Codec.STRING.comapFlatMap(
            MerlinType::parse,
            MerlinType::id);

    private final String id;
    private final String display;

    MerlinType(String id, String display) {
        this.id = id;
        this.display = display;
    }

    public String id() {
        return id;
    }

    public String display() {
        return display;
    }

    public static DataResult<MerlinType> parse(String id) {
        MerlinType type = byId(id);
        if (type == null) {
            return DataResult.error(() -> "Unknown Merlin type " + id);
        }
        return DataResult.success(type);
    }

    @Nullable
    public static MerlinType byId(String id) {
        if (id == null) {
            return null;
        }
        String key = id.toLowerCase(Locale.ROOT);
        for (MerlinType type : values()) {
            if (type.id.equals(key)) {
                return type;
            }
        }
        return null;
    }
}
