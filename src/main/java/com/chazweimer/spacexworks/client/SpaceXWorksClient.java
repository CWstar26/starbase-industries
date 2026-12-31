package com.chazweimer.spacexworks.client;

import com.chazweimer.spacexworks.SpaceXWorks;
import com.chazweimer.spacexworks.registry.ModFalcon;
import com.chazweimer.spacexworks.registry.ModFluids;
import com.chazweimer.spacexworks.registry.ModMerlin;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterParticleProvidersEvent;
import net.minecraft.client.particle.FlameParticle;
import net.minecraft.client.particle.SmokeParticle;
import com.chazweimer.spacexworks.registry.ModGigaBay;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;
import net.neoforged.neoforge.client.extensions.common.IClientFluidTypeExtensions;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;

@EventBusSubscriber(modid = SpaceXWorks.MOD_ID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class SpaceXWorksClient {
    private static final ResourceLocation STILL = SpaceXWorks.id("block/fluid_still");
    private static final ResourceLocation FLOWING = SpaceXWorks.id("block/fluid_flow");

    private SpaceXWorksClient() {}

    @SubscribeEvent
    public static void registerFluidExtensions(RegisterClientExtensionsEvent event) {
        ModFluids.ALL.forEach((id, registered) -> {
            int tint = id.tint();
            event.registerFluidType(new IClientFluidTypeExtensions() {
                @Override
                public int getTintColor() {
                    return tint;
                }

                @Override
                public ResourceLocation getStillTexture() {
                    return STILL;
                }

                @Override
                public ResourceLocation getFlowingTexture() {
                    return FLOWING;
                }
            }, registered.type().get());
        });
        event.registerFluidType(new IClientFluidTypeExtensions() {
            @Override public int getTintColor() { return ModFluids.CRUDE_OIL_TINT; }
            @Override public ResourceLocation getStillTexture() { return STILL; }
            @Override public ResourceLocation getFlowingTexture() { return FLOWING; }
        }, ModFluids.CRUDE_OIL.type().get());
        event.registerFluidType(new IClientFluidTypeExtensions() {
            @Override public int getTintColor() { return ModFluids.LIQUID_NITROGEN_TINT; }
            @Override public ResourceLocation getStillTexture() { return STILL; }
            @Override public ResourceLocation getFlowingTexture() { return FLOWING; }
        }, ModFluids.LIQUID_NITROGEN.type().get());
    }

    @SubscribeEvent
    public static void registerScreens(RegisterMenuScreensEvent event) {
        event.register(ModMerlin.TEST_STAND_MENU.get(), TestStandScreen::new);
        event.register(com.chazweimer.spacexworks.registry.ModProcessing.MENU.get(), ProcessScreen::new);
        event.register(com.chazweimer.spacexworks.registry.ModOil.PUMP_JACK_MENU.get(), PumpJackScreen::new);
        event.register(com.chazweimer.spacexworks.registry.ModOil.CHILLER_MENU.get(), ChillerScreen::new);
        event.register(com.chazweimer.spacexworks.registry.ModFueling.TANK_MENU.get(), TankFarmScreen::new);
        event.register(com.chazweimer.spacexworks.registry.ModFueling.PUMP_MENU.get(), FuelingPumpScreen::new);
        event.register(com.chazweimer.spacexworks.registry.ModWorks.WORKS_MENU.get(), WorksScreen::new);
        event.register(ModMerlin.TEST_STAND_CONTROLLER_MENU.get(), TestStandControllerScreen::new);
        event.register(ModFalcon.VEHICLE_MENU.get(), FalconVehicleScreen::new);
        event.register(ModFalcon.CONSOLE_MENU.get(), LaunchConsoleScreen::new);
        event.register(ModFalcon.CONSOLE_SLOTS_MENU.get(), LaunchConsoleSlotsScreen::new);
        event.register(ModFalcon.STARSHIP_CONSOLE_MENU.get(), StarshipConsoleScreen::new);
        event.register(ModFalcon.STRONGBACK_MENU.get(), StrongbackScreen::new);
        event.register(com.chazweimer.spacexworks.registry.ModGigaBay.GIGA_BAY_MENU.get(), GigaBayScreen::new);
    }

    /** Idea 1: item model predicate "spacexworks:soot" = soot stage 0..SOOT_STAGES, for Graphics Lead's overrides. */
    @SubscribeEvent
    public static void clientSetup(net.neoforged.fml.event.lifecycle.FMLClientSetupEvent event) {
        event.enqueueWork(() -> {
            net.minecraft.client.renderer.item.ItemProperties.register(ModFalcon.VEHICLE_ITEM.get(),
                    SpaceXWorks.id("soot"), (stack, level, entity, seed) -> com.chazweimer.spacexworks.falcon.BoosterHistory
                            .sootStage(com.chazweimer.spacexworks.falcon.BoosterHistory.flights(stack)));
            // "spacexworks:mvac" = 1 for an MVac untested Merlin, else 0 (Graphics Lead's untested_merlin override).
            net.minecraft.client.renderer.item.ItemProperties.register(com.chazweimer.spacexworks.registry.ModMerlin.UNTESTED.get(),
                    SpaceXWorks.id("mvac"), (stack, level, entity, seed) -> com.chazweimer.spacexworks.merlin.MerlinData
                            .typeOf(stack) == com.chazweimer.spacexworks.merlin.MerlinType.MVAC ? 1.0F : 0.0F);
            // "spacexworks:expendable" = 1 when the falcon_vehicle carries the expendable marker, else 0.
            net.minecraft.client.renderer.item.ItemProperties.register(ModFalcon.VEHICLE_ITEM.get(),
                    SpaceXWorks.id("expendable"), (stack, level, entity, seed) ->
                            stack.has(com.chazweimer.spacexworks.registry.ModComponents.EXPENDABLE.get()) ? 1.0F : 0.0F);
        });
    }

    /** Grid fin model is not tied to a block state, so it is baked as a standalone model. */
    @SubscribeEvent
    public static void registerAdditionalModels(net.neoforged.neoforge.client.event.ModelEvent.RegisterAdditional event) {
        event.register(GridFinRenderer.MODEL);
        event.register(LandingLegRenderer.MODEL);
        event.register(StrongbackRenderer.UMBILICAL);
        event.register(StrongbackRenderer.PORT_LOX);
        event.register(StrongbackRenderer.PORT_RP1);
        event.register(StrongbackRenderer.PORT_POWER);
        event.register(HorizontalTestStandRenderer.ENGINE);
        FalconRocketRenderer.reload(net.minecraft.client.Minecraft.getInstance().getResourceManager(), event::register);
    }

    @SubscribeEvent
    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(ModFalcon.ASCENT.get(), FalconAscentRenderer::new);
        event.registerBlockEntityRenderer(ModFalcon.VEHICLE_BE.get(), FalconVehicleRenderer::new);
        event.registerBlockEntityRenderer(com.chazweimer.spacexworks.registry.ModStarship.STAGE_BE.get(), StarshipStageRenderer::new);
        event.registerEntityRenderer(com.chazweimer.spacexworks.registry.ModStarship.FLIGHT.get(), StarshipFlightRenderer::new);
        event.registerBlockEntityRenderer(com.chazweimer.spacexworks.registry.ModStarship.FABRICATOR_BE.get(), PadFabricatorRenderer::new);
        event.registerBlockEntityRenderer(ModFalcon.STRONGBACK_BE.get(), StrongbackRenderer::new);
        event.registerBlockEntityRenderer(ModMerlin.HORIZONTAL_TEST_STAND_BE.get(), HorizontalTestStandRenderer::new);
    }

    @SubscribeEvent
    public static void registerItemColors(RegisterColorHandlersEvent.Item event) {
        ModFluids.ALL.forEach((id, registered) -> {
            int tint = id.tint();
            event.register((stack, index) -> index == 1 ? tint : 0xFFFFFFFF, registered.bucket().get());
        });
        event.register((stack, index) -> index == 1 ? ModFluids.CRUDE_OIL_TINT : 0xFFFFFFFF, ModFluids.CRUDE_OIL.bucket().get());
        event.register((stack, index) -> index == 1 ? ModFluids.LIQUID_NITROGEN_TINT : 0xFFFFFFFF, ModFluids.LIQUID_NITROGEN.bucket().get());
    }

    @SubscribeEvent
    public static void registerParticles(RegisterParticleProvidersEvent event) {
        event.registerSpriteSet(ModGigaBay.ENGINE_FLAME.get(), FlameParticle.Provider::new);
        // Vanilla SmokeParticle tints itself to a random 0-0.3 grey (near black); reset the tint to white so the
        // white-grey launch_smoke texture shows as drawn.
        event.registerSpriteSet(ModGigaBay.LAUNCH_SMOKE.get(), sprites -> {
            SmokeParticle.Provider vanilla = new SmokeParticle.Provider(sprites);
            return (type, level, x, y, z, dx, dy, dz) -> {
                net.minecraft.client.particle.Particle p = vanilla.createParticle(type, level, x, y, z, dx, dy, dz);
                if (p != null) p.setColor(1.0F, 1.0F, 1.0F);
                return p;
            };
        });
    }
}
