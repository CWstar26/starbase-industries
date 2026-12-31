package com.chazweimer.spacexworks.registry;

import com.chazweimer.spacexworks.SpaceXWorks;
import com.chazweimer.spacexworks.starship.RaptorItem;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Phase 4 (Starship): Raptor engines, Super Heavy, ship, and the operator-only test mount. */
public final class ModStarship {
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(SpaceXWorks.MOD_ID);

    public static final DeferredItem<RaptorItem> UNTESTED_RAPTOR = ITEMS.register("untested_raptor",
            () -> new RaptorItem(new Item.Properties().stacksTo(1), false));
    public static final DeferredItem<RaptorItem> RAPTOR_ENGINE = ITEMS.register("raptor_engine",
            () -> new RaptorItem(new Item.Properties().stacksTo(1), true));

    private ModStarship() {}

    public static void register(IEventBus modBus) {
        ITEMS.register(modBus);
    }

    public static void addCreative(CreativeModeTab.Output output) {
        output.accept(UNTESTED_RAPTOR.get());
    }
}
