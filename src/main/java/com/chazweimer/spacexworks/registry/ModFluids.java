package com.chazweimer.spacexworks.registry;

import com.chazweimer.spacexworks.SpaceXWorks;
import com.chazweimer.spacexworks.item.PropellantBucketItem;
import com.chazweimer.spacexworks.propellant.PropellantId;
import java.util.EnumMap;
import java.util.Map;
import net.minecraft.core.registries.Registries;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.common.SoundActions;
import net.neoforged.neoforge.fluids.BaseFlowingFluid;
import net.neoforged.neoforge.fluids.FluidType;
import net.neoforged.neoforge.fluids.capability.wrappers.FluidBucketWrapper;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

public final class ModFluids {
    public static final DeferredRegister<FluidType> FLUID_TYPES =
            DeferredRegister.create(NeoForgeRegistries.Keys.FLUID_TYPES, SpaceXWorks.MOD_ID);
    public static final DeferredRegister<Fluid> FLUIDS =
            DeferredRegister.create(Registries.FLUID, SpaceXWorks.MOD_ID);
    public static final DeferredRegister<Item> ITEMS =
            DeferredRegister.create(Registries.ITEM, SpaceXWorks.MOD_ID);

    public static final Map<PropellantId, Registered> ALL = new EnumMap<>(PropellantId.class);

    static {
        for (PropellantId id : PropellantId.values()) {
            ALL.put(id, register(id));
        }
    }

    // Crude oil is a refinery feedstock, not a flight propellant. There is no world generation for it.
    public static final int CRUDE_OIL_TINT = 0xFF2B2520;
    public static final CrudeOil CRUDE_OIL = registerCrudeOil();

    // Liquid nitrogen: made by the Air Separation Unit in nitrogen mode, used by the LN2 chiller.
    public static final int LIQUID_NITROGEN_TINT = 0xFFBFE8F5;
    public static final CrudeOil LIQUID_NITROGEN = registerSimpleFluid("liquid_nitrogen", 808);

    private ModFluids() {}

    public record CrudeOil(
            DeferredHolder<FluidType, FluidType> type,
            DeferredHolder<Fluid, BaseFlowingFluid.Source> still,
            DeferredHolder<Fluid, BaseFlowingFluid.Flowing> flowing,
            DeferredHolder<Item, net.minecraft.world.item.BucketItem> bucket
    ) {}

    private static CrudeOil registerCrudeOil() {
        return registerSimpleFluid("crude_oil", 870);
    }

    private static CrudeOil registerSimpleFluid(String name, int density) {
        DeferredHolder<FluidType, FluidType> type = FLUID_TYPES.register(name, () -> new FluidType(
                FluidType.Properties.create()
                        .descriptionId("fluid.spacexworks." + name)
                        .density(density)
                        .canSwim(false)
                        .canHydrate(false)
                        .canConvertToSource(false)
                        .sound(SoundActions.BUCKET_FILL, SoundEvents.BUCKET_FILL)
                        .sound(SoundActions.BUCKET_EMPTY, SoundEvents.BUCKET_EMPTY)));
        BaseFlowingFluid.Properties[] properties = new BaseFlowingFluid.Properties[1];
        DeferredHolder<Fluid, BaseFlowingFluid.Source> still = FLUIDS.register(
                name, () -> new BaseFlowingFluid.Source(properties[0]));
        DeferredHolder<Fluid, BaseFlowingFluid.Flowing> flowing = FLUIDS.register(
                "flowing_" + name, () -> new BaseFlowingFluid.Flowing(properties[0]));
        properties[0] = new BaseFlowingFluid.Properties(type, still, flowing);
        DeferredHolder<Item, net.minecraft.world.item.BucketItem> bucket = ITEMS.register(name.equals("crude_oil") ? "crude_oil_bucket" : "liquid_nitrogen_bucket", () ->
                new net.minecraft.world.item.BucketItem(still.get(), new Item.Properties().stacksTo(1).craftRemainder(Items.BUCKET)) {
                    @Override
                    public boolean emptyContents(net.minecraft.world.entity.player.Player player, net.minecraft.world.level.Level level,
                            net.minecraft.core.BlockPos pos, net.minecraft.world.phys.BlockHitResult hit,
                            net.minecraft.world.item.ItemStack stack) {
                        return false; // contained fluid only, like the other spacexworks fluids
                    }

                    @Override
                    public net.minecraft.world.InteractionResultHolder<net.minecraft.world.item.ItemStack> use(
                            net.minecraft.world.level.Level level, net.minecraft.world.entity.player.Player player,
                            net.minecraft.world.InteractionHand hand) {
                        var result = super.use(level, player, hand);
                        if (result.getResult() == net.minecraft.world.InteractionResult.FAIL && !level.isClientSide()) {
                            player.displayClientMessage(net.minecraft.network.chat.Component.translatable("message.spacexworks.tank_only"), true);
                        }
                        return result;
                    }
                });
        properties[0].bucket(bucket);
        return new CrudeOil(type, still, flowing, bucket);
    }

    public static void register(IEventBus modBus) {
        FLUID_TYPES.register(modBus);
        FLUIDS.register(modBus);
        ITEMS.register(modBus);
    }

    public static void registerCapabilities(RegisterCapabilitiesEvent event) {
        for (Registered registered : ALL.values()) {
            event.registerItem(
                    Capabilities.FluidHandler.ITEM,
                    (stack, context) -> new FluidBucketWrapper(stack),
                    registered.bucket.get()
            );
        }
        event.registerItem(Capabilities.FluidHandler.ITEM, (stack, context) -> new FluidBucketWrapper(stack),
                CRUDE_OIL.bucket().get());
        event.registerItem(Capabilities.FluidHandler.ITEM, (stack, context) -> new FluidBucketWrapper(stack),
                LIQUID_NITROGEN.bucket().get());
    }

    private static Registered register(PropellantId id) {
        DeferredHolder<FluidType, FluidType> type = FLUID_TYPES.register(id.path(), () -> new FluidType(
                FluidType.Properties.create()
                        .descriptionId("fluid." + SpaceXWorks.MOD_ID + "." + id.path())
                        .density(id.density())
                        .rarity(id.rarity())
                        .canSwim(false)
                        .canDrown(true)
                        .canPushEntity(false)
                        .canHydrate(false)
                        .canConvertToSource(false)
                        .supportsBoating(false)
                        .lightLevel(0)
                        .motionScale(0.002D)
                        .fallDistanceModifier(0.0F)
                        .sound(SoundActions.BUCKET_FILL, SoundEvents.BUCKET_FILL)
                        .sound(SoundActions.BUCKET_EMPTY, SoundEvents.BUCKET_EMPTY)
        ));
        BaseFlowingFluid.Properties[] properties = new BaseFlowingFluid.Properties[1];
        DeferredHolder<Fluid, BaseFlowingFluid.Source> still = FLUIDS.register(
                id.path(), () -> new BaseFlowingFluid.Source(properties[0]));
        DeferredHolder<Fluid, BaseFlowingFluid.Flowing> flowing = FLUIDS.register(
                "flowing_" + id.path(), () -> new BaseFlowingFluid.Flowing(properties[0]));
        properties[0] = new BaseFlowingFluid.Properties(type, still, flowing)
                .slopeFindDistance(2)
                .levelDecreasePerBlock(2)
                .tickRate(10);
        DeferredHolder<Item, PropellantBucketItem> bucket = ITEMS.register(id.path() + "_bucket", () ->
                new PropellantBucketItem(
                        still.get(),
                        id,
                        new Item.Properties().stacksTo(1).craftRemainder(Items.BUCKET).rarity(id.rarity())
                ));
        properties[0].bucket(bucket);
        return new Registered(type, still, flowing, bucket);
    }

    public record Registered(
            DeferredHolder<FluidType, FluidType> type,
            DeferredHolder<Fluid, BaseFlowingFluid.Source> still,
            DeferredHolder<Fluid, BaseFlowingFluid.Flowing> flowing,
            DeferredHolder<Item, PropellantBucketItem> bucket
    ) {}
}
