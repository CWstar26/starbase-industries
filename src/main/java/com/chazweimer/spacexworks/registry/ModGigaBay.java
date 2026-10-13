package com.chazweimer.spacexworks.registry;

import com.chazweimer.spacexworks.SpaceXWorks;
import com.chazweimer.spacexworks.recipe.GigaBayRecipe;
import com.chazweimer.spacexworks.gigabay.GigaBayControllerBlock;
import com.chazweimer.spacexworks.gigabay.GigaBayControllerBlockEntity;
import com.chazweimer.spacexworks.gigabay.GigaBayMenu;
import com.chazweimer.spacexworks.gigabay.GigaBayPortBlock;
import net.minecraft.world.inventory.MenuType;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import com.chazweimer.spacexworks.gigabay.GigaBayPortBlockEntity;
import java.util.List;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.TransparentBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Giga Bay blocks, recipe type, and launch particles. Multiblock logic is not defined yet. */
public final class ModGigaBay {
    public static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(Registries.BLOCK, SpaceXWorks.MOD_ID);
    public static final DeferredRegister<Item> ITEMS = DeferredRegister.create(Registries.ITEM, SpaceXWorks.MOD_ID);
    public static final DeferredRegister<ParticleType<?>> PARTICLES = DeferredRegister.create(Registries.PARTICLE_TYPE, SpaceXWorks.MOD_ID);
    public static final DeferredRegister<RecipeType<?>> RECIPE_TYPES = DeferredRegister.create(Registries.RECIPE_TYPE, SpaceXWorks.MOD_ID);
    public static final DeferredRegister<RecipeSerializer<?>> RECIPE_SERIALIZERS = DeferredRegister.create(Registries.RECIPE_SERIALIZER, SpaceXWorks.MOD_ID);

    public static final DeferredHolder<Block, Block> CASING = BLOCKS.register("giga_bay_casing", () -> new Block(solid()));
    public static final DeferredHolder<Block, Block> FRAME = BLOCKS.register("giga_bay_frame", () -> new Block(solid().noOcclusion()));
    public static final DeferredHolder<Block, Block> GLASS = BLOCKS.register("giga_bay_glass", () -> new TransparentBlock(
            solid().noOcclusion().sound(SoundType.GLASS).isViewBlocking((s, l, p) -> false).isSuffocating((s, l, p) -> false)
                    .isRedstoneConductor((s, l, p) -> false)));
    public static final DeferredHolder<Block, Block> CONTROLLER = BLOCKS.register("giga_bay_controller", () -> new GigaBayControllerBlock(solid()));
    public static final DeferredHolder<Block, Block> ENERGY_PORT = BLOCKS.register("giga_bay_energy_port", () -> new GigaBayPortBlock(solid(), GigaBayPortBlock.Kind.ENERGY));
    public static final DeferredHolder<Block, Block> ITEM_PORT = BLOCKS.register("giga_bay_item_port", () -> new GigaBayPortBlock(solid(), GigaBayPortBlock.Kind.ITEM));
    public static final DeferredHolder<Block, Block> FLUID_PORT = BLOCKS.register("giga_bay_fluid_port", () -> new GigaBayPortBlock(solid(), GigaBayPortBlock.Kind.FLUID));

    public static final List<DeferredHolder<Item, BlockItem>> BLOCK_ITEMS = List.of(
            blockItem("giga_bay_casing", CASING), blockItem("giga_bay_frame", FRAME), blockItem("giga_bay_glass", GLASS),
            blockItem("giga_bay_controller", CONTROLLER), blockItem("giga_bay_energy_port", ENERGY_PORT),
            blockItem("giga_bay_item_port", ITEM_PORT), blockItem("giga_bay_fluid_port", FLUID_PORT));

    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, SpaceXWorks.MOD_ID);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<GigaBayControllerBlockEntity>> CONTROLLER_BE =
            BLOCK_ENTITIES.register("giga_bay_controller", () -> BlockEntityType.Builder.of(
                    GigaBayControllerBlockEntity::new, CONTROLLER.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<GigaBayPortBlockEntity>> PORT_BE =
            BLOCK_ENTITIES.register("giga_bay_port", () -> BlockEntityType.Builder.of(
                    GigaBayPortBlockEntity::new, ENERGY_PORT.get(), ITEM_PORT.get(), FLUID_PORT.get()).build(null));

    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> ENGINE_FLAME =
            PARTICLES.register("engine_flame", () -> new SimpleParticleType(false));
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> LAUNCH_SMOKE =
            PARTICLES.register("launch_smoke", () -> new SimpleParticleType(false));

    public static final DeferredHolder<RecipeType<?>, RecipeType<GigaBayRecipe>> GIGA_BAY_TYPE =
            RECIPE_TYPES.register("giga_bay", () -> RecipeType.simple(SpaceXWorks.id("giga_bay")));
    public static final DeferredHolder<RecipeSerializer<?>, RecipeSerializer<GigaBayRecipe>> GIGA_BAY_SERIALIZER =
            RECIPE_SERIALIZERS.register("giga_bay", () -> GigaBayRecipe.SERIALIZER);

    public static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, SpaceXWorks.MOD_ID);
    public static final DeferredHolder<MenuType<?>, MenuType<GigaBayMenu>> GIGA_BAY_MENU =
            MENUS.register("giga_bay", () -> IMenuTypeExtension.create(GigaBayMenu::fromNetwork));

    private ModGigaBay() {}

    private static BlockBehaviour.Properties solid() {
        return BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(5.0F, 6.0F).sound(SoundType.METAL);
    }

    private static DeferredHolder<Item, BlockItem> blockItem(String path, DeferredHolder<Block, ? extends Block> block) {
        return ITEMS.register(path, () -> new BlockItem(block.get(), new Item.Properties()));
    }

    public static void register(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        PARTICLES.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        modBus.addListener(ModGigaBay::registerCapabilities);
        RECIPE_TYPES.register(modBus);
        RECIPE_SERIALIZERS.register(modBus);
        MENUS.register(modBus);
    }

    private static void registerCapabilities(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, PORT_BE.get(), GigaBayPortBlockEntity::energy);
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, PORT_BE.get(), GigaBayPortBlockEntity::items);
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, PORT_BE.get(), GigaBayPortBlockEntity::fluids);
    }

    public static void addCreative(CreativeModeTab.Output output) {
        BLOCK_ITEMS.forEach(item -> output.accept(item.get()));
    }
}
