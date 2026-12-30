package com.chazweimer.spacexworks.registry;

import com.chazweimer.spacexworks.SpaceXWorks;
import com.chazweimer.spacexworks.processing.ProcessControllerBlock;
import com.chazweimer.spacexworks.processing.MachineHost;
import com.chazweimer.spacexworks.processing.ProcessControllerBlockEntity;
import com.chazweimer.spacexworks.processing.ProcessMenu;
import com.chazweimer.spacexworks.processing.ProcessPortBlock;
import com.chazweimer.spacexworks.processing.ProcessPortBlockEntity;
import com.chazweimer.spacexworks.processing.ProcessShell;
import com.chazweimer.spacexworks.processing.ProcessSpec;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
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

public final class ModProcessing {
    public static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(Registries.BLOCK, SpaceXWorks.MOD_ID);
    public static final DeferredRegister<Item> ITEMS = DeferredRegister.create(Registries.ITEM, SpaceXWorks.MOD_ID);
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, SpaceXWorks.MOD_ID);
    public static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, SpaceXWorks.MOD_ID);
    private static final Map<String, DeferredHolder<Item, BlockItem>> BLOCK_ITEMS = new LinkedHashMap<>();
    private static final List<DeferredHolder<Block, ProcessControllerBlock>> CONTROLLERS = new ArrayList<>();

    public static final DeferredHolder<Block, Block> REFINERY_CASING =
            block("rp1_refinery_casing", () -> new ProcessShell(solid().noOcclusion()));
    public static final DeferredHolder<Block, ProcessControllerBlock> REFINERY_CONTROLLER =
            controller(ProcessSpec.REFINERY);

    public static final DeferredHolder<Block, Block> ASU_CASING =
            block("air_separation_unit_casing", () -> new ProcessShell(solid().noOcclusion()));
    public static final DeferredHolder<Block, ProcessControllerBlock> ASU_CONTROLLER =
            controller(ProcessSpec.AIR_SEPARATION);

    public static final DeferredHolder<Block, ProcessPortBlock> FLUID_INPUT =
            block("process_fluid_input", () -> new ProcessPortBlock(solid(), ProcessPortBlock.Kind.FLUID_INPUT));
    public static final DeferredHolder<Block, ProcessPortBlock> FLUID_OUTPUT =
            block("process_fluid_output", () -> new ProcessPortBlock(solid(), ProcessPortBlock.Kind.FLUID_OUTPUT));
    public static final DeferredHolder<Block, ProcessPortBlock> ENERGY =
            block("process_energy_port", () -> new ProcessPortBlock(solid(), ProcessPortBlock.Kind.ENERGY));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ProcessControllerBlockEntity>> CONTROLLER_BE =
            BLOCK_ENTITIES.register("process_controller", () -> BlockEntityType.Builder.of(ProcessControllerBlockEntity::new,
                    CONTROLLERS.stream().map(DeferredHolder::get).toArray(Block[]::new)).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ProcessPortBlockEntity>> PORT_BE =
            BLOCK_ENTITIES.register("process_port", () -> BlockEntityType.Builder.of(ProcessPortBlockEntity::new,
                    FLUID_INPUT.get(), FLUID_OUTPUT.get(), ENERGY.get()).build(null));
    public static final DeferredHolder<MenuType<?>, MenuType<ProcessMenu>> MENU =
            MENUS.register("process_controller", () -> IMenuTypeExtension.create(ProcessMenu::fromNetwork));

    private ModProcessing() {}

    private static BlockBehaviour.Properties solid() {
        return BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(4.0F, 6.0F)
                .sound(SoundType.METAL).pushReaction(PushReaction.BLOCK);
    }

    private static <B extends Block> DeferredHolder<Block, B> block(String name, java.util.function.Supplier<B> supplier) {
        DeferredHolder<Block, B> b = BLOCKS.register(name, supplier);
        BLOCK_ITEMS.put(name, ITEMS.register(name, () -> new BlockItem(b.get(), new Item.Properties())));
        return b;
    }

    private static DeferredHolder<Block, ProcessControllerBlock> controller(ProcessSpec spec) {
        DeferredHolder<Block, ProcessControllerBlock> b =
                block(spec.path + "_controller", () -> new ProcessControllerBlock(solid(), spec));
        CONTROLLERS.add(b);
        return b;
    }

    public static DeferredHolder<Block, ProcessControllerBlock> controllerFor(ProcessSpec spec) {
        return spec == ProcessSpec.REFINERY ? REFINERY_CONTROLLER : ASU_CONTROLLER;
    }

    public static DeferredHolder<Block, Block> casing(ProcessSpec spec) {
        return spec == ProcessSpec.REFINERY ? REFINERY_CASING : ASU_CASING;
    }

    public static void register(IEventBus bus) {
        BLOCKS.register(bus);
        ITEMS.register(bus);
        BLOCK_ENTITIES.register(bus);
        MENUS.register(bus);
        bus.addListener(ModProcessing::capabilities);
    }

    private static void capabilities(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, PORT_BE.get(), (port, side) -> {
            MachineHost be = port.host();
            if (be == null || !(port.getBlockState().getBlock() instanceof ProcessPortBlock block)) return null;
            return switch (block.kind()) {
                case FLUID_INPUT -> be.inputHandler();
                case FLUID_OUTPUT -> be.outputHandler();
                case ENERGY -> null;
            };
        });
        event.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, PORT_BE.get(), (port, side) -> {
            MachineHost be = port.host();
            if (be == null || !(port.getBlockState().getBlock() instanceof ProcessPortBlock block)) return null;
            return block.kind() == ProcessPortBlock.Kind.ENERGY ? be.energyStorage() : null;
        });
    }

    public static void addCreative(CreativeModeTab.Output output) {
        BLOCK_ITEMS.values().forEach(i -> output.accept(i.get()));
    }
}
