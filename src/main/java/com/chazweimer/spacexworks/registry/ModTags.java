package com.chazweimer.spacexworks.registry;

import com.chazweimer.spacexworks.SpaceXWorks;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.material.Fluid;

public final class ModTags {
    public static final TagKey<Block> PROPELLANT_STORAGE = TagKey.create(
            Registries.BLOCK, SpaceXWorks.id("propellant_storage"));
    public static final TagKey<Block> INSULATED_TANKS = TagKey.create(
            Registries.BLOCK, SpaceXWorks.id("insulated_tanks"));
    public static final TagKey<Fluid> RP1_FEEDSTOCK = TagKey.create(
            Registries.FLUID, SpaceXWorks.id("rp1_feedstock"));

    /** Common wrench tag (spacexworks:wrench, Create's wrench and other mods' wrenches). */
    public static final TagKey<net.minecraft.world.item.Item> WRENCHES = TagKey.create(
            Registries.ITEM, net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("c", "tools/wrench"));

    public static final TagKey<Fluid> CRUDE_OIL = TagKey.create(
            Registries.FLUID, net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("c", "crude_oil"));
    /** RP-1 Refinery only: any crude oil, plus the existing naphtha feedstock. Create mixing keeps rp1_feedstock. */
    public static final TagKey<Fluid> REFINERY_FEEDSTOCK = TagKey.create(
            Registries.FLUID, SpaceXWorks.id("refinery_feedstock"));

    private ModTags() {}
}
