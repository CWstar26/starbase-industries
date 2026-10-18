package com.chazweimer.spacexworks.registry;

import com.chazweimer.spacexworks.SpaceXWorks;
import com.mojang.serialization.Codec;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.Unit;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Mod data components. */
public final class ModComponents {
    public static final DeferredRegister.DataComponents COMPONENTS =
            DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, SpaceXWorks.MOD_ID);

    /** Q45 (b): marker on spacexworks:falcon_vehicle for the expendable build (no legs or fins, skips recovery). */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Unit>> EXPENDABLE =
            COMPONENTS.registerComponentType("expendable", b -> b
                    .persistent(Codec.unit(Unit.INSTANCE))
                    .networkSynchronized(StreamCodec.unit(Unit.INSTANCE)));

    /**
     * Wrench link: the strongback base selected with a wrench (any item in c:tools/wrench, so it works on other mods'
     * wrenches too). Dimension + position; cleared after a successful console link.
     */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<net.minecraft.core.GlobalPos>> STRONGBACK_SELECTION =
            COMPONENTS.registerComponentType("strongback_selection", b -> b
                    .persistent(net.minecraft.core.GlobalPos.CODEC)
                    .networkSynchronized(net.minecraft.core.GlobalPos.STREAM_CODEC));

    /** Wrench landing-zone assignment: the launch console (main cell) selected with a wrench; cleared after assigning. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<net.minecraft.core.GlobalPos>> CONSOLE_SELECTION =
            COMPONENTS.registerComponentType("console_selection", b -> b
                    .persistent(net.minecraft.core.GlobalPos.CODEC)
                    .networkSynchronized(net.minecraft.core.GlobalPos.STREAM_CODEC));

    private ModComponents() {}

    public static void register(IEventBus modBus) {
        COMPONENTS.register(modBus);
    }
}
