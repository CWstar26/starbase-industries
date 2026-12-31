package com.chazweimer.spacexworks.registry;

import com.chazweimer.spacexworks.SpaceXWorks;
import com.chazweimer.spacexworks.fueling.CryoPipeBlock;
import com.chazweimer.spacexworks.fueling.FuelingPumpBlock;
import com.chazweimer.spacexworks.fueling.FuelingPumpBlockEntity;
import com.chazweimer.spacexworks.fueling.FuelingPumpMenu;
import com.chazweimer.spacexworks.fueling.TankFarmBlockEntity;
import com.chazweimer.spacexworks.fueling.TankFarmCasingBlock;
import com.chazweimer.spacexworks.fueling.TankFarmControllerBlock;
import com.chazweimer.spacexworks.fueling.TankFarmMenu;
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

/** Phase 2 content: propellant storage tank, fueling pump and cryo pipe. */
public final class ModFueling {
    public static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(Registries.BLOCK, SpaceXWorks.MOD_ID);
    public static final DeferredRegister<Item> ITEMS = DeferredRegister.create(Registries.ITEM, SpaceXWorks.MOD_ID);
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, SpaceXWorks.MOD_ID);
    public static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, SpaceXWorks.MOD_ID);
    private static final Map<String, DeferredHolder<Item, BlockItem>> BLOCK_ITEMS = new LinkedHashMap<>();

    public static final DeferredHolder<Block, TankFarmCasingBlock> TANK_CASING =
            block("propellant_tank_casing", () -> new TankFarmCasingBlock(solid()));
    public static final DeferredHolder<Block, TankFarmControllerBlock> TANK_CONTROLLER =
            block("propellant_tank_controller", () -> new TankFarmControllerBlock(solid()));
    public static final DeferredHolder<Block, FuelingPumpBlock> FUELING_PUMP =
            block("fueling_pump", () -> new FuelingPumpBlock(solid()));
    public static final DeferredHolder<Block, CryoPipeBlock> CRYO_PIPE =
            block("cryo_pipe", () -> new CryoPipeBlock(BlockBehaviour.Properties.of().mapColor(MapColor.METAL)
                    .strength(1.5F, 6.0F).sound(SoundType.METAL).noOcclusion()));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<TankFarmBlockEntity>> TANK_BE =
            BLOCK_ENTITIES.register("propellant_tank", () -> BlockEntityType.Builder.of(TankFarmBlockEntity::new,
                    TANK_CONTROLLER.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<FuelingPumpBlockEntity>> PUMP_BE =
            BLOCK_ENTITIES.register("fueling_pump", () -> BlockEntityType.Builder.of(FuelingPumpBlockEntity::new,
                    FUELING_PUMP.get()).build(null));
    public static final DeferredHolder<MenuType<?>, MenuType<TankFarmMenu>> TANK_MENU =
            MENUS.register("propellant_tank", () -> IMenuTypeExtension.create(TankFarmMenu::fromNetwork));
    public static final DeferredHolder<MenuType<?>, MenuType<FuelingPumpMenu>> PUMP_MENU =
            MENUS.register("fueling_pump", () -> IMenuTypeExtension.create(FuelingPumpMenu::fromNetwork));

    private ModFueling() {}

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
        bus.addListener(ModFueling::capabilities);
    }

    private static void capabilities(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, TANK_BE.get(), (be, side) -> be.fluidHandler());
        event.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, PUMP_BE.get(), (be, side) -> be.energyStorage());
    }

    public static void addCreative(CreativeModeTab.Output output) {
        BLOCK_ITEMS.values().forEach(i -> output.accept(i.get()));
    }
}
