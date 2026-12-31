package com.chazweimer.spacexworks.registry;

import com.chazweimer.spacexworks.SpaceXWorks;
import com.chazweimer.spacexworks.works.WorksBlock;
import com.chazweimer.spacexworks.works.WorksBlockEntity;
import com.chazweimer.spacexworks.works.WorksCasingBlock;
import com.chazweimer.spacexworks.works.WorksKind;
import com.chazweimer.spacexworks.works.WorksMenu;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Phase 3 machines (Chaz's "defaults", Dec 30). Models and textures are a simple first pass. */
public final class ModWorks {
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(SpaceXWorks.MOD_ID);
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(SpaceXWorks.MOD_ID);
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, SpaceXWorks.MOD_ID);
    public static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, SpaceXWorks.MOD_ID);
    private static final Map<String, DeferredHolder<Item, BlockItem>> BLOCK_ITEMS = new LinkedHashMap<>();

    public static final Map<WorksKind, DeferredBlock<WorksBlock>> CONTROLLERS = new EnumMap<>(WorksKind.class);
    public static final Map<WorksKind, DeferredBlock<WorksCasingBlock>> CASINGS = new EnumMap<>(WorksKind.class);

    /** Machines built so far, in build order. */
    public static final java.util.List<WorksKind> ENABLED = java.util.List.of(WorksKind.STEEL_FORGE, WorksKind.ROLLING_MILL, WorksKind.GENERATOR, WorksKind.MACHINING_CENTER, WorksKind.ENGINE_BAY, WorksKind.PRINTER_3D, WorksKind.CHEM_LAB, WorksKind.RECOVERY_STATION, WorksKind.FAIRING_STATION, WorksKind.AVIONICS_BENCH, WorksKind.TELEMETRY, WorksKind.PAYLOAD_BAY, WorksKind.STATIC_FIRE_SITE, WorksKind.MISSION_CONTROL, WorksKind.DELUGE_TANK, WorksKind.DELUGE_PRESSURIZER);

    static {
        for (WorksKind kind : ENABLED) {
            CONTROLLERS.put(kind, block(kind.controllerPath(), () -> new WorksBlock(solid(), kind)));
            if (kind.multiblock()) CASINGS.put(kind, block(kind.casingPath(), () -> new WorksCasingBlock(solid(), kind)));
        }
    }

    public static final DeferredItem<Item> RAPTOR_PLACEHOLDER = ITEMS.register("raptor_placeholder",
            () -> new Item(new Item.Properties()));
    public static final DeferredItem<Item> PRINT_TEMPLATE = ITEMS.register("print_template",
            () -> new Item(new Item.Properties().stacksTo(1)));
    public static final DeferredBlock<com.chazweimer.spacexworks.works.DelugePlateBlock> DELUGE_PLATE =
            block("deluge_plate", () -> new com.chazweimer.spacexworks.works.DelugePlateBlock());
    public static final DeferredItem<Item> STEEL_INGOT = ITEMS.register("steel_ingot", () -> new Item(new Item.Properties()));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<WorksBlockEntity>> WORKS_BE =
            BLOCK_ENTITIES.register("works_machine", () -> {
                Block[] blocks = CONTROLLERS.values().stream().map(DeferredBlock::get).toArray(Block[]::new);
                return BlockEntityType.Builder.<WorksBlockEntity>of((pos, state) ->
                        createBlockEntity(((WorksBlock) state.getBlock()).kind(), pos, state), blocks).build(null);
            });
    public static final DeferredHolder<MenuType<?>, MenuType<WorksMenu>> WORKS_MENU =
            MENUS.register("works_machine", () -> IMenuTypeExtension.create(WorksMenu::fromNetwork));

    private ModWorks() {}

    public static WorksBlockEntity createBlockEntity(WorksKind kind, BlockPos pos, BlockState state) {
        if (kind.role == WorksKind.Role.TANK) return new com.chazweimer.spacexworks.works.DelugeTankBlockEntity(pos, state);
        return new WorksBlockEntity(pos, state);
    }

    private static BlockBehaviour.Properties solid() {
        return BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(4.0F, 6.0F)
                .sound(SoundType.METAL).pushReaction(PushReaction.BLOCK);
    }

    private static <B extends Block> DeferredBlock<B> block(String name, java.util.function.Supplier<B> supplier) {
        DeferredBlock<B> b = BLOCKS.register(name, supplier);
        BLOCK_ITEMS.put(name, ITEMS.register(name, () -> new BlockItem(b.get(), new Item.Properties())));
        return b;
    }

    public static void register(IEventBus bus) {
        BLOCKS.register(bus);
        ITEMS.register(bus);
        BLOCK_ENTITIES.register(bus);
        MENUS.register(bus);
        bus.addListener(ModWorks::capabilities);
    }

    private static void capabilities(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, WORKS_BE.get(), (be, side) -> be.energyStorage());
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, WORKS_BE.get(), (be, side) -> be.itemHandler());
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, WORKS_BE.get(), (be, side) -> be.inputHandler());
    }

    public static void addCreative(CreativeModeTab.Output output) {
        BLOCK_ITEMS.values().forEach(i -> output.accept(i.get()));
        output.accept(STEEL_INGOT.get());
        output.accept(RAPTOR_PLACEHOLDER.get());
        output.accept(PRINT_TEMPLATE.get());
    }
}
