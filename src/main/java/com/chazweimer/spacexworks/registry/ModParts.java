package com.chazweimer.spacexworks.registry;

import com.chazweimer.spacexworks.SpaceXWorks;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Phase 1 custom components (Chaz, Dec 30). Item textures are placeholders. */
public final class ModParts {
    public static final DeferredRegister<Item> ITEMS = DeferredRegister.create(Registries.ITEM, SpaceXWorks.MOD_ID);
    private static final Map<String, DeferredHolder<Item, Item>> PARTS = new LinkedHashMap<>();

    public static final DeferredHolder<Item, Item> STEEL_PLATE = item("steel_plate");
    public static final DeferredHolder<Item, Item> STEEL_GEAR = item("steel_gear");
    public static final DeferredHolder<Item, Item> STEEL_ROD = item("steel_rod");
    public static final DeferredHolder<Item, Item> COPPER_PLATE = item("copper_plate");
    public static final DeferredHolder<Item, Item> CIRCUIT_BOARD = item("circuit_board");
    public static final DeferredHolder<Item, Item> WIRING_HARNESS = item("wiring_harness");
    public static final DeferredHolder<Item, Item> VALVE = item("valve");
    public static final DeferredHolder<Item, Item> CRYO_SEAL = item("cryo_seal");

    private ModParts() {}

    private static DeferredHolder<Item, Item> item(String name) {
        DeferredHolder<Item, Item> holder = ITEMS.register(name, () -> new Item(new Item.Properties()));
        PARTS.put(name, holder);
        return holder;
    }

    public static void register(IEventBus modBus) { ITEMS.register(modBus); }

    public static void addCreative(CreativeModeTab.Output output) {
        PARTS.values().forEach(item -> output.accept(item.get()));
    }
}
