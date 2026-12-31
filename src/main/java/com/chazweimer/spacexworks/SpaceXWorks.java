package com.chazweimer.spacexworks;

import com.chazweimer.spacexworks.registry.ModCreativeTabs;
import com.chazweimer.spacexworks.registry.ModFalcon;
import com.chazweimer.spacexworks.registry.ModGigaBay;
import com.chazweimer.spacexworks.registry.ModFluids;
import com.chazweimer.spacexworks.registry.ModMerlin;
import com.mojang.logging.LogUtils;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import org.slf4j.Logger;

@Mod(SpaceXWorks.MOD_ID)
public final class SpaceXWorks {
    public static final String MOD_ID = "spacexworks";
    public static final Logger LOGGER = LogUtils.getLogger();

    public SpaceXWorks(IEventBus modBus) {
        ModFluids.register(modBus);
        ModMerlin.register(modBus);
        com.chazweimer.spacexworks.registry.ModComponents.register(modBus);
        ModFalcon.register(modBus);
        ModGigaBay.register(modBus);
        com.chazweimer.spacexworks.registry.ModParts.register(modBus);
        com.chazweimer.spacexworks.registry.ModProcessing.register(modBus);
        com.chazweimer.spacexworks.registry.ModOil.register(modBus);
        com.chazweimer.spacexworks.registry.ModFueling.register(modBus);
        com.chazweimer.spacexworks.registry.ModWorks.register(modBus);
        com.chazweimer.spacexworks.registry.ModStarship.register(modBus);
        com.chazweimer.spacexworks.starship.TowerCatch.install();
        ModCreativeTabs.register(modBus);
        com.chazweimer.spacexworks.dev.ProcessTestCommands.init();
        com.chazweimer.spacexworks.dev.VanillaFixTestCommands.init();
        com.chazweimer.spacexworks.dev.Phase2TestCommands.init();
        com.chazweimer.spacexworks.dev.Phase3TestCommands.init();
        com.chazweimer.spacexworks.dev.Phase4TestCommands.init();
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(com.chazweimer.spacexworks.dev.DevTestCommands::register);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(com.chazweimer.spacexworks.falcon.FlightLogCommand::register);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(net.neoforged.bus.api.EventPriority.HIGHEST,
                com.chazweimer.spacexworks.falcon.WrenchLinkEvents::onRightClickBlock);
        modBus.addListener(ModFluids::registerCapabilities);
        modBus.addListener(com.chazweimer.spacexworks.registry.ModStarship::registerCapabilities);
        modBus.addListener(ModMerlin::registerCapabilities);
    }

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MOD_ID, path);
    }
}
