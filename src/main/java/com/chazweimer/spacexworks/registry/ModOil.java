package com.chazweimer.spacexworks.registry;

import com.chazweimer.spacexworks.SpaceXWorks;
import com.chazweimer.spacexworks.oil.ChillerBlock;
import com.chazweimer.spacexworks.oil.ChillerBlockEntity;
import com.chazweimer.spacexworks.oil.ChillerMenu;
import com.chazweimer.spacexworks.oil.PumpJackBlockEntity;
import com.chazweimer.spacexworks.oil.PumpJackCasingBlock;
import com.chazweimer.spacexworks.oil.PumpJackControllerBlock;
import com.chazweimer.spacexworks.oil.PumpJackMenu;
import com.chazweimer.spacexworks.oil.SurveyToolItem;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Vanilla-fix content: pump jack, survey tool and LN2 chiller. */
public final class ModOil {
    public static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(Registries.BLOCK, SpaceXWorks.MOD_ID);
    public static final DeferredRegister<Item> ITEMS = DeferredRegister.create(Registries.ITEM, SpaceXWorks.MOD_ID);
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, SpaceXWorks.MOD_ID);
    public static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, SpaceXWorks.MOD_ID);
    private static final Map<String, DeferredHolder<Item, BlockItem>> BLOCK_ITEMS = new LinkedHashMap<>();

    public static final DeferredHolder<Block, PumpJackCasingBlock> PUMP_JACK_CASING =
            block("pump_jack_casing", () -> new PumpJackCasingBlock(solid()));
    public static final DeferredHolder<Block, PumpJackControllerBlock> PUMP_JACK_CONTROLLER =
            block("pump_jack_controller", () -> new PumpJackControllerBlock(solid()));
    public static final DeferredHolder<Block, ChillerBlock> LN2_CHILLER =
            block("ln2_chiller", () -> new ChillerBlock(solid()));
    public static final DeferredHolder<Item, SurveyToolItem> SURVEY_TOOL =
            ITEMS.register("oil_survey_tool", () -> new SurveyToolItem(new Item.Properties().stacksTo(1)));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<PumpJackBlockEntity>> PUMP_JACK_BE =
            BLOCK_ENTITIES.register("pump_jack", () -> BlockEntityType.Builder.of(PumpJackBlockEntity::new,
                    PUMP_JACK_CONTROLLER.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ChillerBlockEntity>> CHILLER_BE =
            BLOCK_ENTITIES.register("ln2_chiller", () -> BlockEntityType.Builder.of(ChillerBlockEntity::new,
                    LN2_CHILLER.get()).build(null));
    public static final DeferredHolder<MenuType<?>, MenuType<PumpJackMenu>> PUMP_JACK_MENU =
            MENUS.register("pump_jack", () -> IMenuTypeExtension.create(PumpJackMenu::fromNetwork));
    public static final DeferredHolder<MenuType<?>, MenuType<ChillerMenu>> CHILLER_MENU =
            MENUS.register("ln2_chiller", () -> IMenuTypeExtension.create(ChillerMenu::fromNetwork));

    private ModOil() {}

    private static BlockBehaviour.Properties solid() {
        return BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(4.0F, 6.0F)
                .sound(SoundType.METAL).pushReaction(PushReaction.BLOCK);
    }

    private static <B extends Block> DeferredHolder<Block, B> block(String name, java.util.function.Supplier<B> supplier) {
        DeferredHolder<Block, B> b = BLOCKS.register(name, supplier);
        BLOCK_ITEMS.put(name, ITEMS.register(name, () -> new BlockItem(b.get(), new Item.Properties())));
        return b;
    }

    public static void register(IEventBus bus) {
        BLOCKS.register(bus);
        ITEMS.register(bus);
        BLOCK_ENTITIES.register(bus);
        MENUS.register(bus);
        bus.addListener(ModOil::capabilities);
    }

    private static void capabilities(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, CHILLER_BE.get(), (be, side) -> be.fluidHandler());
        event.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, CHILLER_BE.get(), (be, side) -> be.energyStorage());
    }

    public static void addCreative(CreativeModeTab.Output output) {
        BLOCK_ITEMS.values().forEach(i -> output.accept(i.get()));
        output.accept(SURVEY_TOOL.get());
        output.accept(ModFluids.LIQUID_NITROGEN.bucket().get());
    }
}
