package com.chazweimer.spacexworks.registry;

import com.chazweimer.spacexworks.SpaceXWorks;
import com.chazweimer.spacexworks.engine.MerlinEngineBlock;
import com.chazweimer.spacexworks.engine.MerlinEngineBlockEntity;
import com.chazweimer.spacexworks.engine.MerlinEngineBlockItem;
import com.chazweimer.spacexworks.engine.UntestedMerlinItem;
import com.chazweimer.spacexworks.merlin.MerlinData;
import com.chazweimer.spacexworks.merlin.MerlinType;
import com.chazweimer.spacexworks.recipe.MerlinRefurbishmentRecipe;
import com.chazweimer.spacexworks.stand.TestStandBlock;
import com.chazweimer.spacexworks.stand.TestStandBlockEntity;
import com.chazweimer.spacexworks.stand.TestStandMenu;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.entity.BlockEntityType.Builder;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModMerlin {
    public static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(Registries.BLOCK, SpaceXWorks.MOD_ID);
    public static final DeferredRegister<Item> ITEMS = DeferredRegister.create(Registries.ITEM, SpaceXWorks.MOD_ID);
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, SpaceXWorks.MOD_ID);
    public static final DeferredRegister<net.minecraft.world.inventory.MenuType<?>> MENUS =
            DeferredRegister.create(Registries.MENU, SpaceXWorks.MOD_ID);
    public static final DeferredRegister<net.minecraft.world.item.crafting.RecipeSerializer<?>> RECIPE_SERIALIZERS =
            DeferredRegister.create(Registries.RECIPE_SERIALIZER, SpaceXWorks.MOD_ID);

    public static final DeferredHolder<Block, MerlinEngineBlock> ENGINE_BLOCK = BLOCKS.register("merlin_engine", () -> new MerlinEngineBlock());
    public static final DeferredHolder<Block, TestStandBlock> TEST_STAND_BLOCK = BLOCKS.register("test_stand", () -> new TestStandBlock());
    public static final DeferredHolder<Block, com.chazweimer.spacexworks.stand.HorizontalTestStandBlock> HORIZONTAL_TEST_STAND_BLOCK =
            BLOCKS.register("horizontal_test_stand", () -> new com.chazweimer.spacexworks.stand.HorizontalTestStandBlock());
    public static final DeferredHolder<Block, com.chazweimer.spacexworks.stand.TestStandControllerBlock> TEST_STAND_CONTROLLER_BLOCK =
            BLOCKS.register("test_stand_controller", () -> new com.chazweimer.spacexworks.stand.TestStandControllerBlock());

    public static final DeferredHolder<Item, Item> INCOMPLETE = item("incomplete_merlin");
    public static final DeferredHolder<Item, Item> TURBOPUMP = item("turbopump_assembly");
    public static final DeferredHolder<Item, Item> FACEPLATE = item("injector_faceplate");
    public static final DeferredHolder<Item, Item> CHAMBER = item("cooled_chamber");
    public static final DeferredHolder<Item, Item> JACKET = item("nozzle_jacket");
    public static final DeferredHolder<Item, Item> CONTROLLER = item("engine_controller");
    public static final DeferredHolder<Item, Item> GIMBAL = item("thrust_gimbal");
    public static final DeferredHolder<Item, Item> NOZZLE_EXTENSION = item("nozzle_extension");
    public static final DeferredHolder<Item, Item> TEA_TEB_CHARGE = item("tea_teb_charge");
    public static final DeferredHolder<Item, Item> TEA_TEB = item("tea_teb");
    public static final DeferredHolder<Item, Item> MISSION_PATCH = ITEMS.register("mission_patch",
            () -> new Item(new Item.Properties().stacksTo(1)));
    public static final DeferredHolder<Item, UntestedMerlinItem> UNTESTED = ITEMS.register("untested_merlin",
            () -> new UntestedMerlinItem(new Item.Properties().stacksTo(1)));
    public static final DeferredHolder<Item, MerlinEngineBlockItem> ENGINE = ITEMS.register("merlin_engine",
            () -> new MerlinEngineBlockItem(ENGINE_BLOCK.get(), new Item.Properties().stacksTo(1)));
    public static final DeferredHolder<Item, BlockItem> TEST_STAND = ITEMS.register("test_stand",
            () -> new BlockItem(TEST_STAND_BLOCK.get(), new Item.Properties()));
    public static final DeferredHolder<Item, BlockItem> HORIZONTAL_TEST_STAND = ITEMS.register("horizontal_test_stand",
            () -> new BlockItem(HORIZONTAL_TEST_STAND_BLOCK.get(), new Item.Properties()));
    public static final DeferredHolder<Item, com.chazweimer.spacexworks.stand.TestStandControllerItem> TEST_STAND_CONTROLLER = ITEMS.register("test_stand_controller",
            () -> new com.chazweimer.spacexworks.stand.TestStandControllerItem(TEST_STAND_CONTROLLER_BLOCK.get(), new Item.Properties()));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<MerlinEngineBlockEntity>> ENGINE_BE =
            BLOCK_ENTITIES.register("merlin_engine", () -> Builder.of(MerlinEngineBlockEntity::new, ENGINE_BLOCK.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<TestStandBlockEntity>> TEST_STAND_BE =
            BLOCK_ENTITIES.register("test_stand", () -> Builder.of(TestStandBlockEntity::new, TEST_STAND_BLOCK.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.chazweimer.spacexworks.stand.HorizontalTestStandBlockEntity>> HORIZONTAL_TEST_STAND_BE =
            BLOCK_ENTITIES.register("horizontal_test_stand", () -> Builder.of(com.chazweimer.spacexworks.stand.HorizontalTestStandBlockEntity::new, HORIZONTAL_TEST_STAND_BLOCK.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.chazweimer.spacexworks.stand.TestStandControllerBlockEntity>> TEST_STAND_CONTROLLER_BE =
            BLOCK_ENTITIES.register("test_stand_controller", () -> Builder.of(com.chazweimer.spacexworks.stand.TestStandControllerBlockEntity::new, TEST_STAND_CONTROLLER_BLOCK.get()).build(null));
    public static final DeferredHolder<net.minecraft.world.inventory.MenuType<?>, net.minecraft.world.inventory.MenuType<TestStandMenu>> TEST_STAND_MENU =
            MENUS.register("test_stand", () -> IMenuTypeExtension.create(TestStandMenu::fromNetwork));
    public static final DeferredHolder<net.minecraft.world.inventory.MenuType<?>, net.minecraft.world.inventory.MenuType<com.chazweimer.spacexworks.stand.TestStandControllerMenu>> TEST_STAND_CONTROLLER_MENU =
            MENUS.register("test_stand_controller", () -> IMenuTypeExtension.create(com.chazweimer.spacexworks.stand.TestStandControllerMenu::fromNetwork));
    public static final DeferredHolder<net.minecraft.world.item.crafting.RecipeSerializer<?>, net.minecraft.world.item.crafting.RecipeSerializer<MerlinRefurbishmentRecipe>> REFURBISHMENT =
            RECIPE_SERIALIZERS.register("merlin_refurbishment", () -> MerlinRefurbishmentRecipe.SERIALIZER);

    private ModMerlin() {}

    public static void register(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        MENUS.register(modBus);
        RECIPE_SERIALIZERS.register(modBus);
    }

    public static void registerCapabilities(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, TEST_STAND_BE.get(), TestStandBlockEntity::itemHandler);
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, TEST_STAND_BE.get(), TestStandBlockEntity::fluidHandler);
        // A5: the horizontal stand exposes the same handlers on every side (any mod's pipes and cables).
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, HORIZONTAL_TEST_STAND_BE.get(), TestStandBlockEntity::itemHandler);
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, HORIZONTAL_TEST_STAND_BE.get(), TestStandBlockEntity::fluidHandler);
    }

    public static void addCreative(CreativeModeTab.Output output) {
        // Cleanup: incomplete_merlin is a sequenced-assembly intermediate; hidden from the creative tab (still registered).
        output.accept(TURBOPUMP.get());
        output.accept(FACEPLATE.get());
        output.accept(CHAMBER.get());
        output.accept(JACKET.get());
        output.accept(CONTROLLER.get());
        output.accept(GIMBAL.get());
        output.accept(NOZZLE_EXTENSION.get());
        output.accept(TEA_TEB_CHARGE.get());
        output.accept(TEA_TEB.get());
        output.accept(MISSION_PATCH.get());
        output.accept(typed(UNTESTED.get(), MerlinType.SEA_LEVEL));
        output.accept(typed(UNTESTED.get(), MerlinType.MVAC));
        output.accept(engine(MerlinType.SEA_LEVEL));
        output.accept(engine(MerlinType.MVAC));
        output.accept(TEST_STAND.get());
        output.accept(HORIZONTAL_TEST_STAND.get());
        output.accept(TEST_STAND_CONTROLLER.get());
    }

    private static DeferredHolder<Item, Item> item(String path) {
        return ITEMS.register(path, () -> new Item(new Item.Properties()));
    }

    private static ItemStack typed(Item item, MerlinType type) {
        ItemStack stack = new ItemStack(item);
        MerlinData.writeUntested(stack, type);
        return stack;
    }

    private static ItemStack engine(MerlinType type) {
        ItemStack stack = new ItemStack(ENGINE.get());
        MerlinData.writeEngine(stack, 85, 0, type);
        return stack;
    }
}
