package com.chazweimer.spacexworks.registry;

import com.chazweimer.spacexworks.SpaceXWorks;
import com.chazweimer.spacexworks.falcon.FalconAscentEntity;
import com.chazweimer.spacexworks.falcon.FalconVehicleBlock;
import com.chazweimer.spacexworks.falcon.FalconVehicleBlockEntity;
import com.chazweimer.spacexworks.falcon.FalconVehicleMenu;
import com.chazweimer.spacexworks.falcon.LandingZoneBlock;
import com.chazweimer.spacexworks.falcon.LaunchConsoleBlock;
import com.chazweimer.spacexworks.falcon.LaunchConsoleBlockEntity;
import com.chazweimer.spacexworks.falcon.LaunchConsoleMenu;
import com.chazweimer.spacexworks.falcon.StrongbackBlock;
import com.chazweimer.spacexworks.falcon.StrongbackBlockEntity;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.entity.BlockEntityType.Builder;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModFalcon {
    public static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(Registries.BLOCK, SpaceXWorks.MOD_ID);
    public static final DeferredRegister<Item> ITEMS = DeferredRegister.create(Registries.ITEM, SpaceXWorks.MOD_ID);
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, SpaceXWorks.MOD_ID);
    public static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, SpaceXWorks.MOD_ID);
    public static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(Registries.ENTITY_TYPE, SpaceXWorks.MOD_ID);

    public static final DeferredHolder<Block, FalconVehicleBlock> VEHICLE_BLOCK =
            BLOCKS.register("falcon_vehicle", () -> new FalconVehicleBlock());
    public static final DeferredHolder<Block, StrongbackBlock> STRONGBACK_BLOCK =
            BLOCKS.register("strongback", () -> new StrongbackBlock());
    public static final DeferredHolder<Block, LaunchConsoleBlock> CONSOLE_BLOCK =
            BLOCKS.register("launch_console", () -> new LaunchConsoleBlock());
    public static final DeferredHolder<Block, com.chazweimer.spacexworks.falcon.LaunchPadBlock> LAUNCH_PAD_BLOCK =
            BLOCKS.register("launch_pad", () -> new com.chazweimer.spacexworks.falcon.LaunchPadBlock());
    public static final DeferredHolder<Block, LandingZoneBlock> LANDING_ZONE_BLOCK =
            BLOCKS.register("landing_zone", () -> new LandingZoneBlock());

    public static final DeferredHolder<Item, BlockItem> VEHICLE_ITEM = ITEMS.register("falcon_vehicle",
            () -> new com.chazweimer.spacexworks.falcon.FalconVehicleItem(VEHICLE_BLOCK.get(), new Item.Properties()));
    public static final DeferredHolder<Item, BlockItem> STRONGBACK_ITEM = blockItem("strongback", STRONGBACK_BLOCK);
    /** Same item id as before. The 2x2 console's desk overhangs the cell in front, so placement only checks that no entity is inside the main cell itself. */
    public static final DeferredHolder<Item, BlockItem> CONSOLE_ITEM = ITEMS.register("launch_console", () -> new BlockItem(CONSOLE_BLOCK.get(), new Item.Properties()) {
        @Override
        protected boolean canPlace(net.minecraft.world.item.context.BlockPlaceContext ctx, net.minecraft.world.level.block.state.BlockState state) {
            net.minecraft.core.BlockPos p = ctx.getClickedPos();
            return state.canSurvive(ctx.getLevel(), p)
                    && ctx.getLevel().isUnobstructed(null, net.minecraft.world.phys.shapes.Shapes.block().move(p.getX(), p.getY(), p.getZ()));
        }
    });
    public static final DeferredHolder<Item, BlockItem> LANDING_ZONE_ITEM = blockItem("landing_zone", LANDING_ZONE_BLOCK);
    public static final DeferredHolder<Item, BlockItem> LAUNCH_PAD_ITEM = blockItem("launch_pad", LAUNCH_PAD_BLOCK);
    /** Wrench (art: Graphics Lead, 2d0d664). Plain tool item for now; no behaviour defined yet. */
    public static final DeferredHolder<Item, Item> WRENCH = ITEMS.register("wrench", () -> new Item(new Item.Properties().stacksTo(1)));
    public static final DeferredHolder<Item, Item> FAIRING = item("payload_fairing");
    /** Payload: payload bay output (fairing + mission patch). Goes in the Falcon 9 fairing slot. */
    public static final DeferredHolder<Item, Item> PAYLOAD = item("payload");
    public static final DeferredHolder<Item, Item> FINS = item("grid_fins");
    public static final DeferredHolder<Item, Item> LEGS = item("landing_legs");
    public static final DeferredHolder<Item, Item> LOX_TANK = item("lox_tank");
    public static final DeferredHolder<Item, Item> RP1_TANK = item("rp1_tank");
    public static final DeferredHolder<Item, Item> UMBILICAL = item("umbilical");

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<FalconVehicleBlockEntity>> VEHICLE_BE =
            BLOCK_ENTITIES.register("falcon_vehicle", () -> Builder.of(FalconVehicleBlockEntity::new, VEHICLE_BLOCK.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<StrongbackBlockEntity>> STRONGBACK_BE =
            BLOCK_ENTITIES.register("strongback", () -> Builder.of(StrongbackBlockEntity::new, STRONGBACK_BLOCK.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<LaunchConsoleBlockEntity>> CONSOLE_BE =
            BLOCK_ENTITIES.register("launch_console", () -> Builder.of(LaunchConsoleBlockEntity::new, CONSOLE_BLOCK.get()).build(null));

    public static final DeferredHolder<MenuType<?>, MenuType<FalconVehicleMenu>> VEHICLE_MENU =
            MENUS.register("falcon_vehicle", () -> IMenuTypeExtension.create(FalconVehicleMenu::fromNetwork));
    public static final DeferredHolder<MenuType<?>, MenuType<LaunchConsoleMenu>> CONSOLE_MENU =
            MENUS.register("launch_console", () -> IMenuTypeExtension.create(LaunchConsoleMenu::fromNetwork));

    /** Starship launch console (opened from an unlinked launch console near a Pad B fabricator). */
    public static final DeferredHolder<MenuType<?>, MenuType<com.chazweimer.spacexworks.starship.StarshipConsoleMenu>> STARSHIP_CONSOLE_MENU =
            MENUS.register("starship_console", () -> net.neoforged.neoforge.common.extensions.IMenuTypeExtension.create(
                    com.chazweimer.spacexworks.starship.StarshipConsoleMenu::fromNetwork));

    public static final DeferredHolder<MenuType<?>, MenuType<com.chazweimer.spacexworks.falcon.LaunchConsoleSlotsMenu>> CONSOLE_SLOTS_MENU =
            MENUS.register("launch_console_slots", () -> IMenuTypeExtension.create(com.chazweimer.spacexworks.falcon.LaunchConsoleSlotsMenu::fromNetwork));

    public static final DeferredHolder<MenuType<?>, MenuType<com.chazweimer.spacexworks.falcon.StrongbackMenu>> STRONGBACK_MENU =
            MENUS.register("strongback", () -> IMenuTypeExtension.create(com.chazweimer.spacexworks.falcon.StrongbackMenu::fromNetwork));

    public static final DeferredHolder<EntityType<?>, EntityType<FalconAscentEntity>> ASCENT = ENTITIES.register("falcon_ascent", () ->
            EntityType.Builder.<FalconAscentEntity>of(FalconAscentEntity::new, MobCategory.MISC)
                    .sized(0.9F, 0.9F)
                    .clientTrackingRange(8)
                    .updateInterval(1)
                    .noSummon()
                    .build("falcon_ascent"));

    private ModFalcon() {}

    public static void register(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        MENUS.register(modBus);
        ENTITIES.register(modBus);
        modBus.addListener(ModFalcon::registerCapabilities);
    }

    /** Any mod's pipe sees the vehicle's slots through the Container rules (canPlaceItem enforced), gated per face (B1). */
    private static void registerCapabilities(net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(net.neoforged.neoforge.capabilities.Capabilities.ItemHandler.BLOCK, VEHICLE_BE.get(),
                com.chazweimer.spacexworks.falcon.FalconVehicleBlockEntity::itemHandler);
        // Cleanup (Chaz, Oct 15): LOX / RP-1 / power inputs on the strongback's back face, standard NeoForge capabilities.
        event.registerBlockEntity(net.neoforged.neoforge.capabilities.Capabilities.FluidHandler.BLOCK, STRONGBACK_BE.get(),
                StrongbackBlockEntity::fluidPort);
        event.registerBlockEntity(net.neoforged.neoforge.capabilities.Capabilities.EnergyStorage.BLOCK, STRONGBACK_BE.get(),
                StrongbackBlockEntity::energyPort);
    }

    public static void addCreative(CreativeModeTab.Output output) {
        output.accept(VEHICLE_ITEM.get());
        // Cleanup: the expendable Falcon (Q45 b) gets its own creative entry.
        net.minecraft.world.item.ItemStack expendable = new net.minecraft.world.item.ItemStack(VEHICLE_ITEM.get());
        expendable.set(ModComponents.EXPENDABLE.get(), net.minecraft.util.Unit.INSTANCE);
        output.accept(expendable);
        output.accept(FAIRING.get());
        output.accept(FINS.get());
        output.accept(LEGS.get());
        output.accept(LOX_TANK.get());
        output.accept(RP1_TANK.get());
        output.accept(STRONGBACK_ITEM.get());
        output.accept(UMBILICAL.get());
        output.accept(CONSOLE_ITEM.get());
        output.accept(WRENCH.get());
        output.accept(LANDING_ZONE_ITEM.get());
        output.accept(LAUNCH_PAD_ITEM.get());
    }

    private static DeferredHolder<Item, Item> item(String path) {
        return ITEMS.register(path, () -> new Item(new Item.Properties()));
    }

    private static DeferredHolder<Item, BlockItem> blockItem(String path, DeferredHolder<Block, ? extends Block> block) {
        return ITEMS.register(path, () -> new BlockItem(block.get(), new Item.Properties()));
    }
}
