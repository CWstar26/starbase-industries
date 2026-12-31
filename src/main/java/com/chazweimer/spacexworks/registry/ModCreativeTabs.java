package com.chazweimer.spacexworks.registry;

import com.chazweimer.spacexworks.SpaceXWorks;
import com.chazweimer.spacexworks.propellant.PropellantId;
import com.chazweimer.spacexworks.registry.ModMerlin;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModCreativeTabs {
    public static final DeferredRegister<CreativeModeTab> TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, SpaceXWorks.MOD_ID);

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> MAIN = TABS.register("main", () ->
            CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup.spacexworks"))
                    .icon(() -> ModFluids.ALL.get(PropellantId.DENSIFIED_LOX_EARLY).bucket().get().getDefaultInstance())
                    .displayItems((parameters, output) -> {
                        for (PropellantId id : PropellantId.values()) {
                            output.accept(ModFluids.ALL.get(id).bucket().get());
                        }
                        ModMerlin.addCreative(output);
                        ModFalcon.addCreative(output);
                        ModGigaBay.addCreative(output);
                        ModParts.addCreative(output);
                        ModProcessing.addCreative(output);
                        ModOil.addCreative(output);
                        ModFueling.addCreative(output);
                        com.chazweimer.spacexworks.registry.ModWorks.addCreative(output);
                        com.chazweimer.spacexworks.registry.ModStarship.addCreative(output);
                        output.accept(ModFluids.CRUDE_OIL.bucket().get());
                    })
                    .build());

    private ModCreativeTabs() {}

    public static void register(IEventBus modBus) {
        TABS.register(modBus);
    }
}
