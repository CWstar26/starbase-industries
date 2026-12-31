package com.chazweimer.spacexworks.registry;

import com.chazweimer.spacexworks.SpaceXWorks;
import com.chazweimer.spacexworks.starship.RaptorItem;
import com.chazweimer.spacexworks.starship.StarshipStageBlock;
import com.chazweimer.spacexworks.starship.StarshipStageBlockEntity;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Phase 4 (Starship): Raptor engines, Super Heavy, ship, flight entity, and the Pad B tower. */
public final class ModStarship {
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(SpaceXWorks.MOD_ID);
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(SpaceXWorks.MOD_ID);
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, SpaceXWorks.MOD_ID);
    public static final DeferredRegister<net.minecraft.world.entity.EntityType<?>> ENTITIES =
            DeferredRegister.create(Registries.ENTITY_TYPE, SpaceXWorks.MOD_ID);

    public static final DeferredItem<RaptorItem> UNTESTED_RAPTOR = ITEMS.register("untested_raptor",
            () -> new RaptorItem(new Item.Properties().stacksTo(1), false));
    public static final DeferredItem<RaptorItem> RAPTOR_ENGINE = ITEMS.register("raptor_engine",
            () -> new RaptorItem(new Item.Properties().stacksTo(1), true));

    public static final DeferredBlock<StarshipStageBlock> SUPER_HEAVY = BLOCKS.register("super_heavy",
            () -> new StarshipStageBlock(false));
    public static final DeferredBlock<StarshipStageBlock> STARSHIP_SHIP = BLOCKS.register("starship_ship",
            () -> new StarshipStageBlock(true));
    public static final DeferredItem<BlockItem> SUPER_HEAVY_ITEM = ITEMS.register("super_heavy",
            () -> new BlockItem(SUPER_HEAVY.get(), new Item.Properties().stacksTo(1)));
    public static final DeferredItem<BlockItem> STARSHIP_SHIP_ITEM = ITEMS.register("starship_ship",
            () -> new BlockItem(STARSHIP_SHIP.get(), new Item.Properties().stacksTo(1)));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<StarshipStageBlockEntity>> STAGE_BE =
            BLOCK_ENTITIES.register("starship_stage", () -> BlockEntityType.Builder.of(StarshipStageBlockEntity::new,
                    SUPER_HEAVY.get(), STARSHIP_SHIP.get()).build(null));

    public static final DeferredHolder<net.minecraft.world.entity.EntityType<?>,
            net.minecraft.world.entity.EntityType<com.chazweimer.spacexworks.starship.StarshipFlightEntity>> FLIGHT =
            ENTITIES.register("starship_flight", () -> net.minecraft.world.entity.EntityType.Builder
                    .<com.chazweimer.spacexworks.starship.StarshipFlightEntity>of(
                            com.chazweimer.spacexworks.starship.StarshipFlightEntity::new,
                            net.minecraft.world.entity.MobCategory.MISC)
                    .sized(0.9F, 0.9F).clientTrackingRange(16).updateInterval(1).noSummon().build("starship_flight"));

    private ModStarship() {}

    public static void register(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        ENTITIES.register(modBus);
    }

    public static void addCreative(CreativeModeTab.Output output) {
        output.accept(UNTESTED_RAPTOR.get());
        output.accept(SUPER_HEAVY_ITEM.get());
        output.accept(STARSHIP_SHIP_ITEM.get());
    }
}
